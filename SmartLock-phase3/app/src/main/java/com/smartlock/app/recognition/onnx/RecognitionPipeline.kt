package com.smartlock.app.recognition.onnx

import ai.onnxruntime.OrtEnvironment
import android.content.Context
import android.graphics.Bitmap
import com.smartlock.app.recognition.AlignmentStatus
import com.smartlock.app.recognition.DetectionStatus
import com.smartlock.app.recognition.FaceAligner
import com.smartlock.app.recognition.FaceGate
import com.smartlock.app.recognition.FaceGateResult
import com.smartlock.app.recognition.RecognitionFrame
import com.smartlock.app.recognition.StageTimings
import java.io.Closeable
import kotlin.math.roundToInt

/**
 * Detect -> gate -> align -> embed for one upright camera frame. Nothing is stored: the bitmap, the aligned crop
 * and the embedding live only for the duration of the call (the caller decides what to do with the embedding).
 * Must be used from a single thread (the camera analysis thread).
 */
class RecognitionPipeline private constructor(
    private val detector: YuNetDetector,
    private val embedder: SFaceEmbedder,
) : Closeable {

    fun process(upright: Bitmap): RecognitionFrame {
        val start = System.nanoTime()
        val faces = detector.detect(upright)
        val afterDetect = System.nanoTime()

        fun finish(
            detection: DetectionStatus,
            widthPercent: Int? = null,
            yaw: Float? = null,
            alignment: AlignmentStatus = AlignmentStatus.NOT_RUN,
            embedding: FloatArray? = null,
            afterAlign: Long = afterDetect,
            end: Long = System.nanoTime(),
        ) = RecognitionFrame(
            detection = detection,
            faceCount = faces.size,
            faceWidthPercent = widthPercent,
            yawProxy = yaw,
            alignment = alignment,
            embedding = embedding,
            timings = StageTimings(
                detectMs = (afterDetect - start) / NANOS_PER_MS,
                alignMs = (afterAlign - afterDetect) / NANOS_PER_MS,
                embedMs = (end - afterAlign) / NANOS_PER_MS,
                totalMs = (end - start) / NANOS_PER_MS,
            ),
        )

        if (faces.isEmpty()) return finish(DetectionStatus.NO_FACE)
        if (faces.size > 1) return finish(DetectionStatus.MULTIPLE_FACES)

        val face = faces.single()
        val widthPercent = (face.width / upright.width * 100f).roundToInt()
        val yaw = FaceGate.yawProxy(face.landmarks)

        when (FaceGate.check(face, upright.width, upright.height)) {
            FaceGateResult.TOO_SMALL -> return finish(DetectionStatus.TOO_SMALL, widthPercent, yaw)
            FaceGateResult.PARTLY_OUT_OF_FRAME -> return finish(DetectionStatus.PARTLY_OUT_OF_FRAME, widthPercent, yaw)
            FaceGateResult.OK -> Unit
        }

        val transform = FaceAligner.estimate(face.landmarks)
        if (transform == null) {
            return finish(DetectionStatus.FACE_OK, widthPercent, yaw, AlignmentStatus.FAILED)
        }
        val aligned = FaceCropper.align(upright, transform)
        val afterAlign = System.nanoTime()
        val embedding = try {
            embedder.embed(aligned)
        } finally {
            aligned.recycle()
        }
        return finish(
            detection = DetectionStatus.FACE_OK,
            widthPercent = widthPercent,
            yaw = yaw,
            alignment = AlignmentStatus.OK,
            embedding = embedding,
            afterAlign = afterAlign,
        )
    }

    override fun close() {
        detector.close()
        embedder.close()
    }

    companion object {
        private const val NANOS_PER_MS = 1_000_000f

        /** @throws ModelUnavailableException if a model file is missing from the APK or cannot be loaded. */
        fun load(context: Context): RecognitionPipeline {
            val env = OrtEnvironment.getEnvironment()
            val detectorSession = OrtModels.createSession(context, env, OrtModels.YUNET_ASSET)
            val embedderSession = try {
                OrtModels.createSession(context, env, OrtModels.SFACE_ASSET)
            } catch (e: Exception) {
                detectorSession.close()
                throw e
            }
            return RecognitionPipeline(
                detector = YuNetDetector(env, detectorSession),
                embedder = SFaceEmbedder(env, embedderSession),
            )
        }
    }
}
