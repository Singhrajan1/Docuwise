package com.docuwise.app.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "documents",
    indices = [
        Index(value = ["absolutePath"], unique = true),
        Index(value = ["fileSizeBytes"]),
        Index(value = ["fullSha256"]),
        Index(value = ["category"]),
        Index(value = ["duplicateClusterId"])
    ]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val absolutePath: String,
    val fileName: String,
    val parentFolder: String,
    val fileSizeBytes: Long,
    val format: DocumentFormat = DocumentFormat.PDF,
    val category: DocumentCategory = DocumentCategory.GENERAL,
    val userCategoryOverride: Boolean = false,
    val pageCount: Int = 0,
    val sparseHash: String? = null,
    val fullSha256: String? = null,
    val minHashSignature: String? = null, // serialized 128-int MinHash signature
    val extractedTextSnippet: String? = null,
    val isScanned: Boolean = false,
    val lastModified: Long = 0L,
    val indexedAt: Long = System.currentTimeMillis(),
    val duplicateClusterId: String? = null,
    val isExactDuplicate: Boolean = false,
    val isSimilarDuplicate: Boolean = false,
    val similarityScore: Float = 0f,
    val revisionCount: Int = 1
)
