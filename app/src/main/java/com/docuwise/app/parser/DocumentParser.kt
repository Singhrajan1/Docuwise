package com.docuwise.app.parser

import android.graphics.Bitmap
import com.docuwise.app.data.model.DocumentFormat
import java.io.File

interface DocumentParser {
    val supportedFormat: DocumentFormat

    fun getPageCount(file: File): Int

    fun extractText(file: File, maxPages: Int = 50, maxWords: Int = 100_000): String

    fun renderThumbnail(file: File, pageIndex: Int = 0, width: Int = 400, height: Int = 600): Bitmap?
}
