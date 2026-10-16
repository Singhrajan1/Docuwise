package com.docuwise.app.ai

import com.docuwise.app.data.model.DocumentEntity
import kotlin.math.ln

/**
 * TF-IDF index for document ranking.
 *
 * - Built once on launch (or after scan) and cached in memory.
 * - Tokenizes both filename (boosted 3×) and extractedTextSnippet.
 * - Uses stemmed tokens throughout for stemming-aware matching.
 * - Thread-safe for reading after build; rebuild should happen on a background thread.
 */
class TfIdfIndex {

    // stemmed_token → number of documents that contain it
    private val docFrequency: MutableMap<String, Int> = HashMap()

    // docId → Map<stemmed_token, raw_term_frequency>
    private val termFrequency: MutableMap<Long, Map<String, Int>> = HashMap()

    // All unique stemmed tokens seen across all documents (vocabulary)
    val vocabulary: MutableSet<String> = HashSet()

    private var totalDocs: Int = 0

    /**
     * Builds (or rebuilds) the index from a list of documents.
     * Must be called on a background thread.
     */
    fun build(documents: List<DocumentEntity>) {
        val newDocFreq = HashMap<String, Int>()
        val newTermFreq = HashMap<Long, Map<String, Int>>()
        val newVocab = HashSet<String>()

        for (doc in documents) {
            // Tokenize: filename tokens repeated 3× for higher weight
            val fileTokens = EnglishStemmer.tokenizeAndStem(
                doc.fileName.replace("[._\\-]".toRegex(), " ")
            )
            val textTokens = EnglishStemmer.tokenizeAndStem(doc.extractedTextSnippet ?: "")
            val folderTokens = EnglishStemmer.tokenizeAndStem(doc.parentFolder)

            // Combine with weights: filename×3, folder×1, text×1
            val allTokens = fileTokens + fileTokens + fileTokens + textTokens + folderTokens

            // Build term frequency for this doc
            val tf = HashMap<String, Int>()
            for (token in allTokens) {
                if (token.length < 2) continue
                tf[token] = (tf[token] ?: 0) + 1
                newVocab.add(token)
            }

            newTermFreq[doc.id] = tf

            // Update document frequency (only count once per doc, not per occurrence)
            for (token in tf.keys) {
                newDocFreq[token] = (newDocFreq[token] ?: 0) + 1
            }
        }

        // Atomically replace index data
        synchronized(this) {
            docFrequency.clear()
            docFrequency.putAll(newDocFreq)
            termFrequency.clear()
            termFrequency.putAll(newTermFreq)
            vocabulary.clear()
            vocabulary.addAll(newVocab)
            totalDocs = documents.size
        }
    }

    /**
     * Returns the TF-IDF score for a document given stemmed query tokens.
     * Returns 0.0 if the document is not in the index.
     */
    fun score(docId: Long, stemmedQueryTokens: List<String>): Double {
        val tf = synchronized(this) { termFrequency[docId] } ?: return 0.0
        val n = synchronized(this) { totalDocs }
        if (n == 0) return 0.0

        var total = 0.0
        for (token in stemmedQueryTokens) {
            val termFreq = tf[token] ?: 0
            if (termFreq == 0) continue
            val df = synchronized(this) { docFrequency[token] ?: 0 }
            val idf = ln((n + 1.0) / (df + 1.0))  // +1 smoothing
            total += termFreq * idf
        }
        return total
    }

    /**
     * Checks if any query token (or its stem) appears in the vocabulary.
     * Used for fast empty-result short-circuit.
     */
    fun hasAnyToken(stemmedTokens: List<String>): Boolean {
        return synchronized(this) { stemmedTokens.any { it in vocabulary } }
    }

    fun isReady(): Boolean = synchronized(this) { totalDocs > 0 }
}
