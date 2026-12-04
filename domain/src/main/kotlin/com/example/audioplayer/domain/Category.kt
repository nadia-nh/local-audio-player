package com.example.audioplayer.domain

/** A user-defined group. A track can be in any number of categories. */
data class Category(
    val id: Long,
    val name: String,
)
