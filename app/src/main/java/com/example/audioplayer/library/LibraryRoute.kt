package com.example.audioplayer.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audioplayer.settings.SettingsRoute

/** Connects [LibraryScreen] to its ViewModel, the system file pickers and the settings. */
@Composable
fun LibraryRoute(viewModel: LibraryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.onAction(LibraryAction.Import(uris.map { it.toString() }))
    }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.onAction(LibraryAction.ImportFolder(uri.toString()))
    }

    LibraryScreen(
        state = state,
        onAction = viewModel::onAction,
        onImportFiles = { filePicker.launch(arrayOf("audio/*", "application/ogg")) },
        onImportFolder = { folderPicker.launch(null) },
        settings = { onClose -> SettingsRoute(onClose) },
    )
}
