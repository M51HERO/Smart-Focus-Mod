package com.smartlock.app.protection

import com.smartlock.app.settings.ProtectionSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class MonitoringStateTest {

    private val on = ProtectionSettings(enabled = true, startMinutes = 8 * 60, endMinutes = 12 * 60)
    private val inside = 10 * 60
    private val outside = 15 * 60

    @Test
    fun runsOnlyWhenEverythingIsReady() {
        assertEquals(MonitoringState.RUN, monitoringState(on, inside, adminActive = true, deviceInUse = true))
    }

    @Test
    fun stopsTheServiceWhenProtectionIsOff() {
        val off = on.copy(enabled = false)
        assertEquals(MonitoringState.STOP_SERVICE, monitoringState(off, inside, adminActive = true, deviceInUse = true))
    }

    @Test
    fun stopsTheServiceWhenTheAdminPermissionIsGone() {
        assertEquals(MonitoringState.STOP_SERVICE, monitoringState(on, inside, adminActive = false, deviceInUse = true))
    }

    @Test
    fun waitsOutsideTheWindowEvenIfThePhoneIsInUse() {
        assertEquals(MonitoringState.WAIT_OUTSIDE_WINDOW, monitoringState(on, outside, adminActive = true, deviceInUse = true))
    }

    @Test
    fun waitsWhileTheScreenIsOffOrLocked() {
        assertEquals(MonitoringState.WAIT_DEVICE_IDLE, monitoringState(on, inside, adminActive = true, deviceInUse = false))
    }

    @Test
    fun stopWinsOverTheOtherWaitingReasons() {
        val off = on.copy(enabled = false)
        assertEquals(MonitoringState.STOP_SERVICE, monitoringState(off, outside, adminActive = false, deviceInUse = false))
    }

    @Test
    fun theWindowIsCheckedBeforeTheScreenState() {
        assertEquals(MonitoringState.WAIT_OUTSIDE_WINDOW, monitoringState(on, outside, adminActive = true, deviceInUse = false))
    }
}
