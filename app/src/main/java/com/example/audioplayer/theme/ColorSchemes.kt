package com.example.audioplayer.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.example.audioplayer.domain.PresetTheme
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

/** The color each preset is built from, which also stands for it where it is picked. */
val PresetTheme.seed: Color
    get() = when (this) {
        PresetTheme.Purple -> Color(0xFF6750A4)
        PresetTheme.Blue -> Color(0xFF1565C0)
        PresetTheme.Teal -> Color(0xFF00897B)
        PresetTheme.Green -> Color(0xFF2E7D32)
        PresetTheme.Orange -> Color(0xFFEF6C00)
        PresetTheme.Red -> Color(0xFFC62828)
        PresetTheme.Pink -> Color(0xFFD81B60)
    }

/** All the colors of a preset. Purple is left as Material's own default. */
fun presetColorScheme(theme: PresetTheme, dark: Boolean): ColorScheme {
    val default = if (dark) darkColorScheme() else lightColorScheme()
    if (theme == PresetTheme.Purple) return default

    val seed = Hue.of(theme.seed)
    val primary = seed
    val secondary = seed.copy(chroma = seed.chroma * 0.3f)
    val tertiary = Hue(angle = seed.angle + (PI / 3).toFloat(), chroma = seed.chroma * 0.5f)
    val neutral = seed.copy(chroma = 0.008f)
    val variant = seed.copy(chroma = 0.018f)
    // The tones are those of Material 3. Each pair is a light theme's and a dark theme's.
    fun Hue.at(light: Int, inDark: Int) = tone(if (dark) inDark else light)

    return default.copy(
        primary = primary.at(40, 80),
        onPrimary = primary.at(100, 20),
        primaryContainer = primary.at(90, 30),
        onPrimaryContainer = primary.at(10, 90),
        inversePrimary = primary.at(80, 40),
        secondary = secondary.at(40, 80),
        onSecondary = secondary.at(100, 20),
        secondaryContainer = secondary.at(90, 30),
        onSecondaryContainer = secondary.at(10, 90),
        tertiary = tertiary.at(40, 80),
        onTertiary = tertiary.at(100, 20),
        tertiaryContainer = tertiary.at(90, 30),
        onTertiaryContainer = tertiary.at(10, 90),
        background = neutral.at(98, 6),
        onBackground = neutral.at(10, 90),
        surface = neutral.at(98, 6),
        onSurface = neutral.at(10, 90),
        surfaceVariant = variant.at(90, 30),
        onSurfaceVariant = variant.at(30, 80),
        surfaceTint = primary.at(40, 80),
        inverseSurface = neutral.at(20, 90),
        inverseOnSurface = neutral.at(95, 20),
        outline = variant.at(50, 60),
        outlineVariant = variant.at(80, 30),
        surfaceBright = neutral.at(98, 24),
        surfaceDim = neutral.at(87, 6),
        surfaceContainerLowest = neutral.at(100, 4),
        surfaceContainerLow = neutral.at(96, 10),
        surfaceContainer = neutral.at(94, 12),
        surfaceContainerHigh = neutral.at(92, 17),
        surfaceContainerHighest = neutral.at(90, 22),
    )
}

/**
 * All the colors of a custom theme. [accent] and [background] are used exactly as given; the rest
 * is worked out so that text can be read on them.
 */
fun customColorScheme(accent: Color, background: Color): ColorScheme {
    val text = bestTextOn(background)
    val dark = text == Color.White
    val default = if (dark) darkColorScheme() else lightColorScheme()
    val awayFromText = if (dark) Color.Black else Color.White

    fun Color.over(base: Color, alpha: Float) = copy(alpha = alpha).compositeOver(base)

    // Panels shade toward the text color, as usual, unless that would leave the text on them too
    // faint, as it would on a middling background.
    val pole = if (contrast(text, text.over(background, HIGHEST_SHADE)) >= TEXT_CONTRAST) {
        text
    } else {
        awayFromText
    }
    fun shade(alpha: Float) = pole.over(background, alpha)

    val highest = shade(HIGHEST_SHADE)
    val faint = text.over(background, 0.78f)
    val faintIsReadable = min(contrast(faint, background), contrast(faint, highest)) >= TEXT_CONTRAST
    val secondaryText = if (faintIsReadable) faint else text

    val highlight = accent.over(background, 0.16f)
    val onAccent = bestTextOn(accent)
    val onHighlight = bestTextOn(highlight)
    val high = shade(0.08f)
    val errorIsVisible =
        min(contrast(default.error, background), contrast(default.error, high)) >= SHAPE_CONTRAST

    return default.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = highlight,
        onPrimaryContainer = onHighlight,
        inversePrimary = accent,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = highlight,
        onSecondaryContainer = onHighlight,
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = highlight,
        onTertiaryContainer = onHighlight,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = highest,
        onSurfaceVariant = secondaryText,
        // Raised surfaces are tinted with this, so it shades the same way as the panels.
        surfaceTint = pole,
        inverseSurface = text,
        inverseOnSurface = background,
        outline = text.over(background, 0.6f),
        outlineVariant = text.over(background, 0.25f),
        surfaceBright = if (dark) highest else background,
        surfaceDim = if (dark) background else highest,
        surfaceContainerLowest = background,
        surfaceContainerLow = shade(0.03f),
        surfaceContainer = shade(0.05f),
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
        error = if (errorIsVisible) default.error else text,
        onError = if (errorIsVisible) default.onError else background,
    )
}

/** Whether things drawn in [accent] would be hard to make out on [background]. */
fun isHardToSee(accent: Color, background: Color): Boolean =
    contrast(accent, background) < SHAPE_CONTRAST

/** How much two colors stand out from each other, from 1 to 21, as WCAG measures it. */
fun contrast(first: Color, second: Color): Float {
    val a = first.luminance()
    val b = second.luminance()
    return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
}

/** Black or white, whichever is easier to read on [color]. One of them always reaches 4.5. */
private fun bestTextOn(color: Color): Color =
    if (contrast(Color.White, color) >= contrast(Color.Black, color)) Color.White else Color.Black

private const val HIGHEST_SHADE = 0.11f

/** WCAG's minimum for text, and for shapes such as icons. */
private const val TEXT_CONTRAST = 4.5f
private const val SHAPE_CONTRAST = 3f
