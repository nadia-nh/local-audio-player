package com.example.audioplayer.data.db

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "tracks",
    indices = [
        Index("uri", unique = true),
        // The picker can give one file several URIs, so name and size identify it too.
        // An unknown size is null, which never matches another row.
        Index("fileName", "sizeBytes", unique = true),
    ],
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val fileName: String,
    val sizeBytes: Long?,
    val title: String,
    val durationMs: Long,
    val positionMs: Long = 0,
)
