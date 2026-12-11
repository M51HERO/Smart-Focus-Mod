package com.smartlock.app.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceTemplateTest {

    private val samples = listOf(
        floatArrayOf(1f, 0f, 0f),
        floatArrayOf(0.9f, 0.1f, 0f),
        floatArrayOf(0.95f, 0f, 0.05f),
    )

    private fun template() = FaceTemplate("sface_2021dec", samples)

    @Test
    fun similarityIsHighForTheSamePersonAndLowForAnother() {
        val template = template()
        assertTrue(template.similarity(floatArrayOf(1f, 0.05f, 0f)) > 0.95f)
        assertTrue(template.similarity(floatArrayOf(0f, 1f, 0f)) < 0.2f)
    }

    @Test
    fun roundTripKeepsEverything() {
        val original = template()
        val restored = FaceTemplate.fromBytes(original.toBytes())
        assertEquals("sface_2021dec", restored.modelId)
        assertEquals(3, restored.sampleCount)
        assertEquals(3, restored.dimension)
        val query = floatArrayOf(0.8f, 0.3f, 0.1f)
        assertEquals(original.similarity(query), restored.similarity(query), 1e-6f)
    }

    @Test
    fun weakestSampleSimilarityShowsEnrollmentConsistency() {
        val weakest = template().weakestSampleSimilarity()
        assertTrue(weakest in 0.9f..1.0f)
    }

    @Test
    fun corruptBytesAreRejected() {
        val valid = template().toBytes()
        assertThrows(IllegalArgumentException::class.java) { FaceTemplate.fromBytes(ByteArray(0)) }
        assertThrows(IllegalArgumentException::class.java) { FaceTemplate.fromBytes(byteArrayOf(1, 2, 3, 4, 5, 6)) }
        assertThrows(IllegalArgumentException::class.java) { FaceTemplate.fromBytes(valid.copyOf(valid.size - 3)) }
        assertThrows(IllegalArgumentException::class.java) { FaceTemplate.fromBytes(valid + byteArrayOf(0)) }
    }

    @Test
    fun invalidContentIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { FaceTemplate("m", emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { FaceTemplate("m", listOf(floatArrayOf(0f, 0f))) }
        assertThrows(IllegalArgumentException::class.java) { FaceTemplate("", samples) }
        assertThrows(IllegalArgumentException::class.java) {
            FaceTemplate("m", listOf(floatArrayOf(1f, 0f), floatArrayOf(1f)))
        }
    }

    @Test
    fun changingTheInputArraysAfterwardsDoesNotChangeTheTemplate() {
        val mutable = floatArrayOf(1f, 0f, 0f)
        val template = FaceTemplate("m", listOf(mutable))
        val before = template.similarity(floatArrayOf(1f, 0f, 0f))
        mutable[0] = 0f
        mutable[1] = 1f
        assertEquals(before, template.similarity(floatArrayOf(1f, 0f, 0f)), 1e-6f)
    }
}
