package com.example.audioplayer.data.playback

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Remembers which track played last, so it can be resumed after the app is closed. It is kept in
 * preferences, not the database, because the media button receiver must read it immediately.
 */
class LastPlayedStore @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = context.getSharedPreferences("playback", Context.MODE_PRIVATE)

    var trackId: Long?
        get() = preferences.getLong(KEY_TRACK_ID, NONE).takeIf { it != NONE }
        set(value) = preferences.edit().putLong(KEY_TRACK_ID, value ?: NONE).apply()

    fun forget(id: Long) {
        if (trackId == id) trackId = null
    }

    private companion object {
        const val KEY_TRACK_ID = "lastTrackId"
        const val NONE = -1L
    }
}
