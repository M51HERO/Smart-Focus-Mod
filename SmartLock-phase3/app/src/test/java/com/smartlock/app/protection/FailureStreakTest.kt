package com.smartlock.app.protection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FailureStreakTest {

    @Test
    fun reportsExactlyOnceWhenTheLimitIsReachedInARow() {
        val streak = FailureStreak(limit = 3)
        assertFalse(streak.onFailure())
        assertFalse(streak.onFailure())
        assertTrue(streak.onFailure())
        assertFalse(streak.onFailure()) // already reported: no repeat
        assertFalse(streak.onFailure())
    }

    @Test
    fun aGoodFrameRestartsTheCount() {
        val streak = FailureStreak(limit = 3)
        streak.onFailure()
        streak.onFailure()
        assertFalse(streak.onSuccess()) // nothing had been reported
        assertFalse(streak.onFailure())
        assertFalse(streak.onFailure())
        assertTrue(streak.onFailure())
    }

    @Test
    fun aGoodFrameAfterAReportWithdrawsItOnce() {
        val streak = FailureStreak(limit = 2)
        streak.onFailure()
        assertTrue(streak.onFailure())
        assertTrue(streak.onSuccess())
        assertFalse(streak.onSuccess())
    }

    @Test
    fun aNewStreakIsReportedAgainAfterRecovery() {
        val streak = FailureStreak(limit = 2)
        streak.onFailure()
        assertTrue(streak.onFailure())
        streak.onSuccess()
        streak.onFailure()
        assertTrue(streak.onFailure())
    }

    @Test
    fun resetForgetsEverything() {
        val streak = FailureStreak(limit = 2)
        streak.onFailure()
        streak.reset()
        assertFalse(streak.onFailure())
        assertTrue(streak.onFailure())
    }

    @Test
    fun aLimitOfOneReportsTheFirstFailure() {
        assertTrue(FailureStreak(limit = 1).onFailure())
    }

    @Test
    fun aLimitBelowOneIsRejected() {
        assertThrows(IllegalArgumentException::class.java) { FailureStreak(limit = 0) }
    }

    @Test
    fun theLimitIsCountedInFramesNotTime() {
        val streak = FailureStreak(limit = 20)
        var reportedAt = -1
        for (frame in 1..30) {
            if (streak.onFailure() && reportedAt < 0) reportedAt = frame
        }
        assertEquals(20, reportedAt)
    }
}
