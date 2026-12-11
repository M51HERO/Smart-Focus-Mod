package com.smartlock.app.util

import java.util.Locale

/** Formats minutes since midnight as 24-hour "HH:mm". */
fun formatMinutes(totalMinutes: Int): String =
    String.format(Locale.US, "%02d:%02d", totalMinutes / 60, totalMinutes % 60)
