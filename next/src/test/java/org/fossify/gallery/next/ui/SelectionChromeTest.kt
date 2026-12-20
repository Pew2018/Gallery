package org.fossify.gallery.next.ui

import org.fossify.gallery.next.viewer.THUMB_CORNER_DP
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionChromeTest {

    @Test
    fun paintedRunUsesTheSameStrokeAtALowerAlpha() {
        assertEquals(SELECTION_PAINT_ALPHA, selectionStrokeAlpha(selected = false, painted = true), 0f)
        assertEquals(SELECTION_PAINT_ALPHA, selectionStrokeAlpha(selected = true, painted = true), 0f)
        assertEquals(1f, selectionStrokeAlpha(selected = true, painted = false), 0f)
        assertEquals(0f, selectionStrokeAlpha(selected = false, painted = false), 0f)
    }

    @Test
    fun checkShowsForASelectionAndForTheCellsUnderTheFinger() {
        assertTrue(selectionCheckShown(selected = true, painted = false))
        assertTrue(selectionCheckShown(selected = false, painted = true))
        assertTrue(selectionCheckShown(selected = true, painted = true))
        assertTrue(!selectionCheckShown(selected = false, painted = false))
    }

    @Test
    fun badgeDiscStaysInsideTheRoundedPhoto() {
        assertEquals(24f, SELECTION_BADGE_DP, 0f)
        assertEquals(16f, SELECTION_CHECK_DP, 0f)
        assertEquals(8f, selectionBadgeInsetDp(), 0f)
        val radius = SELECTION_BADGE_DP / 2f
        val center = selectionBadgeInsetDp() + radius
        // The old disc was centred on the corner arc. This one sits further in.
        assertTrue(center > THUMB_CORNER_DP)
        // The point on the disc nearest the sharp corner is still inside the rounded clip.
        val nearest = center - radius / kotlin.math.sqrt(2f)
        val delta = nearest - THUMB_CORNER_DP
        assertTrue(nearest >= SELECTION_STROKE_DP)
        assertTrue(delta * delta * 2f <= THUMB_CORNER_DP * THUMB_CORNER_DP)
    }

    @Test
    fun albumFoldersShareTheMediaGridTopStartCheck() {
        // Album grid cells and album list rows reuse the media grid mark instead of the old
        // top-end rimmed disc: no photo stroke, top-start badge, visible while selecting or
        // painted exactly like the media grid.
        val mark = albumSelectionMark()
        assertEquals(SelectionMark.GridCheck, mark)
        assertTrue(!selectionDrawsPhotoStroke(mark))
        assertTrue(selectionBadgeVisible(mark, selecting = true, selected = false, painted = false))
        assertTrue(selectionBadgeVisible(mark, selecting = true, selected = true, painted = false))
        assertTrue(selectionBadgeVisible(mark, selecting = false, selected = false, painted = true))
        assertTrue(!selectionBadgeVisible(mark, selecting = false, selected = false, painted = false))
    }

    @Test
    fun gridMarkIsAFixedSquareBadgeWithoutAPhotoStroke() {
        assertEquals(0f, GRID_THUMB_CORNER_DP, 0f)
        assertEquals(20f, GRID_BADGE_DP, 0f)
        assertEquals(5f, GRID_BADGE_INSET_DP, 0f)
        assertEquals(14f, GRID_CHECK_ICON_DP, 0f)
        assertTrue(selectionDrawsPhotoStroke(SelectionMark.Rimmed))
        assertTrue(!selectionDrawsPhotoStroke(SelectionMark.GridCheck))
        assertTrue(
            selectionBadgeVisible(
                mark = SelectionMark.GridCheck,
                selecting = false,
                selected = false,
                painted = true,
            ),
        )
        assertTrue(
            !selectionBadgeVisible(
                mark = SelectionMark.Rimmed,
                selecting = false,
                selected = false,
                painted = true,
            ),
        )
        assertTrue(
            selectionBadgeVisible(
                mark = SelectionMark.GridCheck,
                selecting = true,
                selected = false,
                painted = false,
            ),
        )
        assertTrue(
            !selectionBadgeVisible(
                mark = SelectionMark.GridCheck,
                selecting = false,
                selected = false,
                painted = false,
            ),
        )
    }

    @Test
    fun fluentSelectionBarDropsTheSummaryLineAtTheLargestFontTier() {
        // Fluent AppBar fixes its title band; below Large both lines fit and are kept.
        assertEquals("3 photos", fluentSelectionSubtitle(FontTier.Compact, "3 photos"))
        assertEquals("3 photos", fluentSelectionSubtitle(FontTier.Comfortable, "3 photos"))
        assertEquals(null, fluentSelectionSubtitle(FontTier.Large, "3 photos"))
        assertEquals(null, fluentSelectionSubtitle(FontTier.Compact, null))
        assertEquals(null, fluentSelectionSubtitle(FontTier.Compact, ""))
    }
}
