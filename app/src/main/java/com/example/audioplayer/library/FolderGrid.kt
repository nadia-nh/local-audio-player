package com.example.audioplayer.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.Track

/** The folders as square tiles, below [header], which scrolls away with them. */
@Composable
fun FolderGrid(
    folders: List<FolderTile>,
    gridState: LazyGridState,
    onOpen: (String?) -> Unit,
    continueTrack: Track?,
    onContinue: () -> Unit,
    header: @Composable () -> Unit,
) {
    LazyVerticalGrid(
        // Three across on a phone held upright, and more when there is room.
        columns = GridCells.Adaptive(minSize = 110.dp),
        modifier = Modifier.fillMaxSize(),
        state = gridState,
        contentPadding = PaddingValues(start = EdgePadding, end = EdgePadding, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            // The chips pad themselves, and scroll from one edge of the screen to the other.
            Box(Modifier.outset(EdgePadding)) { header() }
        }
        if (continueTrack != null) {
            item(key = "continue", span = { GridItemSpan(maxLineSpan) }) {
                ContinueCard(continueTrack, onContinue, Modifier.padding(top = 4.dp, bottom = 4.dp))
            }
        }
        // A null key, for the tracks without a folder, cannot be an item key.
        items(folders, key = { it.key?.let { key -> "folder:$key" } ?: "single" }) { folder ->
            Tile(folder, onClick = { onOpen(folder.key) })
        }
    }
}

private val EdgePadding = 8.dp

// Widens an element by [by] on each side, past the padding of its parent.
private fun Modifier.outset(by: Dp) = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val width = constraints.maxWidth + 2 * extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(-extra, 0) }
}

/** The picture, with the number of tracks in its corner, and the name below. */
@Composable
private fun Tile(folder: FolderTile, onClick: () -> Unit) {
    val name = if (folder.key == null) {
        stringResource(R.string.other_files)
    } else {
        folder.name.orEmpty()
    }
    val count = pluralStringResource(R.plurals.track_count, folder.trackCount, folder.trackCount)
    Column(modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)) {
        Box {
            Artwork(
                path = folder.imagePath,
                placeholder = if (folder.key == null) Icons.Filled.AudioFile else Icons.Filled.Folder,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    // The bare number would mean little to a screen reader.
                    .clearAndSetSemantics { contentDescription = count },
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = folder.trackCount.toString(),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Text(
            text = name,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
