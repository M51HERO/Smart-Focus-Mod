package com.smartlock.app.recognition

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EmbeddingsTest {

    @Test
    fun normalizeGivesUnitLength() {
        assertArrayEquals(floatArrayOf(0.6f, 0.8f), Embeddings.l2Normalize(floatArrayOf(3f, 4f)), 1e-6f)
    }

    @Test
    fun zeroVectorCannotBeNormalised() {
        assertThrows(IllegalArgumentException::class.java) { Embeddings.l2Normalize(floatArrayOf(0f, 0f)) }
    }

    @Test
    fun cosineOfIdenticalOrthogonalAndOppositeVectors() {
        val a = floatArrayOf(1f, 2f, 3f)
        assertEquals(1f, Embeddings.cosine(a, a), 1e-6f)
        assertEquals(0f, Embeddings.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 1e-6f)
        assertEquals(-1f, Embeddings.cosine(a, floatArrayOf(-1f, -2f, -3f)), 1e-6f)
    }

    @Test
    fun cosineIgnoresLength() {
        assertEquals(1f, Embeddings.cosine(floatArrayOf(1f, 1f), floatArrayOf(5f, 5f)), 1e-6f)
    }

    @Test
    fun cosineRejectsDifferentSizes() {
        assertThrows(IllegalArgumentException::class.java) {
            Embeddings.cosine(floatArrayOf(1f, 2f), floatArrayOf(1f, 2f, 3f))
        }
    }

    @Test
    fun centroidIsTheNormalisedMean() {
        val centroid = Embeddings.centroid(listOf(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)))
        assertArrayEquals(floatArrayOf(0.70710677f, 0.70710677f), centroid, 1e-6f)
    }

    @Test
    fun centroidNeedsSamplesOfEqualSize() {
        assertThrows(IllegalArgumentException::class.java) { Embeddings.centroid(emptyList()) }
        assertThrows(IllegalArgumentException::class.java) {
            Embeddings.centroid(listOf(floatArrayOf(1f), floatArrayOf(1f, 2f)))
        }
    }
}
