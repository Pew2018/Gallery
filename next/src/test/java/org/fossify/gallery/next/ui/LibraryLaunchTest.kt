package org.fossify.gallery.next.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryLaunchTest {
    @Test
    fun folderAndEditorSkipTheHomeLibraryDerive() {
        val folder = LibraryMode.Folder("/sdcard/Camera", "Camera")
        assertTrue(libraryDefersBrowse(folder, GalleryDestination.Folder("/sdcard/Camera", "Camera")))
        assertFalse(libraryDerivesAlbums(folder, SystemSurface.Home))
        assertFalse(libraryDerivesFavorites(folder))
        assertFalse(libraryDerivesPhotoConfigs(folder))

        val editor = LibraryMode.PhotoConfigEditor(null)
        assertFalse(libraryDefersBrowse(editor, GalleryDestination.PhotoConfigEdit(null)))
        assertFalse(libraryDerivesAlbums(editor, SystemSurface.Home))
        assertFalse(libraryDerivesFavorites(editor))
        assertFalse(libraryDerivesPhotoConfigs(editor))
    }

    @Test
    fun searchListsFoldersWithoutScanningMedia() {
        assertTrue(libraryDerivesAlbums(LibraryMode.Search, SystemSurface.Home))
        assertFalse(libraryDerivesFavorites(LibraryMode.Search))
        assertFalse(libraryDefersBrowse(LibraryMode.Search, GalleryDestination.Search))
        assertFalse(GalleryDestination.Search.supportsLocalNameSearch())
        assertTrue(GalleryDestination.AllContent.supportsLocalNameSearch())
        assertTrue(GalleryDestination.Favorites.supportsLocalNameSearch())
        assertTrue(GalleryDestination.Folder("/sdcard/Camera", "Camera").supportsLocalNameSearch())
        assertTrue(GalleryDestination.PhotoConfigView("id", "Trip").supportsLocalNameSearch())
        assertFalse(GalleryDestination.Albums.supportsLocalNameSearch())
        assertFalse(GalleryDestination.Photos.supportsLocalNameSearch())
    }

    @Test
    fun tabsKeepTheDeriveAndDeferContentBrowse() {
        val tabs = LibraryMode.Tabs(GalleryDestination.Albums)
        assertTrue(libraryDerivesAlbums(tabs, SystemSurface.Home))
        assertTrue(libraryDerivesFavorites(tabs))
        assertTrue(libraryDerivesPhotoConfigs(tabs))
        assertTrue(libraryDerivesPhotoConfigs(LibraryMode.PhotoConfigs))
        assertTrue(
            libraryDefersBrowse(tabs, GalleryDestination.Folder("/sdcard/Camera", "Camera")),
        )
        assertTrue(libraryDefersBrowse(tabs, GalleryDestination.AllContent))
        assertTrue(libraryDefersBrowse(tabs, GalleryDestination.Favorites))
        assertTrue(libraryDefersBrowse(tabs, GalleryDestination.PhotoConfigView("id", "Trip")))
        assertFalse(libraryDefersBrowse(tabs, GalleryDestination.Albums))
        assertFalse(libraryDefersBrowse(tabs, GalleryDestination.Photos))
        assertFalse(libraryDefersBrowse(tabs, GalleryDestination.Search))
    }

    @Test
    fun sessionRestoresPlacesAndStartsEmpty() {
        assertNull(LibrarySession.listPlace("launch-test-missing"))
        LibrarySession.saveListPlace("launch-test-list", 4, 12)
        LibrarySession.saveGridPlace("launch-test-grid", 9, 3)
        assertEquals(4 to 12, LibrarySession.listPlace("launch-test-list"))
        assertEquals(9 to 3, LibrarySession.gridPlace("launch-test-grid"))
    }

    @Test
    fun nameQueryStaysForTheProcessAndClearsWhenEmpty() {
        LibrarySession.setNameQuery("launch-test-query", "cat")
        assertEquals("cat", LibrarySession.nameQuery("launch-test-query"))
        assertEquals("cat", LibrarySession.nameQueries()["launch-test-query"])
        LibrarySession.setNameQuery("launch-test-query", "")
        assertEquals("", LibrarySession.nameQuery("launch-test-query"))
        assertFalse(LibrarySession.nameQueries().containsKey("launch-test-query"))
    }
}
