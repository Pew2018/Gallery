package org.fossify.gallery.next.files

import org.fossify.gallery.next.access.AccessLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileSystemSourceTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun nonAllFilesYieldsEmpty() {
        val root = temporaryFolder.newFolder("store")
        File(root, "a.jpg").writeText("x")
        val items = collectFilesystemMedia(AccessLevel.Media, listOf(root))
        assertTrue(items.isEmpty())
    }

    @Test
    fun nomediaJpgIsIncludedUnderAllFiles() {
        val root = temporaryFolder.newFolder("store")
        val secret = File(root, "secret").apply { mkdirs() }
        File(secret, ".nomedia").writeText("")
        File(secret, "hidden.jpg").writeText("img")
        val items = collectFilesystemMedia(AccessLevel.AllFiles, listOf(root))
        assertEquals(1, items.size)
        assertTrue(items.single().underNomedia)
        assertTrue(items.single().id.endsWith("/secret/hidden.jpg"))
    }

    @Test
    fun androidDataIsSkipped() {
        val root = temporaryFolder.newFolder("store")
        val data = File(root, "Android/data/com.example").apply { mkdirs() }
        File(data, "leak.jpg").writeText("img")
        val visible = File(root, "DCIM").apply { mkdirs() }
        File(visible, "ok.jpg").writeText("img")
        val items = collectFilesystemMedia(AccessLevel.AllFiles, listOf(root))
        assertEquals(1, items.size)
        assertTrue(items.single().id.endsWith("/DCIM/ok.jpg"))
        assertFalse(items.any { it.id.contains("/Android/data/") })
    }

    @Test
    fun nonWhitelistedExtensionSkipped() {
        val root = temporaryFolder.newFolder("store")
        File(root, "notes.txt").writeText("nope")
        File(root, "pic.png").writeText("img")
        val items = collectFilesystemMedia(AccessLevel.AllFiles, listOf(root))
        assertEquals(1, items.size)
        assertTrue(items.single().id.endsWith("/pic.png"))
    }
}
