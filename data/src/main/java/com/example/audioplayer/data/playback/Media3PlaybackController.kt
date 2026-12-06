package com.example.audioplayer.data.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.audioplayer.domain.PlaybackController
import com.example.audioplayer.domain.PlaybackState
import com.example.audioplayer.domain.SleepTimer
import com.example.audioplayer.domain.SleepTimerStatus
import com.example.audioplayer.domain.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** [PlaybackController] that drives [PlaybackService] through a [MediaController]. */
@Singleton
class Media3PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
) : PlaybackController {
    // MediaController must be used from one thread; this scope keeps every call on the main one.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackState())
    override val state = _state.asStateFlow()

    // stop() releases the connection so the session can end; the next command makes a new one.
    private var connection: Deferred<MediaController>? = null

    private fun connect(): Deferred<MediaController> = connection ?: scope.async {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        MediaController.Builder(context, token)
            .setListener(object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) =
                    publish(controller)
            })
            .buildAsync()
            .await()
            .also { c ->
                c.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = publish(player)
                })
                publish(c)
            }
    }.also { attempt ->
        connection = attempt
        // A connection that failed is dropped, so that the next command makes a new one.
        attempt.invokeOnCompletion { failure ->
            if (failure != null && connection === attempt) connection = null
        }
    }

    // The controller of a connection, or null if it could not be made. A failure is logged here
    // and not thrown, as nothing above these coroutines could handle it.
    private suspend fun controllerOf(attempt: Deferred<MediaController>): MediaController? =
        try {
            attempt.await()
        } catch (e: Exception) {
            // Only this coroutine being cancelled is passed on.
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Could not connect to the playback service", e)
            null
        }

    /** For playback started outside the app, which a controller released by [stop] can't see. */
    fun reconnect() {
        connect()
    }

    init {
        connect() // picks up whatever the service is already playing
        scope.launch {
            while (isActive) {
                // The position raises no events, so poll it while something is observing.
                val c = connection?.let { controllerOf(it) }
                // A running sleep timer counts down on screen even while paused.
                val isTicking = c != null && (c.isPlaying || _state.value.sleepTimer != null)
                if (c != null && isTicking && _state.subscriptionCount.value > 0) publish(c)
                delay(500)
            }
        }
    }

    // Zero minutes means the end of the track.
    private fun MediaController.startSleepTimer(minutes: Int) {
        sendCustomCommand(
            SessionCommand(SleepTimerProtocol.COMMAND_SET, Bundle.EMPTY),
            Bundle().apply { putInt(SleepTimerProtocol.ARG_MINUTES, minutes) },
        )
    }

    private fun command(block: MediaController.() -> Unit) {
        val target = connect()
        scope.launch { controllerOf(target)?.block() }
    }

    override fun play(queue: List<Track>, startIndex: Int) = command {
        // IDs only: the service looks up the URIs.
        val items = queue.map { MediaItem.Builder().setMediaId(it.id.toString()).build() }
        setMediaItems(items, startIndex, queue[startIndex].startPositionMs)
        prepare()
        play()
    }

    override fun togglePlayPause() = command {
        if (isPlaying) {
            pause()
        } else {
            if (playbackState == Player.STATE_IDLE) prepare()
            if (playbackState == Player.STATE_ENDED) seekTo(0L)
            play()
        }
    }

    override fun stop() {
        val target = connection ?: return
        connection = null
        scope.launch {
            controllerOf(target)?.run {
                pause()
                seekTo(0L)
                stop()
                clearMediaItems()
                release()
            }
            _state.value = PlaybackState(speed = _state.value.speed)
        }
    }

    override fun skipBack() = command { seekBack() }

    override fun skipForward() = command { seekForward() }

    override fun seekTo(positionMs: Long) = command { seekTo(positionMs) }

    override fun setSpeed(speed: Float) = command { setPlaybackSpeed(speed) }

    override fun setSleepTimer(timer: SleepTimer?) = command {
        when (timer) {
            null -> sendCustomCommand(
                SessionCommand(SleepTimerProtocol.COMMAND_CANCEL, Bundle.EMPTY),
                Bundle.EMPTY,
            )
            is SleepTimer.After -> startSleepTimer(timer.minutes)
            SleepTimer.EndOfTrack -> startSleepTimer(minutes = 0)
        }
    }

    override fun toggleLoop() = command {
        repeatMode = if (repeatMode == Player.REPEAT_MODE_ONE) {
            Player.REPEAT_MODE_OFF
        } else {
            Player.REPEAT_MODE_ONE
        }
    }

    // The service publishes the timer in the session's extras.
    private fun sleepTimerOf(player: Player): SleepTimerStatus? {
        val extras = (player as? MediaController)?.sessionExtras ?: return null
        val deadline = extras.getLong(SleepTimerProtocol.EXTRA_DEADLINE, 0L)
        return when {
            extras.getBoolean(SleepTimerProtocol.EXTRA_END_OF_TRACK, false) ->
                SleepTimerStatus(atEndOfTrack = true, remainingMs = 0)
            deadline > 0 -> SleepTimerStatus(
                atEndOfTrack = false,
                remainingMs = (deadline - System.currentTimeMillis()).coerceAtLeast(0),
            )
            else -> null
        }
    }

    private companion object {
        const val TAG = "PlaybackController"
    }

    private fun publish(player: Player) {
        _state.value = PlaybackState(
            trackId = player.currentMediaItem?.mediaId?.toLongOrNull(),
            title = player.mediaMetadata.title?.toString().orEmpty(),
            isPlaying = player.isPlaying,
            isLooping = player.repeatMode == Player.REPEAT_MODE_ONE,
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0,
            error = player.playerError?.errorCodeName,
            speed = player.playbackParameters.speed,
            sleepTimer = sleepTimerOf(player),
        )
    }
}
