package com.smartlock.app.protection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProtectionBlockerTest {

    @Test
    fun noBlockerWhenEverythingIsInPlace() {
        assertNull(protectionBlocker(faceRegistered = true, hasCameraPermission = true, adminActive = true))
    }

    @Test
    fun aMissingFaceIsReported() {
        assertEquals(
            ProtectionBlocker.NO_FACE,
            protectionBlocker(faceRegistered = false, hasCameraPermission = true, adminActive = true),
        )
    }

    @Test
    fun aWithdrawnCameraPermissionIsReported() {
        assertEquals(
            ProtectionBlocker.CAMERA_PERMISSION,
            protectionBlocker(faceRegistered = true, hasCameraPermission = false, adminActive = true),
        )
    }

    @Test
    fun aMissingAdminPermissionIsReported() {
        assertEquals(
            ProtectionBlocker.ADMIN_PERMISSION,
            protectionBlocker(faceRegistered = true, hasCameraPermission = true, adminActive = false),
        )
    }

    @Test
    fun theNextThingToFixComesFirstInTheEnableOrder() {
        // Same order as the "enable protection" flow: face, then camera, then admin.
        assertEquals(
            ProtectionBlocker.NO_FACE,
            protectionBlocker(faceRegistered = false, hasCameraPermission = false, adminActive = false),
        )
        assertEquals(
            ProtectionBlocker.CAMERA_PERMISSION,
            protectionBlocker(faceRegistered = true, hasCameraPermission = false, adminActive = false),
        )
    }
}
