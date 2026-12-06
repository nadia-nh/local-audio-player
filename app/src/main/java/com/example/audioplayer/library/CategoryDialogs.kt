package com.example.audioplayer.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.Category
import kotlinx.coroutines.flow.first

/**
 * Lists the categories, to add, edit or delete them. Tapping one opens its edit dialog, which has
 * the delete button. Shows one dialog at a time.
 */
@Composable
fun CategoryManager(
    categories: List<Category>,
    onAction: (LibraryAction) -> Unit,
    onDismiss: () -> Unit,
) {
    // Saved, so that rotation keeps the open dialog.
    var isCreating by rememberSaveable { mutableStateOf(false) }
    var renamingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val renaming = categories.find { it.id == renamingId }
    val deleting = categories.find { it.id == deletingId }

    when {
        isCreating -> CategoryNameDialog(
            title = stringResource(R.string.new_category),
            categories = categories,
            onConfirm = {
                onAction(LibraryAction.CreateCategory(it))
                isCreating = false
            },
            onDismiss = { isCreating = false },
        )
        renaming != null -> CategoryNameDialog(
            title = stringResource(R.string.rename_category),
            categories = categories,
            renaming = renaming,
            onConfirm = {
                onAction(LibraryAction.RenameCategory(renaming.id, it))
                renamingId = null
            },
            onDismiss = { renamingId = null },
            // Away from Save and Cancel, and it still asks before deleting.
            onDelete = {
                renamingId = null
                deletingId = renaming.id
            },
        )
        deleting != null -> AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text(stringResource(R.string.delete_category_title, deleting.name)) },
            text = { Text(stringResource(R.string.delete_category_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAction(LibraryAction.DeleteCategory(deleting.id))
                        deletingId = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
        else -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.categories)) },
            text = {
                CategoryList(
                    categories = categories,
                    onEdit = { renamingId = it },
                )
            },
            confirmButton = {
                TextButton(onClick = { isCreating = true }) {
                    Text(stringResource(R.string.new_category))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            },
        )
    }
}

@Composable
private fun CategoryList(categories: List<Category>, onEdit: (Long) -> Unit) {
    if (categories.isEmpty()) {
        Text(stringResource(R.string.no_categories))
        return
    }
    LazyColumn {
        items(categories, key = { it.id }) { category ->
            // The whole row edits, so there is one big target and nothing next to it to hit by
            // mistake.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.rename)) {
                        onEdit(category.id)
                    }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = category.name,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Asks for a new category's name, or a new name for [renaming]. */
@Composable
private fun CategoryNameDialog(
    title: String,
    categories: List<Category>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    renaming: Category? = null,
    /** Shown below the field when editing; null when adding. */
    onDelete: (() -> Unit)? = null,
) {
    // The cursor starts after the old name, ready to change it.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val old = renaming?.name.orEmpty()
        mutableStateOf(TextFieldValue(old, selection = TextRange(old.length)))
    }
    val name = field.text
    val canSave = isCategoryNameFree(name, categories, renaming?.id)
    val isTaken = name.isNotBlank() && !canSave

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // Focused once the dialog's window is, or the keyboard would not open.
            val focus = remember { FocusRequester() }
            val window = LocalWindowInfo.current
            LaunchedEffect(window) {
                snapshotFlow { window.isWindowFocused }.first { it }
                focus.requestFocus()
            }
            Column {
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = it },
                    modifier = Modifier.focusRequester(focus),
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                    isError = isTaken,
                    supportingText = if (isTaken) {
                        { Text(stringResource(R.string.category_name_taken)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (canSave) onConfirm(name) }),
                )
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.delete_category))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = canSave) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
