package com.example.audioplayer.data.library

import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.Track
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Stand-in until Room arrives in step 7, so that playback has tracks to resolve. Tracks are lost
 * when the process ends. Folders and categories are not supported.
 */
@Singleton
class InMemoryLibraryRepository @Inject constructor() : LibraryRepository {
    private val tracks = MutableStateFlow<List<Track>>(emptyList())

    override fun observeTracks(filter: CategoryFilter): Flow<List<Track>> =
        // Without categories, no track belongs to one.
        tracks.map { if (filter is CategoryFilter.One) emptyList() else it }

    override fun observeCategories(): Flow<List<Category>> = flowOf(emptyList())

    override suspend fun getTracks(ids: List<Long>): List<Track> =
        tracks.value.filter { it.id in ids }

    override suspend fun import(uris: List<String>) {
        tracks.update { current ->
            val added = uris.distinct()
                .filter { uri -> current.none { it.uri == uri } }
                .mapIndexed { index, uri ->
                    Track(
                        id = (current.maxOfOrNull { it.id } ?: 0) + index + 1,
                        uri = uri,
                        title = uri.substringAfterLast('/'), // real titles come in step 8
                        durationMs = 0,
                        positionMs = 0,
                    )
                }
            current + added
        }
    }

    override suspend fun removeTrack(id: Long) {
        tracks.update { current -> current.filterNot { it.id == id } }
    }

    override suspend fun savePosition(id: Long, positionMs: Long) {
        tracks.update { current ->
            current.map { if (it.id == id) it.copy(positionMs = positionMs) else it }
        }
    }

    override suspend fun importFolder(treeUri: String): Unit = notYet()
    override suspend fun createCategory(name: String): Unit = notYet()
    override suspend fun renameCategory(id: Long, name: String): Unit = notYet()
    override suspend fun deleteCategory(id: Long): Unit = notYet()
    override suspend fun setCategories(trackId: Long, categoryIds: Set<Long>): Unit = notYet()

    private fun notYet(): Nothing =
        throw UnsupportedOperationException("Needs the database (step 7) or import (step 8)")
}
