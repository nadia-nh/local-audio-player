package com.example.audioplayer.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.audioplayer.R
import com.example.audioplayer.domain.ImportProgress
import com.example.audioplayer.domain.ImportResult

/** While an import runs: how far it has got, or a bar that only moves while files are sought. */
@Composable
fun ImportBanner(progress: ImportProgress, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (progress.total > 0) {
            Text(
                text = stringResource(R.string.importing_progress, progress.done, progress.total),
                style = MaterialTheme.typography.labelLarge,
            )
            LinearProgressIndicator(
                progress = { progress.done.toFloat() / progress.total },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        } else {
            Text(
                text = stringResource(R.string.importing_search),
                style = MaterialTheme.typography.labelLarge,
            )
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        }
    }
}

/** For example "Added 12 tracks, 2 already in the library, 1 skipped". */
@Composable
fun importMessage(result: ImportResult): String {
    if (result.failed) return stringResource(R.string.import_failed)
    if (result.isEmpty) return stringResource(R.string.import_none)
    val parts = buildList {
        add(
            if (result.added > 0) {
                pluralStringResource(R.plurals.import_added, result.added, result.added)
            } else {
                stringResource(R.string.import_nothing_new)
            },
        )
        if (result.alreadyThere > 0) {
            add(stringResource(R.string.import_already_there, result.alreadyThere))
        }
        if (result.skipped > 0) add(stringResource(R.string.import_skipped, result.skipped))
    }
    return parts.joinToString(", ")
}
