package com.example.audioplayer.domain

/** An imported audio file. The file itself stays where the user picked it, at [uri]. */
data class Track(
    val id: Long,
    val uri: String,
    val title: String,
    val durationMs: Long,
    /** Where playback resumes. 0 for a track that is unplayed or finished. */
    val positionMs: Long,
    /** The folder it was imported from. Null for a file picked on its own. */
    val folder: TrackFolder? = null,
    /** A local image taken from the file itself, if it has one. */
    val artworkPath: String? = null,
) {
    /** Where to start playing: where it was left, or the beginning if that was its end. */
    val startPositionMs: Long
        get() = if (durationMs > 0 && positionMs >= durationMs - END_MARGIN_MS) 0 else positionMs

    /** How much has been played, from 0 to 1. 0 when unplayed, finished or of unknown length. */
    val playedFraction: Float
        get() = if (durationMs > 0) (startPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    private companion object {
        const val END_MARGIN_MS = 1_000L
    }
}

/** A device folder that tracks were imported from. */
data class TrackFolder(
    /** Tells folders apart, as two can have the same name. */
    val key: String,
    val name: String,
    /** A local copy of the folder's cover image, if it has one. */
    val coverPath: String? = null,
)
