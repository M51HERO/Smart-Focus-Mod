package com.smartlock.app.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.smartlock.app.R

/** Stores appearance independently from protection settings. */
object AppearanceSettings {
    private const val PREFS_NAME = "appearance_settings"
    private const val KEY_MODE = "night_mode"

    enum class Mode(val delegateValue: Int, val labelRes: Int) {
        SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, R.string.appearance_system),
        LIGHT(AppCompatDelegate.MODE_NIGHT_NO, R.string.appearance_light),
        DARK(AppCompatDelegate.MODE_NIGHT_YES, R.string.appearance_dark)
    }

    fun current(context: Context): Mode {
        val value = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        return Mode.entries.firstOrNull { it.delegateValue == value } ?: Mode.SYSTEM
    }

    fun apply(context: Context) {
        AppCompatDelegate.setDefaultNightMode(current(context).delegateValue)
    }

    fun save(context: Context, mode: Mode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MODE, mode.delegateValue)
            .apply()
        AppCompatDelegate.setDefaultNightMode(mode.delegateValue)
    }
}
