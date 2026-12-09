package org.fossify.gallery.next.ui

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.Alignment
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellMotionTest {

    @Test
    fun motionKindSeparatesSearchTabsFoldersAndSnaps() {
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Favorites,
                snap = true,
            ),
        )
        assertEquals(
            ShellDestinationMotion.SearchEnter,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Search,
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.SearchLeave,
            shellDestinationMotion(
                GalleryDestination.Search,
                GalleryDestination.Favorites,
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.PrimarySharedAxis,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Favorites,
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Folder("/dcim", "DCIM"),
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(
                GalleryDestination.PhotoConfigView("1", "Trip"),
                GalleryDestination.PhotoConfigEdit("1"),
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(
                GalleryDestination.PhotoConfigView("1", "Trip"),
                GalleryDestination.Photos,
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.PrimarySharedAxis,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Photos,
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(
                GalleryDestination.Folder("/dcim", "DCIM"),
                GalleryDestination.Albums,
                snap = false,
            ),
        )
    }

    @Test
    fun siblingExitSlidesTowardTheOtherSideOfTheBar() {
        // Favorites sits to the right of Albums, so it leaves toward +X.
        assertEquals(
            1,
            siblingTabExitSign(
                GalleryDestination.Favorites,
                GalleryDestination.Albums,
                DEFAULT_NAV_SLOTS,
            ),
        )
        assertEquals(
            -1,
            siblingTabExitSign(
                GalleryDestination.Albums,
                GalleryDestination.Favorites,
                DEFAULT_NAV_SLOTS,
            ),
        )
        assertEquals(
            -1,
            siblingTabExitSign(
                GalleryDestination.Favorites,
                GalleryDestination.Albums,
                DEFAULT_NAV_SLOTS,
                rtl = true,
            ),
        )
    }

    @Test
    fun primarySlideFollowsBarOrder() {
        val custom = listOf(HomeNavSlot.Photos, HomeNavSlot.Albums, HomeNavSlot.Favorites)
        assertEquals(
            1,
            primaryTabSlideSign(
                GalleryDestination.Albums,
                GalleryDestination.Favorites,
                custom,
            ),
        )
        assertEquals(
            -1,
            primaryTabSlideSign(
                GalleryDestination.Albums,
                GalleryDestination.Photos,
                custom,
            ),
        )
        assertEquals(
            1,
            primaryTabSlideSign(
                GalleryDestination.Albums,
                GalleryDestination.Photos,
                DEFAULT_NAV_SLOTS,
            ),
        )
    }

    @Test
    fun hiddenSlotFallsBackToEnumOrder() {
        val onlyAlbumsAndAll = listOf(HomeNavSlot.Albums, HomeNavSlot.All)
        assertEquals(
            1,
            primaryTabSlideSign(
                GalleryDestination.Albums,
                GalleryDestination.Photos,
                onlyAlbumsAndAll,
            ),
        )
    }

    @Test
    fun slideSignFlipsInRtl() {
        assertEquals(1, slideSignForLayout(1, rtl = false))
        assertEquals(-1, slideSignForLayout(1, rtl = true))
        assertEquals(1, slideSignForLayout(-1, rtl = true))
    }

    @Test
    fun searchEnterKeepsExitAndDropsSizeClip() {
        val enter = destinationChangeTransform(
            initial = GalleryDestination.Albums,
            target = GalleryDestination.Search,
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        assertNull(enter.sizeTransform)
        assertEquals(1f, enter.targetContentZIndex, 0.001f)
        org.junit.Assert.assertNotEquals(ExitTransition.None, enter.initialContentExit)
        org.junit.Assert.assertNotEquals(EnterTransition.None, enter.targetContentEnter)

        val leave = destinationChangeTransform(
            initial = GalleryDestination.Search,
            target = GalleryDestination.Albums,
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        assertNull(leave.sizeTransform)
        assertEquals(0f, leave.targetContentZIndex, 0.001f)
        org.junit.Assert.assertNotEquals(ExitTransition.None, leave.initialContentExit)
        assertEquals(Alignment.Bottom, searchExpandFrom())
    }

    @Test
    fun tabAndFolderTransformsDoNotClipSize() {
        val tabs = destinationChangeTransform(
            initial = GalleryDestination.Albums,
            target = GalleryDestination.Favorites,
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        val folder = destinationChangeTransform(
            initial = GalleryDestination.Albums,
            target = GalleryDestination.Folder("/a", "A"),
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        val folderBack = destinationChangeTransform(
            initial = GalleryDestination.Folder("/a", "A"),
            target = GalleryDestination.Albums,
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        val snap = destinationChangeTransform(
            initial = GalleryDestination.Folder("/a", "A"),
            target = GalleryDestination.Albums,
            snap = true,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        assertNull(tabs.sizeTransform)
        assertNull(folder.sizeTransform)
        assertNull(folderBack.sizeTransform)
        assertNull(snap.sizeTransform)
        assertSame(EnterTransition.None, snap.targetContentEnter)
        assertSame(ExitTransition.None, snap.initialContentExit)
        assertEquals(1f, tabs.targetContentZIndex, 0.001f)
        // Folder open and close both snap. The dismiss layer owns the card travel,
        // and a second fade would stack a translucent copy on the parent.
        assertSame(EnterTransition.None, folder.targetContentEnter)
        assertSame(ExitTransition.None, folder.initialContentExit)
        assertSame(EnterTransition.None, folderBack.targetContentEnter)
        assertSame(ExitTransition.None, folderBack.initialContentExit)
    }

    @Test
    fun hierarchicalCardStaysOpaqueFromPreviewToOffscreen() {
        assertEquals(1, activityMotionSign(layoutSign = 1, fromRightEdge = false))
        assertEquals(-1, activityMotionSign(layoutSign = 1, fromRightEdge = true))
        assertEquals(-1, activityMotionSign(layoutSign = -1, fromRightEdge = false))
        assertEquals(1f, hierarchicalScale(0f), 0.001f)
        assertEquals(0.95f, hierarchicalScale(0.5f), 0.001f)
        assertEquals(0.90f, hierarchicalScale(1f), 0.001f)
        assertEquals(0.90f, hierarchicalScale(2f), 0.001f)
        assertEquals(0f, hierarchicalCornerDp(0f), 0.001f)
        assertEquals(28f, hierarchicalCornerDp(1f), 0.001f)
        assertEquals(28f, hierarchicalCornerDp(2f), 0.001f)
        assertEquals(1f, hierarchicalAlpha(0f), 0.001f)
        assertEquals(1f, hierarchicalAlpha(1f), 0.001f)
        assertEquals(1f, hierarchicalAlpha(2f), 0.001f)
        // width/20 − 8dp at the preview, then the rest of the width plus the margin.
        assertEquals(0f, hierarchicalTranslationX(0f, 1000f, false, 8f, 24f), 0.001f)
        assertEquals(42f, hierarchicalTranslationX(1f, 1000f, false, 8f, 24f), 0.001f)
        assertEquals(1024f, hierarchicalTranslationX(2f, 1000f, false, 8f, 24f), 0.001f)
        assertEquals(-42f, hierarchicalTranslationX(1f, 1000f, true, 8f, 24f), 0.001f)
        assertEquals(-1024f, hierarchicalTranslationX(2f, 1000f, true, 8f, 24f), 0.001f)
        val halfwayOff = hierarchicalTranslationX(1.5f, 1000f, false, 8f, 24f)
        assertEquals(533f, halfwayOff, 0.001f)
        assertEquals(0f, hierarchicalScrim(0f), 0.001f)
        assertEquals(0.08f, hierarchicalScrim(1f), 0.001f)
        assertEquals(0.04f, hierarchicalScrim(1.5f), 0.001f)
        assertEquals(0f, hierarchicalScrim(2f), 0.001f)
    }

    @Test
    fun fingerSeekLiftsAndShiftsWithinThePlatformMargin() {
        assertEquals(1f, predictiveSurfaceScale(0f), 0.001f)
        assertEquals(0.95f, predictiveSurfaceScale(0.5f), 0.001f)
        assertEquals(0.90f, predictiveSurfaceScale(1f), 0.001f)
        assertEquals(0f, predictiveSurfaceCornerDp(0f), 0.001f)
        assertEquals(28f, predictiveSurfaceCornerDp(1f), 0.001f)
        // Android predictive back: max shift is width/20 − 8dp, toward the starting edge.
        assertEquals(42f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = false, eightDpPx = 8f), 0.001f)
        assertEquals(-42f, predictiveDismissTranslationX(1f, 1000f, fromRightEdge = true, eightDpPx = 8f), 0.001f)
        assertEquals(0f, predictiveSurfaceTranslationY(500f, 1000f, 8f), 0.001f)
        assertEquals(42f, predictiveSurfaceTranslationY(1000f, 1000f, 8f), 0.001f)
        assertEquals(-42f, predictiveSurfaceTranslationY(0f, 1000f, 8f), 0.001f)
        val midway = predictiveSurfaceTranslationY(750f, 1000f, 8f)
        assertTrue(midway > 21f && midway < 42f)
        assertEquals(0f, predictiveSurfaceTranslationY(Float.NaN, 1000f, 8f), 0.001f)
    }

    @Test
    fun hierarchicalCommitAndCancelDurationsFollowRemainingTravel() {
        assertEquals(320, hierarchicalCommitMs(0f))
        assertEquals(240, hierarchicalCommitMs(0.5f))
        assertEquals(160, hierarchicalCommitMs(1f))
        assertEquals(140, hierarchicalCommitMs(2f))
        assertEquals(90, hierarchicalCancelMs(0f))
        assertEquals(90, hierarchicalCancelMs(0.5f))
        assertEquals(180, hierarchicalCancelMs(1f))
        assertEquals(180, hierarchicalCancelMs(2f))
        assertEquals(280, HIERARCHICAL_ENTER_MS)
        assertEquals(0f, StandardDecelerateEasing.transform(0f), 0.001f)
        assertEquals(1f, StandardDecelerateEasing.transform(1f), 0.001f)
        assertTrue(StandardDecelerateEasing.transform(0.2f) > 0.4f)
    }

    @Test
    fun predictiveCommitSnapsAndSkipsDuplicateUnderlayPage() {
        val folder = GalleryDestination.Folder("/a", "A")
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(folder, GalleryDestination.Albums, snap = true),
        )
        val snap = destinationChangeTransform(
            initial = folder,
            target = GalleryDestination.Albums,
            snap = true,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        assertSame(EnterTransition.None, snap.targetContentEnter)
        assertSame(ExitTransition.None, snap.initialContentExit)
        assertEquals(
            true,
            shouldComposeDismissForeground(folder, revealedParent = GalleryDestination.Albums),
        )
        assertEquals(
            false,
            shouldComposeDismissForeground(
                GalleryDestination.Albums,
                revealedParent = GalleryDestination.Albums,
            ),
        )
    }

    @Test
    fun departingPageStaysHiddenOnceItsExitLayerDrops() {
        val photos = GalleryDestination.Photos
        val albums = GalleryDestination.Albums
        assertEquals(
            false,
            hideDepartingDestination(
                animated = photos,
                snapFrom = null,
                snapTo = null,
                current = albums,
                exitState = EnterExitState.Visible,
            ),
        )
        assertEquals(
            true,
            hideDepartingDestination(
                animated = photos,
                snapFrom = null,
                snapTo = null,
                current = albums,
                exitState = EnterExitState.PostExit,
            ),
        )
        assertEquals(
            false,
            hideDepartingDestination(
                animated = albums,
                snapFrom = null,
                snapTo = null,
                current = albums,
                exitState = EnterExitState.Visible,
            ),
        )
        assertEquals(
            true,
            hideDepartingDestination(
                animated = photos,
                snapFrom = photos,
                snapTo = albums,
                current = albums,
                exitState = EnterExitState.Visible,
            ),
        )
        assertEquals(
            false,
            hideDepartingDestination(
                animated = albums,
                snapFrom = photos,
                snapTo = albums,
                current = albums,
                exitState = EnterExitState.Visible,
            ),
        )
    }

}
