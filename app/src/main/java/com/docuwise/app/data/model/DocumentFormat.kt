package com.docuwise.app.data.model

enum class DocumentFormat(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    TXT("txt", "text/plain"),
    EPUB("epub", "application/epub+zip"),
    IMAGE("img", "image/*"),
    OTHER("", "*/*");

    companion object {
        fun fromExtension(ext: String): DocumentFormat {
            return entries.find { it.extension.equals(ext, ignoreCase = true) } ?: OTHER
        }
    }
}
