package com.smartlock.app.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionWindowTest {

    @Test
    fun differentTimesInRangeAreValid() {
        assertTrue(isValidWindow(8 * 60, 12 * 60))
        assertTrue(isValidWindow(0, 1439))
        assertTrue(isValidWindow(1439, 0))
    }

    @Test
    fun overnightWindowIsValid() {
        assertTrue(isValidWindow(22 * 60, 6 * 60))
    }

    @Test
    fun identicalTimesAreInvalid() {
        assertFalse(isValidWindow(0, 0))
        assertFalse(isValidWindow(600, 600))
    }

    @Test
    fun outOfRangeTimesAreInvalid() {
        assertFalse(isValidWindow(-1, 600))
        assertFalse(isValidWindow(600, -1))
        assertFalse(isValidWindow(1440, 600))
        assertFalse(isValidWindow(600, 1440))
    }
}
