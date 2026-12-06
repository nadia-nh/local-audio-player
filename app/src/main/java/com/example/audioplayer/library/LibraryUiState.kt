package com.example.audioplayer.library

import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.ImportProgress
import com.example.audioplayer.domain.ImportResult
import com.example.audioplayer.domain.PlaybackState
import com.example.audioplayer.domain.Track

data class LibraryUiState(
    /** True until the library has been read once, so the empty state does not flash. */
    val isLoading: Boolean = true,
    val categories: List<Category> = emptyList(),
    /** How many tracks each chip would show: in the open folder, or in the whole library. */
    val counts: FilterCounts = FilterCounts(),
    val filter: CategoryFilter = CategoryFilter.All,
    /**
     * The tracks that match [filter], in the order shown: those of [openFolder], also the queue
     * when one is played, or all of them while no folder is open.
     */
    val tracks: List<Track> = emptyList(),
    /** The tiles of the folders that hold a track matching [filter]. */
    val folders: List<FolderTile> = emptyList(),
    /** Null on the home screen, which shows [folders]. */
    val openFolder: OpenFolder? = null,
    val playback: PlaybackState = PlaybackState(),
    /** The track [playback] is about, for its picture and folder. Null if it was removed. */
    val playingTrack: Track? = null,
    /** Set while a track's categories are being edited. */
    val editor: TrackEditor? = null,
    /** Set while an import runs. A total of 0 means the files are still being looked for. */
    val importProgress: ImportProgress? = null,
    /** What the last import did, until the screen has shown it. */
    val importResult: ImportResult? = null,
    /**
     * The track to offer on the home screen: the last one played, if it was left part way and
     * nothing is loaded. Null otherwise.
     */
    val continueTrack: Track? = null,
)

/** The folder whose tracks are shown. A null [key] means the tracks picked on their own. */
data class OpenFolder(val key: String?, val name: String?)

data class TrackEditor(val track: Track, val categoryIds: Set<Long>)
