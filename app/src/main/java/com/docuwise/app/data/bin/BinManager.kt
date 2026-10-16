package com.docuwise.app.data.bin

import android.content.Context
import android.os.Environment
import com.docuwise.app.data.local.BinDao
import com.docuwise.app.data.local.DocumentDao
import com.docuwise.app.data.model.BinItemEntity
import com.docuwise.app.data.model.DocumentEntity
import com.docuwise.app.data.model.DocumentFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

class BinManager(
    private val context: Context,
    private val binDao: BinDao,
    private val documentDao: DocumentDao
) {

    // Isolated directory on external storage root: .docuwise_bin/
    private val binDir: File by lazy {
        val root = Environment.getExternalStorageDirectory()
        val dir = File(root, ".docuwise_bin")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        dir
    }

    suspend fun moveToBin(document: DocumentEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            val clusterId = document.duplicateClusterId ?: documentDao.getDocumentById(document.id)?.duplicateClusterId

            val sourceFile = File(document.absolutePath)
            if (!sourceFile.exists()) {
                documentDao.deleteDocumentById(document.id)
                handleDuplicateClusterAfterDelete(clusterId)
                return@withContext false
            }

            // Create target file in bin with unique name to prevent collisions
            val uniqueSuffix = UUID.randomUUID().toString().take(8)
            val binTargetFile = File(binDir, "${sourceFile.nameWithoutExtension}_$uniqueSuffix.${sourceFile.extension}")

            // Move file (try rename, fallback to copy + delete)
            val moved = if (sourceFile.renameTo(binTargetFile)) {
                true
            } else {
                copyAndDelete(sourceFile, binTargetFile)
            }

            if (moved) {
                // Record in Bin Table
                val binItem = BinItemEntity(
                    originalAbsolutePath = document.absolutePath,
                    binAbsolutePath = binTargetFile.absolutePath,
                    fileName = document.fileName,
                    fileSizeBytes = document.fileSizeBytes,
                    pageCount = document.pageCount,
                    format = document.format,
                    deletedTimestamp = System.currentTimeMillis()
                )
                binDao.insertBinItem(binItem)

                // Remove from Active Documents Table
                documentDao.deleteDocumentById(document.id)

                // Maintain Duplicate Cluster & Dissolve if < 2 copies left
                handleDuplicateClusterAfterDelete(clusterId)

                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private suspend fun handleDuplicateClusterAfterDelete(clusterId: String?) {
        if (clusterId.isNullOrBlank()) return
        val remainingDocs = documentDao.getDocumentsByClusterId(clusterId)
        if (remainingDocs.size <= 1) {
            // Cluster dissolved: delete group record completely
            documentDao.deleteDuplicateGroupByClusterId(clusterId)
            // If 1 solitary file left, it is no longer a duplicate
            if (remainingDocs.size == 1) {
                documentDao.clearDuplicateAssociationForDocument(remainingDocs[0].id)
            }
        } else {
            // 2 or more files still exist: recalculate primary and reclaimable storage
            val sorted = remainingDocs.sortedBy { it.lastModified }
            val newPrimary = sorted.first()
            val newReclaimableBytes = sorted.drop(1).sumOf { it.fileSizeBytes }
            documentDao.updateDuplicateGroupStats(
                clusterId = clusterId,
                count = remainingDocs.size,
                primaryDocId = newPrimary.id,
                reclaimableBytes = newReclaimableBytes
            )
        }
    }

    suspend fun restoreFromBin(binItem: BinItemEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            val binFile = File(binItem.binAbsolutePath)
            val originalFile = File(binItem.originalAbsolutePath)

            if (!binFile.exists()) {
                binDao.deleteBinItemById(binItem.id)
                return@withContext false
            }

            // Ensure parent directory exists
            originalFile.parentFile?.let { if (!it.exists()) it.mkdirs() }

            val restored = if (binFile.renameTo(originalFile)) {
                true
            } else {
                copyAndDelete(binFile, originalFile)
            }

            if (restored) {
                binDao.deleteBinItemById(binItem.id)

                // Re-insert into active documents
                val doc = DocumentEntity(
                    absolutePath = originalFile.absolutePath,
                    fileName = originalFile.name,
                    parentFolder = originalFile.parent ?: "",
                    fileSizeBytes = originalFile.length(),
                    format = binItem.format,
                    pageCount = binItem.pageCount,
                    lastModified = originalFile.lastModified(),
                    indexedAt = System.currentTimeMillis()
                )
                documentDao.insertDocument(doc)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun permanentlyDelete(binItem: BinItemEntity): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(binItem.binAbsolutePath)
            if (file.exists()) {
                file.delete()
            }
            binDao.deleteBinItemById(binItem.id)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun emptyBin(): Int = withContext(Dispatchers.IO) {
        var count = 0
        try {
            val files = binDir.listFiles()
            files?.forEach { file ->
                if (file.delete()) count++
            }
            binDao.clearAllBinItems()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        count
    }

    private fun copyAndDelete(source: File, destination: File): Boolean {
        return try {
            FileInputStream(source).use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            }
            source.delete()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
