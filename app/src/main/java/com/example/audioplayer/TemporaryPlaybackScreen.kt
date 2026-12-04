package com.example.audioplayer

import android.content.ComponentName
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.audioplayer.data.playback.PlaybackService

/** Temporary, to try the playback service until step 5: picks one file and plays it. */
@Composable
fun TemporaryPlaybackScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    var controller by remember { mutableStateOf<MediaController?>(null) }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            { if (!future.isCancelled) controller = future.get() },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            controller = null
            MediaController.releaseFuture(future)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        controller?.run {
            val request = MediaItem.RequestMetadata.Builder().setMediaUri(uri).build()
            setMediaItem(MediaItem.Builder().setRequestMetadata(request).build())
            prepare()
            play()
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Button(
            onClick = { picker.launch(arrayOf("audio/*")) },
            enabled = controller != null,
        ) {
            Text("Pick and play a file")
        }
    }
}
