package com.example.audioplayer.library

import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterCountsTest {

    private fun track(id: Long) = Track(id, "content://$id", "t$id", durationMs = 1_000, positionMs = 0)

    // Track 1 is in categories 10 and 20, track 2 in 20, and tracks 3 and 4 in none.
    private val categoryIds = mapOf(1L to setOf(10L, 20L), 2L to setOf(20L))
    private val tracks = (1L..4L).map(::track)

    @Test
    fun everyFilterHasItsOwnCount() {
        val counts = filterCounts(tracks, categoryIds)

        assertEquals(4, counts[CategoryFilter.All])
        assertEquals(2, counts[CategoryFilter.Uncategorized])
        assertEquals(1, counts[CategoryFilter.One(10)])
        assertEquals(2, counts[CategoryFilter.One(20)])
    }

    @Test
    fun aCategoryWithNoTracksCountsZero() {
        assertEquals(0, filterCounts(tracks, categoryIds)[CategoryFilter.One(99)])
    }

    @Test
    fun onlyThePassedTracksAreCounted() {
        val counts = filterCounts(tracks.filter { it.id in setOf(2L, 3L) }, categoryIds)

        assertEquals(2, counts[CategoryFilter.All])
        assertEquals(1, counts[CategoryFilter.Uncategorized])
        assertEquals(0, counts[CategoryFilter.One(10)])
        assertEquals(1, counts[CategoryFilter.One(20)])
    }

    @Test
    fun eachFilterShowsItsTracksInTheirOrder() {
        fun ids(filter: CategoryFilter) = tracksMatching(tracks, categoryIds, filter).map { it.id }

        assertEquals(listOf(1L, 2L, 3L, 4L), ids(CategoryFilter.All))
        assertEquals(listOf(3L, 4L), ids(CategoryFilter.Uncategorized))
        assertEquals(listOf(1L), ids(CategoryFilter.One(10)))
        assertEquals(listOf(1L, 2L), ids(CategoryFilter.One(20)))
        assertEquals(emptyList<Long>(), ids(CategoryFilter.One(99)))
    }

    @Test
    fun everyCountIsTheSizeOfItsList() {
        val counts = filterCounts(tracks, categoryIds)

        listOf(
            CategoryFilter.All,
            CategoryFilter.Uncategorized,
            CategoryFilter.One(10),
            CategoryFilter.One(20),
            CategoryFilter.One(99),
        ).forEach { filter ->
            assertEquals(counts[filter], tracksMatching(tracks, categoryIds, filter).size)
        }
    }

    @Test
    fun anEmptyLibraryCountsZeroEverywhere() {
        assertEquals(FilterCounts(), filterCounts(emptyList(), emptyMap()))
    }
}
