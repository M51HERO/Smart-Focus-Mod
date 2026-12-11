package com.smartlock.app.recognition

/**
 * Collects the embeddings of the owner during enrollment. A sample is accepted only if it comes at least
 * [minIntervalMs] after the previous one (so the samples are not near-identical frames) and, after the first,
 * resembles the samples already collected (cosine >= [minConsistency]), which rejects a different person
 * stepping into the frame. Pure logic; time is passed in.
 */
class EnrollmentSession(
    val requiredSamples: Int = 5,
    private val minIntervalMs: Long = 800L,
    private val minConsistency: Float,
) {
    enum class Offer { ACCEPTED, TOO_SOON, INCONSISTENT, ALREADY_COMPLETE }

    init {
        require(requiredSamples in 1..32) { "requiredSamples must be 1..32" }
    }

    private val samples = ArrayList<FloatArray>()
    private var lastAcceptedMs: Long? = null

    val count: Int get() = samples.size
    val isComplete: Boolean get() = samples.size >= requiredSamples

    fun offer(embedding: FloatArray, nowMs: Long): Offer {
        if (isComplete) return Offer.ALREADY_COMPLETE
        val last = lastAcceptedMs
        if (last != null && nowMs - last < minIntervalMs) return Offer.TOO_SOON
        if (samples.isNotEmpty() && Embeddings.cosine(embedding, Embeddings.centroid(samples)) < minConsistency) {
            return Offer.INCONSISTENT
        }
        samples += Embeddings.l2Normalize(embedding)
        lastAcceptedMs = nowMs
        return Offer.ACCEPTED
    }

    fun buildTemplate(modelId: String): FaceTemplate {
        check(isComplete) { "Enrollment is not complete" }
        return FaceTemplate(modelId, samples)
    }
}
