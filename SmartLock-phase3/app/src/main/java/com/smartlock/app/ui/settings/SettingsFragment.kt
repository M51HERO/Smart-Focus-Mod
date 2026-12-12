package com.smartlock.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.smartlock.app.R
import com.smartlock.app.admin.AndroidAdminPolicy
import com.smartlock.app.admin.LockResult
import com.smartlock.app.admin.ScreenLocker
import com.smartlock.app.databinding.FragmentSettingsBinding
import com.smartlock.app.protection.ProtectionService
import com.smartlock.app.settings.AppearanceSettings
import com.smartlock.app.settings.SettingsRepository
import com.smartlock.app.settings.isValidWindow
import com.smartlock.app.util.formatMinutes

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val repository by lazy { SettingsRepository(requireContext()) }
    private val adminPolicy by lazy { AndroidAdminPolicy(requireContext()) }
    private val screenLocker by lazy { ScreenLocker(adminPolicy) }

    private val adminLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (_binding == null) return@registerForActivityResult
            renderAdmin()
            if (!adminPolicy.isAdminActive()) {
                Snackbar.make(binding.root, R.string.admin_denied_settings, Snackbar.LENGTH_LONG).show()
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentSettingsBinding.bind(view)

        binding.btnAppearance.setOnClickListener { showAppearancePicker() }
        binding.btnChangeStart.setOnClickListener {
            showPicker(TAG_START, repository.load().startMinutes, R.string.pick_start_time)
        }
        binding.btnChangeEnd.setOnClickListener {
            showPicker(TAG_END, repository.load().endMinutes, R.string.pick_end_time)
        }

        binding.btnGrantAdmin.setOnClickListener {
            adminLauncher.launch(adminPolicy.createAddAdminIntent(getString(R.string.admin_explanation)))
        }
        binding.btnTestLock.setOnClickListener { confirmTestLock() }
        binding.btnRemoveAdmin.setOnClickListener { confirmRemoveAdmin() }
        binding.btnBatterySettings.setOnClickListener { openBatterySettings() }

        reattachPicker(TAG_START)
        reattachPicker(TAG_END)
        render()
        renderAdmin()
        renderBattery()
        renderAppearance()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            renderAdmin()
            renderBattery()
            renderAppearance()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun render() {
        val settings = repository.load()
        binding.tvStartValue.text = formatMinutes(settings.startMinutes)
        binding.tvEndValue.text = formatMinutes(settings.endMinutes)
    }

    private fun renderAppearance() {
        binding.btnAppearance.text = getString(
            R.string.appearance_current,
            getString(AppearanceSettings.current(requireContext()).labelRes)
        )
    }

    private fun showAppearancePicker() {
        val modes = AppearanceSettings.Mode.entries
        val labels = modes.map { getString(it.labelRes) }.toTypedArray()
        val selected = modes.indexOf(AppearanceSettings.current(requireContext())).coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.appearance_title)
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                AppearanceSettings.save(requireContext(), modes[which])
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun renderAdmin() {
        val active = adminPolicy.isAdminActive()
        binding.tvAdminState.setText(if (active) R.string.admin_status_active else R.string.admin_status_inactive)
        binding.btnGrantAdmin.isEnabled = !active
        binding.btnTestLock.isEnabled = active
        binding.btnRemoveAdmin.isEnabled = active
    }

    /** Read-only: whether the system exempts the app from battery optimisation. Asking is the user's choice. */
    private fun renderBattery() {
        val context = requireContext()
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val unrestricted = power.isIgnoringBatteryOptimizations(context.packageName)
        binding.tvBatteryState.setText(
            if (unrestricted) R.string.battery_status_unrestricted else R.string.battery_status_restricted
        )
    }

    /** Opens the system's own battery-optimisation list. The app never changes this setting by itself. */
    private fun openBatterySettings() {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e: Exception) {
            try {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", requireContext().packageName, null))
                )
            } catch (e2: Exception) {
                Snackbar.make(binding.root, R.string.battery_open_failed, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun confirmTestLock() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_test_title)
            .setMessage(R.string.admin_test_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.admin_test_confirm) { _, _ ->
                if (_binding == null) return@setPositiveButton
                when (screenLocker.lockNow()) {
                    LockResult.LOCKED -> Unit
                    LockResult.ADMIN_NOT_ACTIVE -> {
                        renderAdmin()
                        Snackbar.make(binding.root, R.string.admin_not_active_error, Snackbar.LENGTH_LONG).show()
                    }
                    LockResult.FAILED ->
                        Snackbar.make(binding.root, R.string.admin_lock_failed, Snackbar.LENGTH_LONG).show()
                }
            }
            .show()
    }

    private fun confirmRemoveAdmin() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.admin_remove_title)
            .setMessage(R.string.admin_remove_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.admin_remove_confirm) { _, _ ->
                if (_binding == null) return@setPositiveButton
                adminPolicy.removeAdmin()
                repository.setEnabled(false)
                ProtectionService.stop(requireContext())
                renderAdmin()
                Snackbar.make(binding.root, R.string.admin_removed, Snackbar.LENGTH_LONG).show()
            }
            .show()
    }

    private fun showPicker(tag: String, initialMinutes: Int, @StringRes title: Int) {
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(initialMinutes / 60)
            .setMinute(initialMinutes % 60)
            .setTitleText(title)
            .build()
        picker.addOnPositiveButtonClickListener { onTimePicked(tag, picker) }
        picker.show(childFragmentManager, tag)
    }

    private fun reattachPicker(tag: String) {
        val picker = childFragmentManager.findFragmentByTag(tag) as? MaterialTimePicker ?: return
        picker.addOnPositiveButtonClickListener { onTimePicked(tag, picker) }
    }

    private fun onTimePicked(tag: String, picker: MaterialTimePicker) {
        val minutes = picker.hour * 60 + picker.minute
        if (tag == TAG_START) save(start = minutes) else save(end = minutes)
    }

    private fun save(start: Int? = null, end: Int? = null) {
        val current = repository.load()
        val newStart = start ?: current.startMinutes
        val newEnd = end ?: current.endMinutes
        if (!isValidWindow(newStart, newEnd)) {
            Snackbar.make(binding.root, R.string.error_same_time, Snackbar.LENGTH_LONG).show()
            return
        }
        repository.setWindow(newStart, newEnd)
        render()
    }

    private companion object {
        const val TAG_START = "time_picker_start"
        const val TAG_END = "time_picker_end"
    }
}
