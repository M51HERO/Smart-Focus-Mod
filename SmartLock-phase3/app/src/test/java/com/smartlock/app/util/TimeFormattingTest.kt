package com.smartlock.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormattingTest {

    @Test
    fun formatsMidnight() = assertEquals("00:00", formatMinutes(0))

    @Test
    fun padsSingleDigitHoursAndMinutes() = assertEquals("01:01", formatMinutes(61))

    @Test
    fun formatsTheDefaultWindow() {
        assertEquals("08:00", formatMinutes(8 * 60))
        assertEquals("12:00", formatMinutes(12 * 60))
    }

    @Test
    fun formatsLastMinuteOfTheDay() = assertEquals("23:59", formatMinutes(1439))
}
