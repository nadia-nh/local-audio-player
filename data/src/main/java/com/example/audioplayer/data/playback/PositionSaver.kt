package com.example.audioplayer.data.playback

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Saves positions as playback pauses, seeks and moves between tracks, returns a track to its saved
 * position when the queue moves to it, and remembers which track was last. Writes run in [scope],
 * which outlives the service.
 */
internal class PositionSaver(
    private val player: Player,
    private val library: LibraryRepository,
    private val lastPlayed: LastPlayedStore,
    private val scope: CoroutineScope,
) : Player.Listener {
    // Keeps writes in the order they were made, so an older position never lands last.
    private val writes = Mutex()

    // True while the current track has played to its end, so that leaving it saves 0.
    private var isEnded = false

    override fun onPlaybackStateChanged(playbackState: Int) {
        isEnded = playbackState == Player.STATE_ENDED
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val id = mediaItem?.mediaId?.toLongOrNull() ?: return
        // Moving on by itself, or with next and previous. Play and resumption set their own
        // position, and a looping track starts over.
        val hasMovedAlongQueue = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
        // Queued with the writes, so it reads the position before the new playback saves over it.
        write {
            // A track removed from the library can still be queued; it must not be resumed.
            val track = library.getTracks(listOf(id)).singleOrNull() ?: return@write
            lastPlayed.trackId = id
            if (hasMovedAlongQueue) returnTo(track)
        }
    }

    // Seeking also saves the position again, in case a save from the start got in first.
    private fun returnTo(track: Track) {
        val isStillCurrent = player.currentMediaItem?.mediaId == track.id.toString()
        if (isStillCurrent && track.startPositionMs > 0) player.seekTo(track.startPositionMs)
    }

    @OptIn(UnstableApi::class) // for what PositionInfo holds
    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        when {
            // A finished track starts from the beginning next time.
            reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION -> save(oldPosition.mediaItem, 0)
            oldPosition.mediaItem?.mediaId != newPosition.mediaItem?.mediaId ->
                save(oldPosition.mediaItem, if (isEnded) 0 else oldPosition.positionMs)
            else -> save(newPosition.mediaItem, newPosition.positionMs)
        }
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && !player.isPlaying) {
            if (player.playbackState == Player.STATE_ENDED) {
                save(player.currentMediaItem, 0)
            } else {
                saveCurrent()
            }
        }
    }

    fun saveCurrent() = save(player.currentMediaItem, player.currentPosition)

    private companion object {
        const val TAG = "PositionSaver"
    }

    private fun save(item: MediaItem?, positionMs: Long) {
        val id = item?.mediaId?.toLongOrNull() ?: return
        write { library.savePosition(id, positionMs) }
    }

    // A write that fails, such as when storage is full, is skipped. The next one tries again, and
    // playback goes on: an error here must not end the app, which may be playing with the screen off.
    private fun write(block: suspend () -> Unit) {
        scope.launch {
            writes.withLock {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Could not save the playback position", e)
                }
            }
        }
    }
}
