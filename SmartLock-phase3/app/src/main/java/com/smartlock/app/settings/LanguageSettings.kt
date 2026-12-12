package com.smartlock.app.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.smartlock.app.R

/** Stores the app-specific locale through AppCompat, independent from system and protection settings. */
object LanguageSettings {
    enum class Language(val languageTag: String, val labelRes: Int) {
        SYSTEM("", R.string.language_system),
        ARABIC("ar", R.string.language_arabic),
        ENGLISH("en", R.string.language_english)
    }

    fun current(): Language {
        val language = AppCompatDelegate.getApplicationLocales()
            .toLanguageTags()
            .substringBefore('-')
            .lowercase()
        return Language.entries.firstOrNull { it.languageTag == language } ?: Language.SYSTEM
    }

    fun save(language: Language) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.languageTag))
    }
}
