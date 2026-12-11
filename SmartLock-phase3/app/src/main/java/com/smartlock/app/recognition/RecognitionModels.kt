package com.smartlock.app.recognition

enum class DetectionStatus { NO_FACE, MULTIPLE_FACES, TOO_SMALL, PARTLY_OUT_OF_FRAME, FACE_OK }

enum class AlignmentStatus { NOT_RUN, OK, FAILED }

/** Wall-clock time spent in each stage of one frame, in milliseconds. */
class StageTimings(
    val detectMs: Float,
    val alignMs: Float,
    val embedMs: Float,
    val totalMs: Float,
)

/**
 * Everything the pipeline learned from one camera frame. [embedding] (normalised, 128 numbers) is present only when a
 * single usable face was detected and aligned. Plain class on purpose: no generated toString that could leak it.
 */
class RecognitionFrame(
    val detection: DetectionStatus,
    val faceCount: Int,
    val faceWidthPercent: Int?,
    val yawProxy: Float?,
    val alignment: AlignmentStatus,
    val embedding: FloatArray?,
    val timings: StageTimings,
)

/** Identifies the embedding model; stored inside templates so a template from another model is never compared. */
object RecognitionModelInfo {
    const val SFACE_MODEL_ID = "sface_2021dec"
    const val EMBEDDING_SIZE = 128
}
