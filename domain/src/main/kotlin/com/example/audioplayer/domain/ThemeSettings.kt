package com.example.audioplayer.domain

/** Whether the app is light or dark. [System] follows the phone. */
enum class ThemeMode { System, Light, Dark }

/** The two colors of a custom theme, as ARGB values. */
data class CustomColors(val accent: Int, val background: Int)

/**
 * How the app is colored. [custom] holds the custom theme's colors once it has any, and keeps them
 * while a preset is in use. A custom theme is used only if [useCustom] is set, and then [mode] has
 * no effect, as the background decides how light the app is.
 */
data class ThemeSettings(
    val preset: PresetTheme = PresetTheme.Purple,
    val mode: ThemeMode = ThemeMode.System,
    val custom: CustomColors? = null,
    val useCustom: Boolean = false,
) {
    /** The custom colors to show, or null if the preset applies. */
    val activeCustom: CustomColors? get() = custom.takeIf { useCustom }
}
