package com.example.audioplayer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackTest {

    private fun startOf(positionMs: Long, durationMs: Long = 60_000) =
        Track(1, "content://a", "a", durationMs, positionMs).startPositionMs

    @Test
    fun aTrackStartsWhereItWasLeft() {
        assertEquals(0L, startOf(positionMs = 0))
        assertEquals(30_000L, startOf(positionMs = 30_000))
        assertEquals(58_999L, startOf(positionMs = 58_999))
    }

    @Test
    fun aTrackLeftAtItsEndStartsOver() {
        assertEquals(0L, startOf(positionMs = 59_000))
        assertEquals(0L, startOf(positionMs = 60_000))
    }

    @Test
    fun anUnknownDurationKeepsThePosition() {
        assertEquals(30_000L, startOf(positionMs = 30_000, durationMs = 0))
    }

    private fun playedOf(positionMs: Long, durationMs: Long = 60_000) =
        Track(1, "content://a", "a", durationMs, positionMs).playedFraction

    @Test
    fun theFractionPlayedFollowsThePosition() {
        assertEquals(0f, playedOf(positionMs = 0), 0f)
        assertEquals(0.5f, playedOf(positionMs = 30_000), 0.0001f)
    }

    @Test
    fun aFinishedTrackOrOneOfUnknownLengthHasPlayedNothing() {
        assertEquals(0f, playedOf(positionMs = 59_500), 0f)
        assertEquals(0f, playedOf(positionMs = 30_000, durationMs = 0), 0f)
    }
}
