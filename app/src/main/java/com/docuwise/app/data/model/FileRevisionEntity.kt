package com.docuwise.app.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "file_revisions",
    indices = [Index(value = ["documentId"])]
)
data class FileRevisionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val documentId: Long,
    val revisionNumber: Int,
    val modifiedTimestamp: Long,
    val previousHash: String?,
    val newHash: String?,
    val previousSize: Long,
    val newSize: Long,
    val changeSummary: String? = null
)
