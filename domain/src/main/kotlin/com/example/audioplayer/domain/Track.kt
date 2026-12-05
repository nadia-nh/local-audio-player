package com.example.audioplayer.domain

/** An imported audio file. The file itself stays where the user picked it, at [uri]. */
data class Track(
    val id: Long,
    val uri: String,
    val title: String,
    val durationMs: Long,
    /** Where playback resumes. 0 for a track that is unplayed or finished. */
    val positionMs: Long,
) {
    /** Where to start playing: where it was left, or the beginning if that was its end. */
    val startPositionMs: Long
        get() = if (durationMs > 0 && positionMs >= durationMs - END_MARGIN_MS) 0 else positionMs

    private companion object {
        const val END_MARGIN_MS = 1_000L
    }
}
