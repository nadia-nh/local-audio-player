package com.example.audioplayer.data.settings

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.audioplayer.domain.CustomColors
import com.example.audioplayer.domain.PresetTheme
import com.example.audioplayer.domain.ThemeMode
import com.example.audioplayer.domain.ThemeSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Each new repository reads what was saved, as one does after the app is restarted. */
@RunWith(AndroidJUnit4::class)
class PreferencesSettingsRepositoryTest {

    // The test's own package, so the app's settings are not touched.
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    @Before
    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun repository() = PreferencesSettingsRepository(context)

    @Test
    fun startsWithTheDefaults() {
        assertEquals(ThemeSettings(), repository().theme.value)
    }

    @Test
    fun keepsEverythingThatWasChosen() {
        val chosen = ThemeSettings(
            preset = PresetTheme.Green,
            mode = ThemeMode.Dark,
            custom = CustomColors(accent = -0x10000, background = -0x1000000),
            useCustom = true,
        )
        val repository = repository()

        repository.setTheme(chosen)

        assertEquals(chosen, repository.theme.value)
        assertEquals(chosen, repository().theme.value)
    }

    @Test
    fun forgetsCustomColorsThatAreNoLongerSet() {
        repository().setTheme(ThemeSettings(custom = CustomColors(1, 2), useCustom = true))

        repository().setTheme(ThemeSettings(preset = PresetTheme.Red))

        assertEquals(ThemeSettings(preset = PresetTheme.Red), repository().theme.value)
    }

    @Test
    fun ignoresNamesItDoesNotKnow() {
        preferences.edit()
            .putString("themePreset", "Chartreuse")
            .putString("themeMode", "Dusk")
            .commit()

        assertEquals(ThemeSettings(), repository().theme.value)
    }
}
