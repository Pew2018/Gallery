package org.fossify.gallery.next.files

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.media.FakeMediaStoreQuery
import org.fossify.gallery.next.media.MediaStoreRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexMergeTest {

    @Test
    fun duplicatePathKeepsMediaStoreFieldsAndNomediaFlag() {
        val ms = listOf(
            MediaItem(
                id = "/sdcard/secret/a.jpg",
                displayName = "a.jpg",
                folderPath = "/sdcard/secret",
                mime = "image/jpeg",
                kind = MediaKind.Image,
                sizeBytes = 10L,
                modifiedAt = 100L,
                takenAt = 50L,
                durationMs = null,
                mediaStoreId = 99L,
                underNomedia = false,
            ),
        )
        val fs = listOf(
            MediaItem(
                id = "/sdcard/secret/a.jpg",
                displayName = "a.jpg",
                folderPath = "/sdcard/secret",
                mime = "image/png",
                kind = MediaKind.Image,
                sizeBytes = 20L,
                modifiedAt = 200L,
                takenAt = null,
                durationMs = null,
                mediaStoreId = null,
                underNomedia = true,
            ),
        )
        val merged = mergeMediaSources(ms, fs)
        assertEquals(1, merged.size)
        val item = merged.single()
        assertEquals(99L, item.mediaStoreId)
        assertEquals("image/jpeg", item.mime)
        assertEquals(50L, item.takenAt)
        assertTrue(item.underNomedia)
    }

    @Test
    fun buildSnapshotAllFilesMergesSources() {
        val query = FakeMediaStoreQuery(
            images = listOf(
                MediaStoreRow(
                    absolutePath = "/sdcard/DCIM/a.jpg",
                    displayName = "a.jpg",
                    mime = "image/jpeg",
                    sizeBytes = 1L,
                    modifiedAt = 1L,
                    takenAt = 2L,
                    durationMs = null,
                    mediaStoreId = 1L,
                ),
            ),
        )
        val fs = listOf(
            MediaItem(
                id = "/sdcard/secret/b.jpg",
                displayName = "b.jpg",
                folderPath = "/sdcard/secret",
                mime = "image/jpeg",
                kind = MediaKind.Image,
                sizeBytes = 3L,
                modifiedAt = 3L,
                takenAt = null,
                durationMs = null,
                mediaStoreId = null,
                underNomedia = true,
            ),
        )
        val snapshot = buildIndexSnapshot(
            access = AccessSnapshot(AccessLevel.AllFiles, canReadMediaLocation = true),
            mediaStoreQuery = query,
            filesystemItems = fs,
            generation = 4L,
            scannedAt = 9L,
        )
        assertEquals(2, snapshot.items.size)
        assertEquals(AccessLevel.AllFiles, snapshot.accessLevel)
        assertTrue(snapshot.complete)
    }

    @Test
    fun mediaLevelIgnoresFilesystemItems() {
        val query = FakeMediaStoreQuery(
            images = listOf(
                MediaStoreRow(
                    absolutePath = "/sdcard/DCIM/a.jpg",
                    displayName = "a.jpg",
                    mime = "image/jpeg",
                    sizeBytes = 1L,
                    modifiedAt = 1L,
                    takenAt = null,
                    durationMs = null,
                    mediaStoreId = 1L,
                ),
            ),
        )
        val fs = listOf(
            MediaItem(
                id = "/sdcard/secret/b.jpg",
                displayName = "b.jpg",
                folderPath = "/sdcard/secret",
                mime = "image/jpeg",
                kind = MediaKind.Image,
                sizeBytes = 3L,
                modifiedAt = 3L,
                takenAt = null,
                durationMs = null,
                mediaStoreId = null,
                underNomedia = true,
            ),
        )
        val snapshot = buildIndexSnapshot(
            access = AccessSnapshot(AccessLevel.Media, canReadMediaLocation = false),
            mediaStoreQuery = query,
            filesystemItems = fs,
            generation = 1L,
            scannedAt = 1L,
        )
        assertEquals(1, snapshot.items.size)
        assertEquals("/sdcard/DCIM/a.jpg", snapshot.items.single().id)
    }

    @Test
    fun excludedPrefixesDropMatchingItemsAfterMerge() {
        val ms = listOf(
            MediaItem(
                id = "/sdcard/DCIM/a.jpg",
                displayName = "a.jpg",
                folderPath = "/sdcard/DCIM",
                mime = "image/jpeg",
                kind = MediaKind.Image,
                sizeBytes = 1L,
                modifiedAt = 1L,
                takenAt = null,
                durationMs = null,
                mediaStoreId = 1L,
                underNomedia = false,
            ),
            MediaItem(
                id = "/sdcard/Private/b.jpg",
                displayName = "b.jpg",
                folderPath = "/sdcard/Private",
                mime = "image/jpeg",
                kind = MediaKind.Image,
                sizeBytes = 2L,
                modifiedAt = 2L,
                takenAt = null,
                durationMs = null,
                mediaStoreId = 2L,
                underNomedia = false,
            ),
        )
        val merged = mergeMediaSources(
            mediaStoreItems = ms,
            filesystemItems = emptyList(),
            excludedPrefixes = listOf("/sdcard/Private"),
        )
        assertEquals(1, merged.size)
        assertEquals("/sdcard/DCIM/a.jpg", merged.single().id)
    }
}
