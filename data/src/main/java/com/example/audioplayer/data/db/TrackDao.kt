package com.example.audioplayer.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE, id")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query(
        "SELECT * FROM tracks WHERE id NOT IN (SELECT trackId FROM track_category) " +
            "ORDER BY title COLLATE NOCASE, id",
    )
    fun observeUncategorized(): Flow<List<TrackEntity>>

    @Query(
        "SELECT tracks.* FROM tracks " +
            "INNER JOIN track_category ON tracks.id = track_category.trackId " +
            "WHERE track_category.categoryId = :categoryId " +
            "ORDER BY tracks.title COLLATE NOCASE, tracks.id",
    )
    fun observeInCategory(categoryId: Long): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun get(ids: List<Long>): List<TrackEntity>

    /** Skips a track whose URI is already stored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET positionMs = :positionMs WHERE id = :id")
    suspend fun savePosition(id: Long, positionMs: Long)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun delete(id: Long)
}
