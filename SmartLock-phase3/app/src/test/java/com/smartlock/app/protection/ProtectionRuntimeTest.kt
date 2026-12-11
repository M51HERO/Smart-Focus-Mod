package com.smartlock.app.protection

import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionRuntimeTest {

    @Test
    fun everyChangeNotificationAdvancesTheVersionByOne() {
        val before = ProtectionRuntime.ownerDataVersionNow
        ProtectionRuntime.notifyOwnerDataChanged()
        assertEquals(before + 1, ProtectionRuntime.ownerDataVersionNow)
        ProtectionRuntime.notifyOwnerDataChanged()
        assertEquals(before + 2, ProtectionRuntime.ownerDataVersionNow)
    }
}
