package com.example.audioplayer.library

import com.example.audioplayer.domain.CategoryFilter

/** Everything the user can ask the library screen to do. */
sealed interface LibraryAction {
    data class SelectFilter(val filter: CategoryFilter) : LibraryAction
    data class PlayTrack(val id: Long) : LibraryAction
    data class Import(val uris: List<String>) : LibraryAction
    data class ImportFolder(val treeUri: String) : LibraryAction
    data object TogglePlayPause : LibraryAction
    data object Stop : LibraryAction
    data object SkipBack : LibraryAction
    data object SkipForward : LibraryAction
    data class Seek(val positionMs: Long) : LibraryAction
    data object ToggleLoop : LibraryAction
}
