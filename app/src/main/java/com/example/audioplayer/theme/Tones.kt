package com.example.audioplayer.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * A hue and how colorful it is, from which colors of any lightness can be made. The [angle], in
 * radians, and [chroma] are those of the Oklab color space.
 */
internal data class Hue(val angle: Float, val chroma: Float) {

    /**
     * The color of this hue with the lightness [tone], from 0 for black to 100 for white. The tone
     * is CIELAB lightness, so two tones always contrast the same, whatever the hue. A color that a
     * screen can't show is made less colorful.
     */
    fun tone(tone: Int): Color {
        val target = luminanceOfTone(tone)
        // Oklab lightness is not CIELAB lightness, so search for the one with the right luminance.
        var low = 0f
        var high = 1f
        repeat(SEARCH_STEPS) {
            val middle = (low + high) / 2
            if (luminance(displayable(middle)) < target) low = middle else high = middle
        }
        val (red, green, blue) = displayable((low + high) / 2).map(::gammaEncode)
        return Color(red, green, blue)
    }

    /** Linear RGB at this Oklab lightness, with as much of the chroma as a screen can show. */
    private fun displayable(lightness: Float): List<Float> {
        var rgb = linearRgb(lightness, chroma)
        if (rgb.all { it in 0f..1f }) return rgb
        var low = 0f
        var high = chroma
        repeat(SEARCH_STEPS) {
            val middle = (low + high) / 2
            if (linearRgb(lightness, middle).all { it in 0f..1f }) low = middle else high = middle
        }
        rgb = linearRgb(lightness, low)
        return rgb.map { it.coerceIn(0f, 1f) }
    }

    private fun linearRgb(lightness: Float, chroma: Float): List<Float> {
        val a = chroma * cos(angle)
        val b = chroma * sin(angle)
        val l = (lightness + 0.3963377774f * a + 0.2158037573f * b).pow(3)
        val m = (lightness - 0.1055613458f * a - 0.0638541728f * b).pow(3)
        val s = (lightness - 0.0894841775f * a - 1.2914855480f * b).pow(3)
        return listOf(
            4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s,
            -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s,
            -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s,
        )
    }

    companion object {
        private const val SEARCH_STEPS = 20

        /** The hue and chroma of [color]. */
        fun of(color: Color): Hue {
            val oklab = color.convert(ColorSpaces.Oklab)
            // Color names its three components after RGB: here they are L, a and b.
            return Hue(angle = atan2(oklab.blue, oklab.green), chroma = hypot(oklab.green, oklab.blue))
        }

        private fun luminanceOfTone(tone: Int): Float =
            if (tone > 8) ((tone + 16) / 116f).pow(3) else tone / 903.3f

        private fun luminance(linearRgb: List<Float>): Float {
            val (red, green, blue) = linearRgb
            return 0.2126f * red + 0.7152f * green + 0.0722f * blue
        }

        private fun gammaEncode(linear: Float): Float {
            val value =
                if (linear <= 0.0031308f) 12.92f * linear else 1.055f * linear.pow(1 / 2.4f) - 0.055f
            return value.coerceIn(0f, 1f)
        }
    }
}
