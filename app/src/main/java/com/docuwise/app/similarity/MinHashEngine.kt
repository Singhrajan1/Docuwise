package com.docuwise.app.similarity

import java.util.Locale
import kotlin.random.Random

data class DiffChunk(
    val text: String,
    val type: DiffType
)

enum class DiffType {
    SAME,
    ADDED,
    REMOVED
}

class MinHashEngine(private val numHashes: Int = 128) {

    // Seeded coefficients for 128 hash functions: h_i(x) = (a_i * x + b_i) % P
    private val prime = 2147483647L // 2^31 - 1
    private val aCoefficients: LongArray
    private val bCoefficients: LongArray

    init {
        val rand = Random(42) // Fixed seed for reproducible signatures
        aCoefficients = LongArray(numHashes) { (rand.nextInt(1, 1000000)).toLong() }
        bCoefficients = LongArray(numHashes) { (rand.nextInt(0, 1000000)).toLong() }
    }

    fun computeSignature(text: String): IntArray {
        val shingles = createShingles(text, k = 3)
        if (shingles.isEmpty()) {
            return IntArray(numHashes) { 0 }
        }

        val signature = IntArray(numHashes) { Int.MAX_VALUE }

        for (shingle in shingles) {
            val hashCode = shingle.hashCode().toLong() and 0xFFFFFFFFL
            for (i in 0 until numHashes) {
                val hashVal = (((aCoefficients[i] * hashCode + bCoefficients[i]) % prime)).toInt()
                if (hashVal < signature[i]) {
                    signature[i] = hashVal
                }
            }
        }

        return signature
    }

    fun serializeSignature(sig: IntArray): String {
        return sig.joinToString(",")
    }

    fun deserializeSignature(sigStr: String?): IntArray? {
        if (sigStr.isNullOrBlank()) return null
        return try {
            sigStr.split(",").map { it.trim().toInt() }.toIntArray()
        } catch (_: Exception) {
            null
        }
    }

    fun estimateSimilarity(sig1: IntArray?, sig2: IntArray?): Float {
        if (sig1 == null || sig2 == null || sig1.size != sig2.size || sig1.isEmpty()) return 0f
        var matches = 0
        for (i in sig1.indices) {
            if (sig1[i] == sig2[i]) {
                matches++
            }
        }
        return matches.toFloat() / sig1.size.toFloat()
    }

    private fun createShingles(text: String, k: Int = 3): Set<String> {
        val tokens = text.lowercase(Locale.ROOT)
            .replace("[^a-zA-Z0-9\\s]".toRegex(), " ")
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }

        if (tokens.size < k) {
            return tokens.toSet()
        }

        val shingles = mutableSetOf<String>()
        for (i in 0..tokens.size - k) {
            shingles.add(tokens.subList(i, i + k).joinToString(" "))
        }
        return shingles
    }

    /**
     * Sentence-level diff calculation for vertical comparison viewer.
     */
    fun computeSentenceDiff(doc1Text: String, doc2Text: String): Pair<List<DiffChunk>, List<DiffChunk>> {
        val sentences1 = doc1Text.split("(?<=[.!?])\\s+".toRegex()).filter { it.isNotBlank() }
        val sentences2 = doc2Text.split("(?<=[.!?])\\s+".toRegex()).filter { it.isNotBlank() }

        val set2 = sentences2.toSet()
        val set1 = sentences1.toSet()

        val topChunks = sentences1.map { s ->
            if (s in set2) DiffChunk(s, DiffType.SAME) else DiffChunk(s, DiffType.REMOVED)
        }

        val bottomChunks = sentences2.map { s ->
            if (s in set1) DiffChunk(s, DiffType.SAME) else DiffChunk(s, DiffType.ADDED)
        }

        return Pair(topChunks, bottomChunks)
    }
}
