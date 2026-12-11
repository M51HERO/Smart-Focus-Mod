package com.smartlock.app

import android.app.Application
import com.google.android.material.color.DynamicColors

class SmartLockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Uses the wallpaper-based palette on Android 12+; falls back to the theme colors elsewhere.
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
