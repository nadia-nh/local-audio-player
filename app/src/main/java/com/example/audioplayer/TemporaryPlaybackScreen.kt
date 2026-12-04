package com.example.audioplayer

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.PlaybackController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Temporary, to try the controller until the real screens arrive in steps 9 and 11. */
@Composable
fun TemporaryPlaybackScreen(
    library: LibraryRepository,
    player: PlaybackController,
    modifier: Modifier = Modifier,
) {
    val state by player.state.collectAsState()
    val scope = rememberCoroutineScope()
    var dragPositionMs by remember { mutableStateOf<Float?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            library.import(listOf(uri.toString()))
            val tracks = library.observeTracks(CategoryFilter.All).first()
            player.play(tracks, tracks.indexOfFirst { it.uri == uri.toString() })
        }
    }

    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Button(onClick = { picker.launch(arrayOf("audio/*")) }) {
            Text("Pick and play a file")
        }
        Text(state.title)
        Text(if (state.isPlaying) "Playing" else "Not playing")

        val positionMs = dragPositionMs ?: state.positionMs.toFloat()
        Text("${formatTime(positionMs.toLong())} / ${formatTime(state.durationMs)}")
        Slider(
            value = positionMs,
            onValueChange = { dragPositionMs = it },
            onValueChangeFinished = {
                dragPositionMs?.let { player.seekTo(it.toLong()) }
                dragPositionMs = null
            },
            valueRange = 0f..state.durationMs.toFloat(),
            enabled = state.durationMs > 0,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = player::togglePlayPause, enabled = state.trackId != null) {
                Text(if (state.isPlaying) "Pause" else "Play")
            }
            Button(onClick = player::stop, enabled = state.trackId != null) {
                Text("Stop")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = player::skipBack, enabled = state.trackId != null) {
                Text("-30 s")
            }
            Button(onClick = player::skipForward, enabled = state.trackId != null) {
                Text("+30 s")
            }
            Button(onClick = player::toggleLoop) {
                Text(if (state.isLooping) "Loop: on" else "Loop: off")
            }
        }
        state.error?.let { Text(it) }
    }
}

private fun formatTime(ms: Long): String = DateUtils.formatElapsedTime(ms / 1000)
