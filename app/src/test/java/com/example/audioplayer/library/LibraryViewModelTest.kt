package com.example.audioplayer.library

import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.FakeLibraryRepository
import com.example.audioplayer.domain.FakePlaybackController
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
