package com.example.audioplayer.library

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.Track

/** The tracks, below [header], which scrolls away with them. */
@Composable
fun TrackList(
    tracks: List<Track>,
    loadedTrackId: Long?,
    listState: LazyListState,
    onPlay: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    header: @Composable () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), state = listState) {
        item(key = "header") { header() }
        items(tracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                isLoaded = track.id == loadedTrackId,
                onPlay = { onPlay(track.id) },
                onEdit = { onEdit(track.id) },
            )
        }
    }
}

/** Tapping plays; the menu button or a long press edits. The loaded track is highlighted. */
@Composable
private fun TrackRow(track: Track, isLoaded: Boolean, onPlay: () -> Unit, onEdit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .background(if (isLoaded) colors.secondaryContainer else Color.Transparent)
            .combinedClickable(
                onLongClickLabel = stringResource(R.string.edit_track),
                onLongClick = onEdit,
                onClick = onPlay,
            )
            .semantics { selected = isLoaded }
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            path = track.artworkPath,
            placeholder = Icons.Filled.MusicNote,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
        )
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = track.title,
                color = if (isLoaded) colors.primary else colors.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatTime(track.durationMs),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            // The space is kept for every row, so rows stay one height. The saved position
            // updates about every 5 s, which is how often this bar moves on the loaded track.
            Box(modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp)) {
                val played = track.playedFraction
                if (played > 0f) {
                    LinearProgressIndicator(
                        progress = { played },
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = colors.outlineVariant,
                        strokeCap = StrokeCap.Butt,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
            }
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.track_options, track.title))
        }
    }
}
