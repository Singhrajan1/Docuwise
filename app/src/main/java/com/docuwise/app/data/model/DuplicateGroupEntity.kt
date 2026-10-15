package com.docuwise.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DuplicateType {
    EXACT,
    SIMILAR
}

@Entity(tableName = "duplicate_groups")
data class DuplicateGroupEntity(
    @PrimaryKey
    val clusterId: String,
    val type: DuplicateType,
    val documentCount: Int,
    val primaryDocumentId: Long,
    val totalReclaimableBytes: Long,
    val similarityPercentage: Int = 100
)
