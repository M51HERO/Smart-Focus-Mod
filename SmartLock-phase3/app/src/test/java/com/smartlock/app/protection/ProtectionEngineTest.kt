package com.smartlock.app.protection

import com.smartlock.app.settings.ProtectionSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProtectionEngineTest {

    private val inside = 10 * 60 // 10:00, inside the default 08:00-12:00 window
    private val outside = 15 * 60 // 15:00
    private val on = ProtectionSettings(enabled = true, startMinutes = 8 * 60, endMinutes = 12 * 60)

    private fun engine() = ProtectionEngine(unlockGraceMs = 20_000L, lockCooldownMs = 30_000L)

    private fun ProtectionEngine.decide(
        settings: ProtectionSettings = on,
        minute: Int = inside,
        admin: Boolean = true,
        owner: Boolean = true,
        now: Long = 1_000_000L,
    ) = evaluate(settings, minute, admin, owner, now)

    @Test
    fun locksWhenEveryConditionHolds() {
        assertEquals(ProtectionDecision.LOCK, engine().decide())
    }

    @Test
    fun doesNotLockWhenProtectionIsOff() {
        assertEquals(ProtectionDecision.PROTECTION_OFF, engine().decide(settings = on.copy(enabled = false)))
    }

    @Test
    fun doesNotLockOutsideTheWindow() {
        assertEquals(ProtectionDecision.OUTSIDE_WINDOW, engine().decide(minute = outside))
    }

    @Test
    fun windowEndIsExcludedAndStartIsIncluded() {
        assertEquals(ProtectionDecision.LOCK, engine().decide(minute = 8 * 60))
        assertEquals(ProtectionDecision.OUTSIDE_WINDOW, engine().decide(minute = 12 * 60))
    }

    @Test
    fun doesNotLockWithoutTheAdminPermission() {
        assertEquals(ProtectionDecision.ADMIN_MISSING, engine().decide(admin = false))
    }

    @Test
    fun doesNotLockWhenTheOwnerIsNotConfirmed() {
        assertEquals(ProtectionDecision.OWNER_NOT_CONFIRMED, engine().decide(owner = false))
    }

    @Test
    fun protectionOffWinsOverEveryOtherReason() {
        val decision = engine().decide(settings = on.copy(enabled = false), minute = outside, admin = false, owner = false)
        assertEquals(ProtectionDecision.PROTECTION_OFF, decision)
    }

    @Test
    fun aWindowThatSpansMidnightIsHonoured() {
        val night = on.copy(startMinutes = 22 * 60, endMinutes = 6 * 60)
        assertEquals(ProtectionDecision.LOCK, engine().decide(settings = night, minute = 23 * 60))
        assertEquals(ProtectionDecision.LOCK, engine().decide(settings = night, minute = 2 * 60))
        assertEquals(ProtectionDecision.OUTSIDE_WINDOW, engine().decide(settings = night, minute = 12 * 60))
    }

    @Test
    fun aCorruptStoredWindowCountsAsOutsideInsteadOfCrashing() {
        val corrupt = on.copy(startMinutes = 100, endMinutes = 100)
        assertEquals(ProtectionDecision.OUTSIDE_WINDOW, engine().decide(settings = corrupt))
    }

    @Test
    fun noLockDuringTheGraceAfterTheUserBecomesActive() {
        val engine = engine()
        engine.onUserActive(nowMs = 100_000L)
        assertEquals(ProtectionDecision.UNLOCK_GRACE, engine.decide(now = 100_000L))
        assertEquals(ProtectionDecision.UNLOCK_GRACE, engine.decide(now = 119_999L))
        assertEquals(ProtectionDecision.LOCK, engine.decide(now = 120_000L))
    }

    @Test
    fun theGraceNeverBlocksWhenTheOwnerIsNotConfirmedAnyway() {
        val engine = engine()
        engine.onUserActive(nowMs = 100_000L)
        assertEquals(ProtectionDecision.OWNER_NOT_CONFIRMED, engine.decide(owner = false, now = 100_500L))
    }

    @Test
    fun noSecondLockDuringTheCooldown() {
        val engine = engine()
        engine.onLockAttempted(nowMs = 200_000L)
        assertEquals(ProtectionDecision.LOCK_COOLDOWN, engine.decide(now = 200_001L))
        assertEquals(ProtectionDecision.LOCK_COOLDOWN, engine.decide(now = 229_999L))
        assertEquals(ProtectionDecision.LOCK, engine.decide(now = 230_000L))
    }

    @Test
    fun theGraceIsReportedBeforeTheCooldownWhenBothApply() {
        val engine = engine()
        engine.onLockAttempted(nowMs = 300_000L)
        engine.onUserActive(nowMs = 305_000L)
        assertEquals(ProtectionDecision.UNLOCK_GRACE, engine.decide(now = 310_000L))
    }

    @Test
    fun unlockingAgainRestartsTheGrace() {
        val engine = engine()
        engine.onLockAttempted(nowMs = 0L)
        engine.onUserActive(nowMs = 35_000L)
        assertEquals(ProtectionDecision.UNLOCK_GRACE, engine.decide(now = 40_000L))
        assertEquals(ProtectionDecision.LOCK, engine.decide(now = 55_000L))
    }

    @Test
    fun continuousDetectionLocksOncePerCooldownNotOncePerFrame() {
        val engine = engine()
        engine.onUserActive(nowMs = 0L) // protection just started
        val lockTimes = mutableListOf<Long>()
        var now = 0L
        while (now < 60_000L) { // the owner stays in front of the camera, ~4 frames per second
            if (engine.decide(now = now) == ProtectionDecision.LOCK) {
                engine.onLockAttempted(now)
                lockTimes += now
            }
            now += 250L
        }
        // first lock when the grace ends (20 s), second when the cooldown ends (20 s + 30 s)
        assertEquals(listOf(20_000L, 50_000L), lockTimes)
    }

    @Test
    fun evaluatingAloneNeverStartsTheCooldown() {
        val engine = engine()
        assertEquals(ProtectionDecision.LOCK, engine.decide(now = 1_000L))
        assertEquals(ProtectionDecision.LOCK, engine.decide(now = 1_001L))
    }

    @Test
    fun negativeDurationsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) { ProtectionEngine(unlockGraceMs = -1L) }
        assertThrows(IllegalArgumentException::class.java) { ProtectionEngine(lockCooldownMs = -1L) }
    }
}
