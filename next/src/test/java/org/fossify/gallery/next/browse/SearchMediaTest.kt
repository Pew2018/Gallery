package org.fossify.gallery.next.browse

import java.time.ZoneOffset
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.contentPrefKeyPrefix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchMediaTest {

    @Test
    fun matchesDisplayNameContainsIgnoringCase() {
        val cat = named("Cat.JPG", "/sdcard/A/Cat.JPG")
        val catalog = named("catalog.jpg", "/sdcard/B/catalog.jpg")
        val dog = named("dog.png", "/sdcard/B/dog.png")
        val items = listOf(dog, catalog, cat)

        assertEquals(
            listOf(catalog.id, cat.id),
            searchMedia(items, "cAt").map { it.id },
        )
        assertEquals(listOf(cat.id), searchMedia(items, "T.j").map { it.id })
        assertTrue(searchMedia(items, "Vacation").isEmpty())
    }

    @Test
    fun ignoresPathAndMatchesChineseNames() {
        val sunset = named("日落.jpg", "/sdcard/Vacation/日落.jpg")
        assertTrue(searchMedia(listOf(sunset), "Vacation").isEmpty())
        assertEquals(listOf(sunset.id), searchMedia(listOf(sunset), "日落").map { it.id })
        assertTrue(searchMedia(listOf(sunset), "日出").isEmpty())
    }

    @Test
    fun blankQueryMatchesNothingAndTrimmedQueryMatches() {
        val cat = named("Cat.jpg", "/sdcard/A/Cat.jpg")
        assertTrue(searchMedia(listOf(cat), "").isEmpty())
        assertTrue(searchMedia(listOf(cat), "   ").isEmpty())
        assertEquals(listOf(cat.id), searchMedia(listOf(cat), "  cat  ").map { it.id })
    }

    @Test
    fun searchHasNoStoredIndexSoDeleteFollowsNewSnapshot() {
        val cat = named("Cat.jpg", "/sdcard/A/Cat.jpg")
        val dog = named("dog.PNG", "/sdcard/B/dog.PNG")
        val before = listOf(cat, dog)
        assertEquals(listOf(cat.id), searchMedia(before, "cat").map { it.id })

        val afterDelete = listOf(dog)
        assertTrue(searchMedia(afterDelete, "cat").isEmpty())
        assertEquals(listOf(dog.id), searchMedia(afterDelete, "DOG").map { it.id })

        val stillShowingCat = browseContent(
            allItems = before,
            folderKey = SEARCH_CONTENT_KEY,
            kinds = emptySet(),
            sort = ContentSortMode.Name,
            descending = false,
            randomSeed = 0L,
            groupMode = ContentGroupMode.None,
            reverseGroups = false,
            showCount = true,
            zoneId = ZoneOffset.UTC,
            scopedOverride = searchMedia(before, "cat"),
        )
        assertEquals(listOf(cat.id), stillShowingCat.flatItems.map { it.id })

        val gridAfterDelete = browseContent(
            allItems = afterDelete,
            folderKey = SEARCH_CONTENT_KEY,
            kinds = emptySet(),
            sort = ContentSortMode.Name,
            descending = false,
            randomSeed = 0L,
            groupMode = ContentGroupMode.None,
            reverseGroups = false,
            showCount = true,
            zoneId = ZoneOffset.UTC,
            scopedOverride = searchMedia(afterDelete, "cat"),
        )
        assertTrue(gridAfterDelete.flatItems.isEmpty())
    }

    @Test
    fun searchContentKeyIsSyntheticForPrefsAndGrouping() {
        assertTrue(isSyntheticContentKey(SEARCH_CONTENT_KEY))
        assertFalse(isSyntheticContentKey("/sdcard/DCIM"))
        val encoded = contentPrefKeyPrefix(SEARCH_CONTENT_KEY)
        assertEquals(SEARCH_CONTENT_KEY, java.net.URLDecoder.decode(encoded, Charsets.UTF_8))
        assertEquals(
            "/sdcard/DCIM/Camera",
            directSubfolderKey("/sdcard/DCIM/Camera", SEARCH_CONTENT_KEY),
        )
    }

    private fun named(displayName: String, id: String) = MediaItem(
        id = id,
        displayName = displayName,
        folderPath = id.substringBeforeLast('/').ifEmpty { "/" },
        mime = "image/jpeg",
        kind = MediaKind.Image,
        sizeBytes = 1L,
        modifiedAt = 0L,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}
