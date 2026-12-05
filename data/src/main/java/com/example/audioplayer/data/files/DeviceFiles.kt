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
    /** The picture embedded in the file, if any. */
    val picture: ByteArray?,
)

/** A folder that holds audio files. */
data class AudioFolder(
    /** Tells folders apart, as two can have the same name. */
    val key: String,
    val name: String,
    /** The cover image in the folder, if there is one. */
    val cover: Uri?,
    val files: List<Uri>,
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
        var picture: ByteArray? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0
            picture = retriever.embeddedPicture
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
            picture = picture,
        )
    }

    /** The folders with audio in the picked folder [treeUri]: itself and its subfolders. */
    fun audioFoldersIn(treeUri: Uri): List<AudioFolder> {
        val found = mutableListOf<AudioFolder>()
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val folders = ArrayDeque(listOf(rootId to folderName(treeUri, rootId)))
        val visited = mutableSetOf<String>()
        val columns = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_DISPLAY_NAME,
        )
        while (folders.isNotEmpty()) {
            val (folder, name) = folders.removeFirst()
            if (!visited.add(folder)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folder)
            val files = mutableListOf<Uri>()
            val covers = mutableMapOf<String, Uri>()
            // A folder that cannot be listed is skipped; the others are still imported.
            try {
                resolver.query(children, columns, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getString(0)
                        val type = cursor.getString(1).orEmpty()
                        val childName = cursor.getString(2).orEmpty()
                        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                        if (type == Document.MIME_TYPE_DIR) {
                            folders.add(id to childName)
                        } else if (isAudio(type)) {
                            files.add(uri)
                        } else if (childName.lowercase() in COVER_NAMES) {
                            covers[childName.lowercase()] = uri
                        }
                    }
                }
            } catch (e: RuntimeException) {
                // Skipped, as described above.
            }
            if (files.isNotEmpty()) {
                val cover = COVER_NAMES.firstNotNullOfOrNull { covers[it] }
                found.add(AudioFolder("${treeUri.authority}/$folder", name, cover, files))
            }
        }
        return found
    }

    /** The content of a cover image, or null if it cannot be read. */
    fun readImage(uri: Uri): ByteArray? = runCatching {
        val size = nameAndSize(uri)?.second
        if (size != null && size > MAX_IMAGE_BYTES) return null
        resolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull()

    // The picked folder has no listing to take its name from.
    private fun folderName(treeUri: Uri, documentId: String): String {
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        return runCatching { nameAndSize(uri)?.first }.getOrNull()
            ?: documentId.substringAfterLast('/').substringAfterLast(':')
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

        // In order of preference.
        val COVER_NAMES = listOf(
            "cover.jpg", "cover.jpeg", "cover.png", "folder.jpg", "folder.jpeg", "folder.png",
        )
        const val MAX_IMAGE_BYTES = 20L * 1024 * 1024
    }
}
