package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentShortcutsTest {
    @Test
    fun parseRoundTripAndDropsUnknown() {
        val raw = "Share,Delete,NotARealAction,Copy,Move,Favorite,Rotate"
        val parsed = parseContentShortcuts(raw)
        assertEquals(
            listOf(
                ContentShortcutAction.Share,
                ContentShortcutAction.Delete,
                ContentShortcutAction.Copy,
                ContentShortcutAction.Move,
                ContentShortcutAction.Favorite,
            ),
            parsed,
        )
        assertEquals(5, parsed.size)
        assertEquals("Share,Delete,Copy,Move,Favorite", encodeContentShortcuts(parsed))
    }

    @Test
    fun blankUsesDefaults() {
        assertEquals(DEFAULT_CONTENT_SHORTCUTS, parseContentShortcuts(null))
        assertEquals(DEFAULT_CONTENT_SHORTCUTS, parseContentShortcuts("   "))
        assertEquals(DEFAULT_CONTENT_SHORTCUTS, parseContentShortcuts("Nope,StillNope"))
    }

    @Test
    fun sanitizeRejectsMoreThanFive() {
        val six = listOf(
            ContentShortcutAction.Share,
            ContentShortcutAction.Delete,
            ContentShortcutAction.Copy,
            ContentShortcutAction.Move,
            ContentShortcutAction.Favorite,
            ContentShortcutAction.Rotate,
        )
        assertNull(sanitizeContentShortcutsForSave(six))
        assertEquals(
            listOf(ContentShortcutAction.Share, ContentShortcutAction.Delete),
            sanitizeContentShortcutsForSave(
                listOf(ContentShortcutAction.Share, ContentShortcutAction.Delete, ContentShortcutAction.Share),
            ),
        )
    }

    @Test
    fun recycleDefaultsWhenUnset() {
        val shown = effectiveContentShortcuts(DEFAULT_CONTENT_SHORTCUTS, isRecycleBin = true)
        assertEquals(DEFAULT_RECYCLE_SHORTCUTS, shown)
        assertTrue(ContentShortcutAction.Share !in shown)
    }

    @Test
    fun keysDoNotCollideAcrossFolders() {
        val a = org.fossify.gallery.next.userdata.encodeFolderKey("/sdcard/A")
        val b = org.fossify.gallery.next.userdata.encodeFolderKey("/sdcard/B")
        assertTrue(a != b)
        assertEquals("${a}_shortcuts", "${a}_${org.fossify.gallery.next.userdata.ContentViewPreferences.SHORTCUTS_KEY_SUFFIX}")
    }
}
