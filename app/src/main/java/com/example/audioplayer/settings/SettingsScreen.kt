package com.example.audioplayer.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.CustomColors
import com.example.audioplayer.domain.PresetTheme
import com.example.audioplayer.domain.ThemeMode
import com.example.audioplayer.domain.ThemeSettings
import com.example.audioplayer.theme.contrast
import com.example.audioplayer.theme.seed

/** For now, only how the app is colored. A choice applies at once, but custom colors on saving. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    theme: ThemeSettings,
    onAction: (SettingsAction) -> Unit,
    onClose: () -> Unit,
) {
    var isEditingCustom by rememberSaveable { mutableStateOf(false) }
    // Held here, so that the page keeps its place while the editor covers it.
    val scrollState = rememberScrollState()
    if (isEditingCustom) {
        val colors = MaterialTheme.colorScheme
        CustomThemeEditor(
            // The first custom theme starts out as what is on screen.
            initial = theme.custom
                ?: CustomColors(colors.primary.toArgb(), colors.surface.toArgb()),
            onSave = {
                onAction(SettingsAction.SaveCustom(it))
                isEditingCustom = false
            },
            onCancel = { isEditingCustom = false },
        )
        return
    }
    val isCustom = theme.activeCustom != null

    BackHandler(onBack = onClose)
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionTitle(stringResource(R.string.colors))
            FlowRow(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetTheme.entries.forEach { preset ->
                    Swatch(
                        color = preset.seed,
                        name = stringResource(preset.label),
                        selected = !isCustom && theme.preset == preset,
                        onClick = { onAction(SettingsAction.SelectPreset(preset)) },
                    )
                }
                Swatch(
                    color = theme.custom?.let { Color(it.accent) }
                        ?: MaterialTheme.colorScheme.surfaceContainerHighest,
                    name = stringResource(R.string.theme_custom),
                    selected = isCustom,
                    icon = Icons.Filled.Palette,
                    onClick = {
                        // There is nothing to go back to before colors have been saved once.
                        if (theme.custom == null) {
                            isEditingCustom = true
                        } else {
                            onAction(SettingsAction.SelectCustom)
                        }
                    },
                )
            }
            if (isCustom) {
                // Not in the accent color, which may be hard to see on the custom background.
                OutlinedButton(
                    onClick = { isEditingCustom = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Text(stringResource(R.string.edit_custom_colors))
                }
            }
            SectionTitle(stringResource(R.string.light_or_dark))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = theme.mode == mode,
                        onClick = { onAction(SettingsAction.SelectMode(mode)) },
                        enabled = !isCustom,
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                    ) {
                        Text(stringResource(mode.label))
                    }
                }
            }
            if (isCustom) {
                Text(
                    text = stringResource(R.string.mode_off_for_custom),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** A circle of [color] with its name below. The selected one is ringed and ticked. */
@Composable
private fun Swatch(
    color: Color,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    // Shown while not selected.
    icon: ImageVector? = null,
) {
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ring = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent
        Box(
            modifier = Modifier
                .size(56.dp)
                .border(2.dp, ring, CircleShape)
                .padding(5.dp)
                .background(color, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val shown = if (selected) Icons.Filled.Check else icon
            if (shown != null) {
                // The name and the selected state already say it.
                Icon(
                    shown,
                    contentDescription = null,
                    tint = if (contrast(Color.White, color) >= 3f) Color.White else Color.Black,
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}

internal val PresetTheme.label: Int
    get() = when (this) {
        PresetTheme.Purple -> R.string.theme_purple
        PresetTheme.Blue -> R.string.theme_blue
        PresetTheme.Teal -> R.string.theme_teal
        PresetTheme.Green -> R.string.theme_green
        PresetTheme.Orange -> R.string.theme_orange
        PresetTheme.Red -> R.string.theme_red
        PresetTheme.Pink -> R.string.theme_pink
    }

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.System -> R.string.mode_system
        ThemeMode.Light -> R.string.mode_light
        ThemeMode.Dark -> R.string.mode_dark
    }
