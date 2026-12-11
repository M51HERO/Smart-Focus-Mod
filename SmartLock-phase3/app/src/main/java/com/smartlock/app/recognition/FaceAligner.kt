package com.smartlock.app.recognition

/**
 * Aligns a face the way the SFace model expects: the 5 landmarks are mapped by a least-squares similarity
 * transform onto the standard 112x112 template (the same 5-point template OpenCV uses with SFace).
 * Pure math, no Android types, so it is unit-tested on the JVM.
 */
object FaceAligner {

    const val OUTPUT_SIZE = 112

    /** Template order: eye on the image-left, eye on the image-right, nose tip, mouth corner left, mouth corner right. */
    private val TEMPLATE = listOf(
        FacePoint(38.2946f, 51.6963f),
        FacePoint(73.5318f, 51.5014f),
        FacePoint(56.0252f, 71.7366f),
        FacePoint(41.5493f, 92.3655f),
        FacePoint(70.7299f, 92.2041f),
    )

    /**
     * Makes the landmark order geometric (image-left eye first). The detector names its points "right eye, left eye..."
     * (the person's right/left); on an unmirrored frame that is already image-left first, but if a frame ever arrives
     * the other way round, the pairs are swapped so the face is never aligned upside-down-mirrored.
     */
    fun orderLandmarks(landmarks: List<FacePoint>): List<FacePoint> {
        require(landmarks.size == 5) { "Expected 5 landmarks, got ${landmarks.size}" }
        return if (landmarks[0].x <= landmarks[1].x) {
            landmarks
        } else {
            listOf(landmarks[1], landmarks[0], landmarks[2], landmarks[4], landmarks[3])
        }
    }

    /** Returns the transform from frame pixels to the 112x112 aligned face, or null if the landmarks are unusable. */
    fun estimate(landmarks: List<FacePoint>): SimilarityTransform? {
        val src = orderLandmarks(landmarks)
        val n = TEMPLATE.size
        if (src.any { !it.x.isFinite() || !it.y.isFinite() }) return null

        var mpx = 0.0
        var mpy = 0.0
        var mqx = 0.0
        var mqy = 0.0
        for (i in 0 until n) {
            mpx += src[i].x
            mpy += src[i].y
            mqx += TEMPLATE[i].x
            mqy += TEMPLATE[i].y
        }
        mpx /= n
        mpy /= n
        mqx /= n
        mqy /= n

        // Least-squares rotation+scale as one complex number a = sum(conj(p) * q) / sum(|p|^2), with centred points.
        var numRe = 0.0
        var numIm = 0.0
        var den = 0.0
        for (i in 0 until n) {
            val px = src[i].x - mpx
            val py = src[i].y - mpy
            val qx = TEMPLATE[i].x - mqx
            val qy = TEMPLATE[i].y - mqy
            numRe += px * qx + py * qy
            numIm += px * qy - py * qx
            den += px * px + py * py
        }
        if (den < MIN_SPREAD_SQUARED) return null

        val a = numRe / den
        val b = numIm / den
        val tx = mqx - (a * mpx - b * mpy)
        val ty = mqy - (b * mpx + a * mpy)
        val transform = SimilarityTransform(a, b, tx, ty)
        return if (transform.scale.isFinite() && transform.scale > 0.0) transform else null
    }

    private const val MIN_SPREAD_SQUARED = 1e-6
}
