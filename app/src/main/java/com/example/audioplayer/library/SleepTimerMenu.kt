package com.example.audioplayer.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.SleepTimer
import com.example.audioplayer.domain.SleepTimerStatus
import com.example.audioplayer.domain.SleepTimers

/**
 * A moon, which opens the list of timers. While one runs it shows the time left, or that it waits
 * for the end of the track, and the list offers to turn it off.
 */
@Composable
fun SleepTimerMenu(status: SleepTimerStatus?, onSelect: (SleepTimer?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        if (status == null) {
            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Filled.Bedtime, stringResource(R.string.sleep_timer))
            }
        } else {
            val label = if (status.atEndOfTrack) {
                stringResource(R.string.sleep_timer_active_end)
            } else {
                formatRemaining(status.remainingMs)
            }
            val description = stringResource(R.string.sleep_timer_active, label)
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.semantics { contentDescription = description },
            ) {
                Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (status != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sleep_timer_off)) },
                    leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onSelect(null)
                    },
                )
            }
            SleepTimers.options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun label(timer: SleepTimer): String = when (timer) {
    is SleepTimer.After ->
        pluralStringResource(R.plurals.sleep_timer_minutes, timer.minutes, timer.minutes)
    SleepTimer.EndOfTrack -> stringResource(R.string.sleep_timer_end_of_track)
}

/** "14:59", or "1:00:00" from an hour up. Rounds up, so a timer starts at its full length. */
internal fun formatRemaining(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0) + 999) / 1000
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, rest)
    } else {
        "%d:%02d".format(minutes, rest)
    }
}
