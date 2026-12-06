package com.example.audioplayer.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.PlaybackState
import com.example.audioplayer.domain.Track
import kotlin.math.abs
import kotlinx.coroutines.delay

// How close the player's position must be to where a seek was dropped to count as arrived, and
// how long to wait for it before following the player again.
private const val SEEK_ARRIVED_MS = 1_500L
private const val SEEK_WAIT_MS = 1_000L

private val MaxCover = 320.dp
private val MinCover = 120.dp

// The room the title, the seek bar and the controls need, with the padding around them.
private val ControlsAndTitle = 340.dp

/** The full player: picture, seek bar, skips, play or pause, stop and loop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playback: PlaybackState,
    /** The track [playback] is about, for its picture and folder. */
    track: Track?,
    onAction: (LibraryAction) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.now_playing)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.close))
                    }
                },
                actions = {
                    SleepTimerMenu(
                        status = playback.sleepTimer,
                        onSelect = { onAction(LibraryAction.SetSleepTimer(it)) },
                    )
                    SpeedMenu(
                        speed = playback.speed,
                        onSelect = { onAction(LibraryAction.SetSpeed(it)) },
                    )
                },
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding)) {
            // Named here, as the column inside cannot reach the box's own values.
            val width = maxWidth
            val height = maxHeight
            // The title takes the space above, so the controls sit low, within reach. Scrolls,
            // so that nothing is cut off in landscape or with large text.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Evens out the space on both sides of the title.
                Box(Modifier)
                // The picture takes what is left once the controls have their room. It is left
                // out when that is too little, as in landscape.
                val coverSize = minOf(MaxCover, width - 48.dp, height - ControlsAndTitle)
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (coverSize >= MinCover) {
                        Artwork(
                            path = track?.coverPath,
                            placeholder = Icons.Filled.MusicNote,
                            modifier = Modifier.size(coverSize).clip(RoundedCornerShape(16.dp)),
                        )
                    }
                    Text(
                        text = playback.title,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    track?.folder?.name?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    playback.error?.let {
                        Text(
                            text = stringResource(errorMessage(it), it),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    SeekBar(
                        positionMs = playback.positionMs,
                        durationMs = playback.durationMs,
                        onSeek = { onAction(LibraryAction.Seek(it)) },
                    )
                    Controls(playback, onAction, onClose)
                }
            }
        }
    }
}

/** Loop, back 30 s, play or pause, forward 30 s and stop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Controls(
    playback: PlaybackState,
    onAction: (LibraryAction) -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledIconToggleButton(
            checked = playback.isLooping,
            onCheckedChange = { onAction(LibraryAction.ToggleLoop) },
            // Plain while off; filled while on.
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                Icons.Filled.RepeatOne,
                stringResource(if (playback.isLooping) R.string.loop_on else R.string.loop_off),
            )
        }
        IconButton(
            onClick = { onAction(LibraryAction.SkipBack) },
            modifier = Modifier.size(56.dp),
        ) {
            Icon(Icons.Filled.Replay30, stringResource(R.string.skip_back), Modifier.size(36.dp))
        }
        FilledIconButton(
            onClick = { onAction(LibraryAction.TogglePlayPause) },
            modifier = Modifier.size(96.dp),
        ) {
            Icon(
                if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                stringResource(if (playback.isPlaying) R.string.pause else R.string.play),
                Modifier.size(56.dp),
            )
        }
        IconButton(
            onClick = { onAction(LibraryAction.SkipForward) },
            modifier = Modifier.size(56.dp),
        ) {
            Icon(Icons.Filled.Forward30, stringResource(R.string.skip_forward), Modifier.size(36.dp))
        }
        IconButton(
            onClick = {
                onAction(LibraryAction.Stop)
                onClose()
            },
        ) {
            Icon(Icons.Filled.Stop, stringResource(R.string.stop))
        }
    }
}

/**
 * Follows the player, except while being dragged. Seeks when the drag ends, and then stays where
 * it was dropped until the player has got there, so that it doesn't jump back for a moment.
 */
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
    var seekedTo by remember(slider) { mutableStateOf<Long?>(null) }
    LaunchedEffect(slider, positionMs, isDragging, seekedTo) {
        val target = seekedTo
        when {
            isDragging -> Unit
            target == null -> slider.value = positionMs.toFloat()
            // Arrived: follow the player again.
            abs(positionMs - target) <= SEEK_ARRIVED_MS -> seekedTo = null
        }
    }
    // A seek that never arrives, such as one that failed, is given up on.
    LaunchedEffect(seekedTo) {
        if (seekedTo != null) {
            delay(SEEK_WAIT_MS)
            seekedTo = null
        }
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
                val target = slider.value.toLong()
                onSeek(target)
                seekedTo = target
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
