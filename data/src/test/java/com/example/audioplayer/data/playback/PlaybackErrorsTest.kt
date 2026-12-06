package com.example.audioplayer.data.playback

import com.example.audioplayer.domain.PlaybackError.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackErrorsTest {

    @Test
    fun aMissingFileOrNoAccessIsUnavailable() {
        listOf(
            "ERROR_CODE_IO_UNSPECIFIED",
            "ERROR_CODE_IO_FILE_NOT_FOUND",
            "ERROR_CODE_IO_NO_PERMISSION",
        ).forEach { assertEquals(Kind.FileUnavailable, playbackErrorOf(it).kind) }
    }

    @Test
    fun aDamagedOrUnsupportedFileIsUnplayable() {
        listOf(
            "ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED",
            "ERROR_CODE_PARSING_CONTAINER_MALFORMED",
            "ERROR_CODE_DECODING_FAILED",
            "ERROR_CODE_DECODER_INIT_FAILED",
        ).forEach { assertEquals(Kind.FileUnplayable, playbackErrorOf(it).kind) }
    }

    @Test
    fun anythingElseIsOtherAndKeepsItsCode() {
        val error = playbackErrorOf("ERROR_CODE_UNSPECIFIED")

        assertEquals(Kind.Other, error.kind)
        assertEquals("ERROR_CODE_UNSPECIFIED", error.code)
    }
}
