package org.fossify.gallery.next.userdata

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.ContentGroupGranularity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentViewPreferencesTest {
    @Test
    fun showCountRoundTripsPerKey() {
        val folder = encodeFolderKey("/sdcard/Camera")
        val all = encodeFolderKey(ALL_CONTENT_KEY)
        assertNotEquals(folder, all)

        val prefs = mutablePreferencesOf(
            booleanPreferencesKey("${folder}_group_rev") to true,
            booleanPreferencesKey("${folder}_show_count") to false,
            booleanPreferencesKey("${all}_group_rev") to false,
            booleanPreferencesKey("${all}_show_count") to true,
        )

        val folderView = prefs.toContentViewPrefs(folder)
        val allView = prefs.toContentViewPrefs(all)

        assertFalse(folderView.showCount)
        assertTrue(allView.showCount)
        assertEquals(ContentGroupGranularity.None, folderView.groupGranularity)
    }

    @Test
    fun missingKeysUseDefaults() {
        val key = encodeFolderKey("/sdcard/Empty")
        val view = mutablePreferencesOf().toContentViewPrefs(key)
        assertTrue(view.showCount)
        assertEquals(ContentGroupGranularity.None, view.groupGranularity)
        assertFalse(view.showFileName)
    }

    @Test
    fun storedNoneGroupModeIsPreserved() {
        val key = encodeFolderKey("/sdcard/Camera")
        val view = mutablePreferencesOf(
            stringPreferencesKey("${key}_group") to "None",
        ).toContentViewPrefs(key)
        assertEquals(ContentGroupGranularity.None, view.groupGranularity)
    }

    @Test
    fun legacyGroupNamesMapOntoGranularity() {
        val key = encodeFolderKey("/sdcard/Camera")
        assertEquals(
            ContentGroupGranularity.Day,
            mutablePreferencesOf(
                stringPreferencesKey("${key}_group") to "ModifiedDay",
            ).toContentViewPrefs(key).groupGranularity,
        )
        assertEquals(
            ContentGroupGranularity.Day,
            mutablePreferencesOf(
                stringPreferencesKey("${key}_group") to "TakenDay",
            ).toContentViewPrefs(key).groupGranularity,
        )
        assertEquals(
            ContentGroupGranularity.Month,
            mutablePreferencesOf(
                stringPreferencesKey("${key}_group") to "TakenMonth",
            ).toContentViewPrefs(key).groupGranularity,
        )
        assertEquals(
            ContentGroupGranularity.None,
            mutablePreferencesOf(
                stringPreferencesKey("${key}_group") to "Folder",
            ).toContentViewPrefs(key).groupGranularity,
        )
        assertEquals(
            ContentGroupGranularity.Year,
            mutablePreferencesOf(
                stringPreferencesKey("${key}_group") to "Year",
            ).toContentViewPrefs(key).groupGranularity,
        )
    }

    @Test
    fun storedShowFileNameTrueIsPreserved() {
        val key = encodeFolderKey("/sdcard/Camera")
        val view = mutablePreferencesOf(
            booleanPreferencesKey("${key}_show_name") to true,
        ).toContentViewPrefs(key)
        assertTrue(view.showFileName)
    }
}
