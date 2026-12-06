package com.example.audioplayer.data.playback

import android.app.PendingIntent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.audioplayer.data.di.ApplicationScope
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.Track
import com.example.audioplayer.domain.startIndexWithoutNulls
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Owns the player, so audio continues without a visible screen. Media3 moves the service to the
 * foreground and posts the media notification while audio plays.
 */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {
    @Inject lateinit var library: LibraryRepository
    @Inject lateinit var lastPlayed: LastPlayedStore
    @Inject lateinit var speedStore: SpeedStore
    @Inject lateinit var appController: Lazy<Media3PlaybackController>
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope // outlives the service
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaSession? = null
    private var player: ExoPlayer? = null
    private var sleepJob: Job? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones unplug
            .setWakeMode(C.WAKE_MODE_LOCAL) // keep the CPU awake while playing
            .setSeekBackIncrementMs(SKIP_MS)
            .setSeekForwardIncrementMs(SKIP_MS)
            .build()
        // The speed is kept between runs, and saved when it changes, from here or from a controller.
        player.setPlaybackSpeed(speedStore.speed)
        player.addListener(object : Player.Listener {
            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                speedStore.speed = playbackParameters.speed
            }
        })

        // The timer for the end of the track fires as the player pauses there.
        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                    cancelSleepTimer()
                }
            }
        })
        this.player = player

        val positionSaver = PositionSaver(player, library, lastPlayed, appScope)
        player.addListener(positionSaver)
        // The events don't cover the app being killed while playing, so also save regularly.
        scope.launch {
            while (isActive) {
                delay(SAVE_INTERVAL_MS)
                if (player.isPlaying) positionSaver.saveCurrent()
            }
        }

        session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .apply { openAppIntent()?.let(::setSessionActivity) }
            // The skip buttons shown on the notification and lock screen.
            .setMediaButtonPreferences(
                listOf(
                    button(CommandButton.ICON_SKIP_BACK_30, Player.COMMAND_SEEK_BACK, "Back 30 s"),
                    button(
                        CommandButton.ICON_SKIP_FORWARD_30,
                        Player.COMMAND_SEEK_FORWARD,
                        "Forward 30 s",
                    ),
                ),
            )
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun button(icon: Int, command: Int, label: String) =
        CommandButton.Builder(icon)
            .setPlayerCommand(command)
            .setDisplayName(label)
            .build()

    // What tapping the notification opens. The app's own screens are not visible from :data.
    private fun openAppIntent(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE)
    }

    // The controller sends IDs only; real URIs are resolved here.
    private val callback = object : MediaSession.Callback {
        // Stop clears the queue and then disconnects, so the service and session can end here.
        // Stopping as soon as the queue empties is too early: Media3 starts the service again.
        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(SleepTimerProtocol.COMMAND_SET, Bundle.EMPTY))
                .add(SessionCommand(SleepTimerProtocol.COMMAND_CANCEL, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                SleepTimerProtocol.COMMAND_SET ->
                    startSleepTimer(args.getInt(SleepTimerProtocol.ARG_MINUTES, 0))
                SleepTimerProtocol.COMMAND_CANCEL -> cancelSleepTimer()
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onDisconnected(session: MediaSession, controller: MediaSession.ControllerInfo) {
            if (session.player.mediaItemCount == 0) stopSelf()
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ) = scope.future { find(mediaItems).mapNotNull { it?.toMediaItem() } }

        // A new queue also has a start, which must not shift when a track has left the library.
        @OptIn(UnstableApi::class)
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ) = scope.future {
            val tracks = find(mediaItems)
            val items = tracks.mapNotNull { it?.toMediaItem() }
            if (startIndex == C.INDEX_UNSET || items.isEmpty()) {
                MediaSession.MediaItemsWithStartPosition(items, C.INDEX_UNSET, C.TIME_UNSET)
            } else {
                val index = startIndexWithoutNulls(tracks, startIndex)
                // If the requested track is gone, its replacement starts where it was left.
                val position = if (tracks.getOrNull(startIndex) != null) {
                    startPositionMs
                } else {
                    tracks.filterNotNull()[index].startPositionMs
                }
                MediaSession.MediaItemsWithStartPosition(items, index, position)
            }
        }

        /** The library's track for each requested item, or null where it has none. */
        private suspend fun find(mediaItems: List<MediaItem>): List<Track?> {
            val ids = mediaItems.map { it.mediaId.toLongOrNull() }
            val byId = library.getTracks(ids.filterNotNull()).associateBy { it.id }
            return ids.map { byId[it] }
        }

        // Play was asked for with nothing loaded: offer the last track where it was left.
        @OptIn(UnstableApi::class)
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ) = scope.future {
            if (isForPlayback) appController.get().reconnect()
            val track = lastPlayed.trackId?.let { library.getTracks(listOf(it)).singleOrNull() }
                ?: throw UnsupportedOperationException("There is nothing to resume")
            MediaSession.MediaItemsWithStartPosition(
                listOf(track.toMediaItem()),
                /* startIndex = */ 0,
                track.startPositionMs,
            )
        }
    }

    /** Starts the timer, replacing a running one. Zero [minutes] means the end of the track. */
    @OptIn(UnstableApi::class) // for pauseAtEndOfMediaItems
    private fun startSleepTimer(minutes: Int) {
        val player = player ?: return
        cancelSleepTimer()
        if (minutes > 0) {
            val duration = minutes * MINUTE_MS
            publishSleepTimer(deadlineMs = System.currentTimeMillis() + duration, atEnd = false)
            sleepJob = scope.launch {
                delay((duration - FADE_MS).coerceAtLeast(0))
                fadeOutAndPause(player)
                sleepJob = null
                publishSleepTimer(deadlineMs = 0, atEnd = false)
            }
        } else {
            // Pauses as the track ends, though it would loop or move on.
            player.pauseAtEndOfMediaItems = true
            publishSleepTimer(deadlineMs = 0, atEnd = true)
        }
    }

    @OptIn(UnstableApi::class)
    private fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        player?.pauseAtEndOfMediaItems = false
        publishSleepTimer(deadlineMs = 0, atEnd = false)
    }

    // Quieter over the last seconds, then paused. The volume is put back either way, so that
    // playing again is not silent.
    private suspend fun fadeOutAndPause(player: Player) {
        try {
            if (player.isPlaying) {
                val steps = (FADE_MS / FADE_STEP_MS).toInt()
                for (step in steps - 1 downTo 0) {
                    player.volume = step / steps.toFloat()
                    delay(FADE_STEP_MS)
                }
                player.pause()
            }
        } finally {
            player.volume = 1f
        }
    }

    private fun publishSleepTimer(deadlineMs: Long, atEnd: Boolean) {
        session?.setSessionExtras(
            Bundle().apply {
                putLong(SleepTimerProtocol.EXTRA_DEADLINE, deadlineMs)
                putBoolean(SleepTimerProtocol.EXTRA_END_OF_TRACK, atEnd)
            },
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private companion object {
        const val SKIP_MS = 30_000L
        const val SAVE_INTERVAL_MS = 5_000L
        const val MINUTE_MS = 60_000L
        const val FADE_MS = 5_000L
        const val FADE_STEP_MS = 100L
    }
}

private fun Track.toMediaItem() = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
    .build()
