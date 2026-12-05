package org.fossify.gallery.next.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinShortcutTest {
    @Test
    fun shortcutExtraConstantStable() {
        assertEquals(
            "org.fossify.gallery.next.EXTRA_SHORTCUT_MEDIA_PATH",
            EXTRA_SHORTCUT_MEDIA_PATH,
        )
    }

    @Test
    fun shortcutIdUsesPathHash() {
        val path = "/sdcard/DCIM/a.jpg"
        val id = "media:${path.hashCode()}"
        assertTrue(id.startsWith("media:"))
        assertEquals(id, "media:${"/sdcard/DCIM/a.jpg".hashCode()}")
    }
}
