package com.smartlock.app.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Local-only storage for protection settings (SharedPreferences, private to the app). */
class SettingsRepository(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    )

    fun load(): ProtectionSettings = ProtectionSettings(
        enabled = prefs.getBoolean(KEY_ENABLED, false),
        startMinutes = prefs.getInt(KEY_START, ProtectionSettings.DEFAULT_START_MINUTES),
        endMinutes = prefs.getInt(KEY_END, ProtectionSettings.DEFAULT_END_MINUTES),
    )

    fun setEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ENABLED, enabled) }
    }

    /** @throws IllegalArgumentException if the window is not valid (see [isValidWindow]); nothing is stored then. */
    fun setWindow(startMinutes: Int, endMinutes: Int) {
        require(isValidWindow(startMinutes, endMinutes)) {
            "Invalid protection window: $startMinutes-$endMinutes"
        }
        prefs.edit {
            putInt(KEY_START, startMinutes)
            putInt(KEY_END, endMinutes)
        }
    }

    private companion object {
        const val FILE_NAME = "protection_settings"
        const val KEY_ENABLED = "enabled"
        const val KEY_START = "start_minutes"
        const val KEY_END = "end_minutes"
    }
}
