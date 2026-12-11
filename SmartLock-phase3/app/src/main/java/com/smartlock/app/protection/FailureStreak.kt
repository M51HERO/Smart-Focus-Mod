package com.smartlock.app.protection

/**
 * Counts camera frames that failed to process, one after another. A single bad frame is normal and ignored; when
 * [limit] fail in a row, protection is silently not working, so the user must be told. Pure logic, no Android.
 */
class FailureStreak(private val limit: Int) {

    init {
        require(limit >= 1) { "limit must be at least 1" }
    }

    private var streak = 0
    private var tripped = false

    /** Records a failed frame. Returns true exactly once per streak: when the [limit]-th failure in a row happens. */
    fun onFailure(): Boolean {
        streak++
        if (streak >= limit && !tripped) {
            tripped = true
            return true
        }
        return false
    }

    /** Records a good frame. Returns true if the streak had been reported, so the report can now be withdrawn. */
    fun onSuccess(): Boolean {
        streak = 0
        val wasTripped = tripped
        tripped = false
        return wasTripped
    }

    fun reset() {
        streak = 0
        tripped = false
    }
}
