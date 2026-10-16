package com.docuwise.app.ai

import com.docuwise.app.data.model.DocumentCategory
import com.docuwise.app.data.model.DocumentEntity

data class SemanticSearchResult(
    val document: DocumentEntity,
    val relevanceScore: Int, // 0 to 100
    val matchedConcepts: List<String>,
    val highlightedSnippet: String
)

/**
 * Accurate, 100% offline semantic search engine with:
 *  - English stemming (ticket↔tickets, invoice↔invoices)
 *  - Edit-distance-1 fuzzy matching for typos
 *  - Synonym/concept expansion (curated domain clusters)
 *  - TF-IDF scoring with filename 3× weight baked into index
 *  - Category inference from query terms (e.g. "ticket" → boost PERSONAL docs)
 *  - Hard exclusion of user-marked "Not Relevant" documents
 */
class SemanticSearchEngine {

    companion object {

        // ── Stop words ──────────────────────────────────────────────────────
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
            "find", "show", "get", "tell", "give", "look", "search", "list", "check", "fetch", "need", "want"
        )

        // ── Synonym / concept clusters ───────────────────────────────────────
        // Each root maps to a list of surface synonyms (before stemming).
        // Matching is done on STEMMED tokens, so plurals/inflections are handled automatically.
        private val CONCEPT_CLUSTERS: Map<String, Pair<DocumentCategory, List<String>>> = mapOf(
            // ── PERSONAL ────────────────────────────────────────────────────
            "ticket" to (DocumentCategory.PERSONAL to listOf(
                "tickets", "boarding pass", "boarding", "eticket", "e-ticket", "pnr",
                "admit card", "hall ticket", "admit", "pass", "reservation",
                "booking confirmation", "itinerary", "flight ticket", "train ticket",
                "bus ticket", "movie ticket", "event ticket", "entry pass"
            )),
            "passport" to (DocumentCategory.PERSONAL to listOf(
                "passports", "visa", "travel document", "travel doc", "international"
            )),
            "resume" to (DocumentCategory.PERSONAL to listOf(
                "cv", "curriculum vitae", "biodata", "portfolio", "career", "skills",
                "experience", "projects", "education", "job application"
            )),
            "identity" to (DocumentCategory.PERSONAL to listOf(
                "aadhaar", "aadhar", "pan card", "pan", "voter id", "voter",
                "driving license", "driver license", "birth certificate", "degree certificate",
                "id card", "national id"
            )),
            "medical" to (DocumentCategory.PERSONAL to listOf(
                "prescription", "doctor", "hospital", "clinic", "diagnosis", "patient",
                "pathology", "blood test", "health", "report", "vaccination", "discharge summary"
            )),

            // ── FINANCE ─────────────────────────────────────────────────────
            "invoice" to (DocumentCategory.FINANCE to listOf(
                "invoices", "bill", "billing", "receipt", "receipts", "payment receipt",
                "tax invoice", "bill of supply", "amount due", "net payable"
            )),
            "salary" to (DocumentCategory.FINANCE to listOf(
                "salaries", "payslip", "pay slip", "salary slip", "payroll", "earnings",
                "ctc", "allowance", "remuneration", "compensation"
            )),
            "tax" to (DocumentCategory.FINANCE to listOf(
                "taxes", "itr", "gst", "gstin", "form 16", "1040", "w2", "income tax",
                "tds", "refund", "challan", "tax return"
            )),
            "bank" to (DocumentCategory.FINANCE to listOf(
                "bank statement", "account statement", "credit card statement", "transaction",
                "deposit", "passbook", "cheque", "debit", "credit", "balance", "upi"
            )),

            // ── LEGAL ────────────────────────────────────────────────────────
            "contract" to (DocumentCategory.LEGAL to listOf(
                "contracts", "agreement", "agreements", "nda", "non-disclosure",
                "lease", "rental agreement", "mou", "memorandum", "terms of service",
                "privacy policy", "affidavit", "power of attorney", "indemnity",
                "arbitration", "jurisdiction"
            )),

            // ── ACADEMICS ────────────────────────────────────────────────────
            "exam" to (DocumentCategory.ACADEMICS to listOf(
                "examination", "midterm", "endterm", "ese", "semester exam", "question paper",
                "sample paper", "quiz", "marks", "grade", "scorecard", "test"
            )),
            "notes" to (DocumentCategory.ACADEMICS to listOf(
                "unit", "lecture", "slides", "chapter", "module", "study", "handout",
                "tutorial", "class notes", "presentation", "study material"
            )),
            "lab" to (DocumentCategory.ACADEMICS to listOf(
                "laboratory", "practical", "experiment", "manual", "aim", "procedure",
                "output", "program", "exercise", "viva"
            )),
            "programming" to (DocumentCategory.ACADEMICS to listOf(
                "java", "python", "cpp", "oops", "data structures", "algorithm",
                "queue", "stack", "tree", "graph", "sorting", "sql", "code", "coding"
            )),
            "syllabus" to (DocumentCategory.ACADEMICS to listOf(
                "curriculum", "course", "subjects", "schedule", "poornima", "university",
                "faculty", "b.tech", "btech", "cse", "mca", "bca"
            )),

            // ── BOOKS ─────────────────────────────────────────────────────────
            "manual" to (DocumentCategory.BOOKS to listOf(
                "user manual", "user guide", "instruction manual", "handbook",
                "datasheet", "specification", "guide"
            ))
        )

        // ── Query → category hints ───────────────────────────────────────────
        // Maps raw (unstemmed) query keywords to the most likely category.
        // We apply a category boost multiplier to all docs in that category.
        private val QUERY_CATEGORY_HINTS: Map<String, DocumentCategory> = mapOf(
            "ticket" to DocumentCategory.PERSONAL,
            "tickets" to DocumentCategory.PERSONAL,
            "boarding" to DocumentCategory.PERSONAL,
            "pnr" to DocumentCategory.PERSONAL,
            "itinerary" to DocumentCategory.PERSONAL,
            "passport" to DocumentCategory.PERSONAL,
            "visa" to DocumentCategory.PERSONAL,
            "resume" to DocumentCategory.PERSONAL,
            "cv" to DocumentCategory.PERSONAL,
            "aadhaar" to DocumentCategory.PERSONAL,
            "aadhar" to DocumentCategory.PERSONAL,
            "medical" to DocumentCategory.PERSONAL,
            "prescription" to DocumentCategory.PERSONAL,
            "hospital" to DocumentCategory.PERSONAL,
            "invoice" to DocumentCategory.FINANCE,
            "invoices" to DocumentCategory.FINANCE,
            "receipt" to DocumentCategory.FINANCE,
            "salary" to DocumentCategory.FINANCE,
            "payslip" to DocumentCategory.FINANCE,
            "tax" to DocumentCategory.FINANCE,
            "taxes" to DocumentCategory.FINANCE,
            "itr" to DocumentCategory.FINANCE,
            "gst" to DocumentCategory.FINANCE,
            "bank" to DocumentCategory.FINANCE,
            "payment" to DocumentCategory.FINANCE,
            "contract" to DocumentCategory.LEGAL,
            "agreement" to DocumentCategory.LEGAL,
            "nda" to DocumentCategory.LEGAL,
            "lease" to DocumentCategory.LEGAL,
            "affidavit" to DocumentCategory.LEGAL,
            "exam" to DocumentCategory.ACADEMICS,
            "examination" to DocumentCategory.ACADEMICS,
            "notes" to DocumentCategory.ACADEMICS,
            "lab" to DocumentCategory.ACADEMICS,
            "syllabus" to DocumentCategory.ACADEMICS,
            "lecture" to DocumentCategory.ACADEMICS,
            "assignment" to DocumentCategory.ACADEMICS,
            "semester" to DocumentCategory.ACADEMICS,
            "manual" to DocumentCategory.BOOKS,
            "handbook" to DocumentCategory.BOOKS
        )

        /** Category inference boost multiplier when a doc's category matches query intent */
        private const val CATEGORY_BOOST = 1.35
    }

    /**
     * Executes offline semantic search across all indexed documents.
     *
     * @param query         The raw user query string.
     * @param documents     All documents to search.
     * @param tfIdfIndex    The pre-built TF-IDF index (null = fall back to keyword scoring).
     * @param excludedDocIds Doc IDs to hard-exclude (e.g. user-marked "Not Relevant").
     */
    fun search(
        query: String,
        documents: List<DocumentEntity>,
        tfIdfIndex: TfIdfIndex? = null,
        excludedDocIds: Set<Long> = emptySet()
    ): List<SemanticSearchResult> {
        if (query.isBlank()) return emptyList()

        // ── 1. Parse & clean query tokens ───────────────────────────────────
        val rawTokens = query.lowercase()
            .split("[^a-zA-Z0-9+#]+".toRegex())
            .filter { it.length >= 2 && it !in STOP_WORDS }

        if (rawTokens.isEmpty()) return emptyList()

        // ── 2. Stem query tokens ─────────────────────────────────────────────
        val stemmedQueryTokens = rawTokens.map { EnglishStemmer.stem(it) }.distinct()

        // ── 3. Synonym/concept expansion ────────────────────────────────────
        // For each raw token, find matching cluster and collect all synonyms (also stemmed).
        val expandedStemmed = stemmedQueryTokens.toMutableSet()
        val matchedClusters = mutableSetOf<String>() // root concept labels for display

        for (rawToken in rawTokens) {
            val stemmedToken = EnglishStemmer.stem(rawToken)
            for ((root, pair) in CONCEPT_CLUSTERS) {
                val (_, synonyms) = pair
                val rootStemmed = EnglishStemmer.stem(root)
                val synonymsStemmed = synonyms.flatMap { syn ->
                    EnglishStemmer.tokenizeAndStem(syn)
                }
                // Match if: query token stem == root stem, OR matches any synonym stem exactly
                if (stemmedToken == rootStemmed || synonymsStemmed.contains(stemmedToken)) {
                    expandedStemmed.add(rootStemmed)
                    expandedStemmed.addAll(synonymsStemmed)
                    matchedClusters.add(root)
                }
            }
        }

        // ── 4. Infer target category from raw query tokens ───────────────────
        val inferredCategory: DocumentCategory? = rawTokens
            .mapNotNull { QUERY_CATEGORY_HINTS[it] }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key

        // ── 5. Build fuzzy vocabulary for typo tolerance ─────────────────────
        // For each stemmed query token ≥ 5 chars, generate all edit-distance-1 variants
        // and check if any appear in the TF-IDF vocabulary.
        val fuzzyExpanded = mutableSetOf<String>()
        if (tfIdfIndex != null && tfIdfIndex.isReady()) {
            for (token in stemmedQueryTokens) {
                if (token.length >= 5) {
                    val candidates = editDistance1Candidates(token)
                    for (candidate in candidates) {
                        if (candidate in tfIdfIndex.vocabulary) {
                            fuzzyExpanded.add(candidate)
                        }
                    }
                }
            }
        }
        expandedStemmed.addAll(fuzzyExpanded)

        val allQueryStems = (stemmedQueryTokens + expandedStemmed.toList()).distinct()

        // ── 6. Score each document ───────────────────────────────────────────
        val scoredResults = mutableListOf<Pair<SemanticSearchResult, Double>>()

        for (doc in documents) {
            // Hard exclude user-marked irrelevant docs
            if (doc.id in excludedDocIds) continue

            var score: Double

            if (tfIdfIndex != null && tfIdfIndex.isReady()) {
                // TF-IDF path
                score = tfIdfIndex.score(doc.id, allQueryStems)

                // Category boost
                if (inferredCategory != null && doc.category == inferredCategory) {
                    score *= CATEGORY_BOOST
                }
            } else {
                // Fallback keyword scoring (when index not yet built)
                score = keywordScore(doc, rawTokens, stemmedQueryTokens, expandedStemmed, inferredCategory)
            }

            if (score <= 0.0) continue

            // Build matched concept labels for display
            val displayConcepts = buildDisplayConcepts(rawTokens, doc, matchedClusters)

            scoredResults.add(
                SemanticSearchResult(
                    document = doc,
                    relevanceScore = 0, // placeholder — normalized below
                    matchedConcepts = displayConcepts,
                    highlightedSnippet = generateSnippet(doc.extractedTextSnippet ?: doc.fileName, rawTokens + stemmedQueryTokens.toList())
                ) to score
            )
        }

        if (scoredResults.isEmpty()) return emptyList()

        // ── 7. Normalize scores to 1–99 range relative to top score ──────────
        val maxScore = scoredResults.maxOf { it.second }
        if (maxScore <= 0.0) return emptyList()

        return scoredResults
            .sortedByDescending { it.second }
            .map { (result, rawScore) ->
                val normalized = ((rawScore / maxScore) * 98).toInt().coerceIn(1, 99)
                result.copy(relevanceScore = normalized)
            }
    }

    // ── Keyword fallback scoring (when TF-IDF index not ready) ───────────────
    private fun keywordScore(
        doc: DocumentEntity,
        rawTokens: List<String>,
        stemmedTokens: List<String>,
        expandedStems: Set<String>,
        inferredCategory: DocumentCategory?
    ): Double {
        val fileNameLower = doc.fileName.lowercase()
        val textLower = (doc.extractedTextSnippet ?: "").lowercase()
        val folderLower = doc.parentFolder.lowercase()

        var score = 0.0
        var matchedTokenCount = 0

        for (token in rawTokens) {
            var tokenMatched = false
            if (Regex("""(?i)\b${Regex.escape(token)}\b""").containsMatchIn(fileNameLower)) {
                score += 60.0; tokenMatched = true
            } else if (token.length >= 3 && fileNameLower.contains(token)) {
                score += 35.0; tokenMatched = true
            }
            if (Regex("""(?i)\b${Regex.escape(token)}\b""").containsMatchIn(textLower)) {
                score += 25.0; tokenMatched = true
            } else if (token.length >= 4 && textLower.contains(token)) {
                score += 12.0; tokenMatched = true
            }
            if (folderLower.contains(token)) { score += 10.0; tokenMatched = true }
            if (tokenMatched) matchedTokenCount++
        }

        // Stemmed tokens (catch plurals, inflections)
        for (stem in stemmedTokens) {
            val stemmedFileName = EnglishStemmer.tokenizeAndStem(fileNameLower)
            val stemmedText = EnglishStemmer.tokenizeAndStem(textLower)
            if (stem in stemmedFileName) score += 20.0
            if (stem in stemmedText) score += 10.0
        }

        // Expanded synonyms
        for (concept in expandedStems) {
            if (concept in rawTokens || concept in stemmedTokens) continue
            if (fileNameLower.contains(concept)) score += 15.0
            if (textLower.contains(concept)) score += 8.0
        }

        // Coverage multiplier
        if (rawTokens.size >= 2) {
            val ratio = matchedTokenCount.toFloat() / rawTokens.size
            score *= when {
                ratio >= 1.0f -> 1.8
                ratio >= 0.5f -> 1.2
                else -> 0.6
            }
        }

        // Category boost
        if (inferredCategory != null && doc.category == inferredCategory) {
            score *= CATEGORY_BOOST
        }

        return score
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun buildDisplayConcepts(
        rawTokens: List<String>,
        doc: DocumentEntity,
        matchedClusters: Set<String>
    ): List<String> {
        val concepts = mutableListOf<String>()
        concepts.addAll(rawTokens.filter { it.length >= 3 }.take(2))
        if (matchedClusters.isNotEmpty()) concepts.addAll(matchedClusters.take(2))
        return concepts.distinct().take(4)
    }

    private fun generateSnippet(text: String, terms: List<String>): String {
        if (text.isBlank()) return "Document matched by title and metadata."
        val sentences = text.split("(?<=[.!?\n])\\s+".toRegex()).filter { it.isNotBlank() }
        for (sentence in sentences) {
            val lower = sentence.lowercase()
            if (terms.any { lower.contains(it) }) return sentence.trim().take(180)
        }
        return text.take(160).trim() + "…"
    }

    /**
     * Generates all strings within edit distance 1 from [token]:
     * deletions, transpositions, substitutions, insertions (alphabet a-z only).
     * Returns a bounded set — max ~200 candidates for typical 6-char tokens.
     */
    private fun editDistance1Candidates(token: String): Set<String> {
        val candidates = HashSet<String>()
        val alphabet = "abcdefghijklmnopqrstuvwxyz"

        for (i in token.indices) {
            // Deletion
            candidates.add(token.removeRange(i, i + 1))

            // Transposition
            if (i < token.length - 1) {
                val arr = token.toCharArray()
                val tmp = arr[i]; arr[i] = arr[i + 1]; arr[i + 1] = tmp
                candidates.add(String(arr))
            }

            // Substitution & Insertion
            for (c in alphabet) {
                // Substitution
                candidates.add(token.substring(0, i) + c + token.substring(i + 1))
                // Insertion
                candidates.add(token.substring(0, i) + c + token.substring(i))
            }
        }
        // Insertion at end
        for (c in alphabet) candidates.add(token + c)

        candidates.remove(token) // don't include self
        return candidates
    }
}

// Helper extension to make the pair trick compile cleanly
private infix fun SemanticSearchResult.to(score: Double): Pair<SemanticSearchResult, Double> =
    Pair(this, score)
