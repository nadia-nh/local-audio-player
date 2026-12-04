package com.example.audioplayer.library

import android.text.format.DateUtils
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.Track

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onAction: (LibraryAction) -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
) {
    var isManagingCategories by rememberSaveable { mutableStateOf(false) }
    var isPlayerOpen by rememberSaveable { mutableStateOf(false) }
    // Held here, so that the list keeps its place while the player covers it.
    val listState = rememberLazyListState()

    if (isPlayerOpen && state.playback.trackId != null) {
        PlayerScreen(state.playback, onAction, onClose = { isPlayerOpen = false })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    TextButton(onClick = { isManagingCategories = true }) {
                        Text(stringResource(R.string.categories))
                    }
                    ImportMenu(onImportFiles, onImportFolder)
                },
            )
        },
        bottomBar = {
            if (state.playback.trackId != null) {
                MiniPlayer(
                    playback = state.playback,
                    onTogglePlayPause = { onAction(LibraryAction.TogglePlayPause) },
                    onOpen = { isPlayerOpen = true },
                )
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            FilterChips(
                categories = state.categories,
                selected = state.filter,
                onSelect = { onAction(LibraryAction.SelectFilter(it)) },
            )
            when {
                state.isLoading -> Unit
                state.tracks.isEmpty() -> EmptyState(state.filter, onImportFiles, onImportFolder)
                else -> TrackList(
                    tracks = state.tracks,
                    listState = listState,
                    onPlay = {
                        // Playing from the list stays on the list.
                        isPlayerOpen = false
                        onAction(LibraryAction.PlayTrack(it))
                    },
                    onEdit = { onAction(LibraryAction.EditTrack(it)) },
                )
            }
        }
    }
    if (isManagingCategories) {
        CategoryManager(
            categories = state.categories,
            onAction = onAction,
            onDismiss = { isManagingCategories = false },
        )
    }
    state.editor?.let { TrackDialog(it, state.categories, onAction) }
}

@Composable
private fun ImportMenu(onImportFiles: () -> Unit, onImportFolder: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Text(stringResource(R.string.import_button))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_files)) },
                onClick = {
                    expanded = false
                    onImportFiles()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_folder)) },
                onClick = {
                    expanded = false
                    onImportFolder()
                },
            )
        }
    }
}

/** All, Uncategorized, then the user's categories. */
@Composable
private fun FilterChips(
    categories: List<Category>,
    selected: CategoryFilter,
    onSelect: (CategoryFilter) -> Unit,
) {
    val filters = listOf(
        CategoryFilter.All to stringResource(R.string.filter_all),
        CategoryFilter.Uncategorized to stringResource(R.string.filter_uncategorized),
    ) + categories.map { CategoryFilter.One(it.id) to it.name }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(filters) { (filter, label) ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    listState: LazyListState,
    onPlay: (Long) -> Unit,
    onEdit: (Long) -> Unit,
) {
    val editLabel = stringResource(R.string.edit_track)
    LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
        items(tracks, key = { it.id }) { track ->
            ListItem(
                modifier = Modifier.combinedClickable(
                    onLongClickLabel = editLabel,
                    onLongClick = { onEdit(track.id) },
                    onClick = { onPlay(track.id) },
                ),
                supportingContent = { Text(formatTime(track.durationMs)) },
            ) {
                Text(track.title)
            }
        }
    }
}

/** An empty library offers import; an empty category only says so. */
@Composable
private fun EmptyState(
    filter: CategoryFilter,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
) {
    val isLibraryEmpty = filter == CategoryFilter.All
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(
                if (isLibraryEmpty) R.string.empty_library else R.string.empty_filter,
            ),
            style = MaterialTheme.typography.titleMedium,
        )
        if (isLibraryEmpty) {
            Button(onClick = onImportFiles) { Text(stringResource(R.string.import_files)) }
            Button(onClick = onImportFolder) { Text(stringResource(R.string.import_folder)) }
        }
    }
}

internal fun formatTime(ms: Long): String = DateUtils.formatElapsedTime(ms / 1000)
