package com.smartlock.app.recognition.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.smartlock.app.recognition.DetectedFace
import com.smartlock.app.recognition.YuNetDecoder
import com.smartlock.app.recognition.YuNetHead
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.min

/**
 * Runs YuNet (face detector with 5 landmarks) with ONNX Runtime. The model has a fixed 640x640 input
 * (BGR, 0..255, NCHW), so the frame is shrunk to fit and placed in the top-left corner on a black canvas;
 * [YuNetDecoder] maps the results back to frame pixels. Must be used from one thread only.
 */
internal class YuNetDetector(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) : Closeable {

    private val inputName: String = session.inputNames.first()
    private val inputBuffer: FloatBuffer =
        ByteBuffer.allocateDirect(4 * 3 * SIZE * SIZE).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val pixels = IntArray(SIZE * SIZE)
    private val canvasBitmap: Bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(canvasBitmap)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val matrix = Matrix()

    /** [upright] must already be rotated so faces are upright. Returned coordinates are in its pixels. */
    fun detect(upright: Bitmap): List<DetectedFace> {
        val scale = min(SIZE.toFloat() / upright.width, SIZE.toFloat() / upright.height)
        fillInput(upright, scale)
        val shape = longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())
        return OnnxTensor.createTensor(env, inputBuffer, shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val heads = YuNetDecoder.STRIDES.map { stride ->
                    YuNetHead(
                        stride = stride,
                        cls = result.floats("cls_$stride"),
                        obj = result.floats("obj_$stride"),
                        bbox = result.floats("bbox_$stride"),
                        kps = result.floats("kps_$stride"),
                    )
                }
                YuNetDecoder.decode(heads, SIZE, scale)
            }
        }
    }

    private fun fillInput(upright: Bitmap, scale: Float) {
        canvasBitmap.eraseColor(Color.BLACK)
        matrix.setScale(scale, scale)
        canvas.drawBitmap(upright, matrix, paint)
        canvasBitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)

        val plane = SIZE * SIZE
        for (i in 0 until plane) {
            val p = pixels[i]
            inputBuffer.put(i, (p and 0xFF).toFloat()) // B
            inputBuffer.put(plane + i, ((p shr 8) and 0xFF).toFloat()) // G
            inputBuffer.put(2 * plane + i, ((p shr 16) and 0xFF).toFloat()) // R
        }
        inputBuffer.rewind()
    }

    override fun close() {
        session.close()
        canvasBitmap.recycle()
    }

    private companion object {
        const val SIZE = YuNetDecoder.INPUT_SIZE
    }
}
