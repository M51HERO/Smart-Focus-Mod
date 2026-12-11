package com.smartlock.app.admin

enum class LockResult { LOCKED, ADMIN_NOT_ACTIVE, FAILED }

/**
 * Locks the screen through the official device-admin API. It only LOCKS: it never unlocks, never bypasses the
 * system lock screen, never powers off or restarts the phone.
 */
class ScreenLocker(private val policy: AdminPolicy) {

    fun isReady(): Boolean = policy.isAdminActive()

    fun lockNow(): LockResult {
        if (!policy.isAdminActive()) return LockResult.ADMIN_NOT_ACTIVE
        return try {
            policy.lockNow()
            LockResult.LOCKED
        } catch (e: SecurityException) {
            LockResult.ADMIN_NOT_ACTIVE
        } catch (e: Exception) {
            LockResult.FAILED
        }
    }
}
