package com.example.audioplayer.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.PlaybackState

/** The bar under the library while a track is loaded. Tapping it opens the full player. */
@Composable
fun MiniPlayer(
    playback: PlaybackState,
    onTogglePlayPause: () -> Unit,
    onOpen: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.open_player), onClick = onOpen)
                .navigationBarsPadding(),
        ) {
            LinearProgressIndicator(
                progress = {
                    if (playback.durationMs > 0) {
                        playback.positionMs.toFloat() / playback.durationMs
                    } else {
                        0f
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(playback.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val error = playback.error
                    Text(
                        text = if (error != null) {
                            stringResource(R.string.playback_error, error)
                        } else {
                            "${formatTime(playback.positionMs)} / ${formatTime(playback.durationMs)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = onTogglePlayPause) {
                    Text(stringResource(if (playback.isPlaying) R.string.pause else R.string.play))
                }
            }
        }
    }
}
