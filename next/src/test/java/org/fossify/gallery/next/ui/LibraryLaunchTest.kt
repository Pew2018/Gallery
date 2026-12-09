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
        assertTrue(libraryDefersBrowse(folder, GalleryDestination.Folder("/sdcard/Camera", "Camera"), ""))
        assertFalse(libraryDerivesAlbums(folder, SystemSurface.Home))
        assertFalse(libraryDerivesFavorites(folder))
        assertFalse(libraryDerivesPhotoConfigs(folder))

        val editor = LibraryMode.PhotoConfigEditor(null)
        assertFalse(libraryDefersBrowse(editor, GalleryDestination.PhotoConfigEdit(null), ""))
        assertFalse(libraryDerivesAlbums(editor, SystemSurface.Home))
        assertFalse(libraryDerivesFavorites(editor))
        assertFalse(libraryDerivesPhotoConfigs(editor))
    }

    @Test
    fun searchScansOnlyAfterAQuery() {
        assertFalse(libraryDefersBrowse(LibraryMode.Search, GalleryDestination.Search, "  "))
        assertTrue(libraryDefersBrowse(LibraryMode.Search, GalleryDestination.Search, "cat"))
        assertTrue(
            preparedSearchItems(
                items = emptyList(),
                query = " ",
                recycleRoot = null,
                hiddenPaths = emptySet(),
            ).isEmpty(),
        )
    }

    @Test
    fun tabsKeepTheDeriveAndDoNotDeferBrowse() {
        val tabs = LibraryMode.Tabs(GalleryDestination.Albums)
        assertTrue(libraryDerivesAlbums(tabs, SystemSurface.Home))
        assertTrue(libraryDerivesFavorites(tabs))
        assertTrue(libraryDerivesPhotoConfigs(tabs))
        assertTrue(libraryDerivesPhotoConfigs(LibraryMode.PhotoConfigs))
        assertFalse(
            libraryDefersBrowse(tabs, GalleryDestination.Folder("/sdcard/Camera", "Camera"), "cat"),
        )
    }

    @Test
    fun sessionRestoresPlacesAndStartsEmpty() {
        assertNull(LibrarySession.listPlace("launch-test-missing"))
        LibrarySession.saveListPlace("launch-test-list", 4, 12)
        LibrarySession.saveGridPlace("launch-test-grid", 9, 3)
        assertEquals(4 to 12, LibrarySession.listPlace("launch-test-list"))
        assertEquals(9 to 3, LibrarySession.gridPlace("launch-test-grid"))
    }
}
