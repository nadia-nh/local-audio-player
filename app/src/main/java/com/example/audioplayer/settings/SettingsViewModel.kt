package com.example.audioplayer.settings

import androidx.lifecycle.ViewModel
import com.example.audioplayer.domain.CustomColors
import com.example.audioplayer.domain.PresetTheme
import com.example.audioplayer.domain.SettingsRepository
import com.example.audioplayer.domain.ThemeMode
import com.example.audioplayer.domain.ThemeSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** What the user can do on the settings page. */
sealed interface SettingsAction {
    data class SelectPreset(val preset: PresetTheme) : SettingsAction
    data class SelectMode(val mode: ThemeMode) : SettingsAction

    /** Goes back to the custom colors saved before. */
    data object SelectCustom : SettingsAction
    data class SaveCustom(val colors: CustomColors) : SettingsAction
}

/** The theme, for the whole app to draw with and for the settings page to change. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {
    val theme: StateFlow<ThemeSettings> = settings.theme

    fun onAction(action: SettingsAction) {
        val current = theme.value
        settings.setTheme(
            when (action) {
                // The custom colors are kept, to go back to.
                is SettingsAction.SelectPreset ->
                    current.copy(preset = action.preset, useCustom = false)
                is SettingsAction.SelectMode -> current.copy(mode = action.mode)
                SettingsAction.SelectCustom -> current.copy(useCustom = current.custom != null)
                is SettingsAction.SaveCustom ->
                    current.copy(custom = action.colors, useCustom = true)
            },
        )
    }
}
