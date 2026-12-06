package com.example.audioplayer.library

import com.example.audioplayer.domain.PlaybackSpeeds
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedFormatTest {

    @Test
    fun aWholeSpeedHasNoDecimals() {
        assertEquals("1×", formatSpeed(1f))
        assertEquals("2×", formatSpeed(2f))
    }

    @Test
    fun otherSpeedsShowTheirDecimals() {
        assertEquals("0.75×", formatSpeed(0.75f))
        assertEquals("1.25×", formatSpeed(1.25f))
        assertEquals("1.5×", formatSpeed(1.5f))
    }

    @Test
    fun everySpeedOnOfferHasADistinctLabel() {
        val labels = PlaybackSpeeds.options.map(::formatSpeed)

        assertEquals(labels.size, labels.toSet().size)
    }
}
