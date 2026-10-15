package com.docuwise.app

import com.docuwise.app.ai.SemanticSearchEngine
import com.docuwise.app.data.model.DocumentCategory
import com.docuwise.app.data.model.DocumentEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticSearchEngineTest {

    private val engine = SemanticSearchEngine()

    @Test
    fun testSemanticExpansionMatchesSynonyms() {
        val doc1 = DocumentEntity(
            id = 1,
            absolutePath = "/storage/emulated/0/Download/IRS_Form_1040.pdf",
            fileName = "IRS_Form_1040.pdf",
            parentFolder = "/storage/emulated/0/Download",
            fileSizeBytes = 50000,
            category = DocumentCategory.FINANCE,
            extractedTextSnippet = "Internal Revenue Service tax return form for reporting income and deductions"
        )
        val doc2 = DocumentEntity(
            id = 2,
            absolutePath = "/storage/emulated/0/Documents/Lecture_Physics_101.pdf",
            fileName = "Lecture_Physics_101.pdf",
            parentFolder = "/storage/emulated/0/Documents",
            fileSizeBytes = 120000,
            category = DocumentCategory.ACADEMICS,
            extractedTextSnippet = "Quantum mechanics introduction, syllabus, and exam schedule"
        )

        val documents = listOf(doc1, doc2)

        // Searching for "tax" should find doc1 with high score
        val taxResults = engine.search("taxes", documents)
        assertTrue(taxResults.isNotEmpty())
        assertEquals(1L, taxResults.first().document.id)

        // Searching for "exam" should find doc2
        val examResults = engine.search("exam", documents)
        assertTrue(examResults.isNotEmpty())
        assertEquals(2L, examResults.first().document.id)
    }

    @Test
    fun testEmptyQueryReturnsEmptyList() {
        val results = engine.search("", emptyList())
        assertTrue(results.isEmpty())
    }
}
