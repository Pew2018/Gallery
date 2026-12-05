package org.fossify.gallery.next.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryBackNavTest {

    @Test
    fun primaryTabsAreRootsExceptWhenHistoryExists() {
        assertTrue(GalleryDestination.Albums.isPrimaryTab())
        assertTrue(GalleryDestination.AllContent.isPrimaryTab())
        assertTrue(GalleryDestination.Favorites.isPrimaryTab())
        assertTrue(GalleryDestination.Photos.isPrimaryTab())
        assertFalse(GalleryDestination.Search.isPrimaryTab())
        assertFalse(GalleryDestination.Folder("/a", "A").isPrimaryTab())
    }

    @Test
    fun fallbackParentsMatchProductMap() {
        assertNull(GalleryDestination.Albums.fallbackParent())
        assertEquals(GalleryDestination.Albums, GalleryDestination.AllContent.fallbackParent())
        assertEquals(GalleryDestination.Albums, GalleryDestination.Favorites.fallbackParent())
        assertEquals(GalleryDestination.Albums, GalleryDestination.Photos.fallbackParent())
        assertEquals(GalleryDestination.Albums, GalleryDestination.Search.fallbackParent())
        assertEquals(
            GalleryDestination.Albums,
            GalleryDestination.Folder("/dcim", "DCIM").fallbackParent(),
        )
        assertEquals(
            GalleryDestination.Photos,
            GalleryDestination.PhotoConfigView("1", "Trip").fallbackParent(),
        )
        assertEquals(
            GalleryDestination.Photos,
            GalleryDestination.PhotoConfigEdit(null).fallbackParent(),
        )
    }

    @Test
    fun historyPrefersFavoritesWhenFolderOpenedFromThere() {
        val folder = GalleryDestination.Folder("/cam", "Camera")
        val history = listOf(GalleryDestination.Favorites)
        assertEquals(
            GalleryDestination.Favorites to emptyList<GalleryDestination>(),
            resolveNavigateUp(folder, history),
        )
    }

    @Test
    fun emptyHistoryUsesFallbackAndAlbumsFinishes() {
        assertNull(resolveNavigateUp(GalleryDestination.Albums, emptyList()))
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.Favorites, emptyList()),
        )
        assertEquals(
            GalleryDestination.Photos to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.PhotoConfigView("x", "X"), emptyList()),
        )
    }

    @Test
    fun navigateClearsHistoryForTabsAndSearch() {
        val nested = listOf(GalleryDestination.Albums)
        assertEquals(
            emptyList<GalleryDestination>(),
            historyAfterNavigate(
                from = GalleryDestination.Folder("/a", "A"),
                to = GalleryDestination.Favorites,
                history = nested,
            ),
        )
        assertEquals(
            emptyList<GalleryDestination>(),
            historyAfterNavigate(
                from = GalleryDestination.Albums,
                to = GalleryDestination.Search,
                history = nested,
            ),
        )
    }

    @Test
    fun navigatePushesNestedParents() {
        assertEquals(
            listOf(GalleryDestination.Albums),
            historyAfterNavigate(
                from = GalleryDestination.Albums,
                to = GalleryDestination.Folder("/a", "A"),
                history = emptyList(),
            ),
        )
        assertEquals(
            listOf(GalleryDestination.Favorites),
            historyAfterNavigate(
                from = GalleryDestination.Favorites,
                to = GalleryDestination.Folder("/a", "A"),
                history = emptyList(),
            ),
        )
        assertEquals(
            listOf(GalleryDestination.Photos, GalleryDestination.PhotoConfigView("1", "Trip")),
            historyAfterNavigate(
                from = GalleryDestination.PhotoConfigView("1", "Trip"),
                to = GalleryDestination.PhotoConfigEdit("1"),
                history = listOf(GalleryDestination.Photos),
            ),
        )
    }

    @Test
    fun canNavigateUpMatchesResolve() {
        assertFalse(canNavigateUp(GalleryDestination.Albums, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Favorites, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Folder("/a", "A"), emptyList()))
    }
}
