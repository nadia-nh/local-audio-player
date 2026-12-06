package com.example.audioplayer.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    /** Every track-and-category pair, for counting. */
    @Query("SELECT * FROM track_category")
    fun observeLinks(): Flow<List<TrackCategoryEntity>>

    @Query("SELECT categoryId FROM track_category WHERE trackId = :trackId")
    suspend fun idsForTrack(trackId: Long): List<Long>

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Query("UPDATE categories SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM track_category WHERE trackId = :trackId")
    suspend fun removeFromAll(trackId: Long)

    @Insert
    suspend fun insertLinks(links: List<TrackCategoryEntity>)

    /** Replaces all category assignments of a track, or changes nothing if one is invalid. */
    @Transaction
    suspend fun setForTrack(trackId: Long, categoryIds: Set<Long>) {
        removeFromAll(trackId)
        insertLinks(categoryIds.map { TrackCategoryEntity(trackId, it) })
    }
}
