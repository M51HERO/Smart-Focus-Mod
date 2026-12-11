package com.smartlock.app.admin

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** [AdminPolicy] backed by the official [DevicePolicyManager]; only the "force-lock" policy is ever used. */
class AndroidAdminPolicy(context: Context) : AdminPolicy {

    private val appContext = context.applicationContext
    private val policyManager = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val admin = ComponentName(appContext, SmartLockDeviceAdminReceiver::class.java)

    override fun isAdminActive(): Boolean = policyManager.isAdminActive(admin)

    override fun lockNow() = policyManager.lockNow()

    override fun removeAdmin() = policyManager.removeActiveAdmin(admin)

    /** The system screen where the user approves (or refuses) the permission. [explanation] is shown on it. */
    fun createAddAdminIntent(explanation: String): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, explanation)
}
