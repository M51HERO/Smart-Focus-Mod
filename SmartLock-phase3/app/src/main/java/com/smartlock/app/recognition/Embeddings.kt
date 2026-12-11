package com.smartlock.app.recognition

import kotlin.math.sqrt

/** Vector math for face embeddings (pure Kotlin). Embeddings are never logged or printed anywhere in the app. */
object Embeddings {

    fun l2Normalize(vector: FloatArray): FloatArray {
        val norm = norm(vector)
        require(norm > 0.0 && norm.isFinite()) { "Cannot normalise an empty or invalid embedding" }
        return FloatArray(vector.size) { (vector[it] / norm).toFloat() }
    }

    /** Cosine similarity in [-1, 1]; higher means more alike. */
    fun cosine(a: FloatArray, b: FloatArray): Float {
        require(a.size == b.size && a.isNotEmpty()) { "Embeddings must have the same non-zero size (${a.size} vs ${b.size})" }
        var dot = 0.0
        for (i in a.indices) dot += a[i].toDouble() * b[i]
        val denominator = norm(a) * norm(b)
        require(denominator > 0.0 && denominator.isFinite()) { "Cannot compare an empty or invalid embedding" }
        return (dot / denominator).toFloat()
    }

    /** Mean of the (already normalised) samples, normalised again. */
    fun centroid(samples: List<FloatArray>): FloatArray {
        require(samples.isNotEmpty()) { "No samples" }
        val size = samples.first().size
        require(samples.all { it.size == size }) { "Samples must all have the same size" }
        val sum = DoubleArray(size)
        for (sample in samples) for (i in 0 until size) sum[i] += sample[i].toDouble()
        return l2Normalize(FloatArray(size) { (sum[it] / samples.size).toFloat() })
    }

    private fun norm(v: FloatArray): Double {
        var sum = 0.0
        for (x in v) sum += x.toDouble() * x
        return sqrt(sum)
    }
}
