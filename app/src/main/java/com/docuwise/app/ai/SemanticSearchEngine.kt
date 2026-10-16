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
 * Intelligent, 100% offline semantic concept expansion & relevance ranking engine.
 * Strips English query noise/stop-words, enforces word boundaries, applies multi-term coverage boosts,
 * and matches engineering/academic/career domain concepts accurately.
 */
class SemanticSearchEngine {

    companion object {
        // Stop words to discard from natural language user queries
        private val STOP_WORDS = setOf(
            "a", "about", "above", "after", "again", "all", "am", "an", "and", "any", "are", "as",
            "at", "be", "because", "been", "before", "being", "below", "between", "both", "but", "by",
            "can", "could", "did", "do", "does", "doing", "down", "during", "each", "few", "for", "from",
            "further", "had", "has", "have", "having", "he", "her", "here", "hers", "herself", "him",
            "himself", "his", "how", "i", "if", "in", "into", "is", "it", "its", "itself", "just", "me",
            "more", "most", "my", "myself", "no", "nor", "not", "now", "of", "off", "on", "once", "only",
            "or", "other", "our", "ours", "ourselves", "out", "over", "own", "same", "she", "should", "so",
            "some", "such", "than", "that", "the", "their", "theirs", "them", "themselves", "then", "there",
            "these", "they", "this", "those", "through", "to", "too", "under", "until", "up", "very", "was",
            "we", "were", "what", "when", "where", "which", "while", "who", "whom", "why", "will", "with",
            "would", "you", "your", "yours", "yourself", "yourselves",
            // Natural language action verbs
            "find", "show", "get", "tell", "give", "look", "search", "where", "which", "list", "check"
        )

        // Expanded domain concept clusters for rich semantic matching
        private val CONCEPT_CLUSTERS = mapOf(
            DocumentCategory.ACADEMICS to mapOf(
                "exam" to listOf("examination", "midterm", "endterm", "ese", "sem", "semester", "hall ticket", "admit card", "test", "quiz", "marks", "grade", "scorecard", "question paper", "sample paper"),
                "notes" to listOf("unit", "lecture", "slides", "chapter", "module", "study", "handout", "tutorial", "class notes", "presentation"),
                "experiment" to listOf("lab", "practical", "manual", "aim", "procedure", "output", "program", "code", "exercise"),
                "programming" to listOf("java", "python", "c++", "oops", "data structures", "algorithm", "queue", "stack", "tree", "graph", "sorting", "sql", "code"),
                "software" to listOf("testing", "engineering", "uml", "development", "s/w", "requirements", "bug", "sdlc", "agile"),
                "networks" to listOf("networking", "ip", "routing", "tcp", "udp", "osi", "protocol", "packet", "switch", "router"),
                "syllabus" to listOf("curriculum", "course", "subjects", "schedule", "poornima", "university", "faculty", "b.tech", "cse"),
                "power bi" to listOf("business intelligence", "dashboard", "reporting", "data visualization", "analytics")
            ),
            DocumentCategory.PERSONAL to mapOf(
                "resume" to listOf("cv", "curriculum vitae", "portfolio", "biodata", "profile", "career", "skills", "experience", "projects", "education"),
                "identity" to listOf("aadhaar", "pan card", "passport", "driving license", "driver license", "voter id", "birth certificate", "degree certificate", "id card"),
                "medical" to listOf("prescription", "doctor", "hospital", "clinic", "diagnosis", "patient", "pathology", "blood test", "health", "report")
            ),
            DocumentCategory.FINANCE to mapOf(
                "tax" to listOf("taxes", "itr", "gst", "gstin", "form 16", "1040", "w2", "income tax", "tds", "refund", "challan"),
                "invoice" to listOf("bill", "billing", "receipt", "payment", "amount due", "net payable", "subtotal", "bill of supply"),
                "salary" to listOf("payslip", "pay slip", "salary slip", "payroll", "earnings", "ctc", "allowance", "remuneration"),
                "bank" to listOf("bank statement", "account statement", "credit card statement", "transaction", "deposit", "passbook", "cheque")
            ),
            DocumentCategory.LEGAL to mapOf(
                "contract" to listOf("agreement", "nda", "non-disclosure", "lease", "rental agreement", "mou", "terms of service", "privacy policy", "affidavit", "power of attorney")
            ),
            DocumentCategory.BOOKS to mapOf(
                "manual" to listOf("user manual", "user guide", "instruction manual", "handbook", "datasheet", "specification")
            )
        )
    }

    /**
     * Executes offline semantic search across all indexed documents.
     */
    fun search(query: String, documents: List<DocumentEntity>): List<SemanticSearchResult> {
        if (query.isBlank()) return emptyList()

        // 1. Clean query & strip stop-words
        val queryTokens = query.lowercase()
            .split("[^a-zA-Z0-9+#]+".toRegex())
            .filter { it.length >= 2 && !STOP_WORDS.contains(it) }

        if (queryTokens.isEmpty()) {
            // All tokens were noise or stop words; return empty to prevent false matches
            return emptyList()
        }

        // 2. Build semantic expansion map (concept -> synonyms)
        val expandedConcepts = mutableSetOf<String>()
        expandedConcepts.addAll(queryTokens)

        for (token in queryTokens) {
            for ((_, cluster) in CONCEPT_CLUSTERS) {
                for ((rootConcept, synonyms) in cluster) {
                    if (token == rootConcept || synonyms.any { it.contains(token) || token.contains(it) }) {
                        expandedConcepts.add(rootConcept)
                        expandedConcepts.addAll(synonyms)
                    }
                }
            }
        }

        // 3. Score each document
        val scoredResults = mutableListOf<SemanticSearchResult>()

        for (doc in documents) {
            val fileNameLower = doc.fileName.lowercase()
            val textLower = (doc.extractedTextSnippet ?: "").lowercase()
            val folderLower = doc.parentFolder.lowercase()

            var score = 0.0
            val matchedTerms = mutableSetOf<String>()
            var matchedTokenCount = 0

            // Direct Query Tokens (Higher weight + Word boundary match)
            for (token in queryTokens) {
                var tokenMatched = false

                // Filename exact match
                if (Regex("""(?i)\b${Regex.escape(token)}\b""").containsMatchIn(fileNameLower)) {
                    score += 60.0
                    matchedTerms.add(token)
                    tokenMatched = true
                } else if (token.length >= 3 && fileNameLower.contains(token)) {
                    score += 35.0
                    matchedTerms.add(token)
                    tokenMatched = true
                }

                // Extracted text exact word match
                if (Regex("""(?i)\b${Regex.escape(token)}\b""").containsMatchIn(textLower)) {
                    score += 30.0
                    matchedTerms.add(token)
                    tokenMatched = true
                } else if (token.length >= 4 && textLower.contains(token)) {
                    score += 15.0
                    matchedTerms.add(token)
                    tokenMatched = true
                }

                // Folder match
                if (folderLower.contains(token)) {
                    score += 15.0
                    matchedTerms.add(token)
                    tokenMatched = true
                }

                if (tokenMatched) matchedTokenCount++
            }

            // Expanded Semantic Concepts (Medium weight)
            for (concept in expandedConcepts) {
                if (queryTokens.contains(concept)) continue

                if (Regex("""(?i)\b${Regex.escape(concept)}\b""").containsMatchIn(fileNameLower)) {
                    score += 30.0
                    matchedTerms.add(concept)
                } else if (concept.length >= 4 && fileNameLower.contains(concept)) {
                    score += 18.0
                    matchedTerms.add(concept)
                }

                if (Regex("""(?i)\b${Regex.escape(concept)}\b""").containsMatchIn(textLower)) {
                    score += 18.0
                    matchedTerms.add(concept)
                }
            }

            // Category Alignment Bonus
            val categoryName = doc.category.name.lowercase()
            val categoryDisplay = doc.category.displayName.lowercase()
            if (queryTokens.any { categoryName.contains(it) || categoryDisplay.contains(it) }) {
                score += 25.0
            }

            // Multi-Term Coverage Multiplier (Rewards matching all terms in query)
            if (queryTokens.size >= 2) {
                val coverageRatio = matchedTokenCount.toFloat() / queryTokens.size
                if (coverageRatio >= 1.0f) {
                    score *= 1.8 // Full match multiplier
                } else if (coverageRatio >= 0.5f) {
                    score *= 1.2
                } else {
                    score *= 0.6 // Penalty if only 1 out of multiple query terms matched
                }
            }

            // Threshold: must have meaningful score
            if (score >= 25.0 && matchedTerms.isNotEmpty()) {
                val normalizedScore = (score * 1.2).toInt().coerceIn(60, 99)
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

        return scoredResults.sortedByDescending { it.relevanceScore }
    }

    private fun fallbackSubstringSearch(tokens: List<String>, documents: List<DocumentEntity>): List<SemanticSearchResult> {
        val results = mutableListOf<SemanticSearchResult>()
        for (doc in documents) {
            val nameLower = doc.fileName.lowercase()
            val textLower = (doc.extractedTextSnippet ?: "").lowercase()
            val matches = tokens.filter { nameLower.contains(it) || textLower.contains(it) }
            if (matches.isNotEmpty()) {
                val snippet = generateHighlightedSnippet(doc.extractedTextSnippet ?: doc.fileName, matches.toSet())
                results.add(
                    SemanticSearchResult(
                        document = doc,
                        relevanceScore = 75,
                        matchedConcepts = matches,
                        highlightedSnippet = snippet
                    )
                )
            }
        }
        return results
    }

    private fun generateHighlightedSnippet(text: String, matchedTerms: Set<String>): String {
        if (text.isBlank()) return "Document matched by title and metadata."

        val sentences = text.split("(?<=[.!?\n])\\s+".toRegex()).filter { it.isNotBlank() }
        for (sentence in sentences) {
            val sentenceLower = sentence.lowercase()
            if (matchedTerms.any { sentenceLower.contains(it) }) {
                return sentence.trim().take(180)
            }
        }

        return text.take(160).trim() + "..."
    }
}
