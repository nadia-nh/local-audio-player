package com.example.audioplayer.library

import com.example.audioplayer.domain.CategoryFilter
import com.example.audioplayer.domain.Track

/** How many tracks each filter would show. */
data class FilterCounts(
    val all: Int = 0,
    val uncategorized: Int = 0,
    /** By category ID. A category with no tracks is left out. */
    val byCategory: Map<Long, Int> = emptyMap(),
) {
    operator fun get(filter: CategoryFilter): Int = when (filter) {
        CategoryFilter.All -> all
        CategoryFilter.Uncategorized -> uncategorized
        is CategoryFilter.One -> byCategory[filter.id] ?: 0
    }
}

/**
 * Counts [tracks], given the categories each is in ([categoryIds], by track ID). The counts follow
 * the tracks passed in, so passing one folder's tracks counts within that folder.
 */
fun filterCounts(tracks: List<Track>, categoryIds: Map<Long, Set<Long>>): FilterCounts {
    val byCategory = tracks
        .flatMap { categoryIds[it.id].orEmpty() }
        .groupingBy { it }
        .eachCount()
    return FilterCounts(
        all = tracks.size,
        uncategorized = tracks.count { categoryIds[it.id].isNullOrEmpty() },
        byCategory = byCategory,
    )
}
