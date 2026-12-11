package com.smartlock.app.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FaceGateTest {

    private fun landmarks(noseX: Float = 150f) = listOf(
        FacePoint(100f, 100f), // eye on the image-left
        FacePoint(200f, 100f), // eye on the image-right
        FacePoint(noseX, 140f),
        FacePoint(115f, 170f),
        FacePoint(185f, 170f),
    )

    private fun face(width: Float = 200f, landmarks: List<FacePoint> = landmarks()) =
        DetectedFace(left = 50f, top = 50f, right = 50f + width, bottom = 250f, score = 0.99f, landmarks = landmarks)

    @Test
    fun aLargeEnoughFaceInsideTheFrameIsOk() {
        assertEquals(FaceGateResult.OK, FaceGate.check(face(), 480, 640))
    }

    @Test
    fun aSmallFaceIsRejected() {
        assertEquals(FaceGateResult.TOO_SMALL, FaceGate.check(face(width = 60f), 480, 640))
    }

    @Test
    fun aFaceWithLandmarksOutsideTheFrameIsRejected() {
        val cutOff = landmarks().toMutableList().also { it[0] = FacePoint(-5f, 100f) }
        assertEquals(FaceGateResult.PARTLY_OUT_OF_FRAME, FaceGate.check(face(landmarks = cutOff), 480, 640))
        assertEquals(FaceGateResult.PARTLY_OUT_OF_FRAME, FaceGate.check(face(), 0, 640))
    }

    @Test
    fun yawProxyIsZeroForACenteredNoseAndGrowsWithTheTurn() {
        assertEquals(0f, FaceGate.yawProxy(landmarks(noseX = 150f))!!, 1e-6f)
        assertEquals(0.15f, FaceGate.yawProxy(landmarks(noseX = 165f))!!, 1e-6f)
        assertEquals(0.30f, FaceGate.yawProxy(landmarks(noseX = 120f))!!, 1e-6f)
    }

    @Test
    fun yawProxyDoesNotDependOnLandmarkOrder() {
        val normal = landmarks(noseX = 165f)
        val swapped = listOf(normal[1], normal[0], normal[2], normal[4], normal[3])
        assertEquals(FaceGate.yawProxy(normal)!!, FaceGate.yawProxy(swapped)!!, 1e-6f)
    }

    @Test
    fun coincidingEyesGiveNoProxy() {
        val same = listOf(FacePoint(100f, 100f), FacePoint(100f, 100f)) + landmarks().drop(2)
        assertNull(FaceGate.yawProxy(same))
        assertNotNull(FaceGate.yawProxy(landmarks()))
    }
}
