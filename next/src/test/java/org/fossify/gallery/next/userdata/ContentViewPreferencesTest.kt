package org.fossify.gallery.next.userdata

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.ContentGroupMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentViewPreferencesTest {
    @Test
    fun reverseAndShowCountRoundTripPerKey() {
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

        assertTrue(folderView.reverseGroups)
        assertFalse(folderView.showCount)
        assertFalse(allView.reverseGroups)
        assertTrue(allView.showCount)
    }

    @Test
    fun missingKeysUseDefaults() {
        val key = encodeFolderKey("/sdcard/Empty")
        val view = mutablePreferencesOf().toContentViewPrefs(key)
        assertFalse(view.reverseGroups)
        assertTrue(view.showCount)
        assertEquals(ContentGroupMode.ModifiedDay, view.groupMode)
        assertFalse(view.showFileName)
    }

    @Test
    fun storedNoneGroupModeIsPreserved() {
        val key = encodeFolderKey("/sdcard/Camera")
        val view = mutablePreferencesOf(
            stringPreferencesKey("${key}_group") to ContentGroupMode.None.name,
        ).toContentViewPrefs(key)
        assertEquals(ContentGroupMode.None, view.groupMode)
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
