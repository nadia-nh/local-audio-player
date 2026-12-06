package com.example.audioplayer.domain

import kotlinx.coroutines.flow.Flow

/** The source of truth for tracks and categories. */
interface LibraryRepository {
    fun observeTracks(filter: CategoryFilter): Flow<List<Track>>
    fun observeCategories(): Flow<List<Category>>

    /** The IDs of the categories each track is in, by track ID. A track in none is left out. */
    fun observeTrackCategories(): Flow<Map<Long, Set<Long>>>

    /** Returns the tracks that exist among [ids], in no guaranteed order. */
    suspend fun getTracks(ids: List<Long>): List<Track>

    /** The track that played last, or null if there is none or it has been removed. */
    suspend fun getLastPlayed(): Track?

    /**
     * Adds the files at [uris] and keeps access to them. A file that is already in the library, by
     * URI or by name and size, is not added again. A file that cannot be read is skipped.
     */
    suspend fun import(uris: List<String>)

    /** Adds the audio files in the folder at [treeUri], including its subfolders. */
    suspend fun importFolder(treeUri: String)

    /** The IDs of the categories a track is in. */
    suspend fun getCategoryIds(trackId: Long): Set<Long>

    suspend fun createCategory(name: String)
    suspend fun renameCategory(id: Long, name: String)

    /** Deletes the category only. Its tracks stay in the library. */
    suspend fun deleteCategory(id: Long)

    /** Replaces all category assignments of a track. */
    suspend fun setCategories(trackId: Long, categoryIds: Set<Long>)

    /** Removes the track from the library without deleting the file. */
    suspend fun removeTrack(id: Long)

    suspend fun savePosition(id: Long, positionMs: Long)
}
