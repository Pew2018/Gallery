package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPlaybackControlsTest {
    @Test
    fun hold2xRestoresBaseOnRelease() {
        val started = beginHold2x(1.5f)
        assertTrue(started.holding)
        assertEquals(2f, holdPlaybackSpeed(started), 0f)
        val ended = endHold2x(started)
        assertFalse(ended.holding)
        assertEquals(1.5f, holdPlaybackSpeed(ended), 0f)
    }

    @Test
    fun volumeDragUpIncreases() {
        // dragPx negative = finger moves up → volume up
        val next = volumeAfterVerticalDrag(0.5f, dragPx = -100f, sensitivity = 0.0025f)
        assertEquals(0.75f, next, 0.001f)
    }

    @Test
    fun volumeClamped() {
        assertEquals(1f, volumeAfterVerticalDrag(0.9f, -200f), 0.001f)
        assertEquals(0f, volumeAfterVerticalDrag(0.1f, 200f), 0.001f)
    }

    @Test
    fun playTapAtEndRestartsFromTop() {
        // Ended players report isPlaying == false; the tap must restart, not just flip a flag.
        assertEquals(VideoPlayAction.Restart, nextPlayAction(ended = true, isPlaying = false))
        // Even if a stale isPlaying value said true, ENDED wins.
        assertEquals(VideoPlayAction.Restart, nextPlayAction(ended = true, isPlaying = true))
    }

    @Test
    fun playTapTogglesWhilePlaying() {
        assertEquals(VideoPlayAction.Pause, nextPlayAction(ended = false, isPlaying = true))
        assertEquals(VideoPlayAction.Play, nextPlayAction(ended = false, isPlaying = false))
    }
}
