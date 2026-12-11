package com.smartlock.app.settings

const val MINUTES_PER_DAY = 24 * 60

/**
 * A protection window is valid when both times are minutes since midnight (0..1439) and they differ.
 * End before start is allowed (the window then spans midnight); see [isWithinWindow] for how it is evaluated.
 */
fun isValidWindow(startMinutes: Int, endMinutes: Int): Boolean =
    startMinutes in 0 until MINUTES_PER_DAY &&
        endMinutes in 0 until MINUTES_PER_DAY &&
        startMinutes != endMinutes

/**
 * User-configured protection window. Times are minutes since midnight (0..1439).
 * The time condition is [isWithinWindowAt]; the automatic lock that combines it with the face match is
 * [com.smartlock.app.protection.ProtectionEngine] (Phase 4).
 */
data class ProtectionSettings(
    val enabled: Boolean,
    val startMinutes: Int,
    val endMinutes: Int,
) {
    companion object {
        const val DEFAULT_START_MINUTES = 8 * 60
        const val DEFAULT_END_MINUTES = 12 * 60
    }
}
