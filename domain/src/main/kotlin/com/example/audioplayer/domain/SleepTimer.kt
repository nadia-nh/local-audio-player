package com.example.audioplayer.domain

/** A sleep timer that can be started. It pauses playback; it does not stop the session. */
sealed interface SleepTimer {
    /** Pauses after [minutes], fading the sound out over the last few seconds. */
    data class After(val minutes: Int) : SleepTimer

    /** Pauses at the end of the current track, even if it would loop or move on to the next. */
    data object EndOfTrack : SleepTimer
}

/** The timers on offer. */
object SleepTimers {
    val options: List<SleepTimer> = listOf(
        SleepTimer.After(15),
        SleepTimer.After(30),
        SleepTimer.After(45),
        SleepTimer.After(60),
        SleepTimer.EndOfTrack,
    )
}

/** A sleep timer that is running. [remainingMs] means nothing when it is [atEndOfTrack]. */
data class SleepTimerStatus(val atEndOfTrack: Boolean, val remainingMs: Long)
