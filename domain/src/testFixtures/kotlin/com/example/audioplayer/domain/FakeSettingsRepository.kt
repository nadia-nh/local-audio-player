package com.example.audioplayer.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory [SettingsRepository] for tests. */
class FakeSettingsRepository(initial: ThemeSettings = ThemeSettings()) : SettingsRepository {
    private val _theme = MutableStateFlow(initial)
    override val theme = _theme.asStateFlow()

    override fun setTheme(theme: ThemeSettings) {
        _theme.value = theme
    }
}
