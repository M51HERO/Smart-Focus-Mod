package com.smartlock.app.recognition.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import com.smartlock.app.recognition.Embeddings
import com.smartlock.app.recognition.FaceAligner
import com.smartlock.app.recognition.RecognitionModelInfo
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Runs SFace: an aligned 112x112 face (RGB, raw 0..255, NCHW, no mean/std scaling) becomes 128 numbers,
 * which are L2-normalised here so cosine similarity is a dot product. Must be used from one thread only.
 */
internal class SFaceEmbedder(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) : Closeable {

    private val inputName: String = session.inputNames.first()
    private val inputBuffer: FloatBuffer =
        ByteBuffer.allocateDirect(4 * 3 * SIZE * SIZE).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val pixels = IntArray(SIZE * SIZE)

    /** @param aligned a [FaceAligner.OUTPUT_SIZE] square bitmap produced by the aligner. */
    fun embed(aligned: Bitmap): FloatArray {
        require(aligned.width == SIZE && aligned.height == SIZE) { "Aligned face must be ${SIZE}x$SIZE" }
        aligned.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)

        val plane = SIZE * SIZE
        for (i in 0 until plane) {
            val p = pixels[i]
            inputBuffer.put(i, ((p shr 16) and 0xFF).toFloat()) // R
            inputBuffer.put(plane + i, ((p shr 8) and 0xFF).toFloat()) // G
            inputBuffer.put(2 * plane + i, (p and 0xFF).toFloat()) // B
        }
        inputBuffer.rewind()

        val shape = longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())
        val raw = OnnxTensor.createTensor(env, inputBuffer, shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val output = (result.get(0) as OnnxTensor).floatBuffer
                FloatArray(output.remaining()).also { output.get(it) }
            }
        }
        check(raw.size == RecognitionModelInfo.EMBEDDING_SIZE) {
            "Unexpected embedding size ${raw.size} (expected ${RecognitionModelInfo.EMBEDDING_SIZE})"
        }
        return Embeddings.l2Normalize(raw)
    }

    override fun close() {
        session.close()
    }

    private companion object {
        const val SIZE = FaceAligner.OUTPUT_SIZE
    }
}
