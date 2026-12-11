package com.smartlock.app.ui.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.smartlock.app.R
import com.smartlock.app.admin.AndroidAdminPolicy
import com.smartlock.app.databinding.FragmentHomeBinding
import com.smartlock.app.protection.MonitoringState
import com.smartlock.app.protection.ProtectionBlocker
import com.smartlock.app.protection.ProtectionRuntime
import com.smartlock.app.protection.ProtectionService
import com.smartlock.app.protection.protectionBlocker
import com.smartlock.app.settings.ProtectionSettings
import com.smartlock.app.settings.SettingsRepository
import com.smartlock.app.settings.currentMinuteOfDay
import com.smartlock.app.settings.isWithinWindowAt
import com.smartlock.app.storage.TemplateStore
import com.smartlock.app.ui.MainActivity
import com.smartlock.app.util.formatMinutes

class HomeFragment : Fragment(R.layout.fragment_home) {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val repository by lazy { SettingsRepository(requireContext()) }
    private val templateStore by lazy { TemplateStore(requireContext()) }
    private val adminPolicy by lazy { AndroidAdminPolicy(requireContext()) }

    /** Asked at most once per enabling attempt, so a refusal never loops. */
    private var notificationAsked = false

    /** Opens the system screen that asks the user to approve the device-admin permission. */
    private val adminLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (_binding == null) return@registerForActivityResult
            // Trust the system's actual state, not the result code.
            if (adminPolicy.isAdminActive()) {
                proceedEnable()
            } else {
                Snackbar.make(binding.root, R.string.admin_denied, Snackbar.LENGTH_LONG).show()
                render()
            }
        }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (_binding == null) return@registerForActivityResult
            if (granted) {
                proceedEnable()
            } else {
                Snackbar.make(binding.root, R.string.enable_camera_denied, Snackbar.LENGTH_LONG).show()
                render()
            }
        }

    /** The notification permission is optional: the service runs without it, only its notification is hidden. */
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (_binding == null) return@registerForActivityResult
            proceedEnable()
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentHomeBinding.bind(view)

        binding.btnEnable.setOnClickListener {
            notificationAsked = false
            proceedEnable()
        }
        binding.btnDisable.setOnClickListener {
            repository.setEnabled(false)
            ProtectionService.stop(requireContext())
            ProtectionRuntime.problem = null
            render()
        }
        binding.btnRegisterFace.setOnClickListener {
            (requireActivity() as MainActivity).openRecognition()
        }
        binding.btnFaceCheck.setOnClickListener {
            (requireActivity() as MainActivity).openFaceCheck()
        }
        binding.btnSettings.setOnClickListener {
            (requireActivity() as MainActivity).openSettings()
        }
        binding.tvNotificationWarning.setOnClickListener { openNotificationSettings() }
    }

    override fun onResume() {
        super.onResume()
        // The face template is decrypted from the Keystore to answer "is a face registered": do it once per resume.
        val faceRegistered = templateStore.isRegistered()
        resumeMonitoringIfNeeded(faceRegistered)
        render(faceRegistered)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun needsNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    /**
     * Enabling protection needs, in order: a registered face, the camera permission, (optionally) the notification
     * permission and the device-admin permission. Each missing one is asked for, with its reason, and the flow
     * continues from here when the answer comes back. Only when all are in place is protection switched on.
     */
    private fun proceedEnable() {
        if (_binding == null) return
        if (!templateStore.isRegistered()) {
            Snackbar.make(binding.root, R.string.enable_needs_face, Snackbar.LENGTH_LONG).show()
            return
        }
        if (!hasCameraPermission()) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.enable_camera_title)
                .setMessage(R.string.enable_camera_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.continue_button) { _, _ ->
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
                .show()
            return
        }
        if (needsNotificationPermission() && !notificationAsked) {
            notificationAsked = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (!adminPolicy.isAdminActive()) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.enable_needs_admin_title)
                .setMessage(R.string.admin_explanation)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.continue_button) { _, _ ->
                    adminLauncher.launch(adminPolicy.createAddAdminIntent(getString(R.string.admin_explanation)))
                }
                .show()
            return
        }
        ProtectionRuntime.problem = null
        repository.setEnabled(true)
        ProtectionService.start(requireContext())
        render()
        // The service reports its state a moment after it starts; refresh the status line once it has.
        binding.root.postDelayed({ if (_binding != null) render() }, STATUS_REFRESH_DELAY_MS)
    }

    /**
     * Android does not restart a camera service by itself after it was killed (and never after a reboot). The app is
     * on screen now, which is exactly when Android allows starting it again.
     */
    private fun resumeMonitoringIfNeeded(faceRegistered: Boolean) {
        val settings = repository.load()
        val blocker = protectionBlocker(faceRegistered, hasCameraPermission(), adminPolicy.isAdminActive())
        if (settings.enabled && !ProtectionRuntime.running && blocker == null) {
            ProtectionService.start(requireContext())
            binding.root.postDelayed({ if (_binding != null) render() }, STATUS_REFRESH_DELAY_MS)
        }
    }

    private fun render(faceRegistered: Boolean = templateStore.isRegistered()) {
        val settings = repository.load()
        val blocker = protectionBlocker(faceRegistered, hasCameraPermission(), adminPolicy.isAdminActive())
        // "Enabled" but missing a requirement and not running: say so, instead of claiming to be protected.
        val blocked = settings.enabled && !ProtectionRuntime.running && blocker != null
        binding.tvProtectionStatus.setText(
            when {
                blocked -> R.string.protection_on_blocked
                settings.enabled -> R.string.protection_on
                else -> R.string.protection_off
            }
        )
        binding.tvFaceStatus.setText(
            if (faceRegistered) R.string.face_registered else R.string.face_not_registered
        )
        binding.tvStartTime.text = formatMinutes(settings.startMinutes)
        binding.tvEndTime.text = formatMinutes(settings.endMinutes)
        binding.tvWindowNow.setText(
            if (settings.isWithinWindowAt(currentMinuteOfDay())) R.string.window_now_inside
            else R.string.window_now_outside
        )
        binding.tvAdminStatus.setText(
            if (adminPolicy.isAdminActive()) R.string.admin_status_active else R.string.admin_status_inactive
        )
        renderMonitor(settings, blocked, blocker)
        // While something is missing, "enable" stays available: it walks through the missing requirements again.
        binding.btnEnable.isEnabled = !settings.enabled || blocked
        binding.btnDisable.isEnabled = settings.enabled
        binding.tvNotificationWarning.isVisible = settings.enabled && needsNotificationPermission()
    }

    private fun renderMonitor(settings: ProtectionSettings, blocked: Boolean, blocker: ProtectionBlocker?) {
        val problem = ProtectionRuntime.problem
        // The long explanation goes in its own full-width line; the status row keeps a short word.
        val message: String? = when {
            problem != null -> problem
            blocked -> getString(
                when (blocker) {
                    ProtectionBlocker.NO_FACE -> R.string.blocker_no_face
                    ProtectionBlocker.CAMERA_PERMISSION -> R.string.blocker_camera
                    ProtectionBlocker.ADMIN_PERMISSION, null -> R.string.blocker_admin
                }
            )
            else -> null
        }
        binding.tvStatusMessage.text = message
        binding.tvStatusMessage.isVisible = message != null

        binding.tvMonitorStatus.setText(
            when {
                problem != null -> R.string.monitor_problem
                !settings.enabled -> R.string.monitor_off
                !ProtectionRuntime.running -> if (blocked) R.string.monitor_blocked else R.string.monitor_not_running
                else -> when (ProtectionRuntime.state) {
                    MonitoringState.RUN -> R.string.monitor_active
                    MonitoringState.WAIT_OUTSIDE_WINDOW -> R.string.monitor_wait_window
                    MonitoringState.WAIT_DEVICE_IDLE -> R.string.monitor_wait_device
                    MonitoringState.STOP_SERVICE, null -> R.string.monitor_starting
                }
            }
        )
    }

    private fun openNotificationSettings() {
        val context = requireContext()
        val primary = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        try {
            startActivity(primary)
        } catch (e: Exception) {
            // Some phones lack this screen; the app's general settings page always exists.
            try {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(android.net.Uri.fromParts("package", context.packageName, null))
                )
            } catch (e2: Exception) {
                Snackbar.make(binding.root, R.string.battery_open_failed, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private companion object {
        const val STATUS_REFRESH_DELAY_MS = 1_500L
    }
}
