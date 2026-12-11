package com.smartlock.app.recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchStabilizerTest {

    @Test
    fun needsThreeMatchesInARowAndFiresOneEvent() {
        val stabilizer = MatchStabilizer(requiredConsecutive = 3, cooldownMs = 10_000)

        val first = stabilizer.onFrame(true, 0)
        assertEquals(1, first.consecutive)
        assertFalse(first.confirmed)
        assertFalse(first.event)

        val second = stabilizer.onFrame(true, 250)
        assertEquals(2, second.consecutive)
        assertFalse(second.confirmed)

        val third = stabilizer.onFrame(true, 500)
        assertEquals(3, third.consecutive)
        assertTrue(third.confirmed)
        assertTrue(third.event)

        // Still the same run of matches: stays confirmed but does not fire again.
        val fourth = stabilizer.onFrame(true, 750)
        assertEquals(3, fourth.consecutive)
        assertTrue(fourth.confirmed)
        assertFalse(fourth.event)
    }

    @Test
    fun anyMissResetsTheCount() {
        val stabilizer = MatchStabilizer(requiredConsecutive = 3, cooldownMs = 0)
        stabilizer.onFrame(true, 0)
        stabilizer.onFrame(true, 250)
        val miss = stabilizer.onFrame(false, 500)
        assertEquals(0, miss.consecutive)
        assertFalse(miss.confirmed)
        assertFalse(stabilizer.onFrame(true, 750).confirmed)
    }

    @Test
    fun aSingleMatchNeverConfirms() {
        val stabilizer = MatchStabilizer()
        assertFalse(stabilizer.onFrame(true, 0).confirmed)
        assertFalse(stabilizer.onFrame(false, 250).confirmed)
        assertFalse(stabilizer.onFrame(true, 500).confirmed)
        assertFalse(stabilizer.onFrame(false, 750).confirmed)
    }

    @Test
    fun cooldownBlocksRepeatedEventsButNotAfterItEnds() {
        val stabilizer = MatchStabilizer(requiredConsecutive = 3, cooldownMs = 10_000)
        stabilizer.onFrame(true, 0)
        stabilizer.onFrame(true, 250)
        assertTrue(stabilizer.onFrame(true, 500).event)

        // A new run of matches soon after: confirmed, but no new event inside the cooldown.
        stabilizer.onFrame(false, 1_000)
        stabilizer.onFrame(true, 2_000)
        stabilizer.onFrame(true, 2_250)
        val insideCooldown = stabilizer.onFrame(true, 2_500)
        assertTrue(insideCooldown.confirmed)
        assertFalse(insideCooldown.event)

        // After the cooldown a new run fires again.
        stabilizer.onFrame(false, 11_000)
        stabilizer.onFrame(true, 12_000)
        stabilizer.onFrame(true, 12_250)
        assertTrue(stabilizer.onFrame(true, 12_500).event)
    }

    @Test
    fun resetStartsOver() {
        val stabilizer = MatchStabilizer(requiredConsecutive = 2, cooldownMs = 0)
        stabilizer.onFrame(true, 0)
        stabilizer.reset()
        assertFalse(stabilizer.onFrame(true, 250).confirmed)
        assertTrue(stabilizer.onFrame(true, 500).confirmed)
    }

    @Test
    fun invalidSettingsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { MatchStabilizer(requiredConsecutive = 0) }
        assertThrows(IllegalArgumentException::class.java) { MatchStabilizer(cooldownMs = -1) }
    }
}
