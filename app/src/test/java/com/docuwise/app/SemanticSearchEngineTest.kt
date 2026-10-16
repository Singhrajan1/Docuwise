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

        // Natural language query with stop words should still find doc2
        val nlResults = engine.search("where are my lecture notes for the exam", documents)
        assertTrue(nlResults.isNotEmpty())
        assertEquals(2L, nlResults.first().document.id)
    }

    @Test
    fun testStopWordsDoNotMatchUnrelatedDocuments() {
        val doc1 = DocumentEntity(
            id = 1,
            absolutePath = "/storage/emulated/0/Download/FileA.pdf",
            fileName = "FileA.pdf",
            parentFolder = "/storage/emulated/0/Download",
            fileSizeBytes = 50000,
            extractedTextSnippet = "This is a document in a folder on the disk with some content"
        )
        // Searching for pure stop words should return empty
        val results = engine.search("what is in the and of", listOf(doc1))
        assertTrue(results.isEmpty())
    }

    @Test
    fun testEmptyQueryReturnsEmptyList() {
        val results = engine.search("", emptyList())
        assertTrue(results.isEmpty())
    }
}
