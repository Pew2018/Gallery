package org.fossify.gallery.next.browse

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.FolderUserRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumSortTest {

    @Test
    fun naturalOrderPutsImg2BeforeImg10() {
        assertTrue(compareNatural("img2", "img10") < 0)
        assertTrue(compareNatural("img10", "img2") > 0)
        assertEquals(0, compareNatural("img2", "img2"))
    }

    @Test
    fun nameAndPathComparators() {
        val a = album("A", "/sdcard/A")
        val b = album("B", "/sdcard/B")
        assertTrue(albumComparator(AlbumSortMode.Name).compare(a, b) < 0)
        assertTrue(albumComparator(AlbumSortMode.Path).compare(a, b) < 0)
    }

    @Test
    fun sizeCountModified() {
        val small = album("a", "/a", size = 10, count = 1, modified = 100)
        val large = album("b", "/b", size = 99, count = 5, modified = 50)
        assertTrue(albumComparator(AlbumSortMode.Size).compare(small, large) < 0)
        assertTrue(albumComparator(AlbumSortMode.Count).compare(small, large) < 0)
        assertTrue(albumComparator(AlbumSortMode.DateModified).compare(large, small) < 0)
    }

    @Test
    fun dateTakenNullsAlwaysLastEvenWhenDescending() {
        val with = album("a", "/a", taken = 10)
        val without = album("b", "/b", taken = null)
        val other = album("c", "/c", taken = 20)
        val asc = sortAlbums(listOf(without, other, with), AlbumSortMode.DateTaken, false, 0)
        assertEquals(listOf("/a", "/c", "/b"), asc.map { it.path })
        val desc = sortAlbums(listOf(without, other, with), AlbumSortMode.DateTaken, true, 0)
        assertEquals(listOf("/c", "/a", "/b"), desc.map { it.path })
    }

    @Test
    fun customOrderNullsLast() {
        val ordered = album("a", "/a", customOrder = 1)
        val first = album("b", "/b", customOrder = 0)
        val none = album("c", "/c", customOrder = null)
        val result = sortAlbums(listOf(none, ordered, first), AlbumSortMode.Custom, false, 0)
        assertEquals(listOf("/b", "/a", "/c"), result.map { it.path })
    }

    @Test
    fun pinnedAlwaysBeforeUnpinned() {
        val pinnedLate = album("Z", "/z", pinned = true)
        val unpinnedEarly = album("A", "/a", pinned = false)
        val result = sortAlbums(
            listOf(unpinnedEarly, pinnedLate),
            AlbumSortMode.Name,
            false,
            0,
        )
        assertEquals(listOf("/z", "/a"), result.map { it.path })
    }

    @Test
    fun randomIsStableForSameSeed() {
        val albums = listOf(
            album("a", "/a"),
            album("b", "/b"),
            album("c", "/c"),
            album("d", "/d"),
        )
        val first = sortAlbums(albums, AlbumSortMode.Random, false, 42L).map { it.path }
        val second = sortAlbums(albums, AlbumSortMode.Random, false, 42L).map { it.path }
        assertEquals(first, second)
    }

    @Test
    fun presentAlbumsUsesAutomaticCoverAndPinned() {
        val snapshot = IndexSnapshot(
            generation = 1,
            folders = listOf(Folder("/sdcard/A", "A", 2, "/sdcard/A/2.jpg", 30)),
            items = listOf(
                media("/sdcard/A/1.jpg", "/sdcard/A", 10, 1),
                media("/sdcard/A/2.jpg", "/sdcard/A", 30, 2),
            ),
            accessLevel = AccessLevel.Media,
            complete = true,
            scannedAt = 1,
        )
        val records = mapOf(
            "/sdcard/A" to FolderUserRecord(pinned = true),
        )
        val presented = presentAlbums(snapshot, records, AlbumSortMode.Name, false, 0)
        assertEquals(1, presented.size)
        assertEquals("/sdcard/A/2.jpg", presented[0].coverPath)
        assertTrue(presented[0].pinned)
        assertEquals(3L, presented[0].sizeBytes)
    }

    @Test
    fun presentAlbumsAppendsEmptyRecycleBinOnPublishedEmptyIndex() {
        val snapshot = IndexSnapshot(
            generation = 1,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = AccessLevel.Media,
            complete = true,
            scannedAt = 1,
        )
        val presented = presentAlbums(
            snapshot = snapshot,
            records = emptyMap(),
            sort = AlbumSortMode.Name,
            descending = false,
            randomSeed = 0,
            recycleRoot = "/sdcard/Recycle",
            recycleLabel = "回收站",
        )
        assertEquals(1, presented.size)
        assertEquals("/sdcard/Recycle", presented[0].path)
        assertEquals(0, presented[0].count)
    }

    @Test
    fun directionalModesReverseAndKeepTheirAscendingOrder() {
        val low = album("img2", "/sdcard/a", size = 1, count = 1, modified = 10, taken = 10)
        val high = album("img10", "/sdcard/b", size = 9, count = 4, modified = 20, taken = 20)
        val modes = listOf(
            AlbumSortMode.Name,
            AlbumSortMode.NameNumeric,
            AlbumSortMode.Path,
            AlbumSortMode.PathNumeric,
            AlbumSortMode.Size,
            AlbumSortMode.DateModified,
            AlbumSortMode.DateTaken,
            AlbumSortMode.Count,
        )
        for (mode in modes) {
            val asc = sortAlbums(listOf(high, low), mode, descending = false, randomSeed = 0).map { it.path }
            val desc = sortAlbums(listOf(high, low), mode, descending = true, randomSeed = 0).map { it.path }
            val expectedAsc = if (mode == AlbumSortMode.Name) {
                listOf("/sdcard/b", "/sdcard/a")
            } else {
                listOf("/sdcard/a", "/sdcard/b")
            }
            assertEquals(mode.name, expectedAsc, asc)
            assertEquals(mode.name, expectedAsc.reversed(), desc)
        }
    }

    @Test
    fun randomOrderIgnoresDirection() {
        val albums = listOf(album("a", "/a"), album("b", "/b"), album("c", "/c"))
        val asc = sortAlbums(albums, AlbumSortMode.Random, false, 7L).map { it.path }
        val desc = sortAlbums(albums, AlbumSortMode.Random, true, 7L).map { it.path }
        assertEquals(asc, desc)
    }

    @Test
    fun newFoldersWithoutCustomOrderSortAfterExisting() {
        val a = album("a", "/a", customOrder = 0)
        val b = album("b", "/b", customOrder = 1)
        val neu = album("n", "/n", customOrder = null)
        val result = sortAlbums(listOf(neu, b, a), AlbumSortMode.Custom, false, 0)
        assertEquals(listOf("/a", "/b", "/n"), result.map { it.path })
    }

    @Test
    fun nameFilterKeepsSortOrder() {
        val albums = listOf(
            album("Camera", "/sdcard/Camera"),
            album("回收站", "/recycle"),
            album("Screenshots", "/sdcard/Screenshots"),
        )
        assertEquals(albums, filterAlbumsByName(albums, "  "))
        assertEquals(listOf("/sdcard/Camera"), filterAlbumsByName(albums, "cam").map { it.path })
        assertEquals(listOf("/recycle"), filterAlbumsByName(albums, "回收").map { it.path })
    }

    private fun album(
        name: String,
        path: String,
        size: Long = 0,
        count: Int = 0,
        modified: Long = 0,
        taken: Long? = null,
        pinned: Boolean = false,
        customOrder: Int? = null,
    ) = PresentedAlbum(
        path = path,
        name = name,
        count = count,
        coverPath = null,
        modifiedAt = modified,
        sizeBytes = size,
        takenAt = taken,
        pinned = pinned,
        customOrder = customOrder,
    )

    private fun media(id: String, folder: String, modified: Long, size: Long) = MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = folder,
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = size,
        modifiedAt = modified,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
