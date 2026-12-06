package com.example.audioplayer.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorDraftTest {

    private fun argb(rgb: Int) = (0xFF shl 24) or rgb

    @Test
    fun aColorSurvivesBeingTurnedIntoSliderValuesAndBack() {
        // Every fifth level of each channel, 0 and 255 included.
        for (red in 0..255 step 5) {
            for (green in 0..255 step 5) {
                for (blue in 0..255 step 5) {
                    val color = argb((red shl 16) or (green shl 8) or blue)

                    assertEquals(color, Hsv.of(color).toArgb())
                }
            }
        }
    }

    @Test
    fun hexCodesAreReadWithOrWithoutTheHashInEitherCase() {
        assertEquals(argb(0x1A2B3C), parseHex("#1A2B3C"))
        assertEquals(argb(0x1A2B3C), parseHex("1a2b3c"))
        assertEquals("#1A2B3C", hexOf(argb(0x1A2B3C)))
        assertEquals("#00000F", hexOf(argb(0x00000F)))
    }

    @Test
    fun anythingElseIsNotAHexCode() {
        for (text in listOf("", "#", "#12345", "#1234567", "#12345G", "-12345", "+12345")) {
            assertNull(text, parseHex(text))
        }
    }

    @Test
    fun typingChangesTheColorOnlyOnceTheCodeIsWhole() {
        val start = ColorDraft.of(argb(0xFF0000))

        val partial = start.type("#00F")

        assertEquals("#00F", partial.hex)
        assertEquals(start.argb, partial.argb)
        assertFalse(partial.isHexValid)

        val whole = partial.type("#0000FF")

        assertTrue(whole.isHexValid)
        assertEquals(argb(0x0000FF), whole.argb)
        assertEquals(240f, whole.hsv.hue)
        assertEquals("#00F", partial.hex)
        assertEquals("#FF0000", partial.tidied().hex)
    }

    @Test
    fun theHueIsKeptWhileTheSlidersPassThroughGrey() {
        val blue = ColorDraft.of(argb(0x0000FF))

        val grey = blue.slideTo(blue.hsv.copy(saturation = 0f))
        val blueAgain = grey.slideTo(grey.hsv.copy(saturation = 1f))

        assertEquals("#FFFFFF", grey.hex)
        assertEquals(blue.argb, blueAgain.argb)
    }
}
