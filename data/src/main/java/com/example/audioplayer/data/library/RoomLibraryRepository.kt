package com.example.audioplayer.data.library

import android.net.Uri
import com.example.audioplayer.data.db.CategoryDao
import com.example.audioplayer.data.db.CategoryEntity
import com.example.audioplayer.data.db.TrackDao
import com.example.audioplayer.data.db.TrackEntity
import com.example.audioplayer.data.files.AudioFile
import com.example.audioplayer.data.files.DeviceFiles
import com.example.audioplayer.data.playback.LastPlayedStore
import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.Track
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** [LibraryRepository] stored in the Room database. */
@Singleton
class RoomLibraryRepository @Inject constructor(
    private val trackDao: TrackDao,
    private val categoryDao: CategoryDao,
    private val files: DeviceFiles,
    private val lastPlayed: LastPlayedStore,
) : LibraryRepository {

    override fun observeTracks(filter: CategoryFilter): Flow<List<Track>> =
        when (filter) {
            CategoryFilter.All -> trackDao.observeAll()
            CategoryFilter.Uncategorized -> trackDao.observeUncategorized()
            is CategoryFilter.One -> trackDao.observeInCategory(filter.id)
        }.map { entities -> entities.map { it.toTrack() } }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { entities -> entities.map { Category(it.id, it.name) } }

    override suspend fun getTracks(ids: List<Long>): List<Track> =
        ids.chunked(MAX_QUERY_IDS).flatMap { trackDao.get(it) }.map { it.toTrack() }

    override suspend fun import(uris: List<String>) = withContext(Dispatchers.IO) {
        uris.map(Uri::parse).forEach { uri ->
            // Android limits how many files an app may keep, so skipped files are not kept.
            val file = files.read(uri) ?: return@forEach
            if (files.keepReadAccess(uri)) store(file)
        }
    }

    // Access to the folder covers every file in it.
    override suspend fun importFolder(treeUri: String) = withContext(Dispatchers.IO) {
        val folder = Uri.parse(treeUri)
        if (files.keepReadAccess(folder)) {
            files.audioFilesIn(folder).forEach { uri -> files.read(uri)?.let { store(it) } }
        }
    }

    // Tracks are stored one at a time, so a large import shows up as it goes.
    private suspend fun store(file: AudioFile) {
        trackDao.addOrRelink(
            TrackEntity(
                uri = file.uri,
                fileName = file.fileName,
                sizeBytes = file.sizeBytes,
                title = file.title,
                durationMs = file.durationMs,
            ),
        )
    }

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
    }

    override suspend fun savePosition(id: Long, positionMs: Long) =
        trackDao.savePosition(id, positionMs)

    private fun TrackEntity.toTrack() = Track(id, uri, title, durationMs, positionMs)

    private companion object {
        // SQLite before Android 12 accepts at most 999 parameters in one query.
        const val MAX_QUERY_IDS = 900
    }
}
