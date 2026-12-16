package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.userdata.PhotoConfig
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
        assertFalse(GalleryDestination.Photos.isPrimaryTab())
        assertTrue(GalleryDestination.PhotoConfigView("1", "Trip").isPrimaryTab())
        assertFalse(GalleryDestination.Search.isPrimaryTab())
        assertFalse(GalleryDestination.Folder("/a", "A").isPrimaryTab())
    }

    @Test
    fun coldStartUsesTheLeftmostSlot() {
        assertEquals(GalleryDestination.Albums, startupDestination(DEFAULT_NAV_SLOTS))
        val favoritesFirst = listOf(HomeNavSlot.Favorites, HomeNavSlot.Albums)
        assertEquals(GalleryDestination.Favorites, startupDestination(favoritesFirst))
        val photosFirst = listOf(HomeNavSlot.Photos, HomeNavSlot.All)
        assertEquals(GalleryDestination.Photos, startupDestination(photosFirst))
        val trip = PhotoConfig(id = "1", name = "Trip", sources = emptyList())
        val other = PhotoConfig(id = "2", name = "Other", sources = emptyList())
        assertEquals(
            GalleryDestination.PhotoConfigView("1", "Trip"),
            startupDestination(photosFirst, listOf(other, trip), lastOpenedPhotoConfigId = "1"),
        )
        assertEquals(
            GalleryDestination.PhotoConfigView("2", "Other"),
            startupDestination(photosFirst, listOf(other, trip), lastOpenedPhotoConfigId = null),
        )
    }

    @Test
    fun leftmostTabFollowsSavedOrder() {
        assertEquals(GalleryDestination.Albums, leftmostTab(DEFAULT_NAV_SLOTS))
        assertTrue(GalleryDestination.Albums.isLeftmostTab())
        assertFalse(GalleryDestination.AllContent.isLeftmostTab())
        assertFalse(GalleryDestination.Search.isLeftmostTab())
        val favoritesFirst = listOf(HomeNavSlot.Favorites, HomeNavSlot.Photos)
        assertEquals(GalleryDestination.Favorites, leftmostTab(favoritesFirst))
        assertTrue(GalleryDestination.Favorites.isLeftmostTab(favoritesFirst))
        assertFalse(GalleryDestination.Albums.isLeftmostTab(favoritesFirst))
    }

    @Test
    fun emptyHistoryNestedPagesReturnToOpenerNotAlwaysAlbums() {
        val folder = GalleryDestination.Folder("/dcim", "DCIM")
        assertEquals(
            GalleryDestination.AllContent to emptyList<GalleryDestination>(),
            resolveNavigateUp(
                folder,
                emptyList(),
                hostTab = GalleryDestination.AllContent,
            ),
        )
        assertEquals(
            GalleryDestination.Favorites to emptyList<GalleryDestination>(),
            resolveNavigateUp(
                folder,
                emptyList(),
                hostTab = GalleryDestination.Favorites,
            ),
        )
        assertNull(
            resolveNavigateUp(
                GalleryDestination.Search,
                emptyList(),
                hostTab = GalleryDestination.Favorites,
            ),
        )
        assertNull(resolveNavigateUp(GalleryDestination.PhotoConfigEdit(null), emptyList()))
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.PhotoConfigView("1", "Trip"), emptyList()),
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
    fun onlyLeftmostTabFinishesOtherTabsMoveThere() {
        assertNull(resolveNavigateUp(GalleryDestination.Albums, emptyList()))
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.AllContent, emptyList()),
        )
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.Favorites, emptyList()),
        )
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.Photos, emptyList()),
        )
        assertNull(resolveNavigateUp(GalleryDestination.Search, emptyList()))
        assertNull(resolveNavigateUp(GalleryDestination.PhotoConfigEdit("x"), emptyList()))
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.PhotoConfigView("x", "X"), emptyList()),
        )
        val favoritesFirst = listOf(HomeNavSlot.Favorites, HomeNavSlot.All, HomeNavSlot.Photos)
        assertNull(resolveNavigateUp(GalleryDestination.Favorites, emptyList(), favoritesFirst))
        assertEquals(
            GalleryDestination.Favorites to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.AllContent, emptyList(), favoritesFirst),
        )
        assertEquals(
            GalleryDestination.Favorites to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.Photos, emptyList(), favoritesFirst),
        )
        // The gesture reveals this parent. Committing with the default order
        // (Albums first) lands on Albums after that animation.
        assertEquals(
            GalleryDestination.Favorites,
            resolveNavigateUp(GalleryDestination.AllContent, emptyList(), favoritesFirst)?.first,
        )
        assertEquals(
            GalleryDestination.Albums,
            resolveNavigateUp(GalleryDestination.AllContent, emptyList())?.first,
        )
    }

    @Test
    fun folderOpenedFromAllReturnsThereThenLeftmostThenHome() {
        val folder = GalleryDestination.Folder("/dcim", "DCIM")
        val afterFolder = historyAfterNavigate(
            from = GalleryDestination.AllContent,
            to = folder,
            history = emptyList(),
        )
        assertEquals(
            GalleryDestination.AllContent to emptyList<GalleryDestination>(),
            resolveNavigateUp(folder, afterFolder),
        )
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.AllContent, emptyList()),
        )
        assertNull(resolveNavigateUp(GalleryDestination.Albums, emptyList()))
        assertFalse(canNavigateUp(GalleryDestination.Albums, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.AllContent, emptyList()))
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
    fun searchAndEditorStayOffTheInAppStack() {
        assertEquals(
            emptyList<GalleryDestination>(),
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
        assertEquals(
            afterFolder,
            historyAfterNavigate(
                from = folder,
                to = GalleryDestination.Search,
                history = afterFolder,
            ),
        )
        assertNull(resolveNavigateUp(GalleryDestination.Search, afterFolder))
        assertNull(
            resolveNavigateUp(
                GalleryDestination.Search,
                emptyList(),
                hostTab = GalleryDestination.Favorites,
            ),
        )
        val underEdit = listOf(GalleryDestination.Photos)
        assertEquals(
            underEdit,
            historyAfterNavigate(
                from = GalleryDestination.PhotoConfigView("1", "Trip"),
                to = GalleryDestination.PhotoConfigEdit("1"),
                history = underEdit,
            ),
        )
        assertNull(resolveNavigateUp(GalleryDestination.PhotoConfigEdit("1"), emptyList()))
        assertNull(resolveNavigateUp(GalleryDestination.PhotoConfigEdit(null), underEdit))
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
    }

    @Test
    fun canNavigateUpMatchesResolve() {
        assertFalse(canNavigateUp(GalleryDestination.Albums, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Favorites, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.AllContent, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Photos, emptyList()))
        assertFalse(canNavigateUp(GalleryDestination.Search, emptyList()))
        assertFalse(canNavigateUp(GalleryDestination.PhotoConfigEdit(null), emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Folder("/a", "A"), emptyList()))
        val favoritesFirst = listOf(HomeNavSlot.Favorites, HomeNavSlot.Albums)
        assertFalse(canNavigateUp(GalleryDestination.Favorites, emptyList(), favoritesFirst))
        assertTrue(canNavigateUp(GalleryDestination.Albums, emptyList(), favoritesFirst))
    }

    @Test
    fun predictiveDismissTransformTracksProgress() {
        assertEquals(1f, predictiveDismissScale(0f), 0.0001f)
        // D026: platform/Google Photos card is 90%, not M3's 85%.
        assertEquals(0.90f, predictiveDismissScale(1f), 0.0001f)
        // EDGE_LEFT → +X; EDGE_RIGHT → −X; max ≈ width/20.
        assertEquals(0f, predictiveDismissTranslationX(0f, 1000f, fromRightEdge = false), 0.0001f)
        assertEquals(50f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = false), 0.0001f)
        assertEquals(-50f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = true), 0.0001f)
        assertEquals(42f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = false, eightDpPx = 8f), 0.0001f)
        assertEquals(0.95f, predictiveDismissScale(0.5f), 0.0001f)
        assertEquals(0f, predictiveDismissCornerRadiusDp(0f), 0.0001f)
        assertEquals(28f, predictiveDismissCornerRadiusDp(1f), 0.0001f)
        assertEquals(14f, predictiveDismissCornerRadiusDp(0.5f), 0.0001f)
        // Scrim must fade with the card, otherwise the last frame pops bright.
        assertEquals(0.08f, predictiveScrimAlpha(1f, 1f), 0.0001f)
        assertEquals(0.04f, predictiveScrimAlpha(1f, 0.5f), 0.0001f)
        assertEquals(0f, predictiveScrimAlpha(1f, 0f), 0.0001f)
        // Sibling tabs travel a full width in the same direction and stay opaque.
        assertEquals(0f, siblingTabTranslationX(0f, 800f, exitSign = 1), 0.0001f)
        assertEquals(800f, siblingTabTranslationX(1f, 800f, exitSign = 1), 0.0001f)
        assertEquals(-400f, siblingTabTranslationX(0.5f, 800f, exitSign = -1), 0.0001f)
        assertEquals(-800f, siblingUnderlayTranslationX(0f, 800f, exitSign = 1), 0.0001f)
        assertEquals(0f, siblingUnderlayTranslationX(1f, 800f, exitSign = 1), 0.0001f)
        assertEquals(400f, siblingUnderlayTranslationX(0.5f, 800f, exitSign = -1), 0.0001f)
        assertEquals(1f, siblingTabAlpha(0f), 0.0001f)
        assertEquals(1f, siblingTabAlpha(1f), 0.0001f)
    }

    @Test
    fun dismissControllerOnlyRunsWhenBound() {
        val controller = HierarchicalDismissController()
        assertFalse(controller.dismiss())
        var ran = false
        controller.bind { ran = true }
        assertTrue(controller.dismiss())
        assertTrue(ran)
        controller.bind(null)
        assertFalse(controller.dismiss())
    }

    @Test
    fun onlyFoldersAreInAppCards() {
        val grid = GalleryDestination.PhotoConfigView("1", "Trip")
        // D039: folders lift off the tab grid in-app; everything else is its own
        // activity, so the system plays its close.
        assertTrue(GalleryDestination.Folder("/a", "A").usesCardExit())
        assertFalse(grid.usesCardExit())
        assertFalse(GalleryDestination.Albums.usesCardExit())
        assertFalse(GalleryDestination.Search.usesCardExit())
        assertFalse(GalleryDestination.PhotoConfigEdit("1").usesCardExit())
        assertFalse(GalleryDestination.Photos.usesCardExit())
        assertFalse(GalleryDestination.Photos.usesCardExit(history = listOf(grid)))
    }

    @Test
    fun predictiveBackToPhotosOpensTheBrowsedConfig() {
        val photosFirst = listOf(HomeNavSlot.Photos, HomeNavSlot.All)
        val trip = PhotoConfig(id = "1", name = "Trip", sources = emptyList())
        val home = startupDestination(photosFirst, listOf(trip), lastOpenedPhotoConfigId = "1")
        assertEquals(GalleryDestination.PhotoConfigView("1", "Trip"), home)
        assertEquals(
            GalleryDestination.PhotoConfigView("1", "Trip") to emptyList<GalleryDestination>(),
            resolveNavigateUp(
                GalleryDestination.AllContent,
                emptyList(),
                photosFirst,
                home = home,
            ),
        )
        assertEquals(
            GalleryDestination.PhotoConfigView("1", "Trip") to emptyList<GalleryDestination>(),
            resolveNavigateUp(
                GalleryDestination.Favorites,
                emptyList(),
                photosFirst,
                home = home,
            ),
        )
        // The grid is the leftmost root, so the gesture leaves the app.
        assertNull(
            resolveNavigateUp(
                GalleryDestination.PhotoConfigView("1", "Trip"),
                emptyList(),
                photosFirst,
                home = home,
            ),
        )
        // Nothing saved: the list is the home, same as a tap on the slot.
        assertEquals(
            GalleryDestination.Photos to emptyList<GalleryDestination>(),
            resolveNavigateUp(
                GalleryDestination.AllContent,
                emptyList(),
                photosFirst,
                home = GalleryDestination.Photos,
            ),
        )
    }

    @Test
    fun photosTabOpensTheGridWithNothingUnderIt() {
        val trip = PhotoConfig(id = "1", name = "Trip")
        val grid = GalleryDestination.PhotoConfigView("1", "Trip") to emptyList<GalleryDestination>()
        assertEquals(grid, photosTabNavigation(GalleryDestination.Albums, trip))
        assertEquals(grid, photosTabNavigation(GalleryDestination.Favorites, trip))
        assertEquals(grid, photosTabNavigation(GalleryDestination.Photos, trip))
        assertEquals(grid, photosTabNavigation(GalleryDestination.PhotoConfigView("1", "Trip"), trip))
        assertEquals(grid, photosTabNavigation(GalleryDestination.PhotoConfigEdit("1"), trip))
        assertEquals(grid, photosTabNavigation(GalleryDestination.PhotoConfigView("2", "Other"), trip))
        assertEquals(
            GalleryDestination.Photos to emptyList<GalleryDestination>(),
            photosTabNavigation(GalleryDestination.Albums, lastOpened = null),
        )
        assertEquals(
            emptyList<GalleryDestination>(),
            historyAfterNavigate(
                from = GalleryDestination.PhotoConfigView("1", "Trip"),
                to = GalleryDestination.Photos,
                history = emptyList(),
            ),
        )
    }
}
