package com.smartlock.app.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.smartlock.app.protection.ProtectionService
import com.smartlock.app.settings.SettingsRepository

/**
 * Receives the system's device-admin events. When the user removes the admin permission (from the app or from the
 * phone's settings), protection is switched off too: without the permission it could not lock anything, and the
 * screen must not claim to be protected. The user is never blocked from removing the permission.
 */
class SmartLockDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        SettingsRepository(context).setEnabled(false)
        ProtectionService.stop(context)
    }
}
