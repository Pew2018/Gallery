package org.fossify.gallery.next.files

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatchSnapshotTest {
    @Test
    fun deleteAndUpsertRebuildsFolderCounts() {
        val before = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = listOf(
                item("/sdcard/DCIM/a.jpg", "/sdcard/DCIM"),
                item("/sdcard/DCIM/b.jpg", "/sdcard/DCIM"),
                item("/sdcard/Pictures/c.jpg", "/sdcard/Pictures"),
            ),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 10L,
        )
        val recycled = item(
            "/sdcard/Android/media/org.fossify.gallery.next/recycle/DCIM/a.jpg",
            "/sdcard/Android/media/org.fossify.gallery.next/recycle/DCIM",
        )
        val after = patchSnapshot(
            snapshot = before,
            effect = DiskMutationEffect(
                removedIds = setOf("/sdcard/DCIM/a.jpg"),
                upserted = listOf(recycled),
                pathRemap = mapOf("/sdcard/DCIM/a.jpg" to recycled.id),
            ),
            generation = 2L,
        )
        assertEquals(2L, after.generation)
        assertEquals(3, after.folders.size)
        val dcim = after.folders.single { it.path == "/sdcard/DCIM" }
        assertEquals(1, dcim.count)
        assertTrue(after.folders.any { it.path.endsWith("/recycle/DCIM") })
        assertTrue(after.items.any { it.id == recycled.id })
        assertTrue(after.items.none { it.id == "/sdcard/DCIM/a.jpg" })
    }

    @Test
    fun removedPrefixDropsTheWholeSubtree() {
        val before = IndexSnapshot(
            generation = 1L,
            folders = emptyList(),
            items = listOf(
                item("/sdcard/DCIM/Trip/a.jpg", "/sdcard/DCIM/Trip"),
                item("/sdcard/DCIM/Trip/Day/b.jpg", "/sdcard/DCIM/Trip/Day"),
                item("/sdcard/DCIM/Trips/c.jpg", "/sdcard/DCIM/Trips"),
                item("/sdcard/DCIM/d.jpg", "/sdcard/DCIM"),
            ),
            accessLevel = AccessLevel.AllFiles,
            complete = true,
            scannedAt = 10L,
        )
        val after = patchSnapshot(
            snapshot = before,
            effect = DiskMutationEffect(
                removedIds = setOf("/sdcard/DCIM/Trip/a.jpg"),
                removedPrefixes = setOf("/sdcard/DCIM/Trip"),
            ),
            generation = 2L,
        )
        assertEquals(
            listOf("/sdcard/DCIM/Trips/c.jpg", "/sdcard/DCIM/d.jpg"),
            after.items.map { it.id },
        )
        // A prefix must not swallow a sibling whose name merely starts with it.
        assertTrue(after.items.any { it.id == "/sdcard/DCIM/Trips/c.jpg" })
        assertTrue(after.folders.none { it.path == "/sdcard/DCIM/Trip" })
    }

    @Test
    fun filterItemsOutsideRecycle() {
        val root = "/sdcard/Android/media/org.fossify.gallery.next/recycle"
        val items = listOf(
            item("/sdcard/DCIM/a.jpg", "/sdcard/DCIM"),
            item("$root/DCIM/a.jpg", "$root/DCIM"),
        )
        val visible = filterItemsOutsideRecycle(items, root)
        assertEquals(1, visible.size)
        assertEquals("/sdcard/DCIM/a.jpg", visible.single().id)
    }

    private fun item(id: String, folder: String) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = folder,
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = 1L,
        modifiedAt = 1L,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
