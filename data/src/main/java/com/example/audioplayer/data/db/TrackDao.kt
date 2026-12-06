package com.example.audioplayer.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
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

    /** Returns -1 without inserting if the URI, or the name and size, are already stored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(track: TrackEntity): Long

    @Query(
        "UPDATE OR IGNORE tracks SET uri = :uri " +
            "WHERE fileName = :fileName AND sizeBytes = :sizeBytes",
    )
    suspend fun relink(fileName: String, sizeBytes: Long, uri: String)

    @Query("UPDATE tracks SET artworkPath = :artworkPath WHERE uri = :uri")
    suspend fun setArtwork(uri: String, artworkPath: String?)

    @Query(
        "UPDATE tracks SET folderKey = :key, folderName = :name, folderCoverPath = :coverPath " +
            "WHERE uri = :uri",
    )
    suspend fun setFolder(uri: String, key: String, name: String?, coverPath: String?)

    /**
     * Adds [track] unless its file is already stored. A stored file keeps its title, position and
     * categories, but takes the new URI, so importing a moved file again repairs it. It also
     * takes the new artwork, and the new folder if there is one: a file picked on its own stays
     * in the folder it was in.
     *
     * Returns true if the file was new, false if it was already stored.
     */
    @Transaction
    suspend fun addOrRelink(track: TrackEntity): Boolean {
        if (insert(track) != -1L) return true
        if (track.sizeBytes != null) relink(track.fileName, track.sizeBytes, track.uri)
        setArtwork(track.uri, track.artworkPath)
        track.folderKey?.let { setFolder(track.uri, it, track.folderName, track.folderCoverPath) }
        return false
    }

    /** The image files still in use. */
    @Query(
        "SELECT artworkPath FROM tracks WHERE artworkPath IS NOT NULL " +
            "UNION SELECT folderCoverPath FROM tracks WHERE folderCoverPath IS NOT NULL",
    )
    suspend fun imagePaths(): List<String>

    @Query("UPDATE tracks SET positionMs = :positionMs WHERE id = :id")
    suspend fun savePosition(id: Long, positionMs: Long)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun delete(id: Long)
}
