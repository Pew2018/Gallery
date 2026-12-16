package org.fossify.gallery.next.browse

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.userdata.FavoriteFolderPreferences
import org.fossify.gallery.next.userdata.toFavoriteFolderPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteFolderAlbumsTest {
    @Test
    fun keepsFavoriteOrderAndAlbumCovers() {
        val folders = listOf(folder("/b", "B"), folder("/a", "A"))
        val albums = listOf(
            album("/a", coverId = 7L, pinned = true),
            album("/b", coverId = 8L, pinned = false),
            album("/c", coverId = 9L, pinned = false),
        )
        val presented = presentFavoriteFolders(folders, albums)
        assertEquals(listOf("/b", "/a"), presented.map { it.path })
        assertEquals(8L, presented[0].coverMediaStoreId)
        assertEquals(7L, presented[1].coverMediaStoreId)
        assertFalse(presented[0].pinned)
        assertEquals(true, presented[1].pinned)
    }

    @Test
    fun missingAlbumStillShowsTheFolder() {
        val presented = presentFavoriteFolders(listOf(folder("/gone", "Gone")), emptyList())
        assertEquals(1, presented.size)
        assertEquals("Gone", presented[0].name)
        assertEquals("/gone/cover.jpg", presented[0].coverPath)
        assertNull(presented[0].coverMediaStoreId)
        assertFalse(presented[0].pinned)
    }

    @Test
    fun folderViewPrefsStaySeparateFromAlbumDefaults() {
        val stored = mutablePreferencesOf(
            stringPreferencesKey("layout") to "List",
            intPreferencesKey("columns_portrait") to 9,
            intPreferencesKey("columns_landscape") to 1,
        )
        val prefs = stored.toFavoriteFolderPrefs()
        assertEquals(AlbumLayout.List, prefs.layout)
        assertEquals(FavoriteFolderPreferences.MAX_COLUMNS, prefs.columnsPortrait)
        assertEquals(FavoriteFolderPreferences.MIN_COLUMNS, prefs.columnsLandscape)
    }

    @Test
    fun unknownLayoutFallsBackToGrid() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("layout") to "Tiles",
        ).toFavoriteFolderPrefs()
        assertEquals(AlbumLayout.Grid, prefs.layout)
        assertEquals(FavoriteFolderPreferences.DEFAULT_COLUMNS_PORTRAIT, prefs.columnsPortrait)
        assertEquals(FavoriteFolderPreferences.DEFAULT_COLUMNS_LANDSCAPE, prefs.columnsLandscape)
    }

    private fun folder(path: String, name: String) = Folder(
        path = path,
        name = name,
        count = 2,
        coverPath = "$path/cover.jpg",
        modifiedAt = 1L,
    )

    private fun album(path: String, coverId: Long, pinned: Boolean) = PresentedAlbum(
        path = path,
        name = path,
        count = 2,
        coverPath = "$path/cover.jpg",
        modifiedAt = 1L,
        sizeBytes = 10L,
        takenAt = null,
        pinned = pinned,
        customOrder = null,
        coverMediaStoreId = coverId,
        coverIsVideo = false,
    )
}
