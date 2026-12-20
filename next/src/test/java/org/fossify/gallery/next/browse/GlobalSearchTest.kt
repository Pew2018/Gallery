package org.fossify.gallery.next.browse

import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchTest {
    @Test
    fun blankQueryReturnsNothing() {
        val corpus = SearchCorpus(albums = listOf(album("Camera", "/sdcard/Camera")), items = listOf(file("Cat.jpg")))
        assertTrue(searchLibrary(corpus, SearchUiState(query = "   ")).isEmpty)
    }

    @Test
    fun tokensMatchNameAndPathWithAndSemantics() {
        val sunset = file("日落.jpg", folder = "/sdcard/Vacation")
        val other = file("日出.jpg", folder = "/sdcard/Vacation")
        val corpus = SearchCorpus(items = listOf(sunset, other))

        val result = searchLibrary(corpus, SearchUiState(query = "vacation 日落"))
        assertEquals(listOf(sunset.id), result.files.map { it.item.id })
        assertEquals(listOf(HighlightSpan(0, 2)), result.files.single().spans)

        assertTrue(searchLibrary(corpus, SearchUiState(query = "vacation 海滩")).isEmpty)
    }

    @Test
    fun nameMatchesHighlightAndMergeOverlaps() {
        val item = file("Vacation-vacation.jpg")
        val result = searchLibrary(SearchCorpus(items = listOf(item)), SearchUiState(query = "vac"))
        val spans = result.files.single().spans
        assertEquals(listOf(HighlightSpan(0, 3), HighlightSpan(9, 12)), spans)
    }

    @Test
    fun relevanceRanksExactThenPrefixThenSubstringAndFavoriteBreaksTies() {
        val exact = file("cat.jpg")
        val prefix = file("cat-album.jpg")
        val contains = file("my-cat.jpg")
        val favorite = file("cat-favorite.jpg")
        val corpus = SearchCorpus(
            items = listOf(contains, prefix, favorite, exact),
            favoriteFileIds = setOf(favorite.id),
        )
        val ids = searchLibrary(corpus, SearchUiState(query = "cat")).files.map { it.item.id }
        assertEquals(exact.id, ids.first())
        assertTrue(ids.indexOf(prefix.id) < ids.indexOf(contains.id))
        assertTrue(ids.indexOf(favorite.id) < ids.indexOf(contains.id))
    }

    @Test
    fun filtersApplyKindsAlbumFavoritesAndDate() {
        val day = 86_400_000L
        val oldPhoto = file("cat-old.jpg", folder = "/sdcard/A", modifiedAt = day, takenAt = day)
        val video = file("cat-video.mp4", folder = "/sdcard/A", kind = MediaKind.Video, modifiedAt = day * 5)
        val favorite = file("cat-fav.jpg", folder = "/sdcard/B", modifiedAt = day * 5, takenAt = day * 5)
        val corpus = SearchCorpus(
            items = listOf(oldPhoto, video, favorite),
            favoriteFileIds = setOf(favorite.id),
        )

        val images = searchLibrary(corpus, SearchUiState(query = "cat", filters = SearchFilters(kinds = setOf(MediaKind.Image))))
        assertEquals(setOf(oldPhoto.id, favorite.id), images.files.map { it.item.id }.toSet())

        val albumA = searchLibrary(corpus, SearchUiState(query = "cat", filters = SearchFilters(albumPaths = setOf("/sdcard/A"))))
        assertEquals(setOf(oldPhoto.id, video.id), albumA.files.map { it.item.id }.toSet())

        val favs = searchLibrary(corpus, SearchUiState(query = "cat", filters = SearchFilters(favoritesOnly = true)))
        assertEquals(listOf(favorite.id), favs.files.map { it.item.id })

        val recent = searchLibrary(
            corpus,
            SearchUiState(
                query = "cat",
                filters = SearchFilters(dateRange = SearchDateRange(SearchDateField.Modified, fromMs = day * 4)),
            ),
        )
        assertEquals(setOf(video.id, favorite.id), recent.files.map { it.item.id }.toSet())

        val taken = searchLibrary(
            corpus,
            SearchUiState(
                query = "cat",
                filters = SearchFilters(dateRange = SearchDateRange(SearchDateField.Taken, toMs = day * 2)),
            ),
        )
        assertEquals(listOf(oldPhoto.id), taken.files.map { it.item.id })
    }

    @Test
    fun albumSearchMatchesPathAndAppliesFavoriteFilter() {
        val trip = album("旅行", "/sdcard/DCIM/Trip")
        val work = album("工作", "/sdcard/DCIM/Work")
        val corpus = SearchCorpus(albums = listOf(trip, work), favoriteFolderPaths = setOf(trip.path))
        val pathHit = searchLibrary(corpus, SearchUiState(query = "dcim"))
        assertEquals(2, pathHit.albums.size)

        val nameHit = searchLibrary(corpus, SearchUiState(query = "旅行"))
        assertEquals(listOf(trip.path), nameHit.albums.map { it.album.path })
        assertEquals(listOf(HighlightSpan(0, 2)), nameHit.albums.single().spans)

        val favoriteOnly = searchLibrary(corpus, SearchUiState(query = "dcim", filters = SearchFilters(favoritesOnly = true)))
        assertEquals(listOf(trip.path), favoriteOnly.albums.map { it.album.path })
        assertFalse(favoriteOnly.albums.isEmpty())
    }

    @Test
    fun sortModesOrderResultsDeterministically() {
        val a = file("beta.jpg", modifiedAt = 10L, sizeBytes = 5L)
        val b = file("alpha.jpg", modifiedAt = 30L, sizeBytes = 1L)
        val corpus = SearchCorpus(items = listOf(a, b))

        assertEquals(
            listOf(b.id, a.id),
            searchLibrary(corpus, SearchUiState(query = "a", sort = SearchSort.Name)).files.map { it.item.id },
        )
        assertEquals(
            listOf(b.id, a.id),
            searchLibrary(corpus, SearchUiState(query = "a", sort = SearchSort.DateModified)).files.map { it.item.id },
        )
        assertEquals(
            listOf(a.id, b.id),
            searchLibrary(corpus, SearchUiState(query = "a", sort = SearchSort.Size)).files.map { it.item.id },
        )
    }

    @Test
    fun resultsFollowNewSnapshot() {
        val cat = file("cat.jpg")
        val dog = file("dog.png")
        assertEquals(listOf(cat.id), searchLibrary(SearchCorpus(items = listOf(cat, dog)), SearchUiState(query = "cat")).files.map { it.item.id })
        assertTrue(searchLibrary(SearchCorpus(items = listOf(dog)), SearchUiState(query = "cat")).files.isEmpty())
    }

    private fun file(
        name: String,
        folder: String = "/sdcard/Camera",
        kind: MediaKind = MediaKind.Image,
        modifiedAt: Long = 0L,
        takenAt: Long? = null,
        sizeBytes: Long = 1L,
    ) = MediaItem(
        id = "$folder/$name",
        displayName = name,
        folderPath = folder,
        mime = if (kind == MediaKind.Video) "video/mp4" else "image/jpeg",
        kind = kind,
        sizeBytes = sizeBytes,
        modifiedAt = modifiedAt,
        takenAt = takenAt,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )

    private fun album(name: String, path: String, pinned: Boolean = false, modifiedAt: Long = 0L) = PresentedAlbum(
        path = path,
        name = name,
        count = 2,
        coverPath = null,
        modifiedAt = modifiedAt,
        sizeBytes = 10L,
        takenAt = null,
        pinned = pinned,
        customOrder = null,
    )
}
