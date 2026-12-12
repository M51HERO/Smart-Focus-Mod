package com.smartlock.app.ui

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commit
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.smartlock.app.R
import com.smartlock.app.databinding.ActivityMainBinding
import com.smartlock.app.settings.AppearanceSettings
import com.smartlock.app.settings.LanguageSettings
import com.smartlock.app.ui.facecheck.FaceCheckFragment
import com.smartlock.app.ui.home.HomeFragment
import com.smartlock.app.ui.recognition.RecognitionFragment
import com.smartlock.app.ui.settings.SettingsFragment

/** Single-activity host: Home is the root screen; other screens are pushed on top of it. */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        AppearanceSettings.apply(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                replace(R.id.fragmentContainer, HomeFragment())
            }
        }
        supportFragmentManager.addOnBackStackChangedListener { updateToolbar() }
        updateToolbar()
    }

    fun openSettings() {
        supportFragmentManager.commit {
            replace(R.id.fragmentContainer, SettingsFragment())
            addToBackStack(BACK_SETTINGS)
        }
    }

    fun openFaceCheck() {
        supportFragmentManager.commit {
            replace(R.id.fragmentContainer, FaceCheckFragment())
            addToBackStack(BACK_FACE_CHECK)
        }
    }

    fun openRecognition() {
        supportFragmentManager.commit {
            replace(R.id.fragmentContainer, RecognitionFragment())
            addToBackStack(BACK_RECOGNITION)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(Menu.NONE, MENU_LANGUAGE, Menu.NONE, R.string.language_menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == MENU_LANGUAGE) {
            showLanguagePicker()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun showLanguagePicker() {
        val languages = LanguageSettings.Language.entries
        val labels = languages.map { getString(it.labelRes) }.toTypedArray()
        val selected = languages.indexOf(LanguageSettings.current()).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.language_title)
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                LanguageSettings.save(languages[which])
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        supportFragmentManager.popBackStack()
        return true
    }

    private fun updateToolbar() {
        val fm = supportFragmentManager
        val depth = fm.backStackEntryCount
        val top = if (depth > 0) fm.getBackStackEntryAt(depth - 1).name else null
        supportActionBar?.setDisplayHomeAsUpEnabled(depth > 0)
        supportActionBar?.setTitle(
            when (top) {
                BACK_SETTINGS -> R.string.settings_title
                BACK_FACE_CHECK -> R.string.face_check_title
                BACK_RECOGNITION -> R.string.recognition_title
                else -> R.string.app_name
            }
        )
    }

    private companion object {
        const val MENU_LANGUAGE = 1001
        const val BACK_SETTINGS = "settings"
        const val BACK_FACE_CHECK = "face_check"
        const val BACK_RECOGNITION = "recognition"
    }
}
