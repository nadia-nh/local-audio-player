package com.example.audioplayer.library

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.PlaybackState

/** The bar under the library while a track is loaded. Tapping it opens the full player. */
@Composable
fun MiniPlayer(
    playback: PlaybackState,
    /** The loaded track's picture, if it has one. */
    coverPath: String?,
    onTogglePlayPause: () -> Unit,
    onOpen: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.open_player), onClick = onOpen)
                // Clear of the navigation bar, and of a camera cutout in landscape.
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                ),
        ) {
            LinearProgressIndicator(
                progress = {
                    if (playback.durationMs > 0) {
                        playback.positionMs.toFloat() / playback.durationMs
                    } else {
                        0f
                    }
                },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                // The part heard runs on unbroken from the edge, and the rest is easy to tell apart.
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                strokeCap = StrokeCap.Butt,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            val error = playback.error
            val detail = if (error != null) {
                stringResource(errorMessage(error), error)
            } else {
                "${formatTime(playback.positionMs)} / ${formatTime(playback.durationMs)}"
            }
            // Held low in landscape, where the height is scarce: one line, with the time beside
            // the title.
            val isLandscape =
                LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            Row(
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 20.dp,
                    top = if (isLandscape) 4.dp else 8.dp,
                    bottom = if (isLandscape) 4.dp else 8.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(
                    path = coverPath,
                    placeholder = Icons.Filled.MusicNote,
                    modifier = Modifier
                        .size(if (isLandscape) 40.dp else 48.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                if (isLandscape) {
                    Row(
                        modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = playback.title,
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = detail,
                            modifier = Modifier.padding(start = 16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        Text(
                            text = playback.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        stringResource(if (playback.isPlaying) R.string.pause else R.string.play),
                    )
                }
            }
        }
    }
}
