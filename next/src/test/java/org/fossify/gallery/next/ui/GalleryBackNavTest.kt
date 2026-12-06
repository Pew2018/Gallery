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
        assertNull(GalleryDestination.AllContent.fallbackParent())
        assertNull(GalleryDestination.Favorites.fallbackParent())
        assertNull(GalleryDestination.Photos.fallbackParent())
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
    fun emptyHistoryPrimaryTabsFinishAndNestedUseFallback() {
        assertNull(resolveNavigateUp(GalleryDestination.Albums, emptyList()))
        assertNull(resolveNavigateUp(GalleryDestination.AllContent, emptyList()))
        assertNull(resolveNavigateUp(GalleryDestination.Favorites, emptyList()))
        assertNull(resolveNavigateUp(GalleryDestination.Photos, emptyList()))
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.Search, emptyList()),
        )
        assertEquals(
            GalleryDestination.Photos to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.PhotoConfigView("x", "X"), emptyList()),
        )
    }

    @Test
    fun navigateClearsHistoryForPrimaryTabs() {
        val nested = listOf(GalleryDestination.Albums)
        assertEquals(
            emptyList<GalleryDestination>(),
            historyAfterNavigate(
                from = GalleryDestination.Folder("/a", "A"),
                to = GalleryDestination.Favorites,
                history = nested,
            ),
        )
    }

    @Test
    fun navigatePushesSearchOnTheSourcePage() {
        assertEquals(
            listOf(GalleryDestination.Albums),
            historyAfterNavigate(
                from = GalleryDestination.Albums,
                to = GalleryDestination.Search,
                history = emptyList(),
            ),
        )
        val folder = GalleryDestination.Folder("/dcim", "DCIM")
        val afterFolder = historyAfterNavigate(
            from = GalleryDestination.Albums,
            to = folder,
            history = emptyList(),
        )
        val afterSearch = historyAfterNavigate(
            from = folder,
            to = GalleryDestination.Search,
            history = afterFolder,
        )
        assertEquals(listOf(GalleryDestination.Albums, folder), afterSearch)
        assertEquals(
            folder to listOf(GalleryDestination.Albums),
            resolveNavigateUp(GalleryDestination.Search, afterSearch),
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
        assertFalse(canNavigateUp(GalleryDestination.Favorites, emptyList()))
        assertFalse(canNavigateUp(GalleryDestination.AllContent, emptyList()))
        assertFalse(canNavigateUp(GalleryDestination.Photos, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Search, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Folder("/a", "A"), emptyList()))
    }

    @Test
    fun predictiveDismissTransformTracksProgress() {
        assertEquals(1f, predictiveDismissScale(0f), 0.0001f)
        assertEquals(0.85f, predictiveDismissScale(1f), 0.0001f)
        assertEquals(1f, predictiveDismissAlpha(0f), 0.0001f)
        // Foreground stays nearly opaque so underlay chrome does not ghost through.
        assertEquals(0.98f, predictiveDismissAlpha(1f), 0.0001f)
        // D018: gesture commit must not fade the scaled card to translucent.
        assertEquals(false, PREDICTIVE_COMMIT_FADES_FOREGROUND)
        // EDGE_LEFT → +X; EDGE_RIGHT → −X; max ≈ width/20.
        assertEquals(0f, predictiveDismissTranslationX(0f, 1000f, fromRightEdge = false), 0.0001f)
        assertEquals(50f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = false), 0.0001f)
        assertEquals(-50f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = true), 0.0001f)
        assertEquals(42f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = false, eightDpPx = 8f), 0.0001f)
        assertEquals(0.925f, predictiveDismissScale(0.5f), 0.0001f)
        assertEquals(0f, predictiveDismissCornerRadiusDp(0f), 0.0001f)
        assertEquals(28f, predictiveDismissCornerRadiusDp(1f), 0.0001f)
        assertEquals(14f, predictiveDismissCornerRadiusDp(0.5f), 0.0001f)
    }
}
