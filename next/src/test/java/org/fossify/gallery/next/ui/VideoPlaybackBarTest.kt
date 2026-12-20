package org.fossify.gallery.next.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPlaybackBarTest {

    @Test
    fun playPauseExpandsTouchTargetWithoutGrowingTheVisualCircle() {
        // Visual circle and glyph stay exactly as before (48dp / 24dp).
        assertEquals(48.dp, PlayButtonSize)
        // The clickable target fills the 56dp action row so taps around the circle land.
        assertEquals(56.dp, PlayButtonTouchTargetSize)
        assertTrue(PlayButtonTouchTargetSize > PlayButtonSize)
    }
}
