package com.docuwise.app

import com.docuwise.app.classifier.CategoryClassifier
import com.docuwise.app.data.model.DocumentCategory
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class CategoryClassifierTest {

    private val classifier = CategoryClassifier()

    @Test
    fun testFinanceClassification() {
        val file = File("Invoice_Oct2026.pdf")
        val text = "Invoice payment receipt. Bank account transaction details. Balance due: $500. GST tax included."
        val category = classifier.classify(file, text, pageCount = 2)
        assertEquals(DocumentCategory.FINANCE, category)
    }

    @Test
    fun testLegalClassification() {
        val file = File("service_agreement.pdf")
        val text = "This Non-Disclosure Agreement (contract) is entered into by and between the undersigned parties. Governing jurisdiction clause 12."
        val category = classifier.classify(file, text, pageCount = 5)
        assertEquals(DocumentCategory.LEGAL, category)
    }

    @Test
    fun testAcademicsClassification() {
        val file = File("lecture_notes_week3.pdf")
        val text = "Computer Science University syllabus. Chapter 4 quiz and homework assignment. Professor office hours."
        val category = classifier.classify(file, text, pageCount = 8)
        assertEquals(DocumentCategory.ACADEMICS, category)
    }

    @Test
    fun testPersonalClassification() {
        val file = File("medical_report.pdf")
        val text = "Patient diagnostic medical report from City Hospital. Blood test results and doctor prescription."
        val category = classifier.classify(file, text, pageCount = 3)
        assertEquals(DocumentCategory.PERSONAL, category)
    }

    @Test
    fun testBooksClassificationByPageCount() {
        val file = File("document.pdf")
        val text = "General text content."
        val category = classifier.classify(file, text, pageCount = 120)
        assertEquals(DocumentCategory.BOOKS, category)
    }

    @Test
    fun testGeneralFallback() {
        val file = File("random_file.pdf")
        val text = "Lorem ipsum dolor sit amet, consectetur adipiscing elit."
        val category = classifier.classify(file, text, pageCount = 2)
        assertEquals(DocumentCategory.GENERAL, category)
    }
}
