package com.smartlock.app.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class FaceAlignerTest {

    private val template = listOf(
        38.2946f to 51.6963f,
        73.5318f to 51.5014f,
        56.0252f to 71.7366f,
        41.5493f to 92.3655f,
        70.7299f to 92.2041f,
    )

    /** Landmarks of a face that is the template scaled, rotated by [angleDegrees] and shifted. */
    private fun landmarks(scale: Double, angleDegrees: Double, tx: Double, ty: Double): List<FacePoint> {
        val angle = Math.toRadians(angleDegrees)
        return template.map { (x, y) ->
            val rx = cos(angle) * x - sin(angle) * y
            val ry = sin(angle) * x + cos(angle) * y
            FacePoint((scale * rx + tx).toFloat(), (scale * ry + ty).toFloat())
        }
    }

    private fun assertMapsToTemplate(points: List<FacePoint>, transform: SimilarityTransform) {
        for ((i, p) in points.withIndex()) {
            assertEquals("x of point $i", template[i].first, transform.mapX(p.x, p.y), 0.01f)
            assertEquals("y of point $i", template[i].second, transform.mapY(p.x, p.y), 0.01f)
        }
    }

    @Test
    fun recoversScaleRotationAndShift() {
        for (angle in listOf(0.0, 17.0, -30.0)) {
            val points = landmarks(scale = 2.1, angleDegrees = angle, tx = 210.0, ty = 140.0)
            val transform = FaceAligner.estimate(points)
            assertNotNull(transform)
            assertMapsToTemplate(points, transform!!)
            assertEquals(1.0 / 2.1, transform.scale, 1e-4)
        }
    }

    @Test
    fun swappedLeftRightOrderGivesTheSameAlignment() {
        val points = landmarks(scale = 2.0, angleDegrees = 0.0, tx = 100.0, ty = 80.0)
        val swapped = listOf(points[1], points[0], points[2], points[4], points[3])
        val transform = FaceAligner.estimate(swapped)
        assertNotNull(transform)
        assertMapsToTemplate(points, transform!!)
    }

    @Test
    fun coincidingLandmarksAreRejected() {
        val same = List(5) { FacePoint(120f, 90f) }
        assertNull(FaceAligner.estimate(same))
    }

    @Test
    fun nonFiniteLandmarksAreRejected() {
        val points = landmarks(2.0, 0.0, 0.0, 0.0).toMutableList()
        points[2] = FacePoint(Float.NaN, 10f)
        assertNull(FaceAligner.estimate(points))
    }

    @Test
    fun matrixValuesAreRowMajor() {
        val values = SimilarityTransform(a = 2.0, b = 3.0, tx = 4.0, ty = 5.0).toMatrixValues()
        assertEquals(listOf(2f, -3f, 4f, 3f, 2f, 5f, 0f, 0f, 1f), values.toList())
    }
}
