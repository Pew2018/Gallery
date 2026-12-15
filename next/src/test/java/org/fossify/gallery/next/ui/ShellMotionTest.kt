package org.fossify.gallery.next.ui

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SpringSpec
import androidx.compose.material3.MotionScheme
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellMotionTest {

    @Test
    fun motionKindSeparatesTabsFoldersAndSnaps() {
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Favorites,
                snap = true,
            ),
        )
        assertEquals(
            ShellDestinationMotion.Snap,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Search,
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.Snap,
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
    fun searchIsNotAnInAppSheet() {
        val enter = destinationChangeTransform(
            initial = GalleryDestination.Albums,
            target = GalleryDestination.Search,
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        val leave = destinationChangeTransform(
            initial = GalleryDestination.Search,
            target = GalleryDestination.Albums,
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        assertSame(EnterTransition.None, enter.targetContentEnter)
        assertSame(ExitTransition.None, enter.initialContentExit)
        assertSame(EnterTransition.None, leave.targetContentEnter)
        assertSame(ExitTransition.None, leave.initialContentExit)
        assertNull(enter.sizeTransform)
        assertNull(leave.sizeTransform)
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
        // The exit follows the navigation, not the edge: LTR always +X, RTL −X.
        assertEquals(1, hierarchicalExitSign(layoutSign = 1))
        assertEquals(-1, hierarchicalExitSign(layoutSign = -1))
        assertEquals(1, slideSignForLayout(1, rtl = false))
        assertEquals(-1, slideSignForLayout(1, rtl = true))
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
    fun hierarchicalTravelIsOneM3ESpringForEnterCommitAndCancel() {
        // D039: enter, commit, and cancel all run this spec, so the three are the
        // same motion over different distances instead of three hand-tuned ramps.
        val spec = HierarchicalTravelSpec
        assertTrue(spec is SpringSpec<Float>)
        spec as SpringSpec<Float>
        assertEquals(0.9f, spec.dampingRatio, 0.001f)
        assertEquals(300f, spec.stiffness, 0.001f)
    }

    @Test
    fun closeFlightDoesNotTravelPastTheCell() {
        for (spec in listOf(CloseFlightSpec, CloseFlightFastSpec)) {
            assertTrue(spec is SpringSpec<Float>)
            spec as SpringSpec<Float>
            assertEquals(1f, spec.dampingRatio, 0.001f)
            assertTrue(spec.visibilityThreshold != null && spec.visibilityThreshold!! < 0.01f)
        }
        val slow = CloseFlightSpec as SpringSpec<Float>
        val fast = CloseFlightFastSpec as SpringSpec<Float>
        assertEquals(300f, slow.stiffness, 0.001f)
        assertTrue(fast.stiffness > slow.stiffness)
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

    @Test
    fun topBarSwapSpringsTheHeight() {
        val transform = topBarSwapTransform(MotionScheme.expressive())
        // Height is part of the transform. A scale on the bar itself is not.
        assertNotNull(transform.sizeTransform)
    }

}
