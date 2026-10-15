package com.docuwise.app.ai

data class DocumentSummary(
    val keyTakeaways: List<String>,
    val detectedEntities: List<String>,
    val estimatedReadMinutes: Int,
    val wordCount: Int,
    val summaryText: String
)

/**
 * On-device extractive document summarization engine.
 * Computes sentence importance using term frequency, position heuristics, and key entity extraction.
 */
class DocumentSummarizer {

    private val stopWords = setOf(
        "the", "and", "is", "in", "it", "to", "of", "for", "with", "on", "that", "this",
        "by", "an", "be", "are", "from", "at", "as", "your", "all", "have", "new", "more",
        "was", "we", "will", "or", "can", "us", "if", "my", "has", "but", "our", "one"
    )

    private val amountRegex = Regex("[$€£₹]\\s*\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?|\\b\\d+(?:,\\d{3})*(?:\\.\\d{1,2})?\\s*(?:USD|EUR|INR|GBP|dollars|rupees)\\b", RegexOption.IGNORE_CASE)
    private val dateRegex = Regex("\\b(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2},?\\s+\\d{4}\\b|\\b\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}\\b|\\b\\d{4}[/-]\\d{1,2}[/-]\\d{1,2}\\b", RegexOption.IGNORE_CASE)
    private val percentRegex = Regex("\\b\\d+(?:\\.\\d+)?%\\b")

    fun summarize(text: String, maxSentences: Int = 3): DocumentSummary {
        if (text.isBlank()) {
            return DocumentSummary(
                keyTakeaways = emptyList(),
                detectedEntities = emptyList(),
                estimatedReadMinutes = 0,
                wordCount = 0,
                summaryText = "No readable text content found in document."
            )
        }

        val words = text.split("\\s+".toRegex()).filter { it.isNotBlank() }
        val wordCount = words.size
        val readMinutes = (wordCount / 200).coerceAtLeast(1)

        // 1. Extract Entities
        val entities = mutableListOf<String>()
        amountRegex.findAll(text).take(3).forEach { entities.add("Amount: ${it.value}") }
        dateRegex.findAll(text).take(3).forEach { entities.add("Date: ${it.value}") }
        percentRegex.findAll(text).take(2).forEach { entities.add("Percentage: ${it.value}") }

        // 2. Segment Sentences
        val rawSentences = text.split("(?<=[.!?])\\s+".toRegex())
            .map { it.trim() }
            .filter { it.length > 25 && it.split("\\s+".toRegex()).size >= 5 }

        if (rawSentences.isEmpty()) {
            val fallback = text.take(200).trim()
            return DocumentSummary(
                keyTakeaways = listOf(fallback),
                detectedEntities = entities,
                estimatedReadMinutes = readMinutes,
                wordCount = wordCount,
                summaryText = fallback
            )
        }

        // 3. Compute Word Frequencies
        val wordFreq = mutableMapOf<String, Int>()
        for (w in words) {
            val clean = w.lowercase().filter { it.isLetter() }
            if (clean.length > 3 && !stopWords.contains(clean)) {
                wordFreq[clean] = (wordFreq[clean] ?: 0) + 1
            }
        }

        // 4. Score Sentences
        val scoredSentences = rawSentences.mapIndexed { index, sentence ->
            val sentenceWords = sentence.lowercase().split("\\s+".toRegex()).map { it.filter { c -> c.isLetter() } }
            var score = 0.0

            // Word frequency score
            for (sw in sentenceWords) {
                score += (wordFreq[sw] ?: 0)
            }

            // Normalize by sentence length
            score /= (sentenceWords.size.coerceAtLeast(1))

            // Position bias: first sentence of document gets 1.5x boost
            if (index == 0) score *= 1.5
            if (index == 1) score *= 1.2

            index to score
        }

        // 5. Select Top Sentences maintaining original document order
        val topIndices = scoredSentences
            .sortedByDescending { it.second }
            .take(maxSentences)
            .map { it.first }
            .sorted()

        val selectedSentences = topIndices.map { rawSentences[it] }

        return DocumentSummary(
            keyTakeaways = selectedSentences,
            detectedEntities = entities.distinct(),
            estimatedReadMinutes = readMinutes,
            wordCount = wordCount,
            summaryText = selectedSentences.joinToString(" ")
        )
    }
}
