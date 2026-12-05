package com.example.audioplayer.library

import androidx.annotation.StringRes
import com.example.audioplayer.R

/**
 * The message for a playback error, given the Media3 error code name that
 * [com.example.audioplayer.domain.PlaybackState.error] carries. The general message takes the
 * code as an argument, so that an unexpected error can still be identified.
 */
@StringRes
internal fun errorMessage(code: String): Int = when {
    // A deleted file and withdrawn access both arrive as an unspecified IO error.
    code.startsWith("ERROR_CODE_IO_") -> R.string.error_file_unavailable
    code.startsWith("ERROR_CODE_PARSING_") ||
        code.startsWith("ERROR_CODE_DECODING_") ||
        code.startsWith("ERROR_CODE_DECODER_") -> R.string.error_file_unplayable
    else -> R.string.error_playback_other
}
