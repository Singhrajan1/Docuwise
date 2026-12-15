package com.docuwise.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Environment
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.docuwise.app.DocuWiseApp
import com.docuwise.app.MainActivity
import com.docuwise.app.R
import com.docuwise.app.classifier.CategoryClassifier
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.data.model.DocumentFormat
import com.docuwise.app.data.model.DuplicateGroupEntity
import com.docuwise.app.data.model.DuplicateType
import com.docuwise.app.data.model.FileRevisionEntity
import com.docuwise.app.hashing.HashUtils
import com.docuwise.app.parser.PdfParserImpl
import com.docuwise.app.ui.screens.overview.formatBytes
import com.docuwise.app.similarity.MinHashEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class ScanProgress(
    val isRunning: Boolean = false,
    val currentFileName: String = "",
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val statusMessage: String = "Ready to scan"
)

class ScanForegroundService : Service() {

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var scanJob: Job? = null

    private val pdfParser = PdfParserImpl()
    private val classifier = CategoryClassifier()
    private val minHashEngine = MinHashEngine()

    inner class LocalBinder : Binder() {
        fun getService(): ScanForegroundService = this@ScanForegroundService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    companion object {
        private const val TAG = "ScanForegroundService"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START_SCAN = "ACTION_START_SCAN"
        const val ACTION_STOP_SCAN = "ACTION_STOP_SCAN"

        private val _scanProgress = MutableStateFlow(ScanProgress())
        val scanProgress: StateFlow<ScanProgress> = _scanProgress.asStateFlow()

        fun startScan(context: Context) {
            val intent = Intent(context, ScanForegroundService::class.java).apply {
                action = ACTION_START_SCAN
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopScan(context: Context) {
            val intent = Intent(context, ScanForegroundService::class.java).apply {
                action = ACTION_STOP_SCAN
            }
            context.startService(intent)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_SCAN -> {
                startForeground(NOTIFICATION_ID, buildNotification("Initializing scanner...", 0, 0))
                startScanningPipeline()
            }
            ACTION_STOP_SCAN -> {
                scanJob?.cancel()
                _scanProgress.value = _scanProgress.value.copy(isRunning = false, statusMessage = "Scan cancelled")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun cleanPdfBoxScratch() {
        try {
            val cacheDir = applicationContext.cacheDir
            val scratchDir = File(cacheDir, "pdfbox_scratch")
            if (scratchDir.exists() && scratchDir.isDirectory) {
                scratchDir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Throwable) {}
    }

    private fun startScanningPipeline() {
        scanJob?.cancel()
        scanJob = serviceScope.launch {
            try {
                cleanPdfBoxScratch()
                _scanProgress.value = ScanProgress(isRunning = true, statusMessage = "Discovering PDF files...")

                val root = Environment.getExternalStorageDirectory()
                val pdfFiles = mutableListOf<File>()
                crawlDirectory(root, pdfFiles)

                val total = pdfFiles.size
                _scanProgress.value = ScanProgress(
                    isRunning = true,
                    totalCount = total,
                    statusMessage = "Found $total PDFs. Indexing metadata..."
                )

                val documentDao = DocuWiseApp.getDatabase(applicationContext).documentDao()

                // 1. Process files and populate/update Room
                for ((index, file) in pdfFiles.withIndex()) {
                    val current = index + 1
                    _scanProgress.value = ScanProgress(
                        isRunning = true,
                        currentFileName = file.name,
                        processedCount = current,
                        totalCount = total,
                        statusMessage = "Processing ($current/$total): ${file.name}"
                    )
                    updateNotification("Scanning ($current/$total)", file.name, current, total)

                    try {
                        val existing = documentDao.getDocumentByPath(file.absolutePath)
                        val isModified = existing != null && (existing.lastModified != file.lastModified() || existing.fileSizeBytes != file.length())

                        if (existing == null || isModified) {
                            // Extract text & metadata safely
                            val pageCount = pdfParser.getPageCount(file)
                            val text = pdfParser.extractText(file, maxPages = 20)
                            val isScanned = text.isBlank()
                            val category = classifier.classify(file, text, pageCount)
                            val sparseHash = HashUtils.computeSparseHash(file)
                            val minHashSig = if (!isScanned) {
                                minHashEngine.serializeSignature(minHashEngine.computeSignature(text.take(10000)))
                            } else null

                            val nextRevNumber = if (isModified) existing!!.revisionCount + 1 else 1

                            val doc = DocumentEntity(
                                id = existing?.id ?: 0,
                                absolutePath = file.absolutePath,
                                fileName = file.name,
                                parentFolder = file.parent ?: "",
                                fileSizeBytes = file.length(),
                                format = DocumentFormat.PDF,
                                category = if (existing?.userCategoryOverride == true) existing.category else category,
                                pageCount = pageCount,
                                sparseHash = sparseHash,
                                fullSha256 = null, // Computed progressively in duplicate stage
                                minHashSignature = minHashSig,
                                extractedTextSnippet = text.take(8000),
                                isScanned = isScanned,
                                lastModified = file.lastModified(),
                                indexedAt = System.currentTimeMillis(),
                                revisionCount = nextRevNumber
                            )
                            val docId = documentDao.insertDocument(doc)

                            if (isModified) {
                                val sizeDiff = file.length() - existing!!.fileSizeBytes
                                val diffSign = if (sizeDiff >= 0) "+${formatBytes(sizeDiff)}" else "-${formatBytes(-sizeDiff)}"
                                val revision = FileRevisionEntity(
                                    documentId = if (existing.id != 0L) existing.id else docId,
                                    revisionNumber = nextRevNumber,
                                    modifiedTimestamp = file.lastModified(),
                                    previousHash = existing.sparseHash ?: existing.fullSha256,
                                    newHash = sparseHash,
                                    previousSize = existing.fileSizeBytes,
                                    newSize = file.length(),
                                    changeSummary = "Document updated on disk ($diffSign, $pageCount pages)"
                                )
                                documentDao.insertFileRevision(revision)
                            }
                        }
                    } catch (t: Throwable) {
                        if (t is OutOfMemoryError) {
                            System.gc()
                        }
                        Log.e(TAG, "Error processing file: ${file.name}", t)
                        // Fallback: index basic metadata so the file is not lost and pipeline proceeds
                        try {
                            val existing = documentDao.getDocumentByPath(file.absolutePath)
                            if (existing == null) {
                                val fallbackDoc = DocumentEntity(
                                    id = 0,
                                    absolutePath = file.absolutePath,
                                    fileName = file.name,
                                    parentFolder = file.parent ?: "",
                                    fileSizeBytes = file.length(),
                                    format = DocumentFormat.PDF,
                                    category = classifier.classify(file, "", 0),
                                    pageCount = 0,
                                    sparseHash = HashUtils.computeSparseHash(file),
                                    fullSha256 = null,
                                    minHashSignature = null,
                                    extractedTextSnippet = "",
                                    isScanned = true,
                                    lastModified = file.lastModified(),
                                    indexedAt = System.currentTimeMillis(),
                                    revisionCount = 1
                                )
                                documentDao.insertDocument(fallbackDoc)
                            }
                        } catch (inner: Throwable) {
                            Log.e(TAG, "Failed fallback insert for ${file.name}", inner)
                        }
                    }
                }

                // 2. Perform 3-Stage Exact Deduplication
                _scanProgress.value = _scanProgress.value.copy(statusMessage = "Analyzing exact duplicates...")
                runExactDeduplication(documentDao)

                // 3. Perform Near-Duplicate Analysis (MinHash)
                _scanProgress.value = _scanProgress.value.copy(statusMessage = "Analyzing similar files...")
                runNearDuplicateAnalysis(documentDao)

                _scanProgress.value = ScanProgress(
                    isRunning = false,
                    processedCount = total,
                    totalCount = total,
                    statusMessage = "Scan complete. $total files indexed."
                )
            } catch (t: Throwable) {
                if (t is OutOfMemoryError) {
                    System.gc()
                }
                Log.e(TAG, "Scan pipeline interrupted", t)
                _scanProgress.value = _scanProgress.value.copy(
                    isRunning = false,
                    statusMessage = "Scan completed with warnings"
                )
            } finally {
                cleanPdfBoxScratch()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private suspend fun runExactDeduplication(documentDao: com.docuwise.app.data.local.DocumentDao) {
        try {
            val sizeCollisions = documentDao.getPotentialExactDuplicatesBySize()
            val sizeGroups = sizeCollisions.groupBy { it.fileSizeBytes }

            val duplicateGroupsToInsert = mutableListOf<DuplicateGroupEntity>()

            for ((_, group) in sizeGroups) {
                if (group.size < 2) continue

                // Stage 2: Sparse Hash collision check
                val sparseGroups = group.groupBy { it.sparseHash }
                for ((_, sparseCollisions) in sparseGroups) {
                    if (sparseCollisions.size < 2) continue

                    // Stage 3: Full SHA-256 computation
                    val fullHashDocs = mutableListOf<DocumentEntity>()
                    for (doc in sparseCollisions) {
                        val file = File(doc.absolutePath)
                        if (!file.exists()) continue
                        val fullHash = doc.fullSha256 ?: HashUtils.computeFullSha256(file)
                        val updated = doc.copy(fullSha256 = fullHash)
                        documentDao.updateDocument(updated)
                        fullHashDocs.add(updated)
                    }

                    // Group by Full SHA-256
                    val exactMatches = fullHashDocs.groupBy { it.fullSha256 }
                    for ((fullHash, matches) in exactMatches) {
                        if (fullHash != null && matches.size > 1) {
                            val clusterId = "exact_" + UUID.randomUUID().toString().take(8)
                            val sortedByDate = matches.sortedBy { it.lastModified }
                            val primaryDoc = sortedByDate.first() // Oldest = primary
                            val reclaimableBytes = sortedByDate.drop(1).sumOf { it.fileSizeBytes }

                            duplicateGroupsToInsert.add(
                                DuplicateGroupEntity(
                                    clusterId = clusterId,
                                    type = DuplicateType.EXACT,
                                    documentCount = matches.size,
                                    primaryDocumentId = primaryDoc.id,
                                    totalReclaimableBytes = reclaimableBytes,
                                    similarityPercentage = 100
                                )
                            )

                            for (match in matches) {
                                documentDao.updateDocument(
                                    match.copy(
                                        duplicateClusterId = clusterId,
                                        isExactDuplicate = true,
                                        similarityScore = 1.0f
                                    )
                                )
                            }
                        }
                    }
                }
            }

            documentDao.insertDuplicateGroups(duplicateGroupsToInsert)
        } catch (t: Throwable) {
            if (t is OutOfMemoryError) System.gc()
            Log.e(TAG, "Error in exact deduplication", t)
        }
    }

    private suspend fun runNearDuplicateAnalysis(documentDao: com.docuwise.app.data.local.DocumentDao) {
        try {
            val allPdfs = documentDao.getAllPdfDocuments().filter {
                !it.isExactDuplicate && !it.isScanned && it.minHashSignature != null
            }

            val similarGroups = mutableListOf<DuplicateGroupEntity>()
            val visitedIds = mutableSetOf<Long>()

            for (i in allPdfs.indices) {
                val docA = allPdfs[i]
                if (docA.id in visitedIds) continue

                val sigA = minHashEngine.deserializeSignature(docA.minHashSignature) ?: continue
                val clusterMatches = mutableListOf(docA)

                for (j in i + 1 until allPdfs.size) {
                    val docB = allPdfs[j]
                    if (docB.id in visitedIds) continue

                    val sigB = minHashEngine.deserializeSignature(docB.minHashSignature) ?: continue
                    val similarity = minHashEngine.estimateSimilarity(sigA, sigB)

                    // Near Match cutoff: 90%
                    if (similarity >= 0.88f && similarity < 0.999f) {
                        clusterMatches.add(docB)
                        visitedIds.add(docB.id)
                    }
                }

                if (clusterMatches.size > 1) {
                    visitedIds.add(docA.id)
                    val clusterId = "similar_" + UUID.randomUUID().toString().take(8)
                    val sorted = clusterMatches.sortedBy { it.lastModified }
                    val primary = sorted.first()
                    val reclaimable = sorted.drop(1).sumOf { it.fileSizeBytes }

                    similarGroups.add(
                        DuplicateGroupEntity(
                            clusterId = clusterId,
                            type = DuplicateType.SIMILAR,
                            documentCount = clusterMatches.size,
                            primaryDocumentId = primary.id,
                            totalReclaimableBytes = reclaimable,
                            similarityPercentage = 92
                        )
                    )

                    for (doc in clusterMatches) {
                        documentDao.updateDocument(
                            doc.copy(
                                duplicateClusterId = clusterId,
                                isSimilarDuplicate = true,
                                similarityScore = 0.92f
                            )
                        )
                    }
                }
            }

            documentDao.insertDuplicateGroups(similarGroups)
        } catch (t: Throwable) {
            if (t is OutOfMemoryError) System.gc()
            Log.e(TAG, "Error in near duplicate analysis", t)
        }
    }

    private fun crawlDirectory(dir: File, result: MutableList<File>) {
        if (!dir.exists() || !dir.isDirectory || dir.name.startsWith(".")) return

        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory) {
                // Ignore hidden folders, Android/data, and our bin folder
                if (!file.name.startsWith(".") && file.name != ".docuwise_bin" && !file.absolutePath.contains("Android/data")) {
                    crawlDirectory(file, result)
                }
            } else if (file.isFile && file.extension.equals("pdf", ignoreCase = true)) {
                result.add(file)
            }
        }
    }

    private fun buildNotification(title: String, current: Int, total: Int): Notification {
        val launchIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, ScanForegroundService::class.java).apply {
            action = ACTION_STOP_SCAN
        }
        val cancelPendingIntent = PendingIntent.getService(
            this, 1, cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, DocuWiseApp.SCAN_NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.scan_notification_title))
            .setContentText(title)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentIntent(pendingIntent)
            .setProgress(total, current, total == 0)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(title: String, text: String, current: Int, total: Int) {
        val notification = buildNotification("$title: $text", current, total)
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager?.notify(NOTIFICATION_ID, notification)
    }
}
