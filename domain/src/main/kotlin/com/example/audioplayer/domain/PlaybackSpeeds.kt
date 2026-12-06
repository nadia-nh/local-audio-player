package com.example.audioplayer.domain

/** The playback speeds on offer, as multiples of normal. */
object PlaybackSpeeds {
    const val NORMAL = 1f

    val options = listOf(0.75f, NORMAL, 1.25f, 1.5f, 1.75f, 2f)
}
