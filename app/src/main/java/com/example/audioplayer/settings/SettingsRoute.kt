package com.example.audioplayer.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Connects [SettingsScreen] to its ViewModel. */
@Composable
fun SettingsRoute(onClose: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    SettingsScreen(theme = theme, onAction = viewModel::onAction, onClose = onClose)
}
