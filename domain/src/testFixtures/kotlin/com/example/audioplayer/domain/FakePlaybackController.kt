package com.example.audioplayer.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [PlaybackController] for tests. Commands change [state] at once and no time passes. */
class FakePlaybackController : PlaybackController {

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    /** The queue passed to the last [play] call. */
    var queue: List<Track> = emptyList()
        private set

    override fun play(queue: List<Track>, startIndex: Int) {
        val track = queue[startIndex]
        this.queue = queue
        _state.update {
            PlaybackState(
                trackId = track.id,
                title = track.title,
                isPlaying = true,
                isLooping = it.isLooping,
                positionMs = track.startPositionMs,
                durationMs = track.durationMs,
                speed = it.speed,
                sleepTimer = it.sleepTimer,
            )
        }
    }

    override fun togglePlayPause() {
        _state.update { if (it.trackId == null) it else it.copy(isPlaying = !it.isPlaying) }
    }

    override fun stop() {
        queue = emptyList()
        // The session ends, so looping resets too. The speed is remembered.
        _state.value = PlaybackState(speed = _state.value.speed)
    }

    override fun skipBack() = seekTo(state.value.positionMs - SKIP_MS)

    override fun skipForward() = seekTo(state.value.positionMs + SKIP_MS)

    override fun seekTo(positionMs: Long) {
        _state.update { it.copy(positionMs = positionMs.coerceIn(0, it.durationMs)) }
    }

    override fun toggleLoop() {
        _state.update { it.copy(isLooping = !it.isLooping) }
    }

    override fun setSpeed(speed: Float) {
        _state.update { it.copy(speed = speed) }
    }

    override fun setSleepTimer(timer: SleepTimer?) {
        _state.update {
            it.copy(
                sleepTimer = when (timer) {
                    null -> null
                    is SleepTimer.After -> SleepTimerStatus(false, timer.minutes * 60_000L)
                    SleepTimer.EndOfTrack -> SleepTimerStatus(true, 0)
                },
            )
        }
    }

    private companion object {
        const val SKIP_MS = 30_000L
    }
}
