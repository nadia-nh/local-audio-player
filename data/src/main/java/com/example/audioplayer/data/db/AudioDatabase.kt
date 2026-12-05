package com.example.audioplayer.data.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [TrackEntity::class, CategoryEntity::class, TrackCategoryEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)], // 2 added folders and artwork
)
abstract class AudioDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun categoryDao(): CategoryDao
}
