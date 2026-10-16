package com.docuwise.app.ai

/**
 * Lightweight suffix-stripping stemmer for English, tuned for document filenames and content.
 * No external library dependency — pure Kotlin logic.
 * Strips common suffixes while preserving root meaning, without over-stemming short words.
 */
object EnglishStemmer {

    /**
     * Stems a single lowercase word. Returns the stem (or original if no rule applies).
     * Input should already be lowercased.
     */
    fun stem(word: String): String {
        if (word.length <= 3) return word

        // ── Order matters: longest suffix first ──

        // -ation → strip (e.g. taxation→tax, reservation→reserv)
        if (word.length > 7 && word.endsWith("ation")) return word.dropLast(5)

        // -tion → strip last 3 (action→act, etc.)
        if (word.length > 6 && word.endsWith("tion")) return word.dropLast(3)

        // -ment → strip (e.g. payment→pay, agreement→agre)
        if (word.length > 6 && word.endsWith("ment")) return word.dropLast(4)

        // -ness → strip (e.g. kindness→kind)
        if (word.length > 6 && word.endsWith("ness")) return word.dropLast(4)

        // -ings → strip (e.g. earnings→earn)
        if (word.length > 6 && word.endsWith("ings")) return word.dropLast(4)

        // -ing → strip (e.g. booking→book, billing→bill)
        if (word.length > 5 && word.endsWith("ing")) {
            val root = word.dropLast(3)
            // Handle double-consonant (running→run): if root ends with repeated consonant, drop one
            if (root.length >= 3 && root.last() == root[root.length - 2] && isConsonant(root.last())) {
                return root.dropLast(1)
            }
            return root
        }

        // -ies → y  (e.g. activities→activiti, batteries→batter, invoices→invoicy — skip short words)
        if (word.length > 5 && word.endsWith("ies")) return word.dropLast(3) + "y"

        // -sses → ss  (e.g. classes→class)
        if (word.length > 5 && word.endsWith("sses")) return word.dropLast(2)

        // -es → strip the 's' only (keeps invoices→invoice, taxes→tax)
        // But avoid stripping when root would be < 3 chars
        if (word.length > 4 && word.endsWith("es") && !word.endsWith("ss")) {
            val root = word.dropLast(1) // drop just 's' → e.g. invoices→invoice, taxes→taxe (close enough)
            if (root.length >= 3) return root
        }

        // -s plural → strip (e.g. tickets→ticket, receipts→receipt, docs→doc)
        if (word.length > 4 && word.endsWith("s") && !word.endsWith("ss")) {
            return word.dropLast(1)
        }

        // -ed → strip (e.g. invoiced→invoice, scanned→scan)
        if (word.length > 5 && word.endsWith("ed")) {
            val root = word.dropLast(2)
            if (root.length >= 3) return root
        }

        return word
    }

    private fun isConsonant(c: Char): Boolean = c !in "aeiou"

    /**
     * Stems all tokens in a list.
     */
    fun stemAll(tokens: List<String>): List<String> = tokens.map { stem(it) }

    /**
     * Tokenizes a string into lowercase alpha-numeric tokens and stems each.
     */
    fun tokenizeAndStem(text: String): List<String> {
        return text.lowercase()
            .split("[^a-zA-Z0-9]+".toRegex())
            .filter { it.length >= 2 }
            .map { stem(it) }
            .filter { it.length >= 2 }
    }
}
