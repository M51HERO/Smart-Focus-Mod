package com.smartlock.app.face

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceQualityTest {

    // Portrait frame 480x640. Default face: 180px wide (37.5%), centered horizontally, near the middle vertically.
    private fun face(
        left: Float = 150f,
        top: Float = 200f,
        right: Float = 330f,
        bottom: Float = 400f,
        yaw: Float = 0f,
        pitch: Float = 0f,
        roll: Float = 0f,
    ) = FaceObservation(left, top, right, bottom, yaw, pitch, roll)

    private fun evaluate(vararg faces: FaceObservation) =
        FaceQuality.evaluate(480, 640, faces.toList())

    @Test
    fun noFaceAndInvalidFrame() {
        assertEquals(FaceGuidance.NO_FACE, evaluate())
        assertEquals(FaceGuidance.NO_FACE, FaceQuality.evaluate(0, 640, listOf(face())))
        assertEquals(FaceGuidance.NO_FACE, FaceQuality.evaluate(480, 0, listOf(face())))
    }

    @Test
    fun moreThanOneFaceIsRejected() {
        assertEquals(FaceGuidance.MULTIPLE_FACES, evaluate(face(), face()))
    }

    @Test
    fun goodFrontalCenteredFace() {
        assertEquals(FaceGuidance.GOOD, evaluate(face()))
    }

    @Test
    fun smallFaceIsTooFar() {
        // 100px wide = 20.8% of the frame (< 30%).
        assertEquals(FaceGuidance.TOO_FAR, evaluate(face(left = 190f, right = 290f)))
    }

    @Test
    fun hugeFaceIsTooClose() {
        // 440px wide = 91.7% of the frame (> 85%).
        assertEquals(FaceGuidance.TOO_CLOSE, evaluate(face(left = 20f, right = 460f)))
    }

    @Test
    fun faceAtTheEdgeIsNotCentered() {
        // Center x = 90 -> 150px (31%) away from the middle (> 20%).
        assertEquals(FaceGuidance.NOT_CENTERED, evaluate(face(left = 0f, right = 180f)))
    }

    @Test
    fun turnedTiltedOrNoddingHeadIsNotFrontal() {
        assertEquals(FaceGuidance.NOT_FRONTAL, evaluate(face(yaw = 30f)))
        assertEquals(FaceGuidance.NOT_FRONTAL, evaluate(face(pitch = -25f)))
        assertEquals(FaceGuidance.NOT_FRONTAL, evaluate(face(roll = 25f)))
    }

    @Test
    fun angleLimitIsInclusive() {
        assertEquals(FaceGuidance.GOOD, evaluate(face(yaw = 18f, pitch = -18f, roll = 20f)))
    }
}
