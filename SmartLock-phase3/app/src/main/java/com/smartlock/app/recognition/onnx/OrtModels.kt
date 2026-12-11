package com.smartlock.app.recognition.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.IOException

/** The model file is absent from the APK, or ONNX Runtime refused to load it. Carries a message safe to show. */
class ModelUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal object OrtModels {

    // Generated into the APK assets by the Gradle task `download<Variant>FaceModels` (SHA-256 pinned).
    const val YUNET_ASSET = "models/face_detection_yunet_2023mar.onnx"
    const val SFACE_ASSET = "models/face_recognition_sface_2021dec.onnx"

    fun createSession(context: Context, env: OrtEnvironment, assetPath: String): OrtSession {
        val bytes = try {
            context.assets.open(assetPath).use { it.readBytes() }
        } catch (e: IOException) {
            throw ModelUnavailableException("ملف النموذج غير موجود داخل التطبيق: $assetPath", e)
        }
        return try {
            OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(2)
                env.createSession(bytes, options)
            }
        } catch (e: OrtException) {
            throw ModelUnavailableException("تعذّر تحميل النموذج $assetPath: ${e.message}", e)
        }
    }
}

/** Reads one float output tensor by name into a flat array (row-major). */
internal fun OrtSession.Result.floats(name: String): FloatArray {
    val value = get(name).orElseThrow { IllegalStateException("Model output '$name' not found") }
    val buffer = (value as OnnxTensor).floatBuffer
    return FloatArray(buffer.remaining()).also { buffer.get(it) }
}
