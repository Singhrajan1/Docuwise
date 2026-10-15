package com.docuwise.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.concurrent.TimeUnit

@Entity(tableName = "bin_items")
data class BinItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val originalAbsolutePath: String,
    val binAbsolutePath: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val format: DocumentFormat = DocumentFormat.PDF,
    val deletedTimestamp: Long = System.currentTimeMillis()
) {
    fun daysRemaining(retentionDays: Int = 15): Int {
        val elapsedMillis = System.currentTimeMillis() - deletedTimestamp
        val elapsedDays = TimeUnit.MILLISECONDS.toDays(elapsedMillis).toInt()
        return (retentionDays - elapsedDays).coerceAtLeast(0)
    }

    fun isExpired(retentionDays: Int = 15): Boolean {
        val elapsedMillis = System.currentTimeMillis() - deletedTimestamp
        return elapsedMillis >= TimeUnit.DAYS.toMillis(retentionDays.toLong())
    }
}
