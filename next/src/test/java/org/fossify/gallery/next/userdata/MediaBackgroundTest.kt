package org.fossify.gallery.next.userdata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaBackgroundTest {
    @Test
    fun unknownAndMissingNamesFallBackToFollowTheme() {
        assertEquals(MediaBackgroundMode.FollowTheme, mediaBackgroundModeOf(null))
        assertEquals(MediaBackgroundMode.FollowTheme, mediaBackgroundModeOf(""))
        assertEquals(MediaBackgroundMode.FollowTheme, mediaBackgroundModeOf("neon"))
        assertEquals(MediaBackgroundMode.Dark, mediaBackgroundModeOf("Dark"))
        assertEquals(MediaBackgroundMode.Black, mediaBackgroundModeOf("Black"))
    }

    @Test
    fun backdropIsDarkFollowsThemeOnlyForFollowTheme() {
        assertFalse(backdropIsDark(MediaBackgroundMode.FollowTheme, themeIsDark = false))
        assertTrue(backdropIsDark(MediaBackgroundMode.FollowTheme, themeIsDark = true))
        assertTrue(backdropIsDark(MediaBackgroundMode.Dark, themeIsDark = false))
        assertTrue(backdropIsDark(MediaBackgroundMode.Dark, themeIsDark = true))
        assertTrue(backdropIsDark(MediaBackgroundMode.Black, themeIsDark = false))
        assertTrue(backdropIsDark(MediaBackgroundMode.Black, themeIsDark = true))
    }

    @Test
    fun unsetStaysUnsetUntilAdopted() {
        val fresh = AppSettingsFile()
        assertEquals(MEDIA_BACKGROUND_UNSET, fresh.mediaBackground)
        assertEquals(MediaBackgroundMode.FollowTheme, fresh.resolvedMediaBackground())
    }

    @Test
    fun legacyValueIsAdoptedOnlyOnce() {
        val adopted = adoptLegacyMediaBackground(AppSettingsFile(), MediaBackgroundMode.Black)
        assertEquals(MediaBackgroundMode.Black.name, adopted.mediaBackground)

        // A user who later picks follow-theme keeps it: the value is no longer unset.
        val chosen = adopted.copy(mediaBackground = MediaBackgroundMode.FollowTheme.name)
        assertEquals(chosen, adoptLegacyMediaBackground(chosen, MediaBackgroundMode.Black))
    }

    @Test
    fun missingLegacyValueLeavesSettingsUntouched() {
        val fresh = AppSettingsFile()
        assertEquals(fresh, adoptLegacyMediaBackground(fresh, null))
    }

    @Test
    fun normalizedKeepsUnsetAndClampsInvalidNames() {
        assertEquals(
            MEDIA_BACKGROUND_UNSET,
            AppSettingsFile(mediaBackground = "").normalized().mediaBackground,
        )
        assertEquals(
            MediaBackgroundMode.FollowTheme.name,
            AppSettingsFile(mediaBackground = "neon").normalized().mediaBackground,
        )
        assertEquals(
            MediaBackgroundMode.Dark.name,
            AppSettingsFile(mediaBackground = "Dark").normalized().mediaBackground,
        )
    }
}
