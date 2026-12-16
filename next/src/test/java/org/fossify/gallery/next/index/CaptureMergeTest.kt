package org.fossify.gallery.next.index

import org.fossify.gallery.next.access.AccessLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureMergeTest {
    @Test
    fun baseRowWinsWhenThePathIsAlreadyIndexed() {
        val indexed = item("/sdcard/DCIM/a.jpg", takenAt = 20L)
        val captured = CapturedMedia(indexed.copy(takenAt = 1L, modifiedAt = 99L), dismissibleByGeneration = 1L)
        val base = snapshot(listOf(indexed), generation = 4L)
        val merged = mergeCaptured(base, listOf(captured), emptyList(), scanGeneration = 4L)
        assertSame(base, merged.display)
        assertTrue(merged.remaining.isEmpty())
        assertEquals(20L, merged.display.items.single().takenAt)
    }

    @Test
    fun scanThatStartedTooEarlyKeepsTheCapturedRow() {
        val base = snapshot(listOf(item("/sdcard/DCIM/a.jpg")), generation = 2L)
        val fresh = CapturedMedia(item("/sdcard/Camera/new.jpg", modifiedAt = 50L), dismissibleByGeneration = 3L)
        val merged = mergeCaptured(base, listOf(fresh), emptyList(), scanGeneration = 2L)
        assertEquals(2L, merged.display.generation)
        assertEquals(listOf("/sdcard/DCIM/a.jpg", "/sdcard/Camera/new.jpg"), merged.display.items.map { it.id })
        assertEquals(1, merged.remaining.size)
    }

    @Test
    fun laterScanDropsARowItStillDoesNotContain() {
        val base = snapshot(listOf(item("/sdcard/DCIM/a.jpg")), generation = 3L)
        val gone = CapturedMedia(item("/sdcard/Camera/new.jpg"), dismissibleByGeneration = 3L)
        val merged = mergeCaptured(base, listOf(gone), emptyList(), scanGeneration = 3L)
        assertSame(base, merged.display)
        assertTrue(merged.remaining.isEmpty())
    }

    @Test
    fun overlayWithoutAScanKeepsRowsTheBaseLacks() {
        val base = snapshot(listOf(item("/sdcard/DCIM/a.jpg")), generation = 3L)
        val fresh = CapturedMedia(item("/sdcard/Camera/new.jpg", modifiedAt = 80L), dismissibleByGeneration = 1L)
        val merged = mergeCaptured(base, listOf(fresh), emptyList(), scanGeneration = null)
        assertEquals("/sdcard/Camera/new.jpg", merged.display.items.last().id)
        assertEquals(3L, merged.display.generation)
    }

    @Test
    fun excludedPrefixDropsTheCapturedRowAndRecomputesTheCover() {
        val kept = item("/sdcard/DCIM/a.jpg", modifiedAt = 10L)
        val secret = CapturedMedia(item("/sdcard/Private/secret.jpg", modifiedAt = 90L), dismissibleByGeneration = 1L)
        val visible = CapturedMedia(item("/sdcard/Camera/new.jpg", modifiedAt = 40L), dismissibleByGeneration = 1L)
        val merged = mergeCaptured(
            snapshot(listOf(kept), generation = 1L),
            listOf(secret, visible),
            listOf("/sdcard/Private"),
            scanGeneration = null,
        )
        assertEquals(listOf("/sdcard/DCIM/a.jpg", "/sdcard/Camera/new.jpg"), merged.display.items.map { it.id })
        val camera = merged.display.folders.single { it.path == "/sdcard/Camera" }
        assertEquals(1, camera.count)
        assertEquals("/sdcard/Camera/new.jpg", camera.coverPath)
        assertTrue(merged.remaining.none { it.item.id.startsWith("/sdcard/Private") })
    }

    private fun item(path: String, modifiedAt: Long = 1L, takenAt: Long? = null) = MediaItem(
        id = path,
        displayName = path.substringAfterLast('/'),
        folderPath = path.substringBeforeLast('/'),
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = 1L,
        modifiedAt = modifiedAt,
        takenAt = takenAt,
        durationMs = null,
        mediaStoreId = 1L,
        underNomedia = false,
    )

    private fun snapshot(items: List<MediaItem>, generation: Long) = IndexSnapshot(
        generation = generation,
        folders = aggregateFolders(items),
        items = items,
        accessLevel = AccessLevel.AllFiles,
        complete = true,
        scannedAt = 10L,
    )
}
