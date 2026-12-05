package com.example.audioplayer.library

import com.example.audioplayer.domain.Track
import com.example.audioplayer.domain.TrackFolder
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderTilesTest {

    private fun track(id: Long, folder: TrackFolder? = null, artworkPath: String? = null) =
        Track(id, "content://$id", "$id", 0, 0, folder, artworkPath)

    @Test
    fun foldersComeByNameAndSingleFilesLast() {
        val b = TrackFolder("1", "beta")
        val a = TrackFolder("2", "Alpha")

        val tiles = folderTiles(listOf(track(1), track(2, b), track(3, a), track(4, b)))

        assertEquals(listOf("Alpha", "beta", null), tiles.map { it.name })
        assertEquals(listOf(1, 2, 1), tiles.map { it.trackCount })
    }

    @Test
    fun foldersWithTheSameNameStaySeparate() {
        val first = TrackFolder("1", "Disc")
        val second = TrackFolder("2", "Disc")

        val tiles = folderTiles(listOf(track(1, second), track(2, first)))

        assertEquals(listOf("1", "2"), tiles.map { it.key })
    }

    @Test
    fun theFolderCoverComesBeforeATracksPicture() {
        val covered = TrackFolder("1", "a", coverPath = "/cover")
        val bare = TrackFolder("2", "b")

        val tiles = folderTiles(
            listOf(
                track(1, covered, artworkPath = "/art"),
                track(2, bare),
                track(3, bare, artworkPath = "/second"),
                track(4),
            ),
        )

        assertEquals(listOf("/cover", "/second", null), tiles.map { it.imagePath })
    }

    @Test
    fun noTracksMeansNoTiles() {
        assertEquals(emptyList<FolderTile>(), folderTiles(emptyList()))
    }
}
