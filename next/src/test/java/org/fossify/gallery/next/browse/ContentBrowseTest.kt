package org.fossify.gallery.next.browse

import java.time.ZoneOffset
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.contentPrefKeyPrefix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentBrowseTest {

    private val zone = ZoneOffset.UTC

    @Test
    fun filterEmptyMeansAllKinds() {
        val items = listOf(
            media("/a/1.jpg", "/a", MediaKind.Image),
            media("/a/2.gif", "/a", MediaKind.Gif),
        )
        assertEquals(2, filterByKinds(items, emptySet()).size)
        assertEquals(1, filterByKinds(items, setOf(MediaKind.Gif)).size)
    }

    @Test
    fun destinationScopesToExactFolder() {
        val items = listOf(
            media("/sdcard/DCIM/1.jpg", "/sdcard/DCIM", MediaKind.Image),
            media("/sdcard/DCIM/Camera/2.jpg", "/sdcard/DCIM/Camera", MediaKind.Image),
        )
        val scoped = itemsForDestination(items, "/sdcard/DCIM")
        assertEquals(listOf("/sdcard/DCIM/1.jpg"), scoped.map { it.id })
    }

    @Test
    fun groupByModifiedDay() {
        // 2020-01-01 12:00 UTC and 2020-01-02 12:00 UTC
        val items = listOf(
            media("/a/1.jpg", "/a", MediaKind.Image, modified = 1577880000000L),
            media("/a/2.jpg", "/a", MediaKind.Image, modified = 1577966400000L),
            media("/a/3.jpg", "/a", MediaKind.Image, modified = 1577880000000L),
        )
        val sorted = sortMediaItems(items, ContentSortMode.DateModified, false, 0)
        val groups = groupMediaItems(sorted, ContentGroupGranularity.Day, ContentSortMode.DateModified, zone)
        assertEquals(listOf("2020-01-01", "2020-01-02"), groups.map { it.key })
        assertEquals(sorted.map { it.id }, groups.flatMap { it.items }.map { it.id })
        assertEquals(2, groups[0].items.size)
        assertEquals(1, groups[1].items.size)
    }

    @Test
    fun groupByModifiedMonth() {
        val jan = media("/a/1.jpg", "/a", MediaKind.Image, modified = 1577880000000L)
        val feb = media("/a/2.jpg", "/a", MediaKind.Image, modified = 1580558400000L)
        val sorted = sortMediaItems(listOf(feb, jan), ContentSortMode.DateModified, false, 0)
        val groups = groupMediaItems(
            sorted,
            ContentGroupGranularity.Month,
            ContentSortMode.DateModified,
            zone,
        )
        assertEquals(listOf("2020-01", "2020-02"), groups.map { it.key })
    }

    @Test
    fun descendingDayGroupsFollowTheSort() {
        val older = media("/a/1.jpg", "/a", MediaKind.Image, modified = 1577880000000L)
        val newer = media("/a/2.jpg", "/a", MediaKind.Image, modified = 1577966400000L)
        val sorted = sortMediaItems(listOf(older, newer), ContentSortMode.DateModified, true, 0)
        val result = browseContent(
            allItems = listOf(older, newer),
            folderKey = "/a",
            kinds = emptySet(),
            sort = ContentSortMode.DateModified,
            descending = true,
            randomSeed = 0,
            groupGranularity = ContentGroupGranularity.Day,
            showCount = true,
            zoneId = zone,
        )
        assertEquals(listOf("/a/2.jpg", "/a/1.jpg"), result.flatItems.map { it.id })
        assertEquals(sorted.map { it.id }, result.flatItems.map { it.id })
        assertEquals(listOf("2020-01-02", "2020-01-01"), result.groups.map { it.key })
    }

    @Test
    fun yearGroupsFollowModifiedSort() {
        val y2020 = media("/a/1.jpg", "/a", MediaKind.Image, modified = 1577880000000L)
        val y2021 = media("/a/2.jpg", "/a", MediaKind.Image, modified = 1609459200000L)
        val result = browseContent(
            allItems = listOf(y2020, y2021),
            folderKey = "/a",
            kinds = emptySet(),
            sort = ContentSortMode.DateModified,
            descending = false,
            randomSeed = 0,
            groupGranularity = ContentGroupGranularity.Year,
            showCount = false,
            zoneId = zone,
        )
        assertEquals(listOf("2020", "2021"), result.groups.map { it.key })
        assertEquals(listOf("/a/1.jpg", "/a/2.jpg"), result.flatItems.map { it.id })
    }

    @Test
    fun nameSortIgnoresSavedDayGranularity() {
        val items = listOf(
            media("/a/b.jpg", "/a", MediaKind.Image, modified = 2, displayName = "b.jpg"),
            media("/a/a.jpg", "/a", MediaKind.Image, modified = 1, displayName = "a.jpg"),
        )
        val result = browseContent(
            allItems = items,
            folderKey = "/a",
            kinds = emptySet(),
            sort = ContentSortMode.Name,
            descending = false,
            randomSeed = 0,
            groupGranularity = ContentGroupGranularity.Day,
            showCount = true,
            zoneId = zone,
        )
        assertEquals(listOf("/a/a.jpg", "/a/b.jpg"), result.flatItems.map { it.id })
        assertEquals("", result.groups.single().key)
    }

    @Test
    fun nameQueryFiltersBeforeSort() {
        val items = listOf(
            media("/a/cat.jpg", "/a", MediaKind.Image, modified = 1, displayName = "cat.jpg"),
            media("/a/dog.jpg", "/a", MediaKind.Image, modified = 2, displayName = "dog.jpg"),
        )
        val result = browseContent(
            allItems = items,
            folderKey = "/a",
            kinds = emptySet(),
            sort = ContentSortMode.DateModified,
            descending = true,
            randomSeed = 0,
            groupGranularity = ContentGroupGranularity.None,
            showCount = false,
            zoneId = zone,
            nameQuery = "CAT",
        )
        assertEquals(listOf("/a/cat.jpg"), result.flatItems.map { it.id })
    }

    @Test
    fun directSubfolderBucketsUnderFolder() {
        assertEquals("/sdcard/DCIM", directSubfolderKey("/sdcard/DCIM", "/sdcard/DCIM"))
        assertEquals(
            "/sdcard/DCIM/Camera",
            directSubfolderKey("/sdcard/DCIM/Camera", "/sdcard/DCIM"),
        )
        assertEquals(
            "/sdcard/DCIM/Camera",
            directSubfolderKey("/sdcard/DCIM/Camera/Inner", "/sdcard/DCIM"),
        )
    }

    @Test
    fun allContentDirectSubfolderUsesVolumeFirstLevel() {
        assertEquals(
            "/storage/emulated/0/DCIM",
            directSubfolderKey("/storage/emulated/0/DCIM/Camera", ALL_CONTENT_KEY),
        )
        assertEquals(
            "/sdcard/Pictures",
            directSubfolderKey("/sdcard/Pictures/Trip", ALL_CONTENT_KEY),
        )
    }

    @Test
    fun takenUnknownStaysLastWhenReversed() {
        val with = media("/a/1.jpg", "/a", MediaKind.Image, taken = 10)
        val without = media("/a/2.jpg", "/a", MediaKind.Image, taken = null)
        val sorted = sortMediaItems(listOf(without, with), ContentSortMode.DateTaken, true, 0)
        val groups = groupMediaItems(
            sorted,
            ContentGroupGranularity.Day,
            ContentSortMode.DateTaken,
            zone,
        )
        assertEquals(UNKNOWN_TAKEN_KEY, groups.last().key)
        assertEquals(sorted.map { it.id }, groups.flatMap { it.items }.map { it.id })
    }

    @Test
    fun preferenceKeysDoNotCollide() {
        val a = contentPrefKeyPrefix("/sdcard/A")
        val b = contentPrefKeyPrefix("/sdcard/B")
        val all = contentPrefKeyPrefix(ALL_CONTENT_KEY)
        assertNotEquals(a, b)
        assertNotEquals(a, all)
        assertEquals(ALL_CONTENT_KEY, java.net.URLDecoder.decode(all, Charsets.UTF_8))
    }

    @Test
    fun browseFlatOrderMatchesGroups() {
        val items = listOf(
            media("/a/1.jpg", "/a", MediaKind.Image, modified = 1),
            media("/a/2.jpg", "/a", MediaKind.Image, modified = 2),
        )
        val result = browseContent(
            allItems = items,
            folderKey = "/a",
            kinds = emptySet(),
            sort = ContentSortMode.DateModified,
            descending = true,
            randomSeed = 0,
            groupGranularity = ContentGroupGranularity.None,
            showCount = true,
            zoneId = zone,
        )
        assertEquals(listOf("/a/2.jpg", "/a/1.jpg"), result.flatItems.map { it.id })
        assertTrue(result.groups.single().items.map { it.id } == result.flatItems.map { it.id })
    }

    @Test
    fun directionalModesReverseAndKeepTheirAscendingOrder() {
        val low = media(
            id = "/sdcard/a/img2.jpg",
            folder = "/sdcard/a",
            kind = MediaKind.Image,
            modified = 10,
            taken = 10,
            size = 1,
            displayName = "img2.jpg",
        )
        val high = media(
            id = "/sdcard/b/img10.jpg",
            folder = "/sdcard/b",
            kind = MediaKind.Image,
            modified = 20,
            taken = 20,
            size = 9,
            displayName = "img10.jpg",
        )
        val modes = listOf(
            ContentSortMode.Name,
            ContentSortMode.NameNumeric,
            ContentSortMode.Path,
            ContentSortMode.PathNumeric,
            ContentSortMode.Size,
            ContentSortMode.DateModified,
            ContentSortMode.DateTaken,
        )
        for (mode in modes) {
            val asc = sortMediaItems(listOf(high, low), mode, descending = false, randomSeed = 0).map { it.id }
            val desc = sortMediaItems(listOf(high, low), mode, descending = true, randomSeed = 0).map { it.id }
            val expectedAsc = if (mode == ContentSortMode.Name) {
                listOf("/sdcard/b/img10.jpg", "/sdcard/a/img2.jpg")
            } else {
                listOf("/sdcard/a/img2.jpg", "/sdcard/b/img10.jpg")
            }
            assertEquals(mode.name, expectedAsc, asc)
            assertEquals(mode.name, expectedAsc.reversed(), desc)
        }
    }

    @Test
    fun takenNullStaysLastInBothDirections() {
        val early = media("/a/1.jpg", "/a", MediaKind.Image, taken = 10)
        val late = media("/a/2.jpg", "/a", MediaKind.Image, taken = 30)
        val unknown = media("/a/3.jpg", "/a", MediaKind.Image, taken = null)
        val asc = sortMediaItems(listOf(unknown, late, early), ContentSortMode.DateTaken, false, 0)
        val desc = sortMediaItems(listOf(unknown, late, early), ContentSortMode.DateTaken, true, 0)
        assertEquals(listOf("/a/1.jpg", "/a/2.jpg", "/a/3.jpg"), asc.map { it.id })
        assertEquals(listOf("/a/2.jpg", "/a/1.jpg", "/a/3.jpg"), desc.map { it.id })
    }

    @Test
    fun scopedPhotoConfigUsesTheSameSortAsAFolder() {
        val items = listOf(
            media("/y/b.jpg", "/y", MediaKind.Image, modified = 2, taken = 20),
            media("/x/a.jpg", "/x", MediaKind.Image, modified = 1, taken = 10),
            media("/x/c.jpg", "/x", MediaKind.Image, modified = 3, taken = null),
        )
        val byName = browseScoped(items, ContentSortMode.Name, descending = false)
        assertEquals(listOf("/x/a.jpg", "/y/b.jpg", "/x/c.jpg"), byName)
        val byTaken = browseScoped(items, ContentSortMode.DateTaken, descending = true)
        assertEquals(listOf("/y/b.jpg", "/x/a.jpg", "/x/c.jpg"), byTaken)
    }

    private fun browseScoped(
        items: List<MediaItem>,
        sort: ContentSortMode,
        descending: Boolean,
    ): List<String> = browseContent(
        allItems = emptyList(),
        folderKey = "photo:cfg",
        kinds = emptySet(),
        sort = sort,
        descending = descending,
        randomSeed = 0,
        groupGranularity = ContentGroupGranularity.None,
        showCount = true,
        zoneId = zone,
        scopedOverride = items,
    ).flatItems.map { it.id }

    private fun media(
        id: String,
        folder: String,
        kind: MediaKind,
        modified: Long = 0,
        taken: Long? = null,
        size: Long = 1L,
        displayName: String = id.substringAfterLast('/'),
    ) = MediaItem(
        id = id,
        displayName = displayName,
        folderPath = folder,
        mime = "image/jpeg",
        kind = kind,
        sizeBytes = size,
        modifiedAt = modified,
        takenAt = taken,
        durationMs = if (kind == MediaKind.Video) 1000L else null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
