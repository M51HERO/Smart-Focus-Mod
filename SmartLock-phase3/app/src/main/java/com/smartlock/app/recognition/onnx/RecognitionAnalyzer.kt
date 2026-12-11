package com.smartlock.app.recognition.onnx

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.smartlock.app.recognition.RecognitionFrame
import java.io.Closeable

sealed interface RecognitionEvent {
    /** The two models are being read from the APK and prepared (first frame only). */
    object LoadingModels : RecognitionEvent

    class Frame(val frame: RecognitionFrame) : RecognitionEvent

    /** [detail] is a technical message (no face data) to show on the test screen. */
    class Failure(val kind: FailureKind, val detail: String) : RecognitionEvent
}

enum class FailureKind { MODEL_UNAVAILABLE, PROCESSING }

/**
 * CameraX analyzer: converts a frame to an upright bitmap, runs [RecognitionPipeline] a few times per second and
 * reports [RecognitionEvent]s. [onEvent] is called on the analysis thread. Frames are processed in memory and
 * dropped; nothing is saved or sent anywhere.
 *
 * [close] must be called on the analysis thread (the owner submits it to the analysis executor) so the native
 * sessions are never closed while a frame is being processed.
 */
class RecognitionAnalyzer(
    context: Context,
    private val onEvent: (RecognitionEvent) -> Unit,
) : ImageAnalysis.Analyzer, Closeable {

    private val appContext = context.applicationContext
    private var pipeline: RecognitionPipeline? = null
    private var modelLoadFailed = false
    private var lastStartMs = 0L

    override fun analyze(image: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        if (modelLoadFailed || now - lastStartMs < MIN_INTERVAL_MS) {
            image.close()
            return
        }
        lastStartMs = now

        val rotation = image.imageInfo.rotationDegrees
        val bitmap = try {
            image.toBitmap()
        } catch (e: Exception) {
            null
        } finally {
            image.close()
        }
        if (bitmap == null) return

        var upright: Bitmap? = null
        try {
            upright = uprightBitmap(bitmap, rotation)
            val activePipeline = pipeline ?: loadPipeline() ?: return
            onEvent(RecognitionEvent.Frame(activePipeline.process(upright)))
        } catch (e: Exception) {
            onEvent(RecognitionEvent.Failure(FailureKind.PROCESSING, "${e.javaClass.simpleName}: ${e.message}"))
        } finally {
            if (upright != null && upright !== bitmap) upright.recycle()
            bitmap.recycle()
        }
    }

    private fun loadPipeline(): RecognitionPipeline? {
        onEvent(RecognitionEvent.LoadingModels)
        return try {
            RecognitionPipeline.load(appContext).also { pipeline = it }
        } catch (e: Exception) {
            modelLoadFailed = true
            onEvent(RecognitionEvent.Failure(FailureKind.MODEL_UNAVAILABLE, e.message ?: e.javaClass.simpleName))
            null
        }
    }

    /** The camera delivers a sensor-oriented frame; rotate it so faces are upright (not mirrored). */
    private fun uprightBitmap(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    override fun close() {
        pipeline?.close()
        pipeline = null
    }

    private companion object {
        const val MIN_INTERVAL_MS = 250L // at most ~4 frames per second (saves battery)
    }
}
