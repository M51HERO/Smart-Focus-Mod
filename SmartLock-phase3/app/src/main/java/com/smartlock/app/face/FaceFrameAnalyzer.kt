package com.smartlock.app.face

import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.Closeable
import kotlin.math.roundToInt

/** Outcome of analysing one camera frame. [faceWidthPercent] is set only when exactly one face was found. */
data class FaceFrameResult(
    val guidance: FaceGuidance,
    val faceCount: Int,
    val faceWidthPercent: Int?,
)

/**
 * Runs ML Kit face detection (bundled on-device model) on camera frames, a few times per second.
 * This only DETECTS faces; it does not know whose face it is (identity matching comes later).
 * Frames are converted to a bitmap in memory, analysed and dropped: nothing is saved or sent anywhere.
 *
 * [onResult] and [onError] are delivered on the main thread (ML Kit's default task executor).
 */
class FaceFrameAnalyzer(
    private val onResult: (FaceFrameResult) -> Unit,
    private val onError: (Exception) -> Unit,
) : ImageAnalysis.Analyzer, Closeable {

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_NONE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .setMinFaceSize(MIN_FACE_SIZE)
            .build()
    )

    @Volatile
    private var busy = false
    private var lastStartMs = 0L

    override fun analyze(image: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        if (busy || now - lastStartMs < MIN_INTERVAL_MS) {
            image.close()
            return
        }

        val rotation = image.imageInfo.rotationDegrees
        val bitmap = try {
            image.toBitmap()
        } catch (e: Exception) {
            null
        } finally {
            image.close()
        }
        if (bitmap == null) return

        busy = true
        lastStartMs = now

        // ML Kit returns coordinates in the upright (rotated) frame, so measure the frame the same way.
        val swapped = rotation % 180 != 0
        val frameWidth = if (swapped) bitmap.height else bitmap.width
        val frameHeight = if (swapped) bitmap.width else bitmap.height

        detector.process(InputImage.fromBitmap(bitmap, rotation))
            .addOnSuccessListener { faces ->
                val observations = faces.map { face ->
                    val box = face.boundingBox
                    FaceObservation(
                        left = box.left.toFloat(),
                        top = box.top.toFloat(),
                        right = box.right.toFloat(),
                        bottom = box.bottom.toFloat(),
                        yaw = face.headEulerAngleY,
                        pitch = face.headEulerAngleX,
                        roll = face.headEulerAngleZ,
                    )
                }
                val widthPercent = observations.singleOrNull()
                    ?.let { (it.width / frameWidth * 100f).roundToInt() }
                onResult(
                    FaceFrameResult(
                        guidance = FaceQuality.evaluate(frameWidth, frameHeight, observations),
                        faceCount = observations.size,
                        faceWidthPercent = widthPercent,
                    )
                )
            }
            .addOnFailureListener { e -> onError(e) }
            .addOnCompleteListener { busy = false }
    }

    override fun close() {
        detector.close()
    }

    private companion object {
        const val MIN_INTERVAL_MS = 200L // at most ~5 analyses per second (saves battery)
        const val MIN_FACE_SIZE = 0.15f
    }
}
