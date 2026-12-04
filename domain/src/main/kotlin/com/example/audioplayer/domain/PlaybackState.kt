package com.example.audioplayer.domain

/** What the player is doing right now. Held in memory only, never stored. */
data class PlaybackState(
    val trackId: Long? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val isLooping: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val error: String? = null,
)
