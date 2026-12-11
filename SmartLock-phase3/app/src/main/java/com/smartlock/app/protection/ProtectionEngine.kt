package com.smartlock.app.protection

import com.smartlock.app.recognition.FaceTemplate
import com.smartlock.app.settings.ProtectionSettings
import com.smartlock.app.settings.isWithinWindowAt

/** Why a confirmed sighting of the owner did, or did not, end in a screen lock. The first match in [ProtectionEngine.evaluate] wins. */
enum class ProtectionDecision {
    /** Every condition holds: lock the screen now. */
    LOCK,
    PROTECTION_OFF,
    OUTSIDE_WINDOW,
    ADMIN_MISSING,
    OWNER_NOT_CONFIRMED,

    /** The user has just unlocked the phone (or just started protection): leave time to reach the stop button. */
    UNLOCK_GRACE,

    /** A lock was issued a moment ago: never lock again and again for the same sighting. */
    LOCK_COOLDOWN,
}

/**
 * The final protection rule (Phase 4). A lock needs ALL of: protection switched on, the time inside the protection
 * window, the device-admin permission active, and the owner's face confirmed. Two time guards stop endless re-locking:
 * a grace period after the user becomes active, and a cooldown after each lock. Time is passed in (a monotonic
 * millisecond clock), so this is deterministic and unit-tested. Pure Kotlin, no Android classes.
 */
class ProtectionEngine(
    private val unlockGraceMs: Long = DEFAULT_UNLOCK_GRACE_MS,
    private val lockCooldownMs: Long = DEFAULT_LOCK_COOLDOWN_MS,
) {
    init {
        require(unlockGraceMs >= 0L) { "unlockGraceMs must not be negative" }
        require(lockCooldownMs >= 0L) { "lockCooldownMs must not be negative" }
    }

    private var lastUserActiveMs: Long? = null
    private var lastLockMs: Long? = null

    /** Pure query: it records nothing. Call [onLockAttempted] when the answer is [ProtectionDecision.LOCK] and you act on it. */
    fun evaluate(
        settings: ProtectionSettings,
        minuteOfDay: Int,
        adminActive: Boolean,
        ownerConfirmed: Boolean,
        nowMs: Long,
    ): ProtectionDecision {
        if (!settings.enabled) return ProtectionDecision.PROTECTION_OFF
        if (!settings.isWithinWindowAt(minuteOfDay)) return ProtectionDecision.OUTSIDE_WINDOW
        if (!adminActive) return ProtectionDecision.ADMIN_MISSING
        if (!ownerConfirmed) return ProtectionDecision.OWNER_NOT_CONFIRMED
        lastUserActiveMs?.let { if (nowMs - it < unlockGraceMs) return ProtectionDecision.UNLOCK_GRACE }
        lastLockMs?.let { if (nowMs - it < lockCooldownMs) return ProtectionDecision.LOCK_COOLDOWN }
        return ProtectionDecision.LOCK
    }

    /** The user unlocked the phone, or just switched protection on: starts (or restarts) the grace period. */
    fun onUserActive(nowMs: Long) {
        lastUserActiveMs = nowMs
    }

    /** A lock was attempted (even one that failed, so a failing call is not repeated every frame): starts the cooldown. */
    fun onLockAttempted(nowMs: Long) {
        lastLockMs = nowMs
    }

    companion object {
        /** Time after the user unlocks during which no automatic lock happens. Not tuned on a real phone yet. */
        const val DEFAULT_UNLOCK_GRACE_MS = 20_000L

        /** Minimum time between two automatic locks. Not tuned on a real phone yet. */
        const val DEFAULT_LOCK_COOLDOWN_MS = 30_000L
    }
}

/** What the background service should be doing right now. */
enum class MonitoringState {
    /** Camera on, analysing frames. */
    RUN,

    /** Protection is off or the permission is gone: the service has no reason to exist. */
    STOP_SERVICE,

    /** Protection is on but the time is outside the window: camera off. */
    WAIT_OUTSIDE_WINDOW,

    /** Inside the window but the screen is off or the lock screen is showing: camera off. */
    WAIT_DEVICE_IDLE,
}

/** [deviceInUse] means: screen on and the phone unlocked. Looking at a lock screen never needs a lock. */
fun monitoringState(
    settings: ProtectionSettings,
    minuteOfDay: Int,
    adminActive: Boolean,
    deviceInUse: Boolean,
): MonitoringState = when {
    !settings.enabled || !adminActive -> MonitoringState.STOP_SERVICE
    !settings.isWithinWindowAt(minuteOfDay) -> MonitoringState.WAIT_OUTSIDE_WINDOW
    !deviceInUse -> MonitoringState.WAIT_DEVICE_IDLE
    else -> MonitoringState.RUN
}

/** How long the screen may stay off or locked (inside the window) before the loaded face models are freed. */
const val MODEL_IDLE_RELEASE_MS = 5 * 60_000L

/**
 * Whether the two loaded face models (about 40 MB) can be freed now. They are freed outside the window at once, and
 * after [MODEL_IDLE_RELEASE_MS] of an off or locked screen inside it. Loading them again takes a second or two, which
 * fits inside the grace period after the user unlocks, so the 20 s and 30 s timings are not affected.
 */
fun shouldReleaseModels(state: MonitoringState, idleForMs: Long): Boolean = when (state) {
    MonitoringState.WAIT_OUTSIDE_WINDOW -> true
    MonitoringState.WAIT_DEVICE_IDLE -> idleForMs >= MODEL_IDLE_RELEASE_MS
    MonitoringState.RUN, MonitoringState.STOP_SERVICE -> false
}

/**
 * Whether one camera frame shows the registered owner. False when no single usable face was found ([embedding] is
 * null), when the embedding does not fit the template, or when the similarity is below [threshold].
 */
fun isOwnerMatch(embedding: FloatArray?, template: FaceTemplate, threshold: Float): Boolean {
    if (embedding == null || embedding.size != template.dimension) return false
    return try {
        template.similarity(embedding) >= threshold
    } catch (e: IllegalArgumentException) {
        false
    }
}
