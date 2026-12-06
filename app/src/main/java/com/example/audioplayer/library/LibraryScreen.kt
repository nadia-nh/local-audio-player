package com.example.audioplayer.library

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter

private enum class Screen { Library, Player, Settings }

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onAction: (LibraryAction) -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    // Shown in place of the library, until it calls the function it is given.
    settings: @Composable (onClose: () -> Unit) -> Unit,
) {
    var isPlayerOpen by rememberSaveable { mutableStateOf(false) }
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }
    // Held here, so that the grid and the list keep their place while the player or the settings
    // cover them.
    // Each folder's list starts at its top.
    val gridState = rememberLazyGridState()
    val listState = rememberSaveable(state.openFolder, saver = LazyListState.Saver) {
        LazyListState()
    }

    // Once playback has ended, the player is closed for good. Otherwise it would open by itself
    // when playback starts again, as it can from a headset.
    val hasTrack = state.playback.trackId != null
    var hadTrack by remember { mutableStateOf(false) }
    LaunchedEffect(hasTrack) {
        if (hadTrack && !hasTrack) isPlayerOpen = false
        hadTrack = hasTrack
    }

    val screen = when {
        isPlayerOpen && state.playback.trackId != null -> Screen.Player
        isSettingsOpen -> Screen.Settings
        else -> Screen.Library
    }
    AnimatedContent(
        targetState = screen,
        transitionSpec = { screenTransition() },
        label = "screen",
    ) { shown ->
        when (shown) {
            Screen.Player -> PlayerScreen(
                playback = state.playback,
                track = state.playingTrack,
                onAction = onAction,
                onClose = { isPlayerOpen = false },
            )
            Screen.Settings -> settings { isSettingsOpen = false }
            Screen.Library -> LibraryContent(
                state = state,
                onAction = onAction,
                onImportFiles = onImportFiles,
                onImportFolder = onImportFolder,
                gridState = gridState,
                listState = listState,
                onOpenPlayer = { isPlayerOpen = true },
                onClosePlayer = { isPlayerOpen = false },
                onOpenSettings = { isSettingsOpen = true },
            )
        }
    }
}

private const val TransitionMs = 250

/**
 * The player slides up over the library and back down; the settings fade in. Whatever is leaving
 * is drawn under what is arriving, except the player on its way out, which stays on top.
 */
private fun AnimatedContentTransitionScope<Screen>.screenTransition(): ContentTransform {
    val enterPlayer = targetState == Screen.Player
    val leavePlayer = initialState == Screen.Player
    val enter = if (enterPlayer) {
        slideInVertically(tween(TransitionMs)) { it } + fadeIn(tween(TransitionMs))
    } else {
        fadeIn(tween(TransitionMs))
    }
    val exit = if (leavePlayer) {
        slideOutVertically(tween(TransitionMs)) { it } + fadeOut(tween(TransitionMs))
    } else {
        fadeOut(tween(TransitionMs))
    }
    return (enter togetherWith exit).apply {
        targetContentZIndex = if (leavePlayer) -1f else 1f
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryContent(
    state: LibraryUiState,
    onAction: (LibraryAction) -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    gridState: LazyGridState,
    listState: LazyListState,
    onOpenPlayer: () -> Unit,
    onClosePlayer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var isManagingCategories by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val isImporting = state.importProgress != null
    val openFolder = state.openFolder

    BackHandler(enabled = openFolder != null) { onAction(LibraryAction.CloseFolder) }

    // What an import did, shown until it times out or is dismissed, and then cleared. Cleared only
    // then, as clearing it sooner would cancel the message.
    val message = state.importResult?.let { importMessage(it) }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message, withDismissAction = true)
            onAction(LibraryAction.ImportResultShown)
        }
    }

    // The top bar leaves while scrolling down, which matters most in landscape.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    // Moving to another screen brings it back.
    LaunchedEffect(openFolder) { scrollBehavior.state.heightOffset = 0f }
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            openFolder == null -> stringResource(R.string.app_name)
                            openFolder.key == null -> stringResource(R.string.other_files)
                            else -> openFolder.name.orEmpty()
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (openFolder != null) {
                        IconButton(onClick = { onAction(LibraryAction.CloseFolder) }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                stringResource(R.string.back),
                            )
                        }
                    }
                },
                actions = {
                    if (openFolder == null) {
                        // Named in words, as a picture alone did not say what it was for.
                        TextButton(onClick = { isManagingCategories = true }) {
                            Text(stringResource(R.string.categories))
                        }
                    } else {
                        // A folder's name needs the room, so here it is a picture only.
                        IconButton(onClick = { isManagingCategories = true }) {
                            Icon(Icons.Filled.Category, stringResource(R.string.categories))
                        }
                    }
                    ImportMenu(isImporting, onImportFiles, onImportFolder)
                    // On the home screen only, so a folder's name has more room.
                    if (openFolder == null) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.Settings, stringResource(R.string.settings))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            if (state.playback.trackId != null) {
                MiniPlayer(
                    playback = state.playback,
                    coverPath = state.playingTrack?.coverPath,
                    onTogglePlayPause = { onAction(LibraryAction.TogglePlayPause) },
                    onOpen = onOpenPlayer,
                )
            }
        },
    ) { innerPadding ->
        val chips = @Composable {
            FilterChips(
                categories = state.categories,
                counts = state.counts,
                selected = state.filter,
                onSelect = { onAction(LibraryAction.SelectFilter(it)) },
            )
        }
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            state.importProgress?.let { ImportBanner(it) }
            // The grid and a folder's list fade into one another.
            AnimatedContent(
                targetState = openFolder == null,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                label = "folder",
            ) { isHome ->
                when {
                    state.isLoading -> Unit
                    state.tracks.isEmpty() -> Column {
                        chips()
                        EmptyState(
                            filter = state.filter,
                            // A folder that has run out of tracks is not an empty library.
                            isLibraryEmpty = isHome && state.filter == CategoryFilter.All,
                            canImport = !isImporting,
                            onImportFiles = onImportFiles,
                            onImportFolder = onImportFolder,
                        )
                    }
                    isHome -> FolderGrid(
                        folders = state.folders,
                        gridState = gridState,
                        onOpen = { onAction(LibraryAction.OpenFolder(it)) },
                        continueTrack = state.continueTrack,
                        onContinue = {
                            // As with a track from the list, carrying on stays on the library.
                            onClosePlayer()
                            onAction(LibraryAction.ContinueListening)
                        },
                        header = chips,
                    )
                    else -> TrackList(
                        tracks = state.tracks,
                        loadedTrackId = state.playback.trackId,
                        listState = listState,
                        onPlay = {
                            // Playing from the list stays on the list.
                            onClosePlayer()
                            onAction(LibraryAction.PlayTrack(it))
                        },
                        onEdit = { onAction(LibraryAction.EditTrack(it)) },
                        header = chips,
                    )
                }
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
private fun ImportMenu(
    isImporting: Boolean,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        // One import at a time.
        IconButton(onClick = { expanded = true }, enabled = !isImporting) {
            Icon(Icons.Filled.Add, stringResource(R.string.import_button))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_files)) },
                leadingIcon = { Icon(Icons.Filled.AudioFile, contentDescription = null) },
                onClick = {
                    expanded = false
                    onImportFiles()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_folder)) },
                leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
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
    counts: FilterCounts,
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
                label = { Text(stringResource(R.string.chip_with_count, label, counts[filter])) },
            )
        }
    }
}

/**
 * An empty library offers import. An empty category says how to fill it, and an empty folder or
 * Uncategorized only says so.
 */
@Composable
private fun EmptyState(
    filter: CategoryFilter,
    isLibraryEmpty: Boolean,
    canImport: Boolean,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(
                when {
                    isLibraryEmpty -> R.string.empty_library
                    filter is CategoryFilter.One -> R.string.empty_category
                    filter == CategoryFilter.Uncategorized -> R.string.empty_uncategorized
                    else -> R.string.empty_filter
                },
            ),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        if (filter is CategoryFilter.One && !isLibraryEmpty) {
            Text(
                text = stringResource(R.string.empty_category_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (isLibraryEmpty) {
            Button(onClick = onImportFiles, enabled = canImport) {
                Text(stringResource(R.string.import_files))
            }
            Button(onClick = onImportFolder, enabled = canImport) {
                Text(stringResource(R.string.import_folder))
            }
        }
    }
}

internal fun formatTime(ms: Long): String = DateUtils.formatElapsedTime(ms / 1000)
