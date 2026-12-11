package com.smartlock.app.face

import kotlin.math.abs

/** What the person should do next so the camera gets a usable, single, frontal face. */
enum class FaceGuidance {
    NO_FACE,
    MULTIPLE_FACES,
    TOO_FAR,
    TOO_CLOSE,
    NOT_CENTERED,
    NOT_FRONTAL,
    GOOD,
}

/**
 * One detected face in an upright frame (pixels). Angles are in degrees:
 * [yaw] turns left/right, [pitch] up/down, [roll] tilts the head.
 */
data class FaceObservation(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val yaw: Float,
    val pitch: Float,
    val roll: Float,
) {
    val width: Float get() = right - left
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

/**
 * Pure (Android-free) quality rules for deciding whether a frame holds exactly one usable face.
 * Thresholds are starting values; they have not been tuned on real devices yet.
 */
object FaceQuality {
    const val MIN_WIDTH_RATIO = 0.30f
    const val MAX_WIDTH_RATIO = 0.85f
    const val MAX_CENTER_OFFSET_X = 0.20f
    const val MAX_CENTER_OFFSET_Y = 0.25f
    const val MAX_YAW_DEGREES = 18f
    const val MAX_PITCH_DEGREES = 18f
    const val MAX_ROLL_DEGREES = 20f

    fun evaluate(frameWidth: Int, frameHeight: Int, faces: List<FaceObservation>): FaceGuidance {
        if (frameWidth <= 0 || frameHeight <= 0 || faces.isEmpty()) return FaceGuidance.NO_FACE
        if (faces.size > 1) return FaceGuidance.MULTIPLE_FACES

        val face = faces.first()
        val widthRatio = face.width / frameWidth
        if (widthRatio < MIN_WIDTH_RATIO) return FaceGuidance.TOO_FAR
        if (widthRatio > MAX_WIDTH_RATIO) return FaceGuidance.TOO_CLOSE

        val offsetX = abs(face.centerX - frameWidth / 2f) / frameWidth
        val offsetY = abs(face.centerY - frameHeight / 2f) / frameHeight
        if (offsetX > MAX_CENTER_OFFSET_X || offsetY > MAX_CENTER_OFFSET_Y) {
            return FaceGuidance.NOT_CENTERED
        }

        if (abs(face.yaw) > MAX_YAW_DEGREES ||
            abs(face.pitch) > MAX_PITCH_DEGREES ||
            abs(face.roll) > MAX_ROLL_DEGREES
        ) {
            return FaceGuidance.NOT_FRONTAL
        }
        return FaceGuidance.GOOD
    }
}
