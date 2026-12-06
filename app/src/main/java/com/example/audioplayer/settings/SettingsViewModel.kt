package com.example.audioplayer.settings

import androidx.lifecycle.ViewModel
import com.example.audioplayer.domain.SettingsRepository
import com.example.audioplayer.domain.ThemeSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class SettingsViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val theme: StateFlow<ThemeSettings> = settings.theme
}
