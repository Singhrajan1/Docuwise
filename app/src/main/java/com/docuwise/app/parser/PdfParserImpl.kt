package com.docuwise.app.parser

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import com.docuwise.app.DocuWiseApp
import com.docuwise.app.data.model.DocumentFormat
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

class PdfParserImpl : DocumentParser {

    override val supportedFormat: DocumentFormat = DocumentFormat.PDF

    companion object {
        private const val TAG = "PdfParserImpl"
        // 2 MB max in-memory buffer before spooling pages to disk scratch file
        private const val MAX_MAIN_MEMORY_BYTES = 2L * 1024 * 1024

        fun createMemoryUsageSetting(): MemoryUsageSetting {
            return MemoryUsageSetting.setupMixed(MAX_MAIN_MEMORY_BYTES).apply {
                DocuWiseApp.instance?.cacheDir?.let { cacheDir ->
                    val tempDir = File(cacheDir, "pdfbox_scratch").apply {
                        if (!exists()) mkdirs()
                    }
                    setTempDir(tempDir)
                }
            }
        }
    }

    override fun getPageCount(file: File): Int {
        if (!file.exists() || file.length() == 0L) return 0
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        } catch (_: Throwable) {
            try {
                PDDocument.load(file, createMemoryUsageSetting()).use { doc ->
                    doc.numberOfPages
                }
            } catch (t: Throwable) {
                if (t is OutOfMemoryError) System.gc()
                Log.w(TAG, "Failed to get page count for ${file.name}: ${t.message}")
                0
            }
        }
    }

    override fun extractText(file: File, maxPages: Int, maxWords: Int): String {
        if (!file.exists() || file.length() == 0L) return ""

        val fileSize = file.length()
        // Safeguard against gigantic files: cap maxPages strictly to prevent excessive memory & I/O
        val effectiveMaxPages = when {
            fileSize > 50 * 1024 * 1024 -> minOf(maxPages, 2)
            fileSize > 20 * 1024 * 1024 -> minOf(maxPages, 5)
            fileSize > 10 * 1024 * 1024 -> minOf(maxPages, 15)
            else -> minOf(maxPages, 30)
        }

        return try {
            PDDocument.load(file, createMemoryUsageSetting()).use { doc ->
                if (doc.isEncrypted) {
                    return "[Encrypted PDF]"
                }
                val totalPages = doc.numberOfPages
                if (totalPages <= 0) return ""

                val stripper = PDFTextStripper()
                stripper.sortByPosition = true
                stripper.startPage = 1
                stripper.endPage = minOf(totalPages, effectiveMaxPages)
                val fullText = stripper.getText(doc) ?: ""

                // Limit words to avoid memory pressure
                val words = fullText.split("\\s+".toRegex()).take(maxWords)
                words.joinToString(" ")
            }
        } catch (t: Throwable) {
            if (t is OutOfMemoryError) {
                System.gc()
            }
            Log.w(TAG, "Failed to extract text for ${file.name}: ${t.message}")
            ""
        }
    }

    override fun renderThumbnail(file: File, pageIndex: Int, width: Int, height: Int): Bitmap? {
        if (!file.exists() || file.length() == 0L) return null
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex >= renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (t: Throwable) {
            if (t is OutOfMemoryError) {
                System.gc()
            }
            Log.w(TAG, "Failed to render thumbnail for ${file.name}: ${t.message}")
            null
        }
    }
}
