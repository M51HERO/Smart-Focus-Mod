package com.smartlock.app.settings

import java.time.LocalTime

/**
 * Whether [minuteOfDay] (minutes since midnight, 0..1439) falls inside the protection window.
 * The start is included and the end is excluded. When the end is earlier than the start the window spans midnight
 * (for example 22:00 to 06:00 covers 22:00-23:59 and 00:00-05:59).
 *
 * @throws IllegalArgumentException if the window is invalid (see [isValidWindow]) or [minuteOfDay] is out of range.
 */
fun isWithinWindow(minuteOfDay: Int, startMinutes: Int, endMinutes: Int): Boolean {
    require(isValidWindow(startMinutes, endMinutes)) { "Invalid protection window: $startMinutes-$endMinutes" }
    require(minuteOfDay in 0 until MINUTES_PER_DAY) { "Minute of day out of range: $minuteOfDay" }
    return if (startMinutes < endMinutes) {
        minuteOfDay in startMinutes until endMinutes
    } else {
        minuteOfDay >= startMinutes || minuteOfDay < endMinutes
    }
}

/** True if [minuteOfDay] is inside the stored window. A corrupt stored window counts as "outside" instead of crashing. */
fun ProtectionSettings.isWithinWindowAt(minuteOfDay: Int): Boolean =
    isValidWindow(startMinutes, endMinutes) && isWithinWindow(minuteOfDay, startMinutes, endMinutes)

/** The protection logic's time condition: protection is switched on AND the time is inside the window. */
fun ProtectionSettings.isActiveAt(minuteOfDay: Int): Boolean = enabled && isWithinWindowAt(minuteOfDay)

/** Minutes since midnight on the phone's clock and time zone. */
fun currentMinuteOfDay(now: LocalTime = LocalTime.now()): Int = now.hour * 60 + now.minute
