package com.example.audioplayer.library

import com.example.audioplayer.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorMessageTest {

    @Test
    fun aFileThatCannotBeOpenedIsUnavailable() {
        listOf("ERROR_CODE_IO_UNSPECIFIED", "ERROR_CODE_IO_FILE_NOT_FOUND").forEach {
            assertEquals(R.string.error_file_unavailable, errorMessage(it))
        }
    }

    @Test
    fun aFileThatCannotBeReadAsAudioIsUnplayable() {
        listOf(
            "ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED",
            "ERROR_CODE_DECODING_FAILED",
            "ERROR_CODE_DECODER_INIT_FAILED",
        ).forEach { assertEquals(R.string.error_file_unplayable, errorMessage(it)) }
    }

    @Test
    fun anythingElseGetsTheGeneralMessage() {
        assertEquals(R.string.error_playback_other, errorMessage("ERROR_CODE_UNSPECIFIED"))
    }
}
