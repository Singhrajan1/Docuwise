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
        val text = "Tax invoice no: INV-2026-001. Total amount due: $500. GSTIN: 07AAAAA0000A1Z5."
        val category = classifier.classify(file, text, pageCount = 2)
        assertEquals(DocumentCategory.FINANCE, category)
    }

    @Test
    fun testLegalClassification() {
        val file = File("service_agreement.pdf")
        val text = "This Non-Disclosure Agreement (contract) is entered into by and between the parties hereto. Governing law and jurisdiction clause."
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
    fun testResumeClassification() {
        val file = File("Rajan_s_Resume.pdf")
        val text = "Rajan Kumar Singh. Software Developer. B.Tech Computer Science. Skills: Java, Python, SQL. GitHub: github.com/Singhrajan1"
        val category = classifier.classify(file, text, pageCount = 1)
        assertEquals(DocumentCategory.PERSONAL, category)
    }

    @Test
    fun testWhatsAppPathDoesNotTriggerFalseFinance() {
        val file = File("/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/accounts/1002/Media/WhatsApp Documents/Sent/UNIT 4 SE.pdf")
        val text = "UNIT 4 Software Engineering. S/W Testing Fundamentals. Testing is a method to assess functionality."
        val category = classifier.classify(file, text, pageCount = 21)
        assertEquals(DocumentCategory.ACADEMICS, category)
    }

    @Test
    fun testCollegeExamClassifiedAsAcademics() {
        val file = File("EVEN_SEM_ESE_24BCECCE4102_OOPS_With_Java.pdf")
        val text = "POORNIMA UNIVERSITY, JAIPUR. END SEMESTER EXAMINATION, 2025-2026 EVEN SEMESTER. OOPS With Java."
        val category = classifier.classify(file, text, pageCount = 1)
        assertEquals(DocumentCategory.ACADEMICS, category)
    }

    @Test
    fun testPersonalMedicalClassification() {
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
