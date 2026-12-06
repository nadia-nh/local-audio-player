package com.example.audioplayer.data.playback

import android.app.PendingIntent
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
import com.example.audioplayer.data.di.ApplicationScope
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.Track
import com.example.audioplayer.domain.startIndexWithoutNulls
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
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
    }
}

private fun Track.toMediaItem() = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
    .build()
