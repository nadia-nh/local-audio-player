package com.example.audioplayer.library

import com.example.audioplayer.domain.Track

/** A tile on the home screen: a folder, or the tracks that were picked on their own. */
data class FolderTile(
    /** Null for the tracks picked on their own, which have no folder. */
    val key: String?,
    val name: String?,
    val trackCount: Int,
    val imagePath: String?,
)

/**
 * A tile for each folder in [tracks], by name, then one for the tracks without a folder. A tile
 * shows the folder's cover image, or else the first picture found in its tracks.
 */
internal fun folderTiles(tracks: List<Track>): List<FolderTile> =
    tracks.groupBy { it.folder?.key }
        .map { (key, inFolder) ->
            FolderTile(
                key = key,
                name = inFolder.first().folder?.name,
                trackCount = inFolder.size,
                imagePath = inFolder.firstNotNullOfOrNull { it.folder?.coverPath }
                    ?: inFolder.firstNotNullOfOrNull { it.artworkPath },
            )
        }
        .sortedWith(
            compareBy<FolderTile> { it.key == null }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.orEmpty() }
                .thenBy { it.key },
        )
