package com.example.audioplayer.data.di

import com.example.audioplayer.data.library.InMemoryLibraryRepository
import com.example.audioplayer.data.playback.Media3PlaybackController
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.PlaybackController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {
    @Binds
    fun libraryRepository(implementation: InMemoryLibraryRepository): LibraryRepository

    @Binds
    fun playbackController(implementation: Media3PlaybackController): PlaybackController
}
