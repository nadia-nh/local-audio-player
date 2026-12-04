package com.example.audioplayer.domain

/** Which tracks the library shows. */
sealed interface CategoryFilter {
    data object All : CategoryFilter
    data object Uncategorized : CategoryFilter
    data class One(val id: Long) : CategoryFilter
}
