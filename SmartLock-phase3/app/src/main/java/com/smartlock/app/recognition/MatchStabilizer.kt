package com.smartlock.app.recognition

/**
 * Guards against one-frame false matches and against firing again and again for the same person.
 * A match must repeat on [requiredConsecutive] frames in a row before it is "confirmed"; any non-matching
 * frame (or no face, or more than one face) restarts the count. A confirmation EVENT fires once per run of matches
 * and not more often than every [cooldownMs]. Time is passed in, so this is deterministic and unit-tested.
 * Phase 4 (the protection service) acts on [Result.confirmed], not on the one-shot event: the lock rate is limited by
 * [com.smartlock.app.protection.ProtectionEngine]'s grace period and cooldown instead. The event is still used by the
 * test screen.
 */
class MatchStabilizer(
    private val requiredConsecutive: Int = 3,
    private val cooldownMs: Long = 10_000L,
) {
    class Result(val consecutive: Int, val confirmed: Boolean, val event: Boolean)

    init {
        require(requiredConsecutive >= 1) { "requiredConsecutive must be at least 1" }
        require(cooldownMs >= 0L) { "cooldownMs must not be negative" }
    }

    private var run = 0
    private var lastEventMs: Long? = null

    fun onFrame(isMatch: Boolean, nowMs: Long): Result {
        run = if (isMatch) run + 1 else 0
        val confirmed = run >= requiredConsecutive
        var event = false
        if (run == requiredConsecutive) {
            val last = lastEventMs
            if (last == null || nowMs - last >= cooldownMs) {
                event = true
                lastEventMs = nowMs
            }
        }
        return Result(consecutive = minOf(run, requiredConsecutive), confirmed = confirmed, event = event)
    }

    fun reset() {
        run = 0
    }
}
