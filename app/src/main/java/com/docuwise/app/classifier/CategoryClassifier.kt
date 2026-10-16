package com.docuwise.app.classifier

import com.docuwise.app.data.model.DocumentCategory
import java.io.File
import java.util.Locale

/**
 * Intelligent, high-precision contextual document classifier.
 * Uses domain patterns, engineering/academic lexicons, and structural analysis
 * while actively preventing false-positive traps (such as WhatsApp '/accounts/' paths).
 */
class CategoryClassifier {

    companion object {
        // High-confidence regex patterns for filenames (tested on clean space-separated filenames)
        private val ACADEMIC_FILENAME_REGEX = Regex(
            """(?i)\b(unit\s*\d+|exp\s*\d+|experiment\s*\d+|sem\s*\d+|semester\s*\d+|lecture|lab|assignment|syllabus|curriculum|hall\s*ticket|admit\s*card|ese|midterm|endterm|question\s*paper|sample\s*paper|oops|software\s*engineering|computer\s*networks|power\s*bi|dsa|dbms)\b"""
        )

        private val RESUME_FILENAME_REGEX = Regex(
            """(?i)\b(resume|curriculum\s*vitae|cv|biodata|portfolio)\b"""
        )

        private val IDENTITY_FILENAME_REGEX = Regex(
            """(?i)\b(passport|aadhaar|aadhar|pan\s*card|voter|driving\s*licen[sc]e|birth\s*cert|degree\s*cert|marksheet|grade\s*card|scorecard|transcript)\b"""
        )

        private val TRAVEL_TICKET_REGEX = Regex(
            """(?i)\b(flight\s*ticket|train\s*ticket|bus\s*ticket|boarding\s*pass|e[-_]?ticket|eticket|pnr|itinerary|booking\s*confirmation|reservation|event\s*ticket|movie\s*ticket|entry\s*pass)\b"""
        )

        private val MEDICAL_FILENAME_REGEX = Regex(
            """(?i)\b(prescription|patient|hospital|doctor|clinic|diagnostic|pathology|blood\s*test|discharge\s*summary|medical\s*report)\b"""
        )

        private val FINANCE_FILENAME_REGEX = Regex(
            """(?i)\b(tax\s*invoice|bill\s*of\s*supply|salary\s*slip|payslip|pay\s*slip|form\s*16|1040|w[-_]?2|gstin|challan|itr[-_]?v)\b"""
        )

        private val LEGAL_FILENAME_REGEX = Regex(
            """(?i)\b(agreement|contract|nda|non\s*disclosure|lease|rental\s*agreement|memorandum|mou|affidavit|notary|power\s*of\s*attorney|indemnity)\b"""
        )
    }

    // Academic & Study keywords (College, Engineering, Computer Science, School)
    private val academicKeywords = setOf(
        "unit", "lecture", "syllabus", "assignment", "homework", "experiment", "lab",
        "semester", "sem", "university", "college", "faculty", "professor", "exam",
        "examination", "end semester", "midterm", "quiz", "chapter", "course", "curriculum",
        "question paper", "sample questions", "imp question", "answer key", "student",
        "b.tech", "btech", "m.tech", "bca", "mca", "poornima", "class notes", "tutorial",
        "software engineering", "computer networks", "operating system", "dbms", "database",
        "data structures", "algorithms", "oops", "object oriented", "java", "python", "c++",
        "compiler", "automata", "machine learning", "deep learning", "artificial intelligence",
        "power bi", "web technology", "cloud computing", "cyber security", "cryptography",
        "queue", "stack", "linked list", "binary tree", "graph", "sorting", "discrete mathematics"
    )

    // Personal & Identity keywords
    private val personalKeywords = setOf(
        "resume", "curriculum vitae", "education", "experience", "skills", "projects",
        "github.com", "linkedin.com", "portfolio", "career objective", "professional summary",
        "passport", "aadhaar", "aadhar", "pan card", "license", "voter id", "driving license",
        "birth certificate", "degree certificate", "marksheet", "grade card", "scorecard",
        "hall ticket", "admit card", "blood test", "prescription", "hospital", "patient",
        "doctor", "clinic", "pathology", "diagnosis", "vaccination", "medical report",
        // Travel tickets
        "boarding pass", "boarding", "itinerary", "pnr", "eticket", "e-ticket",
        "reservation", "booking confirmation", "flight ticket", "train ticket",
        "bus ticket", "movie ticket", "event ticket", "entry pass"
    )

    // Genuine Finance phrases (strict to avoid false positives like "if statement" or "academic credit")
    private val financePhrases = setOf(
        "tax invoice", "bill of supply", "invoice no", "invoice date", "amount due",
        "net payable", "subtotal", "total amount", "tax return", "income tax", "form 16",
        "w-2", "1040", "gstin", "salary slip", "pay slip", "payslip", "payroll",
        "bank statement", "account statement", "credit card statement", "payment receipt",
        "transaction receipt", "mutual fund", "demat", "fixed deposit", "loan statement",
        "interest paid", "tds deducted", "challan"
    )

    // Legal phrases
    private val legalPhrases = setOf(
        "non-disclosure agreement", "service agreement", "employment agreement",
        "lease agreement", "rental agreement", "memorandum of understanding",
        "terms of service", "privacy policy", "power of attorney", "affidavit",
        "arbitration", "indemnity", "jurisdiction of", "parties hereto",
        "in witness whereof", "hereby agreed", "duly signed", "governing law"
    )

    // Book signals
    private val bookSignals = setOf(
        "isbn", "published by", "publisher", "table of contents", "preface",
        "prologue", "all rights reserved", "copyright ©", "user manual",
        "instruction manual", "operation manual", "user guide"
    )

    fun classify(file: File, extractedText: String, pageCount: Int): DocumentCategory {
        // Clean filename: replace all punctuation, dots, underscores with space for 100% reliable word boundaries
        val cleanFileName = file.name.lowercase(Locale.ROOT).replace("[^a-zA-Z0-9]+".toRegex(), " ")
        val textSnippetLower = extractedText.take(8000).lowercase(Locale.ROOT)

        // Clean user folder (strip WhatsApp system directories)
        val parentFolder = file.parentFile?.name?.lowercase(Locale.ROOT) ?: ""
        val isSystemFolder = parentFolder in setOf("sent", "whatsapp documents", "media", "documents", "download", "1002", "accounts")
        val userFolder = if (isSystemFolder) "" else parentFolder.replace("[^a-zA-Z0-9]+".toRegex(), " ")

        // ── RULE 1: Highest Confidence - Resumes & Identity Documents ──
        if (RESUME_FILENAME_REGEX.containsMatchIn(cleanFileName) || IDENTITY_FILENAME_REGEX.containsMatchIn(cleanFileName)) {
            return DocumentCategory.PERSONAL
        }
        // ── RULE 1b: Travel tickets & boarding passes ──
        if (TRAVEL_TICKET_REGEX.containsMatchIn(cleanFileName)) {
            return DocumentCategory.PERSONAL
        }
        // Content-based Resume check (skills + education/experience + links)
        val isResumeContent = (textSnippetLower.contains("skills") || textSnippetLower.contains("technical skills") || textSnippetLower.contains("education")) &&
                (textSnippetLower.contains("github.com") || textSnippetLower.contains("linkedin.com") || textSnippetLower.contains("projects") || textSnippetLower.contains("experience")) &&
                pageCount in 1..4
        if (isResumeContent) {
            return DocumentCategory.PERSONAL
        }

        // ── RULE 2: Academic & Study Coursework (Filename patterns) ──
        if (ACADEMIC_FILENAME_REGEX.containsMatchIn(cleanFileName)) {
            return DocumentCategory.ACADEMICS
        }

        // ── RULE 3: Financial Filename patterns ──
        if (FINANCE_FILENAME_REGEX.containsMatchIn(cleanFileName)) {
            return DocumentCategory.FINANCE
        }

        // ── RULE 4: Legal Filename patterns ──
        if (LEGAL_FILENAME_REGEX.containsMatchIn(cleanFileName)) {
            return DocumentCategory.LEGAL
        }

        // ── RULE 5: Multi-Factor Scoring with Weighted Domain Signals ──
        val scores = mutableMapOf(
            DocumentCategory.ACADEMICS to 0,
            DocumentCategory.FINANCE to 0,
            DocumentCategory.LEGAL to 0,
            DocumentCategory.PERSONAL to 0,
            DocumentCategory.BOOKS to 0
        )

        // Academic scoring
        for (kw in academicKeywords) {
            if (cleanFileName.contains(kw)) scores[DocumentCategory.ACADEMICS] = scores[DocumentCategory.ACADEMICS]!! + 8
            if (userFolder.contains(kw)) scores[DocumentCategory.ACADEMICS] = scores[DocumentCategory.ACADEMICS]!! + 5
            if (textSnippetLower.contains(kw)) scores[DocumentCategory.ACADEMICS] = scores[DocumentCategory.ACADEMICS]!! + 2
        }

        // Personal scoring
        for (kw in personalKeywords) {
            if (cleanFileName.contains(kw)) scores[DocumentCategory.PERSONAL] = scores[DocumentCategory.PERSONAL]!! + 10
            if (userFolder.contains(kw)) scores[DocumentCategory.PERSONAL] = scores[DocumentCategory.PERSONAL]!! + 5
            if (textSnippetLower.contains(kw)) scores[DocumentCategory.PERSONAL] = scores[DocumentCategory.PERSONAL]!! + 2
        }

        // Finance scoring (strict phrases)
        for (phrase in financePhrases) {
            if (cleanFileName.contains(phrase)) scores[DocumentCategory.FINANCE] = scores[DocumentCategory.FINANCE]!! + 12
            if (userFolder.contains(phrase)) scores[DocumentCategory.FINANCE] = scores[DocumentCategory.FINANCE]!! + 8
            if (textSnippetLower.contains(phrase)) scores[DocumentCategory.FINANCE] = scores[DocumentCategory.FINANCE]!! + 4
        }

        // Legal scoring (strict phrases)
        for (phrase in legalPhrases) {
            if (cleanFileName.contains(phrase)) scores[DocumentCategory.LEGAL] = scores[DocumentCategory.LEGAL]!! + 12
            if (userFolder.contains(phrase)) scores[DocumentCategory.LEGAL] = scores[DocumentCategory.LEGAL]!! + 8
            if (textSnippetLower.contains(phrase)) scores[DocumentCategory.LEGAL] = scores[DocumentCategory.LEGAL]!! + 4
        }

        // Book signals
        for (signal in bookSignals) {
            if (cleanFileName.contains(signal)) scores[DocumentCategory.BOOKS] = scores[DocumentCategory.BOOKS]!! + 10
            if (textSnippetLower.contains(signal)) scores[DocumentCategory.BOOKS] = scores[DocumentCategory.BOOKS]!! + 3
        }
        // Only consider high page count for books if not already strong academic content
        if (pageCount >= 80 && scores[DocumentCategory.ACADEMICS]!! < 6) {
            scores[DocumentCategory.BOOKS] = scores[DocumentCategory.BOOKS]!! + 5
        }

        // Academic documents often have "problem statement" or "software testing" - disqualify accidental finance points
        if (scores[DocumentCategory.ACADEMICS]!! >= 4 && scores[DocumentCategory.FINANCE]!! < 10) {
            scores[DocumentCategory.FINANCE] = 0
        }

        val best = scores.maxByOrNull { it.value }
        return if (best != null && best.value >= 4) {
            best.key
        } else {
            DocumentCategory.GENERAL
        }
    }
}
