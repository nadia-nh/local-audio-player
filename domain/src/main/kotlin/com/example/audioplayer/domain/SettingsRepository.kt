package com.example.audioplayer.domain

import kotlinx.coroutines.flow.StateFlow

/** The user's settings, kept between launches. */
interface SettingsRepository {
    /** Holds the saved value from the start, so the first screen can be drawn with it. */
    val theme: StateFlow<ThemeSettings>

    fun setTheme(theme: ThemeSettings)
}
