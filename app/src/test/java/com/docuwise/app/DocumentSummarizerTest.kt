package com.docuwise.app

import com.docuwise.app.ai.DocumentSummarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSummarizerTest {

    private val summarizer = DocumentSummarizer()

    @Test
    fun testSummarizeExtractsKeySentencesAndEntities() {
        val sampleText = """
            This commercial agreement is made on October 15, 2026 between Alpha Corp and Beta Ltd.
            The total compensation payable under this agreement is $15,000 within 30 days of invoice receipt.
            Both parties agree to maintain strict confidentiality regarding all proprietary information disclosed.
            Any late payments will incur an interest charge of 5% per month.
            The agreement shall remain valid for a period of twelve months unless terminated earlier.
        """.trimIndent()

        val summary = summarizer.summarize(sampleText, maxSentences = 2)

        assertTrue(summary.keyTakeaways.isNotEmpty())
        assertTrue(summary.wordCount > 20)
        assertTrue(summary.detectedEntities.isNotEmpty())
        // Should detect the $15,000 entity
        assertTrue(summary.detectedEntities.any { it.contains("15,000") || it.contains("$") })
    }

    @Test
    fun testEmptyTextHandling() {
        val summary = summarizer.summarize("")
        assertEquals(0, summary.keyTakeaways.size)
        assertEquals(0, summary.wordCount)
    }
}
