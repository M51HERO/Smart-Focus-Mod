package com.smartlock.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SettingsRepositoryTest {

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var repository: SettingsRepository

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        repository = SettingsRepository(prefs)
    }

    @Test
    fun defaultsWhenNothingIsStored() {
        val settings = repository.load()
        assertFalse(settings.enabled)
        assertEquals(8 * 60, settings.startMinutes)
        assertEquals(12 * 60, settings.endMinutes)
    }

    @Test
    fun enabledFlagIsSavedAndRestored() {
        repository.setEnabled(true)
        assertTrue(repository.load().enabled)

        repository.setEnabled(false)
        assertFalse(repository.load().enabled)
    }

    @Test
    fun windowIsSavedAndRestored() {
        repository.setWindow(9 * 60 + 30, 17 * 60 + 15)

        val settings = repository.load()
        assertEquals(9 * 60 + 30, settings.startMinutes)
        assertEquals(17 * 60 + 15, settings.endMinutes)
    }

    @Test
    fun settingsSurviveANewRepositoryOverTheSameStorage() {
        repository.setEnabled(true)
        repository.setWindow(6 * 60, 18 * 60)

        val reopened = SettingsRepository(prefs).load()

        assertTrue(reopened.enabled)
        assertEquals(6 * 60, reopened.startMinutes)
        assertEquals(18 * 60, reopened.endMinutes)
    }

    @Test
    fun changingEnabledDoesNotTouchTheWindow() {
        repository.setWindow(7 * 60, 13 * 60)
        repository.setEnabled(true)

        val settings = repository.load()
        assertEquals(7 * 60, settings.startMinutes)
        assertEquals(13 * 60, settings.endMinutes)
    }

    @Test
    fun changingTheWindowDoesNotTouchEnabled() {
        repository.setEnabled(true)
        repository.setWindow(7 * 60, 13 * 60)

        assertTrue(repository.load().enabled)
    }

    @Test
    fun sameStartAndEndIsRejectedAndNothingChanges() {
        repository.setWindow(7 * 60, 13 * 60)

        assertThrows(IllegalArgumentException::class.java) {
            repository.setWindow(10 * 60, 10 * 60)
        }

        val settings = repository.load()
        assertEquals(7 * 60, settings.startMinutes)
        assertEquals(13 * 60, settings.endMinutes)
    }

    @Test
    fun outOfRangeTimesAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { repository.setWindow(-1, 600) }
        assertThrows(IllegalArgumentException::class.java) { repository.setWindow(600, 1440) }
        assertEquals(8 * 60, repository.load().startMinutes)
    }

    @Test
    fun midnightBoundariesAreAccepted() {
        repository.setWindow(0, 1439)

        val settings = repository.load()
        assertEquals(0, settings.startMinutes)
        assertEquals(1439, settings.endMinutes)
    }

    @Test
    fun windowThatSpansMidnightIsAccepted() {
        repository.setWindow(22 * 60, 6 * 60)

        val settings = repository.load()
        assertEquals(22 * 60, settings.startMinutes)
        assertEquals(6 * 60, settings.endMinutes)
    }
}
