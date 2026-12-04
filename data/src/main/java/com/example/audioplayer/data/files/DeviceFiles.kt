package com.example.audioplayer.data.files

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** What the library records about a file. */
data class AudioFile(
    val uri: String,
    val fileName: String,
    val sizeBytes: Long?,
    val title: String,
    val durationMs: Long,
)

/** Files the user picked, reached through the Storage Access Framework. Calls here block. */
class DeviceFiles @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val resolver = context.contentResolver

    /** Keeps read access to a picked file or folder across restarts. False if not allowed. */
    fun keepReadAccess(uri: Uri): Boolean = runCatching {
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }.isSuccess

    /** Returns null for a playlist, or a file that cannot be opened at all. */
    fun read(uri: Uri): AudioFile? {
        // The file picker offers playlists as audio.
        if (runCatching { resolver.getType(uri) }.getOrNull() in PLAYLIST_TYPES) return null
        val (fileName, sizeBytes) = runCatching { nameAndSize(uri) }.getOrNull() ?: return null
        var title: String? = null
        var durationMs = 0L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0
        } catch (e: RuntimeException) {
            // Unreadable metadata: keep the file, so that playing it reports what is wrong.
        } finally {
            retriever.release()
        }
        return AudioFile(
            uri = uri.toString(),
            fileName = fileName,
            sizeBytes = sizeBytes,
            title = title?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.'),
            durationMs = durationMs,
        )
    }

    /** The audio files in the picked folder [treeUri], including its subfolders. */
    fun audioFilesIn(treeUri: Uri): List<Uri> {
        val found = mutableListOf<Uri>()
        val folders = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(treeUri)))
        val visited = mutableSetOf<String>()
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE)
        while (folders.isNotEmpty()) {
            val folder = folders.removeFirst()
            if (!visited.add(folder)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folder)
            // A folder that cannot be listed is skipped; the others are still imported.
            try {
                resolver.query(children, columns, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0)
                        val type = cursor.getString(1).orEmpty()
                        if (type == Document.MIME_TYPE_DIR) {
                            folders.add(id)
                        } else if (isAudio(type)) {
                            found.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, id))
                        }
                    }
                }
            } catch (e: RuntimeException) {
                // Skipped, as described above.
            }
        }
        return found
    }

    // Playlists are listed under audio/ too, but are not audio.
    private fun isAudio(type: String) =
        (type.startsWith("audio/") && type !in PLAYLIST_TYPES) || type == "application/ogg"

    private fun nameAndSize(uri: Uri): Pair<String, Long?>? {
        val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return resolver.query(uri, columns, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val name = cursor.getString(0) ?: return@use null
            name to if (cursor.isNull(1)) null else cursor.getLong(1)
        }
    }

    private companion object {
        val PLAYLIST_TYPES = setOf("audio/x-mpegurl", "audio/mpegurl", "audio/x-scpls")
    }
}
