package com.docuwise.app

import com.docuwise.app.similarity.MinHashEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MinHashEngineTest {

    private val engine = MinHashEngine()

    @Test
    fun testIdenticalTextYieldsMaxSimilarity() {
        val text = "Artificial intelligence is transforming document management and indexing across modern mobile applications."
        val sig1 = engine.computeSignature(text)
        val sig2 = engine.computeSignature(text)

        val similarity = engine.estimateSimilarity(sig1, sig2)
        assertEquals(1.0f, similarity, 0.001f)
    }

    @Test
    fun testNearDuplicateTextYieldsHighSimilarity() {
        val text1 = "The quick brown fox jumps over the lazy dog. A swift reddish-brown canine leaps over the sleepy hound every morning in the autumn sun."
        val text2 = "The quick brown fox jumps over the lazy dog. A swift reddish-brown canine leaps over the sleepy hound each morning in the autumn sunlight."

        val sig1 = engine.computeSignature(text1)
        val sig2 = engine.computeSignature(text2)

        val similarity = engine.estimateSimilarity(sig1, sig2)
        // High similarity (~80% - 95%)
        assertTrue("Expected similarity >= 0.75, got $similarity", similarity >= 0.75f)
    }

    @Test
    fun testCompletelyDifferentTextYieldsLowSimilarity() {
        val text1 = "Quantum computing relies on qubits, superposition, and quantum entanglement to execute complex calculations."
        val text2 = "Traditional Italian pasta recipes require fresh eggs, semolina flour, olive oil, and slow-simmered tomato sauce."

        val sig1 = engine.computeSignature(text1)
        val sig2 = engine.computeSignature(text2)

        val similarity = engine.estimateSimilarity(sig1, sig2)
        assertTrue("Expected similarity <= 0.15, got $similarity", similarity <= 0.15f)
    }

    @Test
    fun testSignatureSerializationRoundtrip() {
        val text = "Serialization test string for MinHash signature roundtrip validation."
        val originalSig = engine.computeSignature(text)
        val serialized = engine.serializeSignature(originalSig)
        val deserialized = engine.deserializeSignature(serialized)

        org.junit.Assert.assertNotNull(deserialized)
        assertEquals(originalSig.size, deserialized!!.size)
        for (i in originalSig.indices) {
            assertEquals(originalSig[i], deserialized[i])
        }
    }
}
