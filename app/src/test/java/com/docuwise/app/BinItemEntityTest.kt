package com.docuwise.app

import com.docuwise.app.data.model.BinItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class BinItemEntityTest {

    @Test
    fun testNewlyDeletedItemHas15DaysRemaining() {
        val item = BinItemEntity(
            originalAbsolutePath = "/sdcard/Documents/contract.pdf",
            binAbsolutePath = "/sdcard/.docuwise_bin/contract_abc123.pdf",
            fileName = "contract.pdf",
            fileSizeBytes = 1024L * 500,
            pageCount = 4,
            deletedTimestamp = System.currentTimeMillis()
        )

        assertEquals(15, item.daysRemaining(15))
        assertFalse(item.isExpired(15))
    }

    @Test
    fun testItemDeleted10DaysAgoHas5DaysRemaining() {
        val tenDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(10)
        val item = BinItemEntity(
            originalAbsolutePath = "/sdcard/Downloads/notes.pdf",
            binAbsolutePath = "/sdcard/.docuwise_bin/notes_def456.pdf",
            fileName = "notes.pdf",
            fileSizeBytes = 1024L * 250,
            pageCount = 2,
            deletedTimestamp = tenDaysAgo
        )

        assertEquals(5, item.daysRemaining(15))
        assertFalse(item.isExpired(15))
    }

    @Test
    fun testItemDeleted16DaysAgoIsExpired() {
        val sixteenDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(16)
        val item = BinItemEntity(
            originalAbsolutePath = "/sdcard/Downloads/old.pdf",
            binAbsolutePath = "/sdcard/.docuwise_bin/old_xyz789.pdf",
            fileName = "old.pdf",
            fileSizeBytes = 1024L * 100,
            pageCount = 1,
            deletedTimestamp = sixteenDaysAgo
        )

        assertEquals(0, item.daysRemaining(15))
        assertTrue(item.isExpired(15))
    }
}
