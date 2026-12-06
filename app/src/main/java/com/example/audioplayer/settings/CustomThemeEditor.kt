package com.example.audioplayer.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.CustomColors
import com.example.audioplayer.domain.PresetTheme
import com.example.audioplayer.theme.customColorScheme
import com.example.audioplayer.theme.isHardToSee
import com.example.audioplayer.theme.presetColorScheme
import com.example.audioplayer.theme.seed

/** Which of the two custom colors the sliders change. */
private enum class Part { Accent, Background }

private val DraftSaver: Saver<ColorDraft, Any> = listSaver(
    save = { listOf(it.hsv.hue, it.hsv.saturation, it.hsv.brightness, it.hex) },
    restore = {
        ColorDraft(Hsv(it[0] as Float, it[1] as Float, it[2] as Float), it[3] as String)
    },
)

/**
 * Picks the accent and background of the custom theme, starting from [initial]. Only the preview
 * shows them until they are saved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomThemeEditor(
    initial: CustomColors,
    onSave: (CustomColors) -> Unit,
    onCancel: () -> Unit,
) {
    var accent by rememberSaveable(stateSaver = DraftSaver) {
        mutableStateOf(ColorDraft.of(initial.accent))
    }
    var background by rememberSaveable(stateSaver = DraftSaver) {
        mutableStateOf(ColorDraft.of(initial.background))
    }
    var part by rememberSaveable { mutableStateOf(Part.Accent) }
    val draft = if (part == Part.Accent) accent else background
    fun change(new: ColorDraft) {
        if (part == Part.Accent) accent = new else background = new
    }

    BackHandler(onBack = onCancel)
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            // The buttons are up here, where the keyboard can't cover them.
            TopAppBar(
                title = { Text(stringResource(R.string.custom_theme)) },
                actions = {
                    // Not in the accent color, which may be the very thing that can't be seen.
                    TextButton(
                        onClick = onCancel,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = { onSave(CustomColors(accent.argb, background.argb)) },
                        enabled = draft.isHexValid,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(stringResource(R.string.save))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val accentColor = Color(accent.argb)
            val backgroundColor = Color(background.argb)
            Preview(accentColor, backgroundColor)
            // Its room is always taken, as are the lines under the hex field: the controls must not
            // move away from under a finger when a message comes or goes.
            Text(
                text = if (isHardToSee(accentColor, backgroundColor)) {
                    stringResource(R.string.accent_hard_to_see)
                } else {
                    ""
                },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                minLines = 2,
            )
            StartFrom { newAccent, newBackground ->
                accent = ColorDraft.of(newAccent)
                background = ColorDraft.of(newBackground)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Part.entries.forEachIndexed { index, choice ->
                    SegmentedButton(
                        selected = part == choice,
                        onClick = {
                            // Drops a half-typed code, which would otherwise be left unseen.
                            change(draft.tidied())
                            part = choice
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, Part.entries.size),
                    ) {
                        Text(
                            stringResource(
                                when (choice) {
                                    Part.Accent -> R.string.accent
                                    Part.Background -> R.string.background
                                },
                            ),
                        )
                    }
                }
            }
            HexField(draft, ::change)
            Sliders(draft, ::change)
        }
    }
}

/** A small imitation of the library screen, in the colors being picked. */
@Composable
private fun Preview(accent: Color, background: Color) {
    val outline = MaterialTheme.colorScheme.outline
    val description = stringResource(R.string.preview)
    MaterialTheme(colorScheme = customColorScheme(accent, background)) {
        val colors = MaterialTheme.colorScheme
        Surface(
            // One thing to a screen reader: nothing in it can be used.
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {
                contentDescription = description
            },
            color = colors.background,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, outline),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.preview_track),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.secondaryContainer)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(stringResource(R.string.preview_playing), color = colors.primary)
                    Text(
                        text = "02:14",
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinearProgressIndicator(progress = { 0.4f }, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier.size(40.dp).background(colors.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, tint = colors.onPrimary)
                    }
                }
            }
        }
    }
}

/** A circle per preset, which fills in that preset's two colors to change from there. */
@Composable
private fun StartFrom(onPick: (accent: Int, background: Int) -> Unit) {
    // The preset as it would look now, light or dark like the app.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.179f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.start_from),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            PresetTheme.entries.forEach { preset ->
                val description = stringResource(
                    R.string.start_from_preset,
                    stringResource(preset.label),
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            val colors = presetColorScheme(preset, dark)
                            onPick(colors.primary.toArgb(), colors.surface.toArgb())
                        }
                        .semantics { contentDescription = description }
                        .padding(8.dp)
                        .background(preset.seed, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun HexField(draft: ColorDraft, onChange: (ColorDraft) -> Unit) {
    OutlinedTextField(
        value = draft.hex,
        onValueChange = { if (it.length <= 7) onChange(draft.type(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.hex_code)) },
        leadingIcon = {
            Box(
                Modifier
                    .size(24.dp)
                    .background(Color(draft.argb), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            )
        },
        isError = !draft.isHexValid,
        supportingText = {
            Text(if (draft.isHexValid) "" else stringResource(R.string.hex_code_help))
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
    )
}

/** Hue, saturation and brightness, each under a strip showing what it would give. */
@Composable
private fun Sliders(draft: ColorDraft, onChange: (ColorDraft) -> Unit) {
    val (hue, saturation, brightness) = draft.hsv
    Column {
        ColorSlider(
            label = stringResource(R.string.hue),
            value = hue,
            range = 0f..360f,
            strip = (0..360 step 60).map { Color.hsv(it.toFloat(), 1f, 1f) },
            onChange = { onChange(draft.slideTo(draft.hsv.copy(hue = it))) },
        )
        ColorSlider(
            label = stringResource(R.string.saturation),
            value = saturation,
            range = 0f..1f,
            strip = listOf(Color.hsv(hue, 0f, brightness), Color.hsv(hue, 1f, brightness)),
            onChange = { onChange(draft.slideTo(draft.hsv.copy(saturation = it))) },
        )
        ColorSlider(
            label = stringResource(R.string.brightness),
            value = brightness,
            range = 0f..1f,
            strip = listOf(Color.Black, Color.hsv(hue, saturation, 1f)),
            onChange = { onChange(draft.slideTo(draft.hsv.copy(brightness = it))) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    strip: List<Color>,
    onChange: (Float) -> Unit,
) {
    val slider = remember { SliderState(value = value, trackRange = range) }
    // Follows the color when it is typed, or another one is picked to change.
    SideEffect { slider.value = value }
    Column {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(8.dp)
                .background(Brush.horizontalGradient(strip), CircleShape),
        )
        Slider(
            state = slider,
            onValueChange = {
                slider.value = it
                onChange(it)
            },
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}
