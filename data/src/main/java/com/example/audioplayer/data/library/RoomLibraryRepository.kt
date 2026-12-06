package com.example.audioplayer.data.library

import android.net.Uri
import com.example.audioplayer.data.db.CategoryDao
import com.example.audioplayer.data.db.CategoryEntity
import com.example.audioplayer.data.db.TrackDao
import com.example.audioplayer.data.db.TrackEntity
import com.example.audioplayer.data.files.ArtworkStore
import com.example.audioplayer.data.files.AudioFile
import com.example.audioplayer.data.files.DeviceFiles
import com.example.audioplayer.data.playback.LastPlayedStore
import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.ImportProgress
import com.example.audioplayer.domain.ImportResult
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.Track
import com.example.audioplayer.domain.TrackFolder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** [LibraryRepository] stored in the Room database. */
@Singleton
class RoomLibraryRepository @Inject constructor(
    private val trackDao: TrackDao,
    private val categoryDao: CategoryDao,
    private val files: DeviceFiles,
    private val artwork: ArtworkStore,
    private val lastPlayed: LastPlayedStore,
) : LibraryRepository {

    // An image is saved just before the track that uses it. Held while importing, so that
    // unused images are never cleared in between.
    private val images = Mutex()

    override fun observeTracks(filter: CategoryFilter): Flow<List<Track>> =
        when (filter) {
            CategoryFilter.All -> trackDao.observeAll()
            CategoryFilter.Uncategorized -> trackDao.observeUncategorized()
            is CategoryFilter.One -> trackDao.observeInCategory(filter.id)
        }.map { entities -> entities.map { it.toTrack() } }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { entities -> entities.map { Category(it.id, it.name) } }

    override fun observeTrackCategories(): Flow<Map<Long, Set<Long>>> =
        categoryDao.observeLinks().map { links ->
            links.groupBy({ it.trackId }, { it.categoryId }).mapValues { it.value.toSet() }
        }

    override suspend fun getTracks(ids: List<Long>): List<Track> =
        ids.chunked(MAX_QUERY_IDS).flatMap { trackDao.get(it) }.map { it.toTrack() }

    override suspend fun import(
        uris: List<String>,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult = withImages {
        var result = ImportResult()
        uris.map(Uri::parse).forEachIndexed { index, uri ->
            // Android limits how many files an app may keep, so skipped files are not kept.
            val file = files.read(uri)
            result = if (file == null || !files.keepReadAccess(uri)) {
                result.copy(skipped = result.skipped + 1)
            } else {
                result.plus(isNew = store(file, folder = null))
            }
            onProgress(ImportProgress(done = index + 1, total = uris.size))
        }
        result
    }

    // Access to the folder covers every file in it.
    override suspend fun importFolder(
        treeUri: String,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult = withImages {
        val picked = Uri.parse(treeUri)
        var result = ImportResult()
        if (files.keepReadAccess(picked)) {
            val found = files.audioFoldersIn(picked)
            val total = found.sumOf { it.files.size }
            var done = 0
            onProgress(ImportProgress(done = 0, total = total))
            found.forEach { audioFolder ->
                val cover = audioFolder.cover?.let(files::readImage)?.let(artwork::save)
                val folder = TrackFolder(audioFolder.key, audioFolder.name, cover)
                audioFolder.files.forEach { uri ->
                    val file = files.read(uri)
                    result = if (file == null) {
                        result.copy(skipped = result.skipped + 1)
                    } else {
                        result.plus(isNew = store(file, folder))
                    }
                    onProgress(ImportProgress(done = ++done, total = total))
                }
            }
        }
        result
    }

    private fun ImportResult.plus(isNew: Boolean) =
        if (isNew) copy(added = added + 1) else copy(alreadyThere = alreadyThere + 1)

    /** Runs [change], then clears the images it left unused. */
    private suspend fun <T> withImages(change: suspend () -> T): T = withContext(Dispatchers.IO) {
        images.withLock {
            val result = change()
            artwork.keepOnly(trackDao.imagePaths().toSet())
            result
        }
    }

    // Tracks are stored one at a time, so a large import shows up as it goes. True if the track
    // was new.
    private suspend fun store(file: AudioFile, folder: TrackFolder?): Boolean {
        return trackDao.addOrRelink(
            TrackEntity(
                uri = file.uri,
                fileName = file.fileName,
                sizeBytes = file.sizeBytes,
                title = file.title,
                durationMs = file.durationMs,
                folderKey = folder?.key,
                folderName = folder?.name,
                folderCoverPath = folder?.coverPath,
                artworkPath = file.picture?.let(artwork::save),
            ),
        )
    }

    override suspend fun getLastPlayed(): Track? =
        lastPlayed.trackId?.let { getTracks(listOf(it)).firstOrNull() }

    override suspend fun getCategoryIds(trackId: Long): Set<Long> =
        categoryDao.idsForTrack(trackId).toSet()

    override suspend fun createCategory(name: String) {
        categoryDao.insert(CategoryEntity(name = name))
    }

    override suspend fun renameCategory(id: Long, name: String) = categoryDao.rename(id, name)

    override suspend fun deleteCategory(id: Long) = categoryDao.delete(id)

    override suspend fun setCategories(trackId: Long, categoryIds: Set<Long>) =
        categoryDao.setForTrack(trackId, categoryIds)

    override suspend fun removeTrack(id: Long) {
        trackDao.delete(id)
        lastPlayed.forget(id)
        withImages {}
    }

    override suspend fun savePosition(id: Long, positionMs: Long) =
        trackDao.savePosition(id, positionMs)

    private fun TrackEntity.toTrack() = Track(
        id = id,
        uri = uri,
        title = title,
        durationMs = durationMs,
        positionMs = positionMs,
        folder = folderKey?.let { TrackFolder(it, folderName.orEmpty(), folderCoverPath) },
        artworkPath = artworkPath,
    )

    private companion object {
        // SQLite before Android 12 accepts at most 999 parameters in one query.
        const val MAX_QUERY_IDS = 900
    }
}
