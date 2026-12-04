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
