package com.example.audioplayer.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.audioplayer.domain.PresetTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorSchemesTest {

    private fun assertContrast(minimum: Float, front: Color, back: Color, what: String) {
        val actual = contrast(front, back)
        assertTrue("$what: $actual is under $minimum", actual >= minimum)
    }

    private val ColorScheme.panels
        get() = listOf(
            surface,
            background,
            surfaceContainerLow,
            surfaceContainer,
            surfaceContainerHigh,
            surfaceContainerHighest,
        )

    /** The text that every theme has to keep readable. */
    private fun assertReadable(colors: ColorScheme, theme: String) {
        colors.panels.forEachIndexed { index, panel ->
            assertContrast(4.5f, colors.onSurface, panel, "$theme text on panel $index")
            assertContrast(4.5f, colors.onSurfaceVariant, panel, "$theme faint text on panel $index")
        }
        assertContrast(4.5f, colors.onPrimary, colors.primary, "$theme on the accent")
        assertContrast(
            4.5f,
            colors.onSecondaryContainer,
            colors.secondaryContainer,
            "$theme on the highlight",
        )
    }

    @Test
    fun everyPresetIsReadableInLightAndDark() {
        for (preset in PresetTheme.entries) {
            for (dark in listOf(false, true)) {
                val theme = "$preset ${if (dark) "dark" else "light"}"
                val colors = presetColorScheme(preset, dark)

                assertReadable(colors, theme)
                // The loaded track's title, and the accent as text on the screen.
                assertContrast(4.5f, colors.primary, colors.surface, "$theme accent on surface")
                assertContrast(
                    4.5f,
                    colors.primary,
                    colors.secondaryContainer,
                    "$theme accent on highlight",
                )
                assertContrast(4.5f, colors.error, colors.surfaceContainerHigh, "$theme error")
                assertContrast(3f, colors.outline, colors.surface, "$theme outline")
            }
        }
    }

    @Test
    fun purpleIsTheDefaultLook() {
        val light = presetColorScheme(PresetTheme.Purple, dark = false)
        val dark = presetColorScheme(PresetTheme.Purple, dark = true)

        assertEquals(lightColorScheme().primary, light.primary)
        assertEquals(lightColorScheme().surface, light.surface)
        assertEquals(darkColorScheme().primary, dark.primary)
        assertEquals(darkColorScheme().surface, dark.surface)
    }

    @Test
    fun presetsHaveTheColorTheyAreNamedAfter() {
        for (dark in listOf(false, true)) {
            val red = presetColorScheme(PresetTheme.Red, dark).primary
            val green = presetColorScheme(PresetTheme.Green, dark).primary
            val blue = presetColorScheme(PresetTheme.Blue, dark).primary

            assertTrue("$red", red.red > red.green && red.red > red.blue)
            assertTrue("$green", green.green > green.red && green.green > green.blue)
            assertTrue("$blue", blue.blue > blue.red && blue.blue > blue.green)
        }
    }

    @Test
    fun aCustomThemeKeepsTheChosenColors() {
        val accent = Color(0xFFFFC107)
        val background = Color(0xFF102030)

        val colors = customColorScheme(accent, background)

        assertEquals(accent, colors.primary)
        assertEquals(background, colors.surface)
        assertEquals(background, colors.background)
    }

    @Test
    fun anAccentCloseToTheBackgroundIsHardToSee() {
        assertTrue(isHardToSee(Color.Yellow, Color.White))
        assertTrue(isHardToSee(Color(0xFF102030), Color.Black))
        assertFalse(isHardToSee(Color.Yellow, Color.Black))
        assertFalse(isHardToSee(Color.Blue, Color.White))
    }

    /** Black, white, greys and strong colors: every mix of five levels of red, green and blue. */
    private val sample: List<Color> = listOf(0, 64, 128, 191, 255).let { levels ->
        levels.flatMap { red ->
            levels.flatMap { green -> levels.map { blue -> Color(red, green, blue) } }
        }
    }

    @Test
    fun anyCustomColorsStayReadable() {
        for (background in sample) {
            for (accent in sample) {
                val theme = "accent $accent on $background"
                val colors = customColorScheme(accent, background)

                assertReadable(colors, theme)
                assertContrast(3f, colors.error, colors.surfaceContainerHigh, "$theme error")
            }
        }
    }
}
