package org.fossify.gallery.next.files

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecycleBinTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun mapsRelativePathUnderPrimaryStorage() {
        val primary = "/storage/emulated/0"
        val path = "/storage/emulated/0/DCIM/Camera/a.jpg"
        val recycled = toRecyclePath(primary, path)
        assertEquals(
            "/storage/emulated/0/Android/media/org.fossify.gallery.next/recycle/DCIM/Camera/a.jpg",
            recycled,
        )
        assertEquals(path, fromRecyclePath(primary, recycled))
    }

    @Test
    fun uniqueDestinationAppendsCounter() {
        val dir = temp.newFolder("out")
        val first = File(dir, "a.jpg").also { it.writeText("1") }
        val second = uniqueDestination(File(dir, "a.jpg"))
        assertEquals("a (1).jpg", second.name)
        assertFalse(second.exists())
        assertTrue(first.exists())
    }

    @Test
    fun moveToRecycleAndRestoreRoundTrip() {
        val primary = temp.newFolder("primary")
        val dcim = File(primary, "DCIM").also { it.mkdirs() }
        val source = File(dcim, "shot.jpg").also { it.writeText("photo") }
        val modified = 1_700_000_000_000L
        source.setLastModified(modified)

        val recycledPath = toRecyclePath(primary.absolutePath, source.absolutePath)
        val recycled = File(recycledPath)
        assertTrue(moveFilePreservingTime(source, recycled))
        assertFalse(source.exists())
        assertTrue(recycled.isFile)
        assertEquals(modified, recycled.lastModified())

        val restoredPath = fromRecyclePath(primary.absolutePath, recycled.absolutePath)!!
        val restored = File(restoredPath)
        assertTrue(moveFilePreservingTime(recycled, restored))
        assertTrue(restored.isFile)
        assertEquals("photo", restored.readText())
    }

    @Test
    fun isUnderRecycleDetectsNestedPaths() {
        val root = recycleRoot("/storage/emulated/0")
        assertTrue(isUnderRecycle("$root/DCIM/a.jpg", root))
        assertFalse(isUnderRecycle("/storage/emulated/0/DCIM/a.jpg", root))
    }
}
