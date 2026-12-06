package com.example.audioplayer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FakePlaybackControllerTest {

    private val player = FakePlaybackController()
    private val track = Track(
        id = 1,
        uri = "content://a",
        title = "a",
        durationMs = 100_000,
        positionMs = 40_000,
    )

    @Test
    fun playStartsAtTheSavedPosition() {
        player.play(listOf(track), startIndex = 0)

        assertEquals(40_000L, player.state.value.positionMs)
        assertEquals(true, player.state.value.isPlaying)
    }

    @Test
    fun skipsStayInsideTheTrack() {
        player.play(listOf(track), startIndex = 0)

        player.skipForward()
        player.skipForward()
        player.skipForward()
        assertEquals(100_000L, player.state.value.positionMs)

        repeat(4) { player.skipBack() }
        assertEquals(0L, player.state.value.positionMs)
    }

    @Test
    fun theSpeedIsKeptForTheNextTrackAndAfterAStop() {
        player.setSpeed(1.5f)
        player.play(listOf(track), startIndex = 0)
        assertEquals(1.5f, player.state.value.speed, 0f)

        player.stop()
        assertEquals(1.5f, player.state.value.speed, 0f)
    }

    @Test
    fun aSleepTimerCanBeStartedReplacedAndCancelled() {
        player.play(listOf(track), startIndex = 0)

        player.setSleepTimer(SleepTimer.After(30))
        assertEquals(SleepTimerStatus(false, 30 * 60_000L), player.state.value.sleepTimer)

        player.setSleepTimer(SleepTimer.EndOfTrack)
        assertEquals(true, player.state.value.sleepTimer?.atEndOfTrack)

        player.setSleepTimer(null)
        assertEquals(null, player.state.value.sleepTimer)
    }

    @Test
    fun stopEndsTheSleepTimer() {
        player.play(listOf(track), startIndex = 0)
        player.setSleepTimer(SleepTimer.After(15))

        player.stop()

        assertEquals(null, player.state.value.sleepTimer)
    }

    @Test
    fun stopClearsTheCurrentTrack() {
        player.play(listOf(track), startIndex = 0)

        player.stop()

        assertEquals(PlaybackState(), player.state.value)
    }
}
