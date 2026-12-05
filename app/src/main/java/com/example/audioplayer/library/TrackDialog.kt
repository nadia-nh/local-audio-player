package com.example.audioplayer.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.Category

/** Puts one track in categories, or removes it from the library. */
@Composable
fun TrackDialog(
    editor: TrackEditor,
    categories: List<Category>,
    onAction: (LibraryAction) -> Unit,
) {
    val track = editor.track
    // The ticks are only a draft until Save. Saved, so that rotation keeps them.
    var selected by rememberSaveable(track.id) {
        mutableStateOf(editor.categoryIds.toLongArray())
    }
    var isConfirmingRemoval by rememberSaveable(track.id) { mutableStateOf(false) }

    if (isConfirmingRemoval) {
        AlertDialog(
            onDismissRequest = { isConfirmingRemoval = false },
            title = { Text(stringResource(R.string.remove_track_title, track.title)) },
            text = { Text(stringResource(R.string.remove_track_message)) },
            confirmButton = {
                TextButton(
                    onClick = { onAction(LibraryAction.RemoveTrack(track.id)) },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { isConfirmingRemoval = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { onAction(LibraryAction.CloseEditor) },
        title = { Text(track.title) },
        text = {
            Column {
                if (categories.isEmpty()) {
                    Text(stringResource(R.string.no_categories_to_assign))
                }
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(categories, key = { it.id }) { category ->
                        CategoryCheckbox(
                            name = category.name,
                            isChecked = category.id in selected,
                            onCheckedChange = { isChecked ->
                                selected = if (isChecked) {
                                    selected + category.id
                                } else {
                                    selected.filter { it != category.id }.toLongArray()
                                }
                            },
                        )
                    }
                }
                // Set apart from the ticks, as it does not wait for Save.
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                TextButton(
                    onClick = { isConfirmingRemoval = true },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Text(
                        text = stringResource(R.string.remove_from_library),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAction(LibraryAction.SetTrackCategories(track.id, selected.toSet()))
                },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = { onAction(LibraryAction.CloseEditor) }) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun CategoryCheckbox(name: String, isChecked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isChecked, onCheckedChange = null)
        Text(name)
    }
}
