package org.fossify.gallery.next.index

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderAggregateTest {

    @Test
    fun groupsByFolderAndPicksNewestCover() {
        val items = listOf(
            item("/sdcard/A/1.jpg", "/sdcard/A", modifiedAt = 10),
            item("/sdcard/A/2.jpg", "/sdcard/A", modifiedAt = 30),
            item("/sdcard/B/3.jpg", "/sdcard/B", modifiedAt = 20),
        )
        val folders = aggregateFolders(items)
        assertEquals(2, folders.size)
        val a = folders.first { it.path == "/sdcard/A" }
        assertEquals("A", a.name)
        assertEquals(2, a.count)
        assertEquals("/sdcard/A/2.jpg", a.coverPath)
        assertEquals(30L, a.modifiedAt)
    }

    private fun item(id: String, folder: String, modifiedAt: Long): MediaItem {
        return MediaItem(
            id = id,
            displayName = id.substringAfterLast('/'),
            folderPath = folder,
            mime = "image/jpeg",
            kind = MediaKind.Image,
            sizeBytes = 1L,
            modifiedAt = modifiedAt,
            takenAt = null,
            durationMs = null,
            mediaStoreId = null,
            underNomedia = false,
        )
    }
}
