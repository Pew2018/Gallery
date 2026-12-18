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
import org.junit.Assert.assertNull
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
    fun sdCardRoundTripKeepsTheOriginalPath() {
        val primary = "/storage/emulated/0"
        val path = "/storage/ABCD-1234/DCIM/Camera/IMG_20240101_120000.jpg"
        val recycled = toRecyclePath(primary, path)
        assertEquals(
            "/storage/emulated/0/Android/media/org.fossify.gallery.next/recycle/_external/storage/ABCD-1234/DCIM/Camera/IMG_20240101_120000.jpg",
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
    fun permanentDeleteOfADirectoryTakesEveryIndexedChild() {
        val primary = temp.newFolder("primary")
        val trip = File(primary, "DCIM/Trip").also { it.mkdirs() }
        val day = File(trip, "Day").also { it.mkdirs() }
        val a = File(trip, "a.jpg").also { it.writeText("a") }
        val b = File(day, "b.jpg").also { it.writeText("b") }
        val sibling = File(primary, "DCIM/Trips").also { it.mkdirs() }
        val c = File(sibling, "c.jpg").also { it.writeText("c") }
        val ids = listOf(a, b, c).map { normalizeAbsolutePath(it.absolutePath) }
        val items = listOf(
            mediaItem(ids[0], "a.jpg"),
            mediaItem(ids[1], "b.jpg"),
            mediaItem(ids[2], "c.jpg"),
        )
        val snapshot = IndexSnapshot(
            generation = 1L,
            folders = aggregateFolders(items),
            items = items,
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val directoryId = normalizeAbsolutePath(trip.absolutePath)
        val executor = FileMediaChangeExecutor(normalizeAbsolutePath(primary.absolutePath))
        val (result, effect) = executor.apply(
            MediaChange.DeletePermanently(listOf(directoryId)),
            snapshot,
        )
        assertTrue(result.ok)
        assertFalse(trip.exists())
        assertTrue(c.exists())
        assertEquals(setOf(directoryId), result.removedPrefixes)
        assertTrue(result.removedIds.containsAll(ids.take(2)))
        // The patch has to drop both children and keep the sibling's row.
        val patched = patchSnapshot(snapshot, effect!!, generation = 2)
        assertEquals(listOf(ids[2]), patched.items.map { it.id })
    }

    @Test
    fun permanentDeleteRefusesStorageRootsAndUnusablePaths() {
        val primary = temp.newFolder("primary")
        val primaryPath = normalizeAbsolutePath(primary.absolutePath)
        val item = mediaItem("$primaryPath/a.jpg", "a.jpg")
        val snapshot = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = listOf(item),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val executor = FileMediaChangeExecutor(primaryPath)
        // The volume root and the recycle root are not media: refusing them is a counted
        // failure, not an exception and not an empty disk.
        val (rootResult, rootEffect) = executor.apply(
            MediaChange.DeletePermanently(listOf(primaryPath)),
            snapshot,
        )
        assertFalse(rootResult.ok)
        assertNull(rootEffect)
        assertTrue(primary.exists())

        val (blankResult, _) = executor.apply(MediaChange.DeletePermanently(listOf("")), snapshot)
        assertFalse(blankResult.ok)
    }

    @Test
    fun deleteInsideRecycleRemovesTheFileAndReportsIt() {
        val primary = temp.newFolder("primary")
        val primaryPath = normalizeAbsolutePath(primary.absolutePath)
        val root = recycleRoot(primaryPath)
        val file = File(root, "DCIM/a.jpg")
        file.parentFile?.mkdirs()
        file.writeText("a")
        val id = normalizeAbsolutePath(file.absolutePath)
        val item = mediaItem(id, "a.jpg")
        val snapshot = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = listOf(item),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val (result, effect) = FileMediaChangeExecutor(primaryPath).apply(
            MediaChange.DeleteToRecycle(listOf(id)),
            snapshot,
        )
        assertTrue(result.ok)
        assertFalse(file.exists())
        assertEquals(setOf(id), result.removedIds)
        val patched = patchSnapshot(snapshot, effect!!, generation = 2)
        assertTrue(patched.items.isEmpty())
    }

    @Test
    fun recycleDeleteRefusesTheRecycleRootItself() {
        val primary = temp.newFolder("primary")
        val primaryPath = normalizeAbsolutePath(primary.absolutePath)
        val root = recycleRoot(primaryPath)
        File(root, "DCIM").mkdirs()
        val kept = File(root, "DCIM/a.jpg").also { it.writeText("a") }
        val item = mediaItem(normalizeAbsolutePath(kept.absolutePath), "a.jpg")
        val snapshot = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = listOf(item),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val executor = FileMediaChangeExecutor(primaryPath)
        // "Delete" inside the recycle bin is a permanent delete, and it needs the same
        // guard as DeletePermanently: emptying the bin itself is EmptyRecycle's job.
        val (result, effect) = executor.apply(MediaChange.DeleteToRecycle(listOf(root)), snapshot)
        assertFalse(result.ok)
        assertNull(effect)
        assertTrue(File(root).isDirectory)
        assertTrue(kept.isFile)
    }

    @Test
    fun recycleDeleteCountsAnUnusablePathInsteadOfThrowing() {
        val primary = temp.newFolder("primary")
        val executor = FileMediaChangeExecutor(normalizeAbsolutePath(primary.absolutePath))
        val snapshot = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        // normalizeAbsolutePath requires an absolute path; a blank one used to escape the
        // executor and take the process down before anything was touched.
        val (result, effect) = executor.apply(MediaChange.DeleteToRecycle(listOf("")), snapshot)
        assertFalse(result.ok)
        assertNull(effect)
    }

    @Test
    fun emptyRecycleReportsOnlyPathsThatWereDeleted() {
        val primary = temp.newFolder("primary")
        val primaryPath = normalizeAbsolutePath(primary.absolutePath)
        val root = recycleRoot(primaryPath)
        val file = File(root, "DCIM/a.jpg")
        file.parentFile?.mkdirs()
        file.writeText("a")
        val id = normalizeAbsolutePath(file.absolutePath)
        val ghost = "$root/DCIM/missing.jpg"
        val items = listOf(mediaItem(id, "a.jpg"), mediaItem(ghost, "missing.jpg"))
        val snapshot = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = items,
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 1L,
        )
        val (result, effect) = FileMediaChangeExecutor(primaryPath).apply(
            MediaChange.EmptyRecycle,
            snapshot,
        )
        assertTrue(result.ok)
        assertEquals(setOf(id), result.removedIds)
        assertEquals(result.removedIds, effect!!.removedIds)
        assertFalse(file.exists())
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
