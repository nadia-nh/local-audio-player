package com.example.audioplayer.library

import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.SleepTimer

/** Everything the user can ask the library screen to do. */
sealed interface LibraryAction {
    data class SelectFilter(val filter: CategoryFilter) : LibraryAction
    /** A null [key] opens the tracks picked on their own. */
    data class OpenFolder(val key: String?) : LibraryAction
    data object CloseFolder : LibraryAction
    data class PlayTrack(val id: Long) : LibraryAction
    data object ContinueListening : LibraryAction
    data class Import(val uris: List<String>) : LibraryAction
    data class ImportFolder(val treeUri: String) : LibraryAction
    /** The screen has told the user what the last import did. */
    data object ImportResultShown : LibraryAction
    data class CreateCategory(val name: String) : LibraryAction
    data class RenameCategory(val id: Long, val name: String) : LibraryAction
    data class DeleteCategory(val id: Long) : LibraryAction
    data class EditTrack(val id: Long) : LibraryAction
    data object CloseEditor : LibraryAction
    data class SetTrackCategories(val trackId: Long, val categoryIds: Set<Long>) : LibraryAction
    data class RemoveTrack(val id: Long) : LibraryAction
    data object TogglePlayPause : LibraryAction
    data object Stop : LibraryAction
    data object SkipBack : LibraryAction
    data object SkipForward : LibraryAction
    data class Seek(val positionMs: Long) : LibraryAction
    data object ToggleLoop : LibraryAction
    data class SetSpeed(val speed: Float) : LibraryAction

    /** A null [timer] turns the running one off. */
    data class SetSleepTimer(val timer: SleepTimer?) : LibraryAction
}
