package com.example.audioplayer.data.playback

import android.content.Context
import com.example.audioplayer.domain.PlaybackSpeeds
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Remembers the playback speed, so it holds for every track and after the app is closed. The
 * service reads it when it starts and saves it whenever the speed changes.
 */
class SpeedStore @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = context.getSharedPreferences("playback", Context.MODE_PRIVATE)

    var speed: Float
        get() = preferences.getFloat(KEY_SPEED, PlaybackSpeeds.NORMAL).takeIf { it > 0f }
            ?: PlaybackSpeeds.NORMAL
        set(value) = preferences.edit().putFloat(KEY_SPEED, value).apply()

    private companion object {
        const val KEY_SPEED = "speed"
    }
}
