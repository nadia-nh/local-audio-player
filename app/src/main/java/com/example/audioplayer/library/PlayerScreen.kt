package com.example.audioplayer.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.PlaybackState

/** The full player: seek bar, skips, play or pause, stop and loop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playback: PlaybackState,
    onAction: (LibraryAction) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.now_playing)) },
                actions = {
                    TextButton(onClick = onClose) { Text(stringResource(R.string.close)) }
                },
            )
        },
    ) { innerPadding ->
        // Scrolls, so that nothing is cut off in landscape or with large text.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = playback.title,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            SeekBar(
                positionMs = playback.positionMs,
                durationMs = playback.durationMs,
                onSeek = { onAction(LibraryAction.Seek(it)) },
            )
            TransportButtons(playback.isPlaying, onAction)
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        onAction(LibraryAction.Stop)
                        onClose()
                    },
                ) { Text(stringResource(R.string.stop)) }
                FilterChip(
                    selected = playback.isLooping,
                    onClick = { onAction(LibraryAction.ToggleLoop) },
                    label = {
                        Text(
                            stringResource(
                                if (playback.isLooping) R.string.loop_on else R.string.loop_off,
                            ),
                        )
                    },
                )
            }
            playback.error?.let {
                Text(
                    text = stringResource(errorMessage(it), it),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TransportButtons(isPlaying: Boolean, onAction: (LibraryAction) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { onAction(LibraryAction.SkipBack) }) {
            Text(stringResource(R.string.skip_back))
        }
        Button(onClick = { onAction(LibraryAction.TogglePlayPause) }) {
            Text(stringResource(if (isPlaying) R.string.pause else R.string.play))
        }
        TextButton(onClick = { onAction(LibraryAction.SkipForward) }) {
            Text(stringResource(R.string.skip_forward))
        }
    }
}

/** Follows the player, except while being dragged. Seeks when the drag ends. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit) {
    // A SliderState's range is fixed, so each duration needs its own.
    val slider = remember(durationMs) {
        SliderState(
            value = positionMs.toFloat(),
            trackRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
        )
    }
    var isDragging by remember(slider) { mutableStateOf(false) }
    LaunchedEffect(slider, positionMs, isDragging) {
        if (!isDragging) slider.value = positionMs.toFloat()
    }

    Column {
        Slider(
            state = slider,
            onValueChange = {
                isDragging = true
                slider.value = it
            },
            enabled = durationMs > 0,
            onValueChangeFinished = {
                onSeek(slider.value.toLong())
                isDragging = false
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatTime(slider.value.toLong()))
            Text(formatTime(durationMs))
        }
    }
}
