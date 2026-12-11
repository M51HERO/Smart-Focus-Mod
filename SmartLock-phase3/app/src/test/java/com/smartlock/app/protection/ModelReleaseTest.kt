package com.smartlock.app.protection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelReleaseTest {

    @Test
    fun theIdleTimeoutIsFiveMinutes() {
        assertEquals(300_000L, MODEL_IDLE_RELEASE_MS)
    }

    @Test
    fun modelsAreFreedAtOnceOutsideTheWindow() {
        assertTrue(shouldReleaseModels(MonitoringState.WAIT_OUTSIDE_WINDOW, idleForMs = 0L))
    }

    @Test
    fun modelsStayLoadedForAShortIdleInsideTheWindow() {
        assertFalse(shouldReleaseModels(MonitoringState.WAIT_DEVICE_IDLE, idleForMs = 0L))
        assertFalse(shouldReleaseModels(MonitoringState.WAIT_DEVICE_IDLE, idleForMs = MODEL_IDLE_RELEASE_MS - 1L))
    }

    @Test
    fun modelsAreFreedOnceTheIdleTimeoutIsReached() {
        assertTrue(shouldReleaseModels(MonitoringState.WAIT_DEVICE_IDLE, idleForMs = MODEL_IDLE_RELEASE_MS))
        assertTrue(shouldReleaseModels(MonitoringState.WAIT_DEVICE_IDLE, idleForMs = MODEL_IDLE_RELEASE_MS * 10))
    }

    @Test
    fun modelsAreNeverFreedWhileRunning() {
        assertFalse(shouldReleaseModels(MonitoringState.RUN, idleForMs = Long.MAX_VALUE))
    }

    @Test
    fun theStopStateLeavesFreeingToTheServiceShutdown() {
        assertFalse(shouldReleaseModels(MonitoringState.STOP_SERVICE, idleForMs = Long.MAX_VALUE))
    }

    @Test
    fun theTimingsTheUserApprovedAreUnchanged() {
        assertEquals(20_000L, ProtectionEngine.DEFAULT_UNLOCK_GRACE_MS)
        assertEquals(30_000L, ProtectionEngine.DEFAULT_LOCK_COOLDOWN_MS)
    }
}
