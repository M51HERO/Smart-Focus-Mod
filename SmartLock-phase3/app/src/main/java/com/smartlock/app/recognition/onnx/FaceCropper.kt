package com.smartlock.app.recognition.onnx

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.smartlock.app.recognition.FaceAligner
import com.smartlock.app.recognition.SimilarityTransform

/** Warps the upright frame into the 112x112 aligned face using the transform from [FaceAligner.estimate]. */
internal object FaceCropper {

    private const val SIZE = FaceAligner.OUTPUT_SIZE

    /** The caller owns (and should recycle) the returned bitmap. Areas outside the frame stay black. */
    fun align(upright: Bitmap, transform: SimilarityTransform): Bitmap {
        val output = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        output.eraseColor(Color.BLACK)
        val matrix = Matrix()
        matrix.setValues(transform.toMatrixValues())
        Canvas(output).drawBitmap(upright, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        return output
    }
}
