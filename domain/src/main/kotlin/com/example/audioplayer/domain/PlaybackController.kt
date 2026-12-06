package com.example.audioplayer.domain

import kotlinx.coroutines.flow.StateFlow

/** Sends commands to the player and reports its [state]. */
interface PlaybackController {
    val state: StateFlow<PlaybackState>

    /** Replaces the queue and starts at [startIndex], from that track's saved position. */
    fun play(queue: List<Track>, startIndex: Int)

    fun togglePlayPause()

    /** Returns to 0:00 and ends the media session. */
    fun stop()

    /** Jumps 30 seconds back. */
    fun skipBack()

    /** Jumps 30 seconds forward. */
    fun skipForward()

    fun seekTo(positionMs: Long)

    /** Turns looping of the current track on or off. */
    fun toggleLoop()

    /** Plays at [speed] times normal, with the pitch kept. Remembered for every track and run. */
    fun setSpeed(speed: Float)

    /** Starts [timer], replacing any running one, or cancels the running one if it is null. */
    fun setSleepTimer(timer: SleepTimer?)
}
