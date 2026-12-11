package org.fossify.gallery.next.userdata

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerPreferencesTest {
    @Test
    fun gestureFlagsRoundTrip() {
        val prefs = mutablePreferencesOf(
            ViewerPreferences.KEY_ZOOM to false,
            ViewerPreferences.KEY_DOUBLE_TAP to false,
            ViewerPreferences.KEY_ONE_TO_ONE to false,
            ViewerPreferences.KEY_ROTATE to false,
            ViewerPreferences.KEY_SWIPE_DOWN to false,
            ViewerPreferences.KEY_MAX_BRIGHTNESS to true,
            ViewerPreferences.KEY_KEEP_SCREEN_ON to true,
        )
        val view = prefs.toViewerPrefs()
        assertFalse(view.allowZoom)
        assertFalse(view.allowDoubleTap)
        assertFalse(view.allowOneToOne)
        assertFalse(view.allowRotate)
        assertFalse(view.allowSwipeDownClose)
        assertTrue(view.maxBrightness)
        assertTrue(view.keepScreenOn)
    }

    @Test
    fun defaultsAllowGestures() {
        val view = mutablePreferencesOf().toViewerPrefs()
        assertTrue(view.allowZoom)
        assertTrue(view.allowDoubleTap)
        assertTrue(view.allowOneToOne)
        assertTrue(view.allowRotate)
        assertTrue(view.allowSwipeDownClose)
    }

    @Test
    fun legacyVideoBackgroundDefaultsToFollowTheme() {
        assertEquals(
            MediaBackgroundMode.FollowTheme,
            mutablePreferencesOf().toViewerPrefs().videoBackground,
        )
    }

    @Test
    fun legacyVideoBackgroundReadsStoredMode() {
        val prefs = mutablePreferencesOf(
            ViewerPreferences.KEY_VIDEO_BACKGROUND to MediaBackgroundMode.Black.name,
        )
        assertEquals(MediaBackgroundMode.Black, prefs.toViewerPrefs().videoBackground)
    }

    @Test
    fun legacyVideoBackgroundFallsBackOnUnknownName() {
        val prefs = mutablePreferencesOf(
            ViewerPreferences.KEY_VIDEO_BACKGROUND to "neon",
        )
        assertEquals(MediaBackgroundMode.FollowTheme, prefs.toViewerPrefs().videoBackground)
    }
}
