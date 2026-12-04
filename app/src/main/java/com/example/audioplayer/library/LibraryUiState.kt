package com.example.audioplayer.library

import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.PlaybackState
import com.example.audioplayer.domain.Track

data class LibraryUiState(
    /** True until the library has been read once, so the empty state does not flash. */
    val isLoading: Boolean = true,
    val categories: List<Category> = emptyList(),
    val filter: CategoryFilter = CategoryFilter.All,
    /** The tracks that match [filter], in the order shown. Also the queue when one is played. */
    val tracks: List<Track> = emptyList(),
    val playback: PlaybackState = PlaybackState(),
    /** Set while a track's categories are being edited. */
    val editor: TrackEditor? = null,
)

data class TrackEditor(val track: Track, val categoryIds: Set<Long>)
