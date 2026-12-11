package com.smartlock.app.protection

import java.util.concurrent.atomic.AtomicInteger

/**
 * What the running [ProtectionService] is doing, readable by the screens, plus a signal from the screens to the
 * service. It lives in memory only: if Android kills the app process the service dies with it and this resets, so
 * [running] is never stale.
 */
object ProtectionRuntime {
    @Volatile
    var running: Boolean = false

    @Volatile
    var state: MonitoringState? = null

    /** A technical problem that stops protection from working (for example a missing model). Shown on the home screen. */
    @Volatile
    var problem: String? = null

    private val ownerDataVersion = AtomicInteger(0)

    /** Changes every time the owner's face template or the match threshold is changed or deleted. */
    val ownerDataVersionNow: Int get() = ownerDataVersion.get()

    /** Called by the screens after they save or delete the face template or change the threshold. */
    fun notifyOwnerDataChanged() {
        ownerDataVersion.incrementAndGet()
    }
}
