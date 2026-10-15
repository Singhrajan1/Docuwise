package com.docuwise.app.classifier

import com.docuwise.app.data.model.DocumentCategory
import java.io.File
import java.util.Locale

class CategoryClassifier {

    private val financeKeywords = setOf(
        "invoice", "statement", "bank", "transaction", "tax", "balance", "payment",
        "credit", "debit", "receipt", "gst", "bill", "salary", "expense", "account",
        "wire", "payroll", "dividend", "mutual fund", "loan", "remittance", "financial"
    )

    private val legalKeywords = setOf(
        "agreement", "contract", "terms", "condition", "non-disclosure", "clause",
        "party", "jurisdiction", "affidavit", "nda", "tenant", "lease", "deed",
        "power of attorney", "indemnity", "arbitration", "intellectual property",
        "confidentiality", "settlement", "court", "hereby", "undersigned"
    )

    private val academicKeywords = setOf(
        "lecture", "syllabus", "assignment", "semester", "university", "homework",
        "quiz", "chapter", "professor", "exam", "course", "lesson", "notes",
        "tutorial", "curriculum", "grade", "faculty", "thesis", "dissertation", "lab"
    )

    private val personalKeywords = setOf(
        "passport", "license", "aadhaar", "certificate", "registration", "birth",
        "medical", "prescription", "blood", "hospital", "doctor", "identity",
        "patient", "diagnostic", "clinic", "vaccination", "vehicle", "voter"
    )

    private val bookKeywords = setOf(
        "isbn", "published", "publisher", "bibliography", "preface", "prologue",
        "table of contents", "acknowledgments", "copyright page", "all rights reserved"
    )

    fun classify(file: File, extractedText: String, pageCount: Int): DocumentCategory {
        val fileNameLower = file.name.lowercase(Locale.ROOT)
        val pathLower = file.absolutePath.lowercase(Locale.ROOT)
        val textSnippetLower = extractedText.take(4000).lowercase(Locale.ROOT)

        val scores = mutableMapOf(
            DocumentCategory.FINANCE to 0,
            DocumentCategory.LEGAL to 0,
            DocumentCategory.ACADEMICS to 0,
            DocumentCategory.PERSONAL to 0,
            DocumentCategory.BOOKS to 0
        )

        // Books heuristics: high page count
        if (pageCount >= 60) {
            scores[DocumentCategory.BOOKS] = scores.getOrDefault(DocumentCategory.BOOKS, 0) + 5
        }

        fun scoreCategory(category: DocumentCategory, keywords: Set<String>) {
            var score = scores.getOrDefault(category, 0)
            for (keyword in keywords) {
                // Filename match has high weight (+4)
                if (fileNameLower.contains(keyword)) score += 4
                // Path/folder match (+2)
                if (pathLower.contains(keyword)) score += 2
                // Text occurrence (+1 per match)
                if (textSnippetLower.contains(keyword)) score += 1
            }
            scores[category] = score
        }

        scoreCategory(DocumentCategory.FINANCE, financeKeywords)
        scoreCategory(DocumentCategory.LEGAL, legalKeywords)
        scoreCategory(DocumentCategory.ACADEMICS, academicKeywords)
        scoreCategory(DocumentCategory.PERSONAL, personalKeywords)
        scoreCategory(DocumentCategory.BOOKS, bookKeywords)

        val best = scores.maxByOrNull { it.value }
        return if (best != null && best.value >= 3) {
            best.key
        } else {
            DocumentCategory.GENERAL
        }
    }
}
