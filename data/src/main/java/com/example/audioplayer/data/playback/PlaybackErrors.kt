package com.example.audioplayer.data.playback

import com.example.audioplayer.domain.PlaybackError

/**
 * The [PlaybackError] for a Media3 error code name, such as `ERROR_CODE_IO_FILE_NOT_FOUND`. A
 * deleted file and withdrawn access both arrive as IO errors.
 */
internal fun playbackErrorOf(codeName: String): PlaybackError {
    val kind = when {
        codeName.startsWith("ERROR_CODE_IO_") -> PlaybackError.Kind.FileUnavailable
        codeName.startsWith("ERROR_CODE_PARSING_") ||
            codeName.startsWith("ERROR_CODE_DECODING_") ||
            codeName.startsWith("ERROR_CODE_DECODER_") -> PlaybackError.Kind.FileUnplayable
        else -> PlaybackError.Kind.Other
    }
    return PlaybackError(kind, codeName)
}
