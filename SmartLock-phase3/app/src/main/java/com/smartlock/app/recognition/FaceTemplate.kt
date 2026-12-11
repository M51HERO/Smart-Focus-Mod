package com.smartlock.app.recognition

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

/**
 * The owner's face template: a few normalised embeddings of the owner (no photos) plus the id of the model that made
 * them. [similarity] compares a new embedding with the normalised mean of the samples.
 * Serialised with [toBytes]; the bytes are encrypted by the storage layer before they touch the disk.
 */
class FaceTemplate(val modelId: String, samples: List<FloatArray>) {

    private val samples: List<FloatArray> = samples.map { it.copyOf() }
    private val centroid: FloatArray

    init {
        require(modelId.isNotEmpty() && modelId.length <= MAX_MODEL_ID_LENGTH) { "Invalid model id" }
        require(this.samples.size in 1..MAX_SAMPLES) { "A template needs 1..$MAX_SAMPLES samples" }
        val dimension = this.samples.first().size
        require(dimension in 1..MAX_DIMENSION && this.samples.all { it.size == dimension }) { "Invalid embedding size" }
        centroid = Embeddings.centroid(this.samples.map { Embeddings.l2Normalize(it) })
    }

    val sampleCount: Int get() = samples.size
    val dimension: Int get() = centroid.size

    /** Cosine similarity between [embedding] and the owner's template. */
    fun similarity(embedding: FloatArray): Float = Embeddings.cosine(embedding, centroid)

    /** Lowest similarity between any enrolled sample and the template: how consistent the enrollment was. */
    fun weakestSampleSimilarity(): Float = samples.minOf { Embeddings.cosine(it, centroid) }

    fun toBytes(): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(MAGIC)
            out.writeByte(VERSION)
            out.writeUTF(modelId)
            out.writeInt(samples.size)
            out.writeInt(dimension)
            for (sample in samples) for (value in sample) out.writeFloat(value)
        }
        return buffer.toByteArray()
    }

    companion object {
        private const val MAGIC = 0x534C5431 // "SLT1"
        private const val VERSION = 1
        private const val MAX_SAMPLES = 64
        private const val MAX_DIMENSION = 1024
        private const val MAX_MODEL_ID_LENGTH = 64

        /** @throws IllegalArgumentException if the bytes are not a valid template. */
        fun fromBytes(bytes: ByteArray): FaceTemplate {
            return try {
                DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                    require(input.readInt() == MAGIC) { "Not a face template" }
                    require(input.readUnsignedByte() == VERSION) { "Unsupported template version" }
                    val modelId = input.readUTF()
                    val count = input.readInt()
                    val dimension = input.readInt()
                    require(count in 1..MAX_SAMPLES && dimension in 1..MAX_DIMENSION) { "Invalid template size" }
                    val samples = List(count) { FloatArray(dimension) { input.readFloat() } }
                    require(input.read() == -1) { "Unexpected trailing data" }
                    FaceTemplate(modelId, samples)
                }
            } catch (e: IOException) {
                throw IllegalArgumentException("Corrupt face template", e)
            }
        }
    }
}
