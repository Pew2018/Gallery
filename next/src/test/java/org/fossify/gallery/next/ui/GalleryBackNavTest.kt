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
        assertEquals(
            GalleryDestination.Favorites to emptyList<GalleryDestination>(),
            resolveNavigateUp(
                GalleryDestination.Search,
                emptyList(),
                hostTab = GalleryDestination.Favorites,
            ),
        )
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.PhotoConfigView("1", "Trip"), emptyList()),
        )
        assertEquals(
            GalleryDestination.PhotoConfigView("1", "Trip") to emptyList<GalleryDestination>(),
            resolveNavigateUp(
                GalleryDestination.Photos,
                listOf(GalleryDestination.PhotoConfigView("1", "Trip")),
            ),
        )
        assertEquals(
            GalleryDestination.Photos to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.PhotoConfigEdit(null), emptyList()),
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
        assertEquals(
            GalleryDestination.Albums to emptyList<GalleryDestination>(),
            resolveNavigateUp(GalleryDestination.Search, emptyList()),
        )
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
        assertTrue(canNavigateUp(GalleryDestination.Favorites, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.AllContent, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Photos, emptyList()))
        assertTrue(canNavigateUp(GalleryDestination.Search, emptyList()))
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
    fun onlyPhotoConfigEditAndStackedListUseTheCardArrow() {
        val grid = GalleryDestination.PhotoConfigView("1", "Trip")
        assertFalse(GalleryDestination.Folder("/a", "A").usesCardExit())
        assertFalse(grid.usesCardExit())
        assertFalse(GalleryDestination.Albums.usesCardExit())
        assertFalse(GalleryDestination.Search.usesCardExit())
        assertTrue(GalleryDestination.PhotoConfigEdit("1").usesCardExit())
        assertFalse(GalleryDestination.Photos.usesCardExit())
        assertTrue(GalleryDestination.Photos.usesCardExit(history = listOf(grid)))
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
            listOf(GalleryDestination.PhotoConfigView("1", "Trip")),
            historyAfterNavigate(
                from = GalleryDestination.PhotoConfigView("1", "Trip"),
                to = GalleryDestination.Photos,
                history = emptyList(),
            ),
        )
    }
}
