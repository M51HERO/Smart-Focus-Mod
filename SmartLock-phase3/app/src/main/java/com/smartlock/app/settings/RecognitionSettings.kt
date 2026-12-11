package com.smartlock.app.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Face-match threshold on cosine similarity (higher = stricter). OpenCV documents 0.363 for SFace on the LFW benchmark,
 * but on the owner's own phone that value also accepted his brothers; 0.600 worked well, so it is the default.
 * It was tuned on one person and one phone: the test screen lets it be changed.
 */
class RecognitionSettingsRepository(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    )

    fun matchThreshold(): Float {
        val stored = prefs.getFloat(KEY_THRESHOLD, DEFAULT_THRESHOLD)
        return if (stored.isFinite()) stored.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD) else DEFAULT_THRESHOLD
    }

    fun setMatchThreshold(value: Float) {
        require(value.isFinite()) { "Threshold must be a finite number" }
        prefs.edit { putFloat(KEY_THRESHOLD, value.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD)) }
    }

    companion object {
        const val DEFAULT_THRESHOLD = 0.600f
        const val MIN_THRESHOLD = 0.20f
        const val MAX_THRESHOLD = 0.80f
        private const val FILE_NAME = "recognition_settings"
        private const val KEY_THRESHOLD = "match_threshold"
    }
}
