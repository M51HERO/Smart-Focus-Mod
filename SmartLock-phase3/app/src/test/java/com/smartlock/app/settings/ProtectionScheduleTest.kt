package com.smartlock.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class ProtectionScheduleTest {

    private fun at(hour: Int, minute: Int = 0) = hour * 60 + minute

    @Test
    fun sameDayWindowIncludesStartAndExcludesEnd() {
        val start = at(8)
        val end = at(12)
        assertFalse(isWithinWindow(at(7, 59), start, end))
        assertTrue(isWithinWindow(at(8), start, end))
        assertTrue(isWithinWindow(at(11, 59), start, end))
        assertFalse(isWithinWindow(at(12), start, end))
        assertFalse(isWithinWindow(at(23, 59), start, end))
        assertFalse(isWithinWindow(0, start, end))
    }

    @Test
    fun windowThatSpansMidnight() {
        val start = at(22)
        val end = at(6)
        assertFalse(isWithinWindow(at(21, 59), start, end))
        assertTrue(isWithinWindow(at(22), start, end))
        assertTrue(isWithinWindow(at(23, 59), start, end))
        assertTrue(isWithinWindow(0, start, end))
        assertTrue(isWithinWindow(at(5, 59), start, end))
        assertFalse(isWithinWindow(at(6), start, end))
        assertFalse(isWithinWindow(at(12), start, end))
    }

    @Test
    fun windowAroundMidnightBoundaries() {
        assertTrue(isWithinWindow(0, startMinutes = 0, endMinutes = at(1)))
        assertFalse(isWithinWindow(at(1), startMinutes = 0, endMinutes = at(1)))
        assertTrue(isWithinWindow(at(23, 59), startMinutes = at(23, 59), endMinutes = at(1)))
    }

    @Test
    fun invalidInputIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { isWithinWindow(at(9), at(8), at(8)) }
        assertThrows(IllegalArgumentException::class.java) { isWithinWindow(-1, at(8), at(12)) }
        assertThrows(IllegalArgumentException::class.java) { isWithinWindow(MINUTES_PER_DAY, at(8), at(12)) }
    }

    @Test
    fun activeOnlyWhenEnabledAndInsideTheWindow() {
        val enabled = ProtectionSettings(enabled = true, startMinutes = at(8), endMinutes = at(12))
        val disabled = enabled.copy(enabled = false)
        assertTrue(enabled.isActiveAt(at(10)))
        assertFalse(enabled.isActiveAt(at(13)))
        assertFalse(disabled.isActiveAt(at(10)))
        assertTrue(disabled.isWithinWindowAt(at(10)))
    }

    @Test
    fun aCorruptStoredWindowIsTreatedAsOutside() {
        val corrupt = ProtectionSettings(enabled = true, startMinutes = at(8), endMinutes = at(8))
        assertFalse(corrupt.isActiveAt(at(8)))
        assertFalse(ProtectionSettings(true, -5, 99_999).isWithinWindowAt(0))
    }

    @Test
    fun currentMinuteOfDayUsesHourAndMinute() {
        assertEquals(0, currentMinuteOfDay(LocalTime.of(0, 0)))
        assertEquals(825, currentMinuteOfDay(LocalTime.of(13, 45, 59)))
        assertEquals(1439, currentMinuteOfDay(LocalTime.of(23, 59)))
    }
}
