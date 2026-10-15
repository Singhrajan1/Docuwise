package com.docuwise.app.parser

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.docuwise.app.data.model.DocumentFormat
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

class PdfParserImpl : DocumentParser {

    override val supportedFormat: DocumentFormat = DocumentFormat.PDF

    override fun getPageCount(file: File): Int {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        } catch (_: Exception) {
            try {
                PDDocument.load(file).use { doc ->
                    doc.numberOfPages
                }
            } catch (_: Exception) {
                0
            }
        }
    }

    override fun extractText(file: File, maxPages: Int, maxWords: Int): String {
        return try {
            PDDocument.load(file).use { doc ->
                if (doc.isEncrypted) {
                    return "[Encrypted PDF]"
                }
                val stripper = PDFTextStripper()
                stripper.startPage = 1
                stripper.endPage = minOf(doc.numberOfPages, maxPages)
                val fullText = stripper.getText(doc)

                // Limit words to avoid memory pressure
                val words = fullText.split("\\s+".toRegex()).take(maxWords)
                words.joinToString(" ")
            }
        } catch (_: Exception) {
            ""
        }
    }

    override fun renderThumbnail(file: File, pageIndex: Int, width: Int, height: Int): Bitmap? {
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
        } catch (_: Exception) {
            null
        }
    }
}
