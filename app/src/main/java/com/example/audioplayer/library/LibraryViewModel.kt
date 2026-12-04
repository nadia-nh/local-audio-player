package com.example.audioplayer.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val player: PlaybackController,
) : ViewModel() {
    private val filter = MutableStateFlow<CategoryFilter>(CategoryFilter.All)

    // The filter travels with its tracks, so the screen never pairs one with the other's list.
    private val content = filter.flatMapLatest { selected ->
        library.observeTracks(selected).map { selected to it }
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        library.observeCategories(),
        content,
        player.state,
    ) { categories, (selected, tracks), playback ->
        LibraryUiState(
            isLoading = false,
            categories = categories,
            filter = selected,
            tracks = tracks,
            playback = playback,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun onAction(action: LibraryAction) {
        when (action) {
            is LibraryAction.SelectFilter -> filter.value = action.filter
            is LibraryAction.PlayTrack -> play(action.id)
            // Importing runs here, so it carries on when the screen is rotated.
            is LibraryAction.Import -> viewModelScope.launch { library.import(action.uris) }
            is LibraryAction.ImportFolder -> viewModelScope.launch {
                library.importFolder(action.treeUri)
            }
            LibraryAction.TogglePlayPause -> player.togglePlayPause()
            LibraryAction.Stop -> player.stop()
            LibraryAction.SkipBack -> player.skipBack()
            LibraryAction.SkipForward -> player.skipForward()
            is LibraryAction.Seek -> player.seekTo(action.positionMs)
            LibraryAction.ToggleLoop -> player.toggleLoop()
        }
    }

    /** Queues the visible list and starts at the track with [id]. */
    private fun play(id: Long) {
        val queue = uiState.value.tracks
        val index = queue.indexOfFirst { it.id == id }
        if (index >= 0) player.play(queue, index)
    }
}
