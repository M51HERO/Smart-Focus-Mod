package com.smartlock.app.protection

/** Something missing that stops protection from running even though the user switched it on. */
enum class ProtectionBlocker {
    /** No registered face (never registered, or deleted). */
    NO_FACE,

    /** The camera permission was refused or withdrawn (for example from the phone's own settings). */
    CAMERA_PERMISSION,

    /** The device-admin permission is not active. */
    ADMIN_PERMISSION,
}

/**
 * The first missing requirement, or null when everything needed is in place. The order is the same as the order in
 * which "enable protection" asks for them (face, camera, admin), so the message shown is always the next thing to fix.
 */
fun protectionBlocker(
    faceRegistered: Boolean,
    hasCameraPermission: Boolean,
    adminActive: Boolean,
): ProtectionBlocker? = when {
    !faceRegistered -> ProtectionBlocker.NO_FACE
    !hasCameraPermission -> ProtectionBlocker.CAMERA_PERMISSION
    !adminActive -> ProtectionBlocker.ADMIN_PERMISSION
    else -> null
}
