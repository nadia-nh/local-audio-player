package com.example.audioplayer.settings

import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A color as the sliders set it: [hue] from 0 to 360, the others from 0 to 1. */
internal data class Hsv(val hue: Float, val saturation: Float, val brightness: Float) {

    /** The color as an opaque ARGB value. */
    fun toArgb(): Int {
        fun channel(offset: Float): Int {
            val k = (offset + hue / 60f) % 6f
            val value = brightness * (1f - saturation * max(0f, min(min(k, 4f - k), 1f)))
            return (value * 255f).roundToInt()
        }
        return OPAQUE or (channel(5f) shl 16) or (channel(3f) shl 8) or channel(1f)
    }

    companion object {
        fun of(argb: Int): Hsv {
            val red = (argb shr 16 and 0xFF) / 255f
            val green = (argb shr 8 and 0xFF) / 255f
            val blue = (argb and 0xFF) / 255f
            val highest = maxOf(red, green, blue)
            val spread = highest - minOf(red, green, blue)
            val sector = when {
                spread == 0f -> 0f
                highest == red -> ((green - blue) / spread + 6f) % 6f
                highest == green -> (blue - red) / spread + 2f
                else -> (red - green) / spread + 4f
            }
            val saturation = if (highest == 0f) 0f else spread / highest
            return Hsv(hue = sector * 60f, saturation = saturation, brightness = highest)
        }
    }
}

private const val OPAQUE = 0xFF shl 24

/** The color as "#RRGGBB". */
internal fun hexOf(argb: Int): String = String.format(Locale.ROOT, "#%06X", argb and 0xFFFFFF)

/** The opaque color of six hex digits, with or without "#", or null if [text] is anything else. */
internal fun parseHex(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it.digitToIntOrNull(16) == null }) return null
    return OPAQUE or digits.toInt(16)
}

/**
 * One color being edited: where the sliders are, and what is in the hex field. The sliders' own
 * values are kept, since a grey or black color no longer says what hue they were on.
 */
internal data class ColorDraft(val hsv: Hsv, val hex: String) {
    val argb: Int get() = hsv.toArgb()
    val isHexValid: Boolean get() = parseHex(hex) != null

    fun slideTo(hsv: Hsv) = ColorDraft(hsv, hexOf(hsv.toArgb()))

    /** Keeps the last whole color while the field holds only part of one. */
    fun type(text: String): ColorDraft =
        parseHex(text)?.let { ColorDraft(Hsv.of(it), text) } ?: copy(hex = text)

    /** Puts the hex field back in step with the color. */
    fun tidied() = copy(hex = hexOf(argb))

    companion object {
        fun of(argb: Int) = ColorDraft(Hsv.of(argb), hexOf(argb))
    }
}
