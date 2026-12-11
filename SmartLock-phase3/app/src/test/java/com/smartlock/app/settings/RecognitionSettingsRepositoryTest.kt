package com.smartlock.app.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class RecognitionSettingsRepositoryTest {

    private lateinit var prefs: FakeSharedPreferences
    private lateinit var repository: RecognitionSettingsRepository

    @Before
    fun setUp() {
        prefs = FakeSharedPreferences()
        repository = RecognitionSettingsRepository(prefs)
    }

    @Test
    fun defaultIsTheValueTunedOnTheOwnersPhone() {
        assertEquals(0.600f, repository.matchThreshold(), 1e-6f)
    }

    @Test
    fun savedThresholdIsRestored() {
        repository.setMatchThreshold(0.45f)
        assertEquals(0.45f, RecognitionSettingsRepository(prefs).matchThreshold(), 1e-6f)
    }

    @Test
    fun valuesOutsideTheRangeAreClamped() {
        repository.setMatchThreshold(0.05f)
        assertEquals(RecognitionSettingsRepository.MIN_THRESHOLD, repository.matchThreshold(), 1e-6f)
        repository.setMatchThreshold(0.95f)
        assertEquals(RecognitionSettingsRepository.MAX_THRESHOLD, repository.matchThreshold(), 1e-6f)
    }

    @Test
    fun nonNumbersAreRejectedAndAStoredOneFallsBackToTheDefault() {
        assertThrows(IllegalArgumentException::class.java) { repository.setMatchThreshold(Float.NaN) }
        prefs.edit().putFloat("match_threshold", Float.NaN).apply()
        assertEquals(RecognitionSettingsRepository.DEFAULT_THRESHOLD, repository.matchThreshold(), 1e-6f)
    }
}
