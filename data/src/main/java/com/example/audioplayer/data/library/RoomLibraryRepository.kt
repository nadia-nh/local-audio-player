package com.example.audioplayer.data.library

import com.example.audioplayer.data.db.CategoryDao
import com.example.audioplayer.data.db.CategoryEntity
import com.example.audioplayer.data.db.TrackDao
import com.example.audioplayer.data.db.TrackEntity
import com.example.audioplayer.domain.Category
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.Track
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [LibraryRepository] stored in the Room database. */
@Singleton
class RoomLibraryRepository @Inject constructor(
    private val trackDao: TrackDao,
    private val categoryDao: CategoryDao,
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

    override suspend fun import(uris: List<String>) {
        uris.forEach { uri ->
            trackDao.addOrRelink(
                TrackEntity(
                    uri = uri,
                    fileName = uri.substringAfterLast('/'), // real names and sizes come next
                    sizeBytes = null,
                    title = uri.substringAfterLast('/'), // real titles come in step 8
                    durationMs = 0,
                ),
            )
        }
    }

    override suspend fun importFolder(treeUri: String): Unit =
        throw UnsupportedOperationException("Folder import arrives in step 8")

    override suspend fun createCategory(name: String) {
        categoryDao.insert(CategoryEntity(name = name))
    }

    override suspend fun renameCategory(id: Long, name: String) = categoryDao.rename(id, name)

    override suspend fun deleteCategory(id: Long) = categoryDao.delete(id)

    override suspend fun setCategories(trackId: Long, categoryIds: Set<Long>) =
        categoryDao.setForTrack(trackId, categoryIds)

    override suspend fun removeTrack(id: Long) = trackDao.delete(id)

    override suspend fun savePosition(id: Long, positionMs: Long) =
        trackDao.savePosition(id, positionMs)

    private fun TrackEntity.toTrack() = Track(id, uri, title, durationMs, positionMs)

    private companion object {
        // SQLite before Android 12 accepts at most 999 parameters in one query.
        const val MAX_QUERY_IDS = 900
    }
}
