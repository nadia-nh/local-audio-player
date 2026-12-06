package com.example.audioplayer.library

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.audioplayer.R
import com.example.audioplayer.domain.PlaybackSpeeds

/** The current speed as a button, which opens the list of speeds. */
@Composable
fun SpeedMenu(speed: Float, onSelect: (Float) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = formatSpeed(speed)
    val description = stringResource(R.string.speed_button, label)
    Box {
        TextButton(
            onClick = { expanded = true },
            // "1.25x" alone would not say what it is.
            modifier = Modifier.semantics { contentDescription = description },
        ) { Text(label) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PlaybackSpeeds.options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(formatSpeed(option)) },
                    leadingIcon = {
                        if (option == speed) Icon(Icons.Filled.Check, contentDescription = null)
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** "1×" for a whole number, else "1.25×". */
internal fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}×" else "$speed×"
