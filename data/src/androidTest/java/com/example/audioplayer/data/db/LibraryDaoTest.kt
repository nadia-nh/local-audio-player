package com.example.audioplayer.data.db

import android.database.SQLException
import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryDaoTest {

    private val database = Room
        .inMemoryDatabaseBuilder<AudioDatabase>(
            InstrumentationRegistry.getInstrumentation().targetContext,
        )
        .setDriver(AndroidSQLiteDriver())
        .build()
    private val tracks = database.trackDao()
    private val categories = database.categoryDao()

    @After
    fun close() = database.close()

    private fun track(title: String) = TrackEntity(
        uri = "content://$title",
        fileName = "$title.mp3",
        sizeBytes = 100,
        title = title,
        durationMs = 1_000,
    )

    private suspend fun add(vararg titles: String) =
        titles.forEach { tracks.addOrRelink(track(it)) }

    private suspend fun allTracks() = tracks.observeAll().first()

    private suspend fun linkCount(): Long = database.useReaderConnection { connection ->
        connection.usePrepared("SELECT COUNT(*) FROM track_category") { statement ->
            statement.step()
            statement.getLong(0)
        }
    }

    @Test
    fun tracksAreListedByTitleIgnoringCase() = runTest {
        add("b", "C", "a")

        assertEquals(listOf("a", "b", "C"), allTracks().map { it.title })
    }

    @Test
    fun insertingAKnownUriKeepsTheStoredTrack() = runTest {
        add("a")
        val stored = allTracks().single()
        tracks.savePosition(stored.id, 500)

        add("a", "b")

        assertEquals(listOf("a", "b"), allTracks().map { it.title })
        assertEquals(stored.copy(positionMs = 500), allTracks().first())
    }

    @Test
    fun theSameNameAndSizeUnderANewUriMovesTheTrackThere() = runTest {
        add("a")
        val stored = allTracks().single()
        tracks.savePosition(stored.id, 500)
        val talks = categories.insert(CategoryEntity(name = "Talks"))
        categories.setForTrack(stored.id, setOf(talks))

        tracks.addOrRelink(track("a").copy(uri = "content://elsewhere/a", title = "other"))

        val moved = stored.copy(uri = "content://elsewhere/a", positionMs = 500)
        assertEquals(listOf(moved), tracks.observeInCategory(talks).first())
        assertEquals(listOf(moved), allTracks())
    }

    @Test
    fun aDifferentSizeIsADifferentTrack() = runTest {
        add("a")

        tracks.addOrRelink(track("a").copy(uri = "content://elsewhere/a", sizeBytes = 101))

        assertEquals(2, allTracks().size)
    }

    @Test
    fun unknownSizesNeverMatch() = runTest {
        tracks.addOrRelink(track("a").copy(sizeBytes = null))
        tracks.addOrRelink(track("a").copy(uri = "content://elsewhere/a", sizeBytes = null))

        assertEquals(2, allTracks().size)
    }

    @Test
    fun importingAgainTakesTheNewFolderAndArtwork() = runTest {
        add("a")
        val stored = allTracks().single()

        val inFolder = track("a").copy(
            folderKey = "folder",
            folderName = "Course",
            folderCoverPath = "/cover",
            artworkPath = "/art",
        )
        tracks.addOrRelink(inFolder)

        assertEquals(listOf(inFolder.copy(id = stored.id)), allTracks())
    }

    @Test
    fun aFilePickedOnItsOwnStaysInItsFolder() = runTest {
        tracks.addOrRelink(track("a").copy(folderKey = "folder", folderName = "Course"))

        tracks.addOrRelink(track("a").copy(uri = "content://picked/a"))

        val moved = allTracks().single()
        assertEquals("content://picked/a", moved.uri)
        assertEquals("folder", moved.folderKey)
        assertEquals("Course", moved.folderName)
    }

    @Test
    fun imagePathsAreThoseStillInUse() = runTest {
        tracks.addOrRelink(track("a").copy(folderKey = "f", folderCoverPath = "/cover"))
        tracks.addOrRelink(track("b").copy(artworkPath = "/art"))
        tracks.addOrRelink(track("c").copy(artworkPath = "/art"))

        assertEquals(setOf("/cover", "/art"), tracks.imagePaths().toSet())

        tracks.delete(allTracks().first().id)

        assertEquals(listOf("/art"), tracks.imagePaths())
    }

    @Test
    fun getReturnsOnlyTheRequestedTracksThatExist() = runTest {
        add("a", "b")
        val b = allTracks().last()

        assertEquals(listOf(b), tracks.get(listOf(b.id, 999)))
    }

    @Test
    fun filtersSplitTracksByCategory() = runTest {
        add("a", "b")
        val (a, b) = allTracks()
        val talks = categories.insert(CategoryEntity(name = "Talks"))

        categories.setForTrack(a.id, setOf(talks))

        assertEquals(listOf(a), tracks.observeInCategory(talks).first())
        assertEquals(listOf(b), tracks.observeUncategorized().first())
    }

    @Test
    fun deletingACategoryKeepsItsTracks() = runTest {
        add("a")
        val a = allTracks().single()
        val talks = categories.insert(CategoryEntity(name = "Talks"))
        categories.setForTrack(a.id, setOf(talks))

        categories.delete(talks)

        assertEquals(listOf(a), allTracks())
        assertEquals(listOf(a), tracks.observeUncategorized().first())
        assertEquals(0L, linkCount())
    }

    @Test
    fun deletingATrackKeepsItsCategories() = runTest {
        add("a")
        val a = allTracks().single()
        val talks = categories.insert(CategoryEntity(name = "Talks"))
        categories.setForTrack(a.id, setOf(talks))

        tracks.delete(a.id)

        assertEquals(listOf("Talks"), categories.observeAll().first().map { it.name })
        assertEquals(0L, linkCount())
    }

    @Test
    fun aFailedAssignmentKeepsTheOldOne() = runTest {
        add("a")
        val a = allTracks().single()
        val talks = categories.insert(CategoryEntity(name = "Talks"))
        categories.setForTrack(a.id, setOf(talks))

        val failure = runCatching { categories.setForTrack(a.id, setOf(999)) }

        assertTrue(failure.exceptionOrNull() is SQLException)
        assertEquals(listOf(a), tracks.observeInCategory(talks).first())
    }

    @Test
    fun aTracksCategoriesCanBeRead() = runTest {
        add("a", "b")
        val (a, b) = allTracks()
        val talks = categories.insert(CategoryEntity(name = "Talks"))
        val music = categories.insert(CategoryEntity(name = "Music"))

        categories.setForTrack(a.id, setOf(talks, music))

        assertEquals(setOf(talks, music), categories.idsForTrack(a.id).toSet())
        assertEquals(emptyList<Long>(), categories.idsForTrack(b.id))
    }

    @Test
    fun addingSaysWhetherTheFileWasNew() = runTest {
        assertEquals(true, tracks.addOrRelink(track("a")))
        assertEquals(false, tracks.addOrRelink(track("a")))
        // The same name and size under a new URI is the same file.
        assertEquals(false, tracks.addOrRelink(track("a").copy(uri = "content://moved")))
        assertEquals(1, allTracks().size)
    }

    @Test
    fun allLinksCanBeObserved() = runTest {
        add("a", "b")
        val (a, b) = allTracks()
        val talks = categories.insert(CategoryEntity(name = "Talks"))
        val music = categories.insert(CategoryEntity(name = "Music"))
        categories.setForTrack(a.id, setOf(talks, music))
        categories.setForTrack(b.id, setOf(music))

        val links = categories.observeLinks().first()

        assertEquals(
            setOf(
                TrackCategoryEntity(a.id, talks),
                TrackCategoryEntity(a.id, music),
                TrackCategoryEntity(b.id, music),
            ),
            links.toSet(),
        )
    }

    @Test
    fun categoriesCanBeRenamed() = runTest {
        val id = categories.insert(CategoryEntity(name = "Talks"))

        categories.rename(id, "Lectures")

        assertEquals(listOf(CategoryEntity(id, "Lectures")), categories.observeAll().first())
    }
}
