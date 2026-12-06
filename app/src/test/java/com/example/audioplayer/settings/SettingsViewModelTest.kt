package com.example.audioplayer.settings

import com.example.audioplayer.domain.CustomColors
import com.example.audioplayer.domain.FakeSettingsRepository
import com.example.audioplayer.domain.PresetTheme
import com.example.audioplayer.domain.ThemeMode
import com.example.audioplayer.domain.ThemeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsViewModelTest {

    @Test
    fun choosingAPresetAndAModeSavesBoth() {
        val repository = FakeSettingsRepository()
        val viewModel = SettingsViewModel(repository)

        viewModel.onAction(SettingsAction.SelectPreset(PresetTheme.Teal))
        viewModel.onAction(SettingsAction.SelectMode(ThemeMode.Dark))

        val expected = ThemeSettings(preset = PresetTheme.Teal, mode = ThemeMode.Dark)
        assertEquals(expected, repository.theme.value)
        assertEquals(expected, viewModel.theme.value)
    }

    @Test
    fun choosingAPresetLeavesTheCustomThemeButKeepsItsColors() {
        val colors = CustomColors(accent = 1, background = 2)
        val repository = FakeSettingsRepository(ThemeSettings(custom = colors, useCustom = true))
        val viewModel = SettingsViewModel(repository)

        viewModel.onAction(SettingsAction.SelectPreset(PresetTheme.Red))

        assertEquals(
            ThemeSettings(preset = PresetTheme.Red, custom = colors, useCustom = false),
            repository.theme.value,
        )
    }

    @Test
    fun savedCustomColorsAreUsedAndCanBeGoneBackTo() {
        val colors = CustomColors(accent = 1, background = 2)
        val repository = FakeSettingsRepository()
        val viewModel = SettingsViewModel(repository)

        viewModel.onAction(SettingsAction.SaveCustom(colors))

        assertEquals(colors, repository.theme.value.activeCustom)

        viewModel.onAction(SettingsAction.SelectPreset(PresetTheme.Pink))
        assertNull(repository.theme.value.activeCustom)

        viewModel.onAction(SettingsAction.SelectCustom)
        assertEquals(colors, repository.theme.value.activeCustom)
    }

    @Test
    fun thereIsNoCustomThemeToSelectBeforeOneIsSaved() {
        val repository = FakeSettingsRepository()

        SettingsViewModel(repository).onAction(SettingsAction.SelectCustom)

        assertEquals(ThemeSettings(), repository.theme.value)
    }
}
