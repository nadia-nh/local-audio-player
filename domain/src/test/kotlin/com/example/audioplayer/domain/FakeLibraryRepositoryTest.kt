package com.example.audioplayer.domain

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeLibraryRepositoryTest {

    private val library: LibraryRepository = FakeLibraryRepository()

    private suspend fun titles(filter: CategoryFilter) =
        library.observeTracks(filter).first().map { it.title }

    @Test
    fun importingTheSameUriTwiceAddsOneTrack() = runTest {
        library.import(listOf("content://a", "content://a"))
        library.import(listOf("content://a"))

        assertEquals(listOf("a"), titles(CategoryFilter.All))
    }

    @Test
    fun anImportCountsWhatItAddedKnewAndSkipped() = runTest {
        val fake = FakeLibraryRepository().apply { unreadable += "content://bad" }
        fake.import(listOf("content://a"))

        val result = fake.import(listOf("content://a", "content://b", "content://bad"))

        assertEquals(ImportResult(added = 1, alreadyThere = 1, skipped = 1), result)
    }

    @Test
    fun anImportReportsProgressAfterEachFile() = runTest {
        val progress = mutableListOf<ImportProgress>()

        library.import(listOf("content://a", "content://b")) { progress += it }

        assertEquals(listOf(ImportProgress(1, 2), ImportProgress(2, 2)), progress)
    }

    @Test
    fun filtersSplitTracksByCategory() = runTest {
        library.import(listOf("content://a", "content://b"))
        library.createCategory("Talks")
        val category = library.observeCategories().first().single()
        val a = library.observeTracks(CategoryFilter.All).first().first()

        library.setCategories(a.id, setOf(category.id))

        assertEquals(listOf("a"), titles(CategoryFilter.One(category.id)))
        assertEquals(listOf("b"), titles(CategoryFilter.Uncategorized))
    }

    @Test
    fun deletingACategoryKeepsItsTracks() = runTest {
        library.import(listOf("content://a"))
        library.createCategory("Talks")
        val category = library.observeCategories().first().single()
        val a = library.observeTracks(CategoryFilter.All).first().single()
        library.setCategories(a.id, setOf(category.id))

        library.deleteCategory(category.id)

        assertEquals(listOf("a"), titles(CategoryFilter.Uncategorized))
    }
}
