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
    /** How fast it plays, as a multiple of normal. Kept between runs, so not reset by a stop. */
    val speed: Float = PlaybackSpeeds.NORMAL,
    /** The sleep timer that is running, if any. */
    val sleepTimer: SleepTimerStatus? = null,
)
