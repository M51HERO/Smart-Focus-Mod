package com.smartlock.app.recognition

import kotlin.math.hypot

/** A point in pixels. */
class FacePoint(val x: Float, val y: Float)

/**
 * A face found by the detector, in pixels of the UPRIGHT camera frame (the frame as the person sees it,
 * not mirrored like the preview). [landmarks] are 5 points: both eyes, nose tip, both mouth corners.
 *
 * Deliberately a plain class (not a data class) so nothing prints face coordinates by accident.
 */
class DetectedFace(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val score: Float,
    val landmarks: List<FacePoint>,
) {
    init {
        require(landmarks.size == 5) { "A face needs exactly 5 landmarks, got ${landmarks.size}" }
    }

    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/**
 * Maps source points (x, y) to (a*x - b*y + tx, b*x + a*y + ty): rotation + uniform scale + shift, no mirroring.
 * [a] = scale*cos(angle), [b] = scale*sin(angle).
 */
class SimilarityTransform(val a: Double, val b: Double, val tx: Double, val ty: Double) {

    val scale: Double get() = hypot(a, b)

    fun mapX(x: Float, y: Float): Float = (a * x - b * y + tx).toFloat()

    fun mapY(x: Float, y: Float): Float = (b * x + a * y + ty).toFloat()

    /** The 9 values of an android.graphics.Matrix (row-major 3x3), so this class stays free of Android types. */
    fun toMatrixValues(): FloatArray = floatArrayOf(
        a.toFloat(), (-b).toFloat(), tx.toFloat(),
        b.toFloat(), a.toFloat(), ty.toFloat(),
        0f, 0f, 1f,
    )
}
