package com.example.audioplayer.library

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.audioplayer.domain.PlaybackState

/** Temporary, so that playback can be controlled until step 11 builds the player. */
@Composable
fun TemporaryPlayerControls(playback: PlaybackState, onAction: (LibraryAction) -> Unit) {
    var dragPositionMs by remember { mutableStateOf<Float?>(null) }
    val positionMs = dragPositionMs ?: playback.positionMs.toFloat()

    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(playback.title, maxLines = 1)
            Text("${formatTime(positionMs.toLong())} / ${formatTime(playback.durationMs)}")
            Slider(
                value = positionMs,
                onValueChange = { dragPositionMs = it },
                onValueChangeFinished = {
                    dragPositionMs?.let { onAction(LibraryAction.Seek(it.toLong())) }
                    dragPositionMs = null
                },
                valueRange = 0f..playback.durationMs.toFloat(),
                enabled = playback.durationMs > 0,
            )
            Row(horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = { onAction(LibraryAction.SkipBack) }) { Text("-30 s") }
                TextButton(onClick = { onAction(LibraryAction.TogglePlayPause) }) {
                    Text(if (playback.isPlaying) "Pause" else "Play")
                }
                TextButton(onClick = { onAction(LibraryAction.SkipForward) }) { Text("+30 s") }
                TextButton(onClick = { onAction(LibraryAction.Stop) }) { Text("Stop") }
                TextButton(onClick = { onAction(LibraryAction.ToggleLoop) }) {
                    Text(if (playback.isLooping) "Loop on" else "Loop off")
                }
            }
            playback.error?.let { Text(it) }
        }
    }
}

fun formatTime(ms: Long): String = DateUtils.formatElapsedTime(ms / 1000)
