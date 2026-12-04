package com.example.audioplayer.data.db

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index

/** Puts a track in a category. Deleting either side deletes only this link. */
@Entity(
    tableName = "track_category",
    primaryKeys = ["trackId", "categoryId"],
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    // The primary key already indexes trackId.
    indices = [Index("categoryId")],
)
data class TrackCategoryEntity(
    val trackId: Long,
    val categoryId: Long,
)
