package com.example.audioplayer.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.Track

/** The last track, with where it was left. Tapping it carries on from there. */
@Composable
fun ContinueCard(track: Track, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val folder = track.folder?.name ?: stringResource(R.string.other_files)
    val left = formatTime(track.durationMs - track.startPositionMs)
    Surface(
        onClick = onContinue,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.secondaryContainer,
    ) {
        Column {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(
                    path = track.coverPath,
                    placeholder = Icons.Filled.MusicNote,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        text = stringResource(R.string.continue_listening),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.continue_detail, folder, left),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(color = colors.primary, shape = CircleShape) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        // The whole card is the button; this is its picture.
                        contentDescription = null,
                        modifier = Modifier.padding(10.dp).size(28.dp),
                        tint = colors.onPrimary,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { track.playedFraction },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                trackColor = colors.onSecondaryContainer.copy(alpha = 0.2f),
                strokeCap = StrokeCap.Butt,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}
