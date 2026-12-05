package com.example.audioplayer.data.playback

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.example.audioplayer.domain.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Saves positions as playback pauses, seeks and moves between tracks, and remembers which track
 * was last. Writes run in [scope], which outlives the service.
 */
internal class PositionSaver(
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
        write {
            // A track removed from the library can still be queued; it must not be resumed.
            if (library.getTracks(listOf(id)).isNotEmpty()) lastPlayed.trackId = id
        }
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
                saveCurrent(player)
            }
        }
    }

    fun saveCurrent(player: Player) = save(player.currentMediaItem, player.currentPosition)

    private fun save(item: MediaItem?, positionMs: Long) {
        val id = item?.mediaId?.toLongOrNull() ?: return
        write { library.savePosition(id, positionMs) }
    }

    private fun write(block: suspend () -> Unit) {
        scope.launch { writes.withLock { block() } }
    }
}
