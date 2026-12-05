package com.example.audioplayer.data.playback

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver

/** Starts [PlaybackService] when play is pressed on a headset while it isn't running. */
@OptIn(UnstableApi::class)
class ResumptionReceiver : MediaButtonReceiver() {
    // A service started this way must show a notification, or Android stops the app. With nothing
    // to resume there would be none, so don't start it.
    override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean =
        LastPlayedStore(context.applicationContext).trackId != null
}
