package com.example.audioplayer.library

import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.FakeLibraryRepository
import com.example.audioplayer.domain.FakePlaybackController
import com.example.audioplayer.domain.ImportProgress
import com.example.audioplayer.domain.ImportResult
import com.example.audioplayer.domain.LibraryRepository
import com.example.audioplayer.domain.SleepTimer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val library = FakeLibraryRepository()
    private val player = FakePlaybackController()

    @Before
    fun setMain() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun resetMain() = Dispatchers.resetMain()

    /** A ViewModel whose state is being observed, as it is while the screen is shown. */
    private fun TestScope.observedViewModel(): LibraryViewModel {
        val viewModel = LibraryViewModel(library, player)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        return viewModel
    }

    private val LibraryViewModel.titles get() = uiState.value.tracks.map { it.title }

    /** Imports a, b and c, and puts a and c in one category. */
    private suspend fun fillLibrary(): CategoryFilter.One {
        library.import(listOf("content://a", "content://b", "content://c"))
        library.createCategory("Talks")
        val category = library.observeCategories().first().single()
        val (a, _, c) = library.observeTracks(CategoryFilter.All).first()
        library.setCategories(a.id, setOf(category.id))
        library.setCategories(c.id, setOf(category.id))
        return CategoryFilter.One(category.id)
    }

    @Test
    fun isLoadingUntilTheLibraryHasBeenRead() = runTest {
        assertTrue(LibraryViewModel(library, player).uiState.value.isLoading)

        val state = observedViewModel().uiState.value

        assertEquals(LibraryUiState(isLoading = false), state)
    }

    @Test
    fun importedFilesAndFoldersAppearInTheList() = runTest {
        val viewModel = observedViewModel()
        library.folders["content://folder"] = listOf("content://folder/b")

        viewModel.onAction(LibraryAction.Import(listOf("content://a")))
        viewModel.onAction(LibraryAction.ImportFolder("content://folder"))

        assertEquals(listOf("a", "b"), viewModel.titles)
    }

    /** Imports a on its own, and b and c from a folder. */
    private suspend fun fillFolders() {
        library.import(listOf("content://a"))
        library.folders["content://course"] = listOf("content://course/b", "content://course/c")
        library.importFolder("content://course")
    }

    private val LibraryViewModel.tiles
        get() = uiState.value.folders.map { it.name to it.trackCount }

    @Test
    fun aTickOfThePlayerLeavesTheLibraryAsItWas() = runTest {
        library.importedDurationMs = 60_000
        fillFolders()
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.PlayTrack(viewModel.uiState.value.tracks.first().id))
        val before = viewModel.uiState.value

        player.seekTo(30_000)

        val after = viewModel.uiState.value
        assertEquals(30_000, after.playback.positionMs)
        // The same lists, not equal ones: worked out again, they would redraw the screen.
        assertSame(before.tracks, after.tracks)
        assertSame(before.folders, after.folders)
        assertSame(before.categories, after.categories)
        assertSame(before.counts, after.counts)
    }

    @Test
    fun theHomeScreenHasATileForEachFolder() = runTest {
        fillFolders()
        val viewModel = observedViewModel()

        assertEquals(listOf("course" to 2, null to 1), viewModel.tiles)
        assertNull(viewModel.uiState.value.openFolder)
    }

    @Test
    fun anOpenFolderShowsAndQueuesOnlyItsTracks() = runTest {
        fillFolders()
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.OpenFolder("content://course"))

        assertEquals(OpenFolder("content://course", "course"), viewModel.uiState.value.openFolder)
        assertEquals(listOf("b", "c"), viewModel.titles)

        viewModel.onAction(LibraryAction.PlayTrack(viewModel.uiState.value.tracks.last().id))

        assertEquals(listOf("b", "c"), player.queue.map { it.title })

        viewModel.onAction(LibraryAction.CloseFolder)

        assertNull(viewModel.uiState.value.openFolder)
        assertEquals(listOf("a", "b", "c"), viewModel.titles)
    }

    /** Leaves b, in the course folder, half played and the last one played. */
    private suspend fun leaveBHalfPlayed() {
        library.importedDurationMs = 60_000
        fillFolders()
        val b = library.observeTracks(CategoryFilter.All).first()[1]
        library.savePosition(b.id, 30_000)
        library.lastPlayedId = b.id
    }

    @Test
    fun aPartlyPlayedLastTrackIsOfferedOnTheHomeScreen() = runTest {
        leaveBHalfPlayed()
        val viewModel = observedViewModel()

        assertEquals("b", viewModel.uiState.value.continueTrack?.title)
    }

    @Test
    fun nothingIsOfferedForATrackThatWasNotLeftPartWay() = runTest {
        leaveBHalfPlayed()
        val b = library.observeTracks(CategoryFilter.All).first()[1]
        library.savePosition(b.id, 0)

        assertNull(observedViewModel().uiState.value.continueTrack)
    }

    @Test
    fun nothingIsOfferedWhileATrackIsLoadedOrInAFolderOrFiltered() = runTest {
        leaveBHalfPlayed()
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.OpenFolder("content://course"))
        assertNull(viewModel.uiState.value.continueTrack)

        viewModel.onAction(LibraryAction.CloseFolder)
        viewModel.onAction(LibraryAction.SelectFilter(CategoryFilter.Uncategorized))
        assertNull(viewModel.uiState.value.continueTrack)

        viewModel.onAction(LibraryAction.SelectFilter(CategoryFilter.All))
        assertEquals("b", viewModel.uiState.value.continueTrack?.title)

        player.play(viewModel.uiState.value.tracks, 0)
        assertNull(viewModel.uiState.value.continueTrack)
    }

    @Test
    fun continuingPlaysTheLastTrackWithItsFolderQueued() = runTest {
        leaveBHalfPlayed()
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.ContinueListening)

        assertEquals(listOf("b", "c"), player.queue.map { it.title })
        assertEquals("b", viewModel.uiState.value.playback.title)
        assertEquals(30_000L, viewModel.uiState.value.playback.positionMs)
    }

    @Test
    fun theChipsCountTheLibraryOrTheOpenFolder() = runTest {
        fillFolders()
        library.createCategory("Talks")
        val talks = CategoryFilter.One(library.observeCategories().first().single().id)
        val b = library.observeTracks(CategoryFilter.All).first()[1]
        library.setCategories(b.id, setOf(talks.id))
        val viewModel = observedViewModel()

        val home = viewModel.uiState.value.counts
        assertEquals(listOf(3, 2, 1), listOf(home[CategoryFilter.All], home[CategoryFilter.Uncategorized], home[talks]))

        viewModel.onAction(LibraryAction.OpenFolder("content://course"))

        val folder = viewModel.uiState.value.counts
        assertEquals(listOf(2, 1, 1), listOf(folder[CategoryFilter.All], folder[CategoryFilter.Uncategorized], folder[talks]))

        // The counts follow the library, not the selected filter.
        viewModel.onAction(LibraryAction.SelectFilter(talks))
        assertEquals(2, viewModel.uiState.value.counts[CategoryFilter.All])
        viewModel.onAction(LibraryAction.SetTrackCategories(b.id, emptySet()))
        assertEquals(0, viewModel.uiState.value.counts[talks])
    }

    @Test
    fun anImportShowsItsResultUntilTheScreenHasShownIt() = runTest {
        library.unreadable += "content://bad"
        library.import(listOf("content://a"))
        val viewModel = observedViewModel()

        viewModel.onAction(
            LibraryAction.Import(listOf("content://a", "content://b", "content://bad")),
        )

        assertEquals(
            ImportResult(added = 1, alreadyThere = 1, skipped = 1),
            viewModel.uiState.value.importResult,
        )
        assertNull(viewModel.uiState.value.importProgress)

        viewModel.onAction(LibraryAction.ImportResultShown)

        assertNull(viewModel.uiState.value.importResult)
    }

    @Test
    fun anImportThatFailsIsReportedAndAnotherCanStart() = runTest {
        var failures = 1
        val flaky = object : LibraryRepository by library {
            override suspend fun import(
                uris: List<String>,
                onProgress: (ImportProgress) -> Unit,
            ): ImportResult {
                if (failures-- > 0) throw IllegalStateException("The disk is full")
                return library.import(uris, onProgress)
            }
        }
        val viewModel = LibraryViewModel(flaky, player)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onAction(LibraryAction.Import(listOf("content://a")))

        assertEquals(ImportResult(failed = true), viewModel.uiState.value.importResult)
        assertNull(viewModel.uiState.value.importProgress)

        viewModel.onAction(LibraryAction.Import(listOf("content://a")))

        assertEquals(1, viewModel.uiState.value.importResult?.added)
    }

    @Test
    fun onlyOneImportRunsAtATime() = runTest {
        val gate = CompletableDeferred<Unit>()
        library.importGate = gate
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.Import(listOf("content://a")))
        assertEquals(ImportProgress(0, 0), viewModel.uiState.value.importProgress)

        // Ignored, not queued.
        viewModel.onAction(LibraryAction.Import(listOf("content://b")))
        gate.complete(Unit)

        assertEquals(listOf("a"), viewModel.titles)
        assertNull(viewModel.uiState.value.importProgress)
        assertEquals(1, viewModel.uiState.value.importResult?.added)
    }

    @Test
    fun theChosenSpeedIsInThePlaybackState() = runTest {
        val viewModel = observedViewModel()
        assertEquals(1f, viewModel.uiState.value.playback.speed, 0f)

        viewModel.onAction(LibraryAction.SetSpeed(1.5f))

        assertEquals(1.5f, viewModel.uiState.value.playback.speed, 0f)
    }

    @Test
    fun aSleepTimerIsStartedAndTurnedOff() = runTest {
        val viewModel = observedViewModel()
        assertNull(viewModel.uiState.value.playback.sleepTimer)

        viewModel.onAction(LibraryAction.SetSleepTimer(SleepTimer.After(30)))
        assertEquals(30 * 60_000L, viewModel.uiState.value.playback.sleepTimer?.remainingMs)

        viewModel.onAction(LibraryAction.SetSleepTimer(null))
        assertNull(viewModel.uiState.value.playback.sleepTimer)
    }

    @Test
    fun theLoadedTrackIsInTheStateForItsPicture() = runTest {
        fillFolders()
        val viewModel = observedViewModel()
        assertNull(viewModel.uiState.value.playingTrack)

        viewModel.onAction(LibraryAction.OpenFolder("content://course"))
        viewModel.onAction(LibraryAction.PlayTrack(viewModel.uiState.value.tracks.last().id))

        assertEquals("c", viewModel.uiState.value.playingTrack?.title)
        assertEquals("course", viewModel.uiState.value.playingTrack?.folder?.name)

        // It stays when the track is no longer listed, and goes when playback stops.
        library.createCategory("Talks")
        val talks = library.observeCategories().first().single()
        viewModel.onAction(LibraryAction.SelectFilter(CategoryFilter.One(talks.id)))
        assertEquals("c", viewModel.uiState.value.playingTrack?.title)

        viewModel.onAction(LibraryAction.Stop)

        assertNull(viewModel.uiState.value.playingTrack)
    }

    @Test
    fun theTracksPickedOnTheirOwnOpenLikeAFolder() = runTest {
        fillFolders()
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.OpenFolder(null))

        assertEquals(OpenFolder(null, null), viewModel.uiState.value.openFolder)
        assertEquals(listOf("a"), viewModel.titles)
    }

    @Test
    fun aFilterNarrowsTheTilesAndTheOpenFolder() = runTest {
        fillFolders()
        library.createCategory("Talks")
        val talks = library.observeCategories().first().single()
        val b = library.observeTracks(CategoryFilter.All).first()[1]
        library.setCategories(b.id, setOf(talks.id))
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.SelectFilter(CategoryFilter.One(talks.id)))

        assertEquals(listOf("course" to 1), viewModel.tiles)

        viewModel.onAction(LibraryAction.OpenFolder("content://course"))
        assertEquals(listOf("b"), viewModel.titles)

        // The folder stays open, with its name, when nothing in it matches.
        viewModel.onAction(LibraryAction.SetTrackCategories(b.id, emptySet()))

        assertEquals("course", viewModel.uiState.value.openFolder?.name)
        assertEquals(emptyList<String>(), viewModel.titles)
    }

    @Test
    fun selectingAFilterShowsItsTracks() = runTest {
        val talks = fillLibrary()
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.SelectFilter(talks))

        assertEquals(talks, viewModel.uiState.value.filter)
        assertEquals(listOf("a", "c"), viewModel.titles)

        viewModel.onAction(LibraryAction.SelectFilter(CategoryFilter.Uncategorized))

        assertEquals(listOf("b"), viewModel.titles)
    }

    @Test
    fun playingATrackQueuesTheVisibleList() = runTest {
        val talks = fillLibrary()
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.SelectFilter(talks))
        val c = viewModel.uiState.value.tracks.last()

        viewModel.onAction(LibraryAction.PlayTrack(c.id))

        assertEquals(listOf("a", "c"), player.queue.map { it.title })
        assertEquals(c.id, viewModel.uiState.value.playback.trackId)
    }

    @Test
    fun playingATrackThatIsNotShownDoesNothing() = runTest {
        val talks = fillLibrary()
        val b = library.observeTracks(CategoryFilter.Uncategorized).first().single()
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.SelectFilter(talks))

        viewModel.onAction(LibraryAction.PlayTrack(b.id))

        assertNull(viewModel.uiState.value.playback.trackId)
    }

    private val LibraryViewModel.names get() = uiState.value.categories.map { it.name }

    @Test
    fun categoryNamesAreTrimmedAndStayUnique() = runTest {
        val viewModel = observedViewModel()

        viewModel.onAction(LibraryAction.CreateCategory("  Talks "))
        viewModel.onAction(LibraryAction.CreateCategory("talks"))
        viewModel.onAction(LibraryAction.CreateCategory("   "))

        assertEquals(listOf("Talks"), viewModel.names)
    }

    @Test
    fun aCategoryCanBeRenamedButNotToAnotherOnesName() = runTest {
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.CreateCategory("Talks"))
        viewModel.onAction(LibraryAction.CreateCategory("Music"))
        val talks = viewModel.uiState.value.categories.first()

        viewModel.onAction(LibraryAction.RenameCategory(talks.id, "music"))

        assertEquals(listOf("Talks", "Music"), viewModel.names)

        // Changing only the case of its own name is allowed.
        viewModel.onAction(LibraryAction.RenameCategory(talks.id, "TALKS"))

        assertEquals(listOf("TALKS", "Music"), viewModel.names)
    }

    @Test
    fun deletingTheSelectedCategoryShowsAllTracks() = runTest {
        val talks = fillLibrary()
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.SelectFilter(talks))

        viewModel.onAction(LibraryAction.DeleteCategory(talks.id))

        assertEquals(CategoryFilter.All, viewModel.uiState.value.filter)
        assertEquals(emptyList<String>(), viewModel.names)
        assertEquals(listOf("a", "b", "c"), viewModel.titles)
    }

    @Test
    fun takingATrackOutOfTheSelectedCategoryUpdatesTheList() = runTest {
        val talks = fillLibrary()
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.SelectFilter(talks))
        val a = viewModel.uiState.value.tracks.first()

        viewModel.onAction(LibraryAction.EditTrack(a.id))

        assertEquals(TrackEditor(a, setOf(talks.id)), viewModel.uiState.value.editor)

        viewModel.onAction(LibraryAction.SetTrackCategories(a.id, emptySet()))

        assertNull(viewModel.uiState.value.editor)
        assertEquals(listOf("c"), viewModel.titles)
    }

    @Test
    fun closingTheEditorChangesNothing() = runTest {
        val talks = fillLibrary()
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.SelectFilter(talks))
        viewModel.onAction(LibraryAction.EditTrack(viewModel.uiState.value.tracks.first().id))

        viewModel.onAction(LibraryAction.CloseEditor)

        assertNull(viewModel.uiState.value.editor)
        assertEquals(listOf("a", "c"), viewModel.titles)
    }

    @Test
    fun aRemovedTrackLeavesTheList() = runTest {
        fillLibrary()
        val viewModel = observedViewModel()
        val a = viewModel.uiState.value.tracks.first()
        viewModel.onAction(LibraryAction.EditTrack(a.id))

        viewModel.onAction(LibraryAction.RemoveTrack(a.id))

        assertNull(viewModel.uiState.value.editor)
        assertEquals(listOf("b", "c"), viewModel.titles)
    }

    @Test
    fun seekingAndSkippingMoveThePosition() = runTest {
        library.import(listOf("content://a"))
        val a = library.observeTracks(CategoryFilter.All).first().single()
        player.play(listOf(a.copy(durationMs = 100_000)), startIndex = 0)
        val viewModel = observedViewModel()
        fun position() = viewModel.uiState.value.playback.positionMs

        viewModel.onAction(LibraryAction.Seek(50_000))
        assertEquals(50_000L, position())

        viewModel.onAction(LibraryAction.SkipForward)
        assertEquals(80_000L, position())

        viewModel.onAction(LibraryAction.SkipBack)
        assertEquals(50_000L, position())
    }

    @Test
    fun playbackActionsReachThePlayer() = runTest {
        fillLibrary()
        val viewModel = observedViewModel()
        viewModel.onAction(LibraryAction.PlayTrack(viewModel.uiState.value.tracks.first().id))

        viewModel.onAction(LibraryAction.TogglePlayPause)
        viewModel.onAction(LibraryAction.ToggleLoop)

        assertEquals(false, viewModel.uiState.value.playback.isPlaying)
        assertEquals(true, viewModel.uiState.value.playback.isLooping)

        viewModel.onAction(LibraryAction.Stop)

        assertNull(viewModel.uiState.value.playback.trackId)
    }
}
