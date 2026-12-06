package org.fossify.gallery.next.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.Alignment
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
            ShellDestinationMotion.Hierarchical,
            shellDestinationMotion(
                GalleryDestination.Albums,
                GalleryDestination.Folder("/dcim", "DCIM"),
                snap = false,
            ),
        )
        assertEquals(
            ShellDestinationMotion.Hierarchical,
            shellDestinationMotion(
                GalleryDestination.PhotoConfigView("1", "Trip"),
                GalleryDestination.PhotoConfigEdit("1"),
                snap = false,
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
    fun hierarchicalSignPushesAndPops() {
        val folder = GalleryDestination.Folder("/dcim", "DCIM")
        assertEquals(1, hierarchicalSlideSign(GalleryDestination.Albums, folder))
        assertEquals(-1, hierarchicalSlideSign(folder, GalleryDestination.Albums))
        assertEquals(
            1,
            hierarchicalSlideSign(
                GalleryDestination.PhotoConfigView("1", "Trip"),
                GalleryDestination.PhotoConfigEdit("1"),
            ),
        )
        assertEquals(
            -1,
            hierarchicalSlideSign(
                GalleryDestination.PhotoConfigEdit("1"),
                GalleryDestination.Photos,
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
        val snap = destinationChangeTransform(
            initial = GalleryDestination.Folder("/a", "A"),
            target = GalleryDestination.Albums,
            snap = true,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        assertNull(tabs.sizeTransform)
        assertNull(folder.sizeTransform)
        assertNull(snap.sizeTransform)
        assertSame(EnterTransition.None, snap.targetContentEnter)
        assertSame(ExitTransition.None, snap.initialContentExit)
        assertEquals(1f, tabs.targetContentZIndex, 0.001f)
        // D019: the page arriving in front draws above; the parent trails behind.
        assertEquals(1f, folder.targetContentZIndex, 0.001f)
        val folderBack = destinationChangeTransform(
            initial = GalleryDestination.Folder("/a", "A"),
            target = GalleryDestination.Albums,
            snap = false,
            navOrder = DEFAULT_NAV_SLOTS,
        )
        assertEquals(-1f, folderBack.targetContentZIndex, 0.001f)
        assertEquals(0.25f, HIERARCHICAL_PARALLAX_FRACTION, 0.0001f)
        assertEquals(320, HIERARCHICAL_MOTION_MS)
        org.junit.Assert.assertNotEquals(ExitTransition.None, folderBack.initialContentExit)
    }

    @Test
    fun frontPageAlwaysTravelsAFullWidth() {
        // A partial exit is what made the last frame pop: the leaving page stayed
        // on screen covering the parent until AnimatedContent dropped it.
        // Forward the child is in front and arrives from the trailing edge.
        assertEquals(1f, hierarchicalEnterFraction(forward = true), 0.0001f)
        // Backward the child is in front and leaves to the trailing edge.
        assertEquals(1f, hierarchicalExitFraction(forward = false), 0.0001f)
        // The page behind only trails, so a partial travel is enough there.
        assertEquals(-HIERARCHICAL_PARALLAX_FRACTION, hierarchicalExitFraction(forward = true), 0.0001f)
        assertEquals(-HIERARCHICAL_PARALLAX_FRACTION, hierarchicalEnterFraction(forward = false), 0.0001f)
    }

    @Test
    fun hierarchicalPagesNeverLeaveAGap() {
        val p = HIERARCHICAL_PARALLAX_FRACTION
        for (step in 0..20) {
            val t = step / 20f
            // Backward: the child leaves to the trailing edge, the parent trails in.
            org.junit.Assert.assertTrue(
                "backward gap at t=$t",
                t <= 1f - p * (1f - t),
            )
            // Forward: the child arrives from the trailing edge, the parent trails out.
            org.junit.Assert.assertTrue(
                "forward gap at t=$t",
                1f - t <= 1f - p * t,
            )
        }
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
    fun spaceEvenlySplitsFreeSpaceIntoNPlusOneGaps() {
        assertEquals(listOf(7, 23), spaceEvenlyStarts(listOf(10, 10), parentWidth = 40))
        assertEquals(emptyList<Int>(), spaceEvenlyStarts(emptyList(), parentWidth = 40))
    }

    @Test
    fun pillSticksToOneSlotAndLerpsBetweenTwo() {
        val starts = listOf(0, 100)
        val widths = listOf(40, 80)
        assertNull(navPillBounds(starts, widths, listOf(0f, 0f)))
        assertEquals(0f to 40f, navPillBounds(starts, widths, listOf(1f, 0f)))
        assertEquals(100f to 80f, navPillBounds(starts, widths, listOf(0f, 1f)))
        assertEquals(50f to 60f, navPillBounds(starts, widths, listOf(0.5f, 0.5f)))
        assertEquals(0f to 40f, navPillBounds(starts, widths, listOf(1f, 0.0005f)))
        val moving = navPillBounds(starts, widths, listOf(0.25f, 0.75f))
        assertEquals(110f, moving!!.first + moving.second / 2f, 0.01f)
        assertEquals(70f, moving.second, 0.01f)
    }
}
