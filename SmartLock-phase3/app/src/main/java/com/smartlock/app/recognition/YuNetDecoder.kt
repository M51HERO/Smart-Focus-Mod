package com.smartlock.app.recognition

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The four raw output tensors of one YuNet stride, flattened row-major (see [YuNetDecoder]). */
class YuNetHead(
    val stride: Int,
    val cls: FloatArray,
    val obj: FloatArray,
    val bbox: FloatArray,
    val kps: FloatArray,
)

/**
 * Turns YuNet (2023mar, fixed 640x640 input) raw outputs into faces. Pure math, unit-tested on the JVM.
 *
 * Per stride s in {8, 16, 32} the model emits cls_s [1,A,1], obj_s [1,A,1], bbox_s [1,A,4], kps_s [1,A,10] with
 * A = (640/s)^2 anchors laid out row by row. For anchor (row r, column c):
 *  score = sqrt(clamp01(cls) * clamp01(obj));  centre = ((c + dx) * s, (r + dy) * s);  size = (exp(dw), exp(dh)) * s;
 *  landmark k = ((c + kx) * s, (r + ky) * s).
 * Boxes closer than [NMS_THRESHOLD] IoU to a better one are dropped. Coordinates are divided by [decode]'s scale to
 * return to the camera frame (the frame was shrunk by that factor to fit the network input).
 */
object YuNetDecoder {

    const val INPUT_SIZE = 640
    val STRIDES = intArrayOf(8, 16, 32)

    const val SCORE_THRESHOLD = 0.9f
    const val NMS_THRESHOLD = 0.3f
    private const val MAX_FACES = 20

    fun decode(
        heads: List<YuNetHead>,
        inputSize: Int = INPUT_SIZE,
        scale: Float = 1f,
        scoreThreshold: Float = SCORE_THRESHOLD,
        nmsThreshold: Float = NMS_THRESHOLD,
    ): List<DetectedFace> {
        require(scale > 0f && scale.isFinite()) { "Invalid scale: $scale" }
        val candidates = ArrayList<DetectedFace>()

        for (head in heads) {
            val stride = head.stride
            val cols = inputSize / stride
            val anchors = cols * cols
            require(
                head.cls.size == anchors && head.obj.size == anchors &&
                    head.bbox.size == anchors * 4 && head.kps.size == anchors * 10
            ) {
                "Unexpected YuNet output sizes for stride $stride: cls=${head.cls.size} obj=${head.obj.size} " +
                    "bbox=${head.bbox.size} kps=${head.kps.size} (expected anchors=$anchors)"
            }

            for (index in 0 until anchors) {
                val clsScore = head.cls[index].coerceIn(0f, 1f)
                val objScore = head.obj[index].coerceIn(0f, 1f)
                val score = sqrt(clsScore * objScore)
                if (score < scoreThreshold) continue

                val row = index / cols
                val col = index % cols
                val b = index * 4
                val centerX = (col + head.bbox[b]) * stride
                val centerY = (row + head.bbox[b + 1]) * stride
                val width = exp(head.bbox[b + 2]) * stride
                val height = exp(head.bbox[b + 3]) * stride

                val k = index * 10
                val landmarks = List(5) { n ->
                    FacePoint(
                        x = (col + head.kps[k + 2 * n]) * stride / scale,
                        y = (row + head.kps[k + 2 * n + 1]) * stride / scale,
                    )
                }
                candidates += DetectedFace(
                    left = (centerX - width / 2f) / scale,
                    top = (centerY - height / 2f) / scale,
                    right = (centerX + width / 2f) / scale,
                    bottom = (centerY + height / 2f) / scale,
                    score = score,
                    landmarks = landmarks,
                )
            }
        }

        candidates.sortByDescending { it.score }
        val kept = ArrayList<DetectedFace>()
        for (candidate in candidates) {
            if (kept.size >= MAX_FACES) break
            if (kept.none { iou(it, candidate) >= nmsThreshold }) kept += candidate
        }
        return kept
    }

    private fun iou(a: DetectedFace, b: DetectedFace): Float {
        val interW = min(a.right, b.right) - max(a.left, b.left)
        val interH = min(a.bottom, b.bottom) - max(a.top, b.top)
        if (interW <= 0f || interH <= 0f) return 0f
        val inter = interW * interH
        val union = a.width * a.height + b.width * b.height - inter
        return if (union <= 0f) 0f else inter / union
    }
}
