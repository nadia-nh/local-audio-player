package com.example.audioplayer.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.ImportProgress
import com.example.audioplayer.domain.ImportResult
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.PlaybackController
import com.example.audioplayer.domain.Track
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val player: PlaybackController,
) : ViewModel() {
    private val filter = MutableStateFlow<CategoryFilter>(CategoryFilter.All)

    private val editor = MutableStateFlow<TrackEditor?>(null)

    private val openFolder = MutableStateFlow<OpenFolder?>(null)

    /**
     * What the library screen shows, apart from playback. It is worked out when the library, the
     * filter or the open folder changes, and not with every tick of the player, which comes twice
     * a second. The lists in it are the same instances until then.
     */
    private data class Shown(
        val categories: List<Category>,
        val counts: FilterCounts,
        val filter: CategoryFilter,
        val tracks: List<Track>,
        val folders: List<FolderTile>,
        val openFolder: OpenFolder?,
        val lastPlayed: Track?,
    )

    // One list of every track, which the filter and the open folder then choose from, so that a
    // saved position makes one query and the filter and its tracks always match. Counts are of
    // the open folder's tracks, or of the whole library on the home screen. The last played track
    // is read again whenever the library changes, which includes each saved position.
    private val shown = combine(
        library.observeCategories(),
        library.observeTracks(CategoryFilter.All),
        library.observeTrackCategories(),
        filter,
        openFolder,
    ) { categories, all, categoryIds, selected, open ->
        val inScope = if (open == null) all else all.filter { it.folder?.key == open.key }
        val matching = tracksMatching(all, categoryIds, selected)
        Shown(
            categories = categories,
            counts = filterCounts(inScope, categoryIds),
            filter = selected,
            tracks = if (open == null) matching else matching.filter { it.folder?.key == open.key },
            folders = folderTiles(matching),
            openFolder = open,
            lastPlayed = null,
        )
    }.map { it.copy(lastPlayed = library.getLastPlayed()) }

    // The loaded track, looked up when it changes, for its picture. It trails the state by a
    // moment, so it is only paired with a state that is about the same track.
    private val playbackWithTrack = combine(
        player.state,
        player.state.map { it.trackId }.distinctUntilChanged().map { id ->
            id?.let { library.getTracks(listOf(it)).firstOrNull() }
        },
    ) { state, track -> state to track?.takeIf { it.id == state.trackId } }

    // The import that is running, and what the last one did until the screen has said so.
    private val importProgress = MutableStateFlow<ImportProgress?>(null)
    private val importResult = MutableStateFlow<ImportResult?>(null)

    private val overlays = combine(editor, importProgress, importResult) { editing, progress, result ->
        Triple(editing, progress, result)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        shown,
        playbackWithTrack,
        overlays,
    ) { library, (playback, playing), (editing, importing, imported) ->
        LibraryUiState(
            isLoading = false,
            categories = library.categories,
            counts = library.counts,
            filter = library.filter,
            tracks = library.tracks,
            folders = library.folders,
            openFolder = library.openFolder,
            playback = playback,
            playingTrack = playing,
            editor = editing,
            importProgress = importing,
            importResult = imported,
            continueTrack = library.lastPlayed.takeIf {
                library.openFolder == null &&
                    library.filter == CategoryFilter.All &&
                    playback.trackId == null
            }?.takeIf { it.playedFraction > 0f },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun onAction(action: LibraryAction) {
        when (action) {
            is LibraryAction.SelectFilter -> filter.value = action.filter
            is LibraryAction.OpenFolder -> open(action.key)
            LibraryAction.CloseFolder -> openFolder.value = null
            is LibraryAction.PlayTrack -> play(action.id)
            LibraryAction.ContinueListening -> continueListening()
            is LibraryAction.Import -> runImport { library.import(action.uris, it) }
            is LibraryAction.ImportFolder -> runImport { library.importFolder(action.treeUri, it) }
            LibraryAction.ImportResultShown -> importResult.value = null
            is LibraryAction.CreateCategory -> createCategory(action.name.trim())
            is LibraryAction.RenameCategory -> renameCategory(action.id, action.name.trim())
            is LibraryAction.DeleteCategory -> deleteCategory(action.id)
            is LibraryAction.EditTrack -> edit(action.id)
            LibraryAction.CloseEditor -> editor.value = null
            is LibraryAction.SetTrackCategories -> {
                editor.value = null
                viewModelScope.launch {
                    library.setCategories(action.trackId, action.categoryIds)
                }
            }
            is LibraryAction.RemoveTrack -> {
                editor.value = null
                viewModelScope.launch { library.removeTrack(action.id) }
            }
            LibraryAction.TogglePlayPause -> player.togglePlayPause()
            LibraryAction.Stop -> player.stop()
            LibraryAction.SkipBack -> player.skipBack()
            LibraryAction.SkipForward -> player.skipForward()
            is LibraryAction.Seek -> player.seekTo(action.positionMs)
            LibraryAction.ToggleLoop -> player.toggleLoop()
            is LibraryAction.SetSpeed -> player.setSpeed(action.speed)
            is LibraryAction.SetSleepTimer -> player.setSleepTimer(action.timer)
        }
    }

    /**
     * Runs an import here, so it carries on when the screen is rotated. One at a time: another
     * asked for meanwhile is ignored, and the screen disables the buttons.
     */
    private fun runImport(import: suspend ((ImportProgress) -> Unit) -> ImportResult) {
        if (importProgress.value != null) return
        // Until a count is known, this shows as looking for files.
        importProgress.value = ImportProgress(done = 0, total = 0)
        importResult.value = null
        viewModelScope.launch {
            try {
                importResult.value = import { importProgress.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // An import that fails must not end the app. What it stored before stays.
                importResult.value = ImportResult(failed = true)
            } finally {
                importProgress.value = null
            }
        }
    }

    private fun open(key: String?) {
        val tile = uiState.value.folders.find { it.key == key } ?: return
        // Keeps the name, as the folder stays open when the filter leaves it with no tracks.
        openFolder.value = OpenFolder(tile.key, tile.name)
    }

    /** Queues the visible list and starts at the track with [id]. */
    private fun play(id: Long) {
        val queue = uiState.value.tracks
        val index = queue.indexOfFirst { it.id == id }
        if (index >= 0) player.play(queue, index)
    }

    /** Plays the last track from where it was left, with the rest of its folder queued. */
    private fun continueListening() {
        val last = uiState.value.continueTrack ?: return
        // On the home screen with no filter, the tracks are all of them.
        val queue = uiState.value.tracks.filter { it.folder?.key == last.folder?.key }
        val index = queue.indexOfFirst { it.id == last.id }
        if (index >= 0) player.play(queue, index)
    }

    private fun createCategory(name: String) {
        if (!isCategoryNameFree(name, uiState.value.categories)) return
        viewModelScope.launch { library.createCategory(name) }
    }

    private fun renameCategory(id: Long, name: String) {
        if (!isCategoryNameFree(name, uiState.value.categories, renamingId = id)) return
        viewModelScope.launch { library.renameCategory(id, name) }
    }

    private fun deleteCategory(id: Long) {
        // A deleted category must not stay selected.
        if (filter.value == CategoryFilter.One(id)) filter.value = CategoryFilter.All
        viewModelScope.launch { library.deleteCategory(id) }
    }

    private fun edit(id: Long) {
        val track = uiState.value.tracks.find { it.id == id } ?: return
        viewModelScope.launch { editor.value = TrackEditor(track, library.getCategoryIds(id)) }
    }
}

/** A category name must not be blank, or belong to another category, ignoring case. */
internal fun isCategoryNameFree(
    name: String,
    categories: List<Category>,
    renamingId: Long? = null,
): Boolean = name.isNotBlank() &&
    categories.none { it.id != renamingId && it.name.equals(name.trim(), ignoreCase = true) }
