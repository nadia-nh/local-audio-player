package com.example.audioplayer.data.settings

import android.content.Context
import com.example.audioplayer.domain.CustomColors
import com.example.audioplayer.domain.PresetTheme
import com.example.audioplayer.domain.SettingsRepository
import com.example.audioplayer.domain.ThemeMode
import com.example.audioplayer.domain.ThemeSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the settings in preferences, which can be read at once, so the app doesn't first appear in
 * other colors.
 */
@Singleton
class PreferencesSettingsRepository @Inject constructor(@ApplicationContext context: Context) :
    SettingsRepository {

    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _theme = MutableStateFlow(read())
    override val theme = _theme.asStateFlow()

    override fun setTheme(theme: ThemeSettings) {
        val editor = preferences.edit()
            .putString(KEY_PRESET, theme.preset.name)
            .putString(KEY_MODE, theme.mode.name)
            .putBoolean(KEY_USE_CUSTOM, theme.useCustom)
        val custom = theme.custom
        if (custom == null) {
            editor.remove(KEY_ACCENT).remove(KEY_BACKGROUND)
        } else {
            editor.putInt(KEY_ACCENT, custom.accent).putInt(KEY_BACKGROUND, custom.background)
        }
        editor.apply()
        _theme.value = theme
    }

    private fun read(): ThemeSettings {
        val defaults = ThemeSettings()
        val custom = if (preferences.contains(KEY_ACCENT) && preferences.contains(KEY_BACKGROUND)) {
            CustomColors(
                accent = preferences.getInt(KEY_ACCENT, 0),
                background = preferences.getInt(KEY_BACKGROUND, 0),
            )
        } else {
            null
        }
        return ThemeSettings(
            // A name this version doesn't know falls back to the default.
            preset = PresetTheme.entries.find { it.name == preferences.getString(KEY_PRESET, null) }
                ?: defaults.preset,
            mode = ThemeMode.entries.find { it.name == preferences.getString(KEY_MODE, null) }
                ?: defaults.mode,
            custom = custom,
            useCustom = preferences.getBoolean(KEY_USE_CUSTOM, defaults.useCustom),
        )
    }

    private companion object {
        const val KEY_PRESET = "themePreset"
        const val KEY_MODE = "themeMode"
        const val KEY_USE_CUSTOM = "themeUseCustom"
        const val KEY_ACCENT = "themeCustomAccent"
        const val KEY_BACKGROUND = "themeCustomBackground"
    }
}
