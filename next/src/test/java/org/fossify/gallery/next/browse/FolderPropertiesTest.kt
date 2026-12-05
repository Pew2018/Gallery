package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderPropertiesTest {
    @Test
    fun marksHiddenAndExcluded() {
        val album = PresentedAlbum(
            path = "/sdcard/Hidden/Cam",
            name = "Cam",
            count = 3,
            coverPath = null,
            modifiedAt = 10L,
            sizeBytes = 100L,
            takenAt = null,
            pinned = false,
            customOrder = null,
        )
        val view = folderPropertiesView(
            album = album,
            hiddenPaths = setOf("/sdcard/Hidden/Cam"),
            excludedPrefixes = setOf("/sdcard/Hidden"),
        )
        assertTrue(view.hidden)
        assertTrue(view.excluded)
        assertEquals(3, view.count)
        assertEquals(100L, view.sizeBytes)
    }

    @Test
    fun notExcludedWhenPrefixDifferent() {
        val album = PresentedAlbum(
            path = "/sdcard/DCIM",
            name = "DCIM",
            count = 0,
            coverPath = null,
            modifiedAt = 0L,
            sizeBytes = 0L,
            takenAt = null,
            pinned = false,
            customOrder = null,
        )
        val view = folderPropertiesView(album, emptySet(), setOf("/sdcard/Other"))
        assertFalse(view.hidden)
        assertFalse(view.excluded)
    }
}
