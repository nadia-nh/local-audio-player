package com.example.audioplayer.library

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerFormatTest {

    @Test
    fun aTimerStartsAtItsFullLength() {
        assertEquals("15:00", formatRemaining(15 * 60_000L))
        assertEquals("15:00", formatRemaining(15 * 60_000L - 400))
    }

    @Test
    fun partsOfASecondRoundUp() {
        assertEquals("0:01", formatRemaining(1))
        assertEquals("0:59", formatRemaining(58_001))
        assertEquals("0:00", formatRemaining(0))
        assertEquals("0:00", formatRemaining(-5))
    }

    @Test
    fun anHourAndMoreShowsHours() {
        assertEquals("1:00:00", formatRemaining(60 * 60_000L))
        assertEquals("1:01:05", formatRemaining(61 * 60_000L + 5_000))
    }
}
