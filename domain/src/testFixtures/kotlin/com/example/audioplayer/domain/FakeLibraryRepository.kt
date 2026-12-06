package com.example.audioplayer.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [LibraryRepository] for tests. It never touches a file system. */
class FakeLibraryRepository : LibraryRepository {

    private data class Library(
        val tracks: List<Track> = emptyList(),
        val categories: List<Category> = emptyList(),
        val categoryIdsByTrack: Map<Long, Set<Long>> = emptyMap(),
    )

    private val library = MutableStateFlow(Library())
    private var nextTrackId = 1L
    private var nextCategoryId = 1L

    /** The file URIs that [importFolder] finds, keyed by tree URI. */
    val folders = mutableMapOf<String, List<String>>()

    override fun observeTracks(filter: CategoryFilter): Flow<List<Track>> =
        library.map { current ->
            current.tracks.filter { track ->
                val categoryIds = current.categoryIdsByTrack[track.id].orEmpty()
                when (filter) {
                    CategoryFilter.All -> true
                    CategoryFilter.Uncategorized -> categoryIds.isEmpty()
                    is CategoryFilter.One -> filter.id in categoryIds
                }
            }
        }.distinctUntilChanged()

    override fun observeCategories(): Flow<List<Category>> =
        library.map { it.categories }.distinctUntilChanged()

    override fun observeTrackCategories(): Flow<Map<Long, Set<Long>>> =
        library.map { current -> current.categoryIdsByTrack.filterValues { it.isNotEmpty() } }
            .distinctUntilChanged()

    override suspend fun getTracks(ids: List<Long>): List<Track> =
        library.value.tracks.filter { it.id in ids }

    /** The length given to files that are imported from now on. */
    var importedDurationMs = 0L

    /** The ID that [getLastPlayed] looks up. */
    var lastPlayedId: Long? = null

    override suspend fun getLastPlayed(): Track? =
        library.value.tracks.find { it.id == lastPlayedId }

    /** URIs that cannot be read, so that an import skips them. */
    val unreadable = mutableSetOf<String>()

    /** While set, an import waits for it before it starts, so a test can look in between. */
    var importGate: CompletableDeferred<Unit>? = null

    override suspend fun import(
        uris: List<String>,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult {
        importGate?.await()
        return add(uris, folder = null, onProgress)
    }

    private fun add(
        uris: List<String>,
        folder: TrackFolder?,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult {
        var result = ImportResult()
        uris.forEachIndexed { index, uri ->
            result = if (uri in unreadable) {
                result.copy(skipped = result.skipped + 1)
            } else if (library.value.tracks.any { it.uri == uri }) {
                result.copy(alreadyThere = result.alreadyThere + 1)
            } else {
                library.update { current ->
                    val track = Track(
                        id = nextTrackId++,
                        uri = uri,
                        title = uri.substringAfterLast('/'),
                        durationMs = importedDurationMs,
                        positionMs = 0,
                        folder = folder,
                    )
                    current.copy(tracks = current.tracks + track)
                }
                result.copy(added = result.added + 1)
            }
            onProgress(ImportProgress(done = index + 1, total = uris.size))
        }
        return result
    }

    override suspend fun importFolder(
        treeUri: String,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult {
        importGate?.await()
        return add(
            folders[treeUri].orEmpty(),
            TrackFolder(key = treeUri, name = treeUri.substringAfterLast('/')),
            onProgress,
        )
    }

    override suspend fun getCategoryIds(trackId: Long): Set<Long> =
        library.value.categoryIdsByTrack[trackId].orEmpty()

    override suspend fun createCategory(name: String) {
        library.update { it.copy(categories = it.categories + Category(nextCategoryId++, name)) }
    }

    override suspend fun renameCategory(id: Long, name: String) {
        library.update { current ->
            current.copy(
                categories = current.categories.map { if (it.id == id) it.copy(name = name) else it },
            )
        }
    }

    override suspend fun deleteCategory(id: Long) {
        library.update { current ->
            current.copy(
                categories = current.categories.filterNot { it.id == id },
                categoryIdsByTrack = current.categoryIdsByTrack.mapValues { (_, ids) -> ids - id },
            )
        }
    }

    override suspend fun setCategories(trackId: Long, categoryIds: Set<Long>) {
        library.update {
            it.copy(categoryIdsByTrack = it.categoryIdsByTrack + (trackId to categoryIds))
        }
    }

    override suspend fun removeTrack(id: Long) {
        library.update { current ->
            current.copy(
                tracks = current.tracks.filterNot { it.id == id },
                categoryIdsByTrack = current.categoryIdsByTrack - id,
            )
        }
    }

    override suspend fun savePosition(id: Long, positionMs: Long) {
        library.update { current ->
            current.copy(
                tracks = current.tracks.map {
                    if (it.id == id) it.copy(positionMs = positionMs) else it
                },
            )
        }
    }
}
