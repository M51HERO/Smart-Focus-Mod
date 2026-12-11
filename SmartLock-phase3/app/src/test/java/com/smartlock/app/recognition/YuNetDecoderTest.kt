package com.smartlock.app.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YuNetDecoderTest {

    private val ln2 = 0.6931472f

    /** Zeroed raw outputs for one stride on the 640x640 input; [anchor] fills in one cell. */
    private class HeadBuilder(val stride: Int) {
        val cols = 640 / stride
        val cls = FloatArray(cols * cols)
        val obj = FloatArray(cols * cols)
        val bbox = FloatArray(cols * cols * 4)
        val kps = FloatArray(cols * cols * 10)

        fun anchor(row: Int, col: Int, score: Float, dx: Float = 0.5f, dy: Float = 0.5f, dw: Float, dh: Float) {
            val i = row * cols + col
            cls[i] = score
            obj[i] = score
            bbox[i * 4] = dx
            bbox[i * 4 + 1] = dy
            bbox[i * 4 + 2] = dw
            bbox[i * 4 + 3] = dh
            for (n in 0 until 5) {
                kps[i * 10 + 2 * n] = 0.25f + 0.5f * n
                kps[i * 10 + 2 * n + 1] = 0.75f
            }
        }

        fun build() = YuNetHead(stride, cls, obj, bbox, kps)
    }

    private fun heads(configure: (HeadBuilder) -> Unit): List<YuNetHead> =
        YuNetDecoder.STRIDES.map { stride ->
            val builder = HeadBuilder(stride)
            if (stride == 32) configure(builder)
            builder.build()
        }

    @Test
    fun decodesBoxAndLandmarks() {
        val faces = YuNetDecoder.decode(heads { it.anchor(row = 5, col = 10, score = 0.95f, dw = ln2, dh = ln2) })
        assertEquals(1, faces.size)
        val face = faces.single()
        // centre = ((10 + 0.5) * 32, (5 + 0.5) * 32) = (336, 176); size = 2 * 32 = 64
        assertEquals(304f, face.left, 0.05f)
        assertEquals(144f, face.top, 0.05f)
        assertEquals(368f, face.right, 0.05f)
        assertEquals(208f, face.bottom, 0.05f)
        assertEquals(0.95f, face.score, 1e-3f)
        // landmark n: x = (10 + 0.25 + 0.5n) * 32, y = (5 + 0.75) * 32 = 184
        assertEquals(328f, face.landmarks[0].x, 0.05f)
        assertEquals(392f, face.landmarks[4].x, 0.05f)
        for (point in face.landmarks) assertEquals(184f, point.y, 0.05f)
    }

    @Test
    fun scaleMapsBackToTheCameraFrame() {
        val faces = YuNetDecoder.decode(
            heads { it.anchor(row = 5, col = 10, score = 0.95f, dw = ln2, dh = ln2) },
            scale = 0.5f,
        )
        val face = faces.single()
        assertEquals(608f, face.left, 0.1f)
        assertEquals(736f, face.right, 0.1f)
        assertEquals(656f, face.landmarks[0].x, 0.1f)
    }

    @Test
    fun lowScoresAreIgnored() {
        val faces = YuNetDecoder.decode(heads { it.anchor(row = 5, col = 10, score = 0.5f, dw = ln2, dh = ln2) })
        assertTrue(faces.isEmpty())
    }

    @Test
    fun overlappingBoxesAreMergedKeepingTheBestScore() {
        val faces = YuNetDecoder.decode(
            heads {
                it.anchor(row = 5, col = 10, score = 0.97f, dw = ln2, dh = ln2)
                // shifted by half a box: IoU = 1/3, above the 0.3 NMS threshold
                it.anchor(row = 5, col = 11, score = 0.93f, dw = ln2, dh = ln2)
            }
        )
        assertEquals(1, faces.size)
        assertEquals(0.97f, faces.single().score, 1e-3f)
    }

    @Test
    fun farApartBoxesAreBothKept() {
        val faces = YuNetDecoder.decode(
            heads {
                it.anchor(row = 5, col = 4, score = 0.97f, dw = ln2, dh = ln2)
                it.anchor(row = 5, col = 14, score = 0.93f, dw = ln2, dh = ln2)
            }
        )
        assertEquals(2, faces.size)
        assertEquals(0.97f, faces[0].score, 1e-3f)
    }

    @Test
    fun unexpectedOutputSizesAreReported() {
        val broken = YuNetHead(32, FloatArray(10), FloatArray(10), FloatArray(40), FloatArray(100))
        assertThrows(IllegalArgumentException::class.java) { YuNetDecoder.decode(listOf(broken)) }
    }

    @Test
    fun invalidScaleIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { YuNetDecoder.decode(emptyList(), scale = 0f) }
    }
}
