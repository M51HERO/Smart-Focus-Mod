package com.smartlock.app.admin

/** The few device-admin operations the app needs. An interface so the lock logic can be unit-tested without Android. */
interface AdminPolicy {
    fun isAdminActive(): Boolean

    /** @throws SecurityException if the admin permission is not active. */
    fun lockNow()

    fun removeAdmin()
}
