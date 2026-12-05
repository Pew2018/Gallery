package org.fossify.gallery.next.media

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaStoreSourceTest {

    @Test
    fun noneYieldsEmptyCompleteSnapshot() {
        val snapshot = buildMediaStoreSnapshot(
            access = AccessSnapshot(AccessLevel.None, canReadMediaLocation = false),
            query = FakeMediaStoreQuery(images = listOf(sampleRow("/sdcard/a.jpg", id = 1))),
            generation = 3L,
            scannedAt = 10L,
        )
        assertTrue(snapshot.complete)
        assertEquals(AccessLevel.None, snapshot.accessLevel)
        assertTrue(snapshot.items.isEmpty())
        assertTrue(snapshot.folders.isEmpty())
        assertEquals(3L, snapshot.generation)
    }

    @Test
    fun partialYieldsEmptyCompleteSnapshot() {
        val snapshot = buildMediaStoreSnapshot(
            access = AccessSnapshot(AccessLevel.Partial, canReadMediaLocation = false),
            query = FakeMediaStoreQuery(images = listOf(sampleRow("/sdcard/a.jpg", id = 1))),
            generation = 1L,
            scannedAt = 1L,
        )
        assertTrue(snapshot.complete)
        assertEquals(AccessLevel.Partial, snapshot.accessLevel)
        assertTrue(snapshot.items.isEmpty())
    }

    @Test
    fun duplicatePathsCollapseToOne() {
        val query = FakeMediaStoreQuery(
            images = listOf(
                sampleRow("/sdcard/DCIM/a.jpg", id = 10, mime = "image/jpeg"),
                sampleRow("/sdcard/DCIM//a.jpg", id = 11, mime = "image/jpeg"),
            ),
        )
        val snapshot = buildMediaStoreSnapshot(
            access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false),
            query = query,
            generation = 2L,
            scannedAt = 5L,
        )
        assertEquals(1, snapshot.items.size)
        assertEquals("/sdcard/DCIM/a.jpg", snapshot.items.single().id)
        assertEquals(10L, snapshot.items.single().mediaStoreId)
        assertEquals(1, snapshot.folders.size)
        assertEquals("/sdcard/DCIM", snapshot.folders.single().path)
    }

    @Test
    fun portraitDirectoryMarksKind() {
        val item = sampleRow(
            path = "/sdcard/DCIM/img_burst/cover.jpg",
            id = 7,
            displayName = "cover.jpg",
            mime = "image/jpeg",
        ).toMediaItem()!!
        assertEquals(MediaKind.Portrait, item.kind)
        assertEquals(false, item.underNomedia)
    }

    @Test
    fun takenAtZeroBecomesNull() {
        val item = sampleRow("/sdcard/a.jpg", id = 1, takenAt = 0L).toMediaItem()!!
        assertNull(item.takenAt)
    }

    private fun sampleRow(
        path: String,
        id: Long,
        displayName: String = path.substringAfterLast('/'),
        mime: String = "image/jpeg",
        takenAt: Long? = 1_700_000_000_000L,
    ): MediaStoreRow {
        return MediaStoreRow(
            absolutePath = path,
            displayName = displayName,
            mime = mime,
            sizeBytes = 100L,
            modifiedAt = 1_700_000_000_000L,
            takenAt = takenAt,
            durationMs = null,
            mediaStoreId = id,
        )
    }
}
