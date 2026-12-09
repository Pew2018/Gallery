package org.fossify.gallery.next.files

import java.io.File
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.aggregateFolders
import org.fossify.gallery.next.index.normalizeAbsolutePath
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
    fun permanentDeleteRemovesTheFileAndSkipsRecycle() {
        val primary = temp.newFolder("primary")
        val dcim = File(primary, "DCIM").also { it.mkdirs() }
        val source = File(dcim, "shot.jpg").also { it.writeText("photo") }
        val keep = File(dcim, "keep.jpg").also { it.writeText("keep") }
        val primaryPath = normalizeAbsolutePath(primary.absolutePath)
        val id = normalizeAbsolutePath(source.absolutePath)
        val keepId = normalizeAbsolutePath(keep.absolutePath)
        val items = listOf(mediaItem(id, "shot.jpg"), mediaItem(keepId, "keep.jpg"))
        val snapshot = IndexSnapshot(
            generation = 1L,
            folders = aggregateFolders(items),
            items = items,
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val executor = FileMediaChangeExecutor(primaryPath)
        val (result, effect) = executor.apply(MediaChange.DeletePermanently(listOf(id)), snapshot)
        assertTrue(result.ok)
        assertFalse(source.exists())
        assertTrue(keep.isFile)
        assertEquals(setOf(id), result.removedIds)
        val recycle = File(recycleRoot(primaryPath))
        assertTrue(!recycle.exists() || recycle.walk().none { it.isFile })
        val patched = patchSnapshot(snapshot, effect!!, generation = 2)
        assertEquals(listOf(keepId), patched.items.map { it.id })
    }

    @Test
    fun isUnderRecycleDetectsNestedPaths() {
        val root = recycleRoot("/storage/emulated/0")
        assertTrue(isUnderRecycle("$root/DCIM/a.jpg", root))
        assertFalse(isUnderRecycle("/storage/emulated/0/DCIM/a.jpg", root))
    }

    private fun mediaItem(id: String, name: String) = MediaItem(
        id = id,
        displayName = name,
        folderPath = id.substringBeforeLast('/'),
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = 1,
        modifiedAt = 1,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
