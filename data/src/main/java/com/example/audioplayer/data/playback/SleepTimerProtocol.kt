package com.example.audioplayer.data.playback

/**
 * What the app's controller and the service say to one another about the sleep timer. The timer
 * runs in the service, so it keeps going with the screen off. The controller starts and cancels it
 * with custom commands, and the service publishes it in the session's extras.
 */
internal object SleepTimerProtocol {
    const val COMMAND_SET = "com.example.audioplayer.SLEEP_SET"
    const val COMMAND_CANCEL = "com.example.audioplayer.SLEEP_CANCEL"

    /** Argument of [COMMAND_SET]: minutes, or 0 for the end of the track. */
    const val ARG_MINUTES = "minutes"

    /** Extra: when the timer fires, in wall-clock milliseconds, or 0 if there is none. */
    const val EXTRA_DEADLINE = "sleepDeadlineMs"

    /** Extra: true while the timer waits for the end of the track. */
    const val EXTRA_END_OF_TRACK = "sleepEndOfTrack"
}
