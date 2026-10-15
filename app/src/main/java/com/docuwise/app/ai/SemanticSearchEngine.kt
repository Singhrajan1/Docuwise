package com.docuwise.app.ai

import com.docuwise.app.data.model.DocumentCategory
import com.docuwise.app.data.model.DocumentEntity

data class SemanticSearchResult(
    val document: DocumentEntity,
    val relevanceScore: Int, // 0 to 100%
    val matchedConcepts: List<String>,
    val highlightedSnippet: String
)

/**
 * High-performance, 100% offline semantic concept expansion & BM25-inspired ranking engine.
 * Allows natural language search queries to match related documents without needing an internet connection.
 */
class SemanticSearchEngine {

    companion object {
        // Domain concept clusters for offline semantic expansion
        private val CONCEPT_CLUSTERS = mapOf(
            DocumentCategory.FINANCE to mapOf(
                "tax" to listOf("taxes", "w2", "1040", "irs", "deduction", "income", "filing", "refund", "withholding", "revenue"),
                "invoice" to listOf("bill", "billing", "receipt", "payment", "amount due", "remit", "invoice", "subtotal", "balance due"),
                "bank" to listOf("statement", "account", "transaction", "deposit", "withdrawal", "checking", "savings", "credit card", "debit"),
                "salary" to listOf("payroll", "paycheck", "compensation", "earnings", "gross pay", "net pay", "wage", "stipend")
            ),
            DocumentCategory.LEGAL to mapOf(
                "contract" to listOf("agreement", "terms", "conditions", "parties", "hereby", "sign", "signature", "executed", "covenant"),
                "lease" to listOf("tenant", "landlord", "rent", "rental", "premises", "occupancy", "security deposit", "eviction"),
                "nda" to listOf("confidential", "non-disclosure", "proprietary", "trade secret", "disclosing party", "receiving party"),
                "affidavit" to listOf("sworn", "notary", "oath", "testimony", "witness", "jurisdiction", "court")
            ),
            DocumentCategory.ACADEMICS to mapOf(
                "lecture" to listOf("slides", "notes", "presentation", "professor", "class", "week", "session", "topic", "overview"),
                "exam" to listOf("quiz", "test", "midterm", "final", "grades", "solution", "answer key", "score", "rubric"),
                "homework" to listOf("assignment", "problem set", "due date", "submission", "exercise", "lab", "project"),
                "syllabus" to listOf("course", "curriculum", "schedule", "readings", "office hours", "prerequisites", "textbook")
            ),
            DocumentCategory.PERSONAL to mapOf(
                "passport" to listOf("visa", "travel", "nationality", "citizenship", "immigration", "entry", "departure", "consulate"),
                "identity" to listOf("id card", "license", "driving", "driver", "voter", "birth certificate", "ssn", "social security"),
                "resume" to listOf("cv", "experience", "education", "skills", "employment", "qualifications", "references")
            ),
            DocumentCategory.GENERAL to mapOf(
                "medical" to listOf("doctor", "hospital", "clinic", "prescription", "health", "diagnosis", "patient", "treatment", "pharmacy", "lab report"),
                "insurance" to listOf("policy", "coverage", "claim", "premium", "deductible", "beneficiary", "underwriter", "insured"),
                "manual" to listOf("guide", "user manual", "documentation", "instructions", "setup", "specifications", "troubleshooting", "warranty")
            )
        )
    }

    /**
     * Executes offline semantic search across all indexed documents.
     */
    fun search(query: String, documents: List<DocumentEntity>): List<SemanticSearchResult> {
        if (query.isBlank()) return emptyList()

        val rawTokens = query.lowercase().split("[\\s,;:.\\-_/]+".toRegex()).filter { it.length >= 2 }
        if (rawTokens.isEmpty()) return emptyList()

        // 1. Expand query tokens with semantic synonyms
        val expandedConcepts = mutableSetOf<String>()
        expandedConcepts.addAll(rawTokens)

        for (token in rawTokens) {
            for ((_, cluster) in CONCEPT_CLUSTERS) {
                for ((rootConcept, synonyms) in cluster) {
                    if (token == rootConcept || synonyms.any { it.contains(token) || token.contains(it) }) {
                        expandedConcepts.add(rootConcept)
                        expandedConcepts.addAll(synonyms)
                    }
                }
            }
        }

        // 2. Score each document
        val scoredResults = mutableListOf<SemanticSearchResult>()

        for (doc in documents) {
            val fileNameLower = doc.fileName.lowercase()
            val textLower = (doc.extractedTextSnippet ?: "").lowercase()
            val folderLower = doc.parentFolder.lowercase()

            var score = 0.0
            val matchedTerms = mutableSetOf<String>()

            // Direct query token matches
            for (token in rawTokens) {
                if (fileNameLower.contains(token)) {
                    score += 40.0
                    matchedTerms.add(token)
                }
                if (textLower.contains(token)) {
                    score += 25.0
                    matchedTerms.add(token)
                }
                if (folderLower.contains(token)) {
                    score += 15.0
                    matchedTerms.add(token)
                }
            }

            // Expanded semantic concept matches
            for (concept in expandedConcepts) {
                if (!rawTokens.contains(concept)) {
                    if (fileNameLower.contains(concept)) {
                        score += 20.0
                        matchedTerms.add(concept)
                    }
                    if (textLower.contains(concept)) {
                        score += 12.0
                        matchedTerms.add(concept)
                    }
                }
            }

            // Category match boost
            val categoryMatches = rawTokens.any { token ->
                doc.category.name.lowercase().contains(token) || doc.category.displayName.lowercase().contains(token)
            }
            if (categoryMatches) {
                score += 20.0
            }

            if (score > 0) {
                val normalizedScore = score.toInt().coerceIn(20, 99)
                val snippet = generateHighlightedSnippet(doc.extractedTextSnippet ?: doc.fileName, matchedTerms)
                scoredResults.add(
                    SemanticSearchResult(
                        document = doc,
                        relevanceScore = normalizedScore,
                        matchedConcepts = matchedTerms.take(4).toList(),
                        highlightedSnippet = snippet
                    )
                )
            }
        }

        // Sort by relevance score descending
        return scoredResults.sortedByDescending { it.relevanceScore }
    }

    private fun generateHighlightedSnippet(text: String, matchedTerms: Set<String>): String {
        if (text.isBlank()) return "Document matched by title and metadata."

        // Find the earliest sentence containing a matched term
        val sentences = text.split("(?<=[.!?])\\s+".toRegex()).filter { it.isNotBlank() }
        for (sentence in sentences) {
            val sentenceLower = sentence.lowercase()
            if (matchedTerms.any { sentenceLower.contains(it) }) {
                return sentence.trim().take(180)
            }
        }

        return text.take(160).trim() + "..."
    }
}
