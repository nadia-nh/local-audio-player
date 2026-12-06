package com.example.audioplayer.theme

import android.graphics.Color.TRANSPARENT
import android.graphics.Color.argb
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.audioplayer.domain.ThemeMode
import com.example.audioplayer.domain.ThemeSettings

/** [content] in the chosen colors, with system bar icons that show up against them. */
@Composable
fun AppTheme(settings: ThemeSettings, content: @Composable () -> Unit) {
    val custom = settings.activeCustom
    val colors = if (custom != null) {
        customColorScheme(accent = Color(custom.accent), background = Color(custom.background))
    } else {
        val dark = when (settings.mode) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
        presetColorScheme(settings.preset, dark)
    }
    // Judged from the background, which also covers a custom theme.
    SystemBars(dark = colors.background.luminance() < MIDDLE_LUMINANCE)
    MaterialTheme(colorScheme = colors, content = content)
}

/**
 * Draws behind the system bars, with light icons on a [dark] app. By default the icons would
 * follow the phone's theme, not the app's.
 */
@Composable
private fun SystemBars(dark: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    DisposableEffect(activity, dark) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { dark },
            // The scrims are the library's defaults, seen behind three-button navigation.
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = argb(0xe6, 0xFF, 0xFF, 0xFF),
                darkScrim = argb(0x80, 0x1b, 0x1b, 0x1b),
            ) { dark },
        )
        onDispose {}
    }
}

/** The luminance at which black and white text are equally easy to read. */
private const val MIDDLE_LUMINANCE = 0.179f
