package com.example.audioplayer.domain

/** Why playback failed, for the screen to word. [code] names the cause exactly, for a log or a report. */
data class PlaybackError(val kind: Kind, val code: String) {
    enum class Kind {
        /** The file is gone, or the app no longer has access to it. */
        FileUnavailable,

        /** The file is there but is damaged, empty or of a type that can't be played. */
        FileUnplayable,

        /** Anything else. */
        Other,
    }
}
