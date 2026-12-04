package com.example.audioplayer.domain

/** An imported audio file. The file itself stays where the user picked it, at [uri]. */
data class Track(
    val id: Long,
    val uri: String,
    val title: String,
    val durationMs: Long,
    /** Where playback resumes. 0 for a track that is unplayed or finished. */
    val positionMs: Long,
)
