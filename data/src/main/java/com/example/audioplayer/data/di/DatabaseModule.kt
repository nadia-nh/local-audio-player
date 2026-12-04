package com.example.audioplayer.data.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.example.audioplayer.data.db.AudioDatabase
import com.example.audioplayer.data.db.CategoryDao
import com.example.audioplayer.data.db.TrackDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AudioDatabase =
        Room.databaseBuilder<AudioDatabase>(context, "library.db")
            .setDriver(AndroidSQLiteDriver()) // the device's own SQLite
            .build()

    @Provides
    fun trackDao(database: AudioDatabase): TrackDao = database.trackDao()

    @Provides
    fun categoryDao(database: AudioDatabase): CategoryDao = database.categoryDao()
}
