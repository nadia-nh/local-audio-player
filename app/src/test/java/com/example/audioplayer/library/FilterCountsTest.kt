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
    fun anEmptyLibraryCountsZeroEverywhere() {
        assertEquals(FilterCounts(), filterCounts(emptyList(), emptyMap()))
    }
}
