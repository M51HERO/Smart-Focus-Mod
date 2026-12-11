package com.smartlock.app.admin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenLockerTest {

    private class FakePolicy(
        var active: Boolean = true,
        var failure: Exception? = null,
    ) : AdminPolicy {
        var lockCalls = 0

        override fun isAdminActive() = active

        override fun lockNow() {
            lockCalls++
            failure?.let { throw it }
        }

        override fun removeAdmin() {
            active = false
        }
    }

    @Test
    fun locksWhenTheAdminPermissionIsActive() {
        val policy = FakePolicy(active = true)
        val locker = ScreenLocker(policy)
        assertTrue(locker.isReady())
        assertEquals(LockResult.LOCKED, locker.lockNow())
        assertEquals(1, policy.lockCalls)
    }

    @Test
    fun doesNotTryToLockWithoutTheAdminPermission() {
        val policy = FakePolicy(active = false)
        val locker = ScreenLocker(policy)
        assertFalse(locker.isReady())
        assertEquals(LockResult.ADMIN_NOT_ACTIVE, locker.lockNow())
        assertEquals(0, policy.lockCalls)
    }

    @Test
    fun aSecurityExceptionMeansTheAdminPermissionIsGone() {
        val policy = FakePolicy(active = true, failure = SecurityException("no admin"))
        assertEquals(LockResult.ADMIN_NOT_ACTIVE, ScreenLocker(policy).lockNow())
    }

    @Test
    fun anyOtherFailureIsReportedAsFailed() {
        val policy = FakePolicy(active = true, failure = IllegalStateException("boom"))
        assertEquals(LockResult.FAILED, ScreenLocker(policy).lockNow())
    }
}
