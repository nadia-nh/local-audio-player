package com.example.audioplayer.library

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import com.example.audioplayer.domain.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The picture to show for a track: its own, else its folder's cover. */
val Track.coverPath: String? get() = artworkPath ?: folder?.coverPath

/**
 * The picture at [path], cropped to fill, or [placeholder] while there is none to show. It is
 * decoration beside a name, so it has no description.
 */
@Composable
fun Artwork(path: String?, placeholder: ImageVector, modifier: Modifier = Modifier) {
    var image by remember(path) { mutableStateOf(path?.let { images[it] }) }
    LaunchedEffect(path) {
        if (path != null && image == null) {
            image = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(path)?.asImageBitmap()?.also { images.put(path, it) }
            }
        }
    }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = image
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = placeholder,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.5f),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Decoded pictures, so that scrolling back does not flash the placeholder. A file's name comes
// from its content, so an entry never goes stale. Sized in kilobytes.
private val images = object : LruCache<String, ImageBitmap>(16 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4 / 1024
}
