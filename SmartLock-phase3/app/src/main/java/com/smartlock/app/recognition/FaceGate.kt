package com.smartlock.app.recognition

import kotlin.math.abs
import kotlin.math.hypot

enum class FaceGateResult { OK, TOO_SMALL, PARTLY_OUT_OF_FRAME }

/**
 * Cheap geometric checks run before a face is aligned and embedded. Thresholds are STARTING values that have
 * not been tuned on a real device yet.
 */
object FaceGate {

    /** The face box must be at least this fraction of the frame width, so the 112x112 crop has enough pixels. */
    const val MIN_WIDTH_RATIO = 0.20f

    /** Enrollment only accepts near-frontal faces: nose offset from the eye midpoint, as a fraction of the eye distance. */
    const val ENROLL_MAX_YAW_PROXY = 0.15f

    fun check(face: DetectedFace, frameWidth: Int, frameHeight: Int): FaceGateResult {
        if (frameWidth <= 0 || frameHeight <= 0) return FaceGateResult.PARTLY_OUT_OF_FRAME
        if (face.width / frameWidth < MIN_WIDTH_RATIO) return FaceGateResult.TOO_SMALL
        val outside = face.landmarks.any {
            it.x < 0f || it.y < 0f || it.x > frameWidth || it.y > frameHeight
        }
        return if (outside) FaceGateResult.PARTLY_OUT_OF_FRAME else FaceGateResult.OK
    }

    /**
     * A rough head-turn indicator: how far the nose tip sits from the midpoint between the eyes, divided by the
     * eye distance. About 0 for a frontal face and growing as the head turns. Null if the eyes coincide.
     */
    fun yawProxy(landmarks: List<FacePoint>): Float? {
        val ordered = FaceAligner.orderLandmarks(landmarks)
        val eyeDistance = hypot(ordered[1].x - ordered[0].x, ordered[1].y - ordered[0].y)
        if (!eyeDistance.isFinite() || eyeDistance < 1f) return null
        val midX = (ordered[0].x + ordered[1].x) / 2f
        return abs(ordered[2].x - midX) / eyeDistance
    }
}
