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
    fun badgeSitsOnTheCornerArcInsideTheStroke() {
        val inset = selectionBadgeInsetDp()
        val badgeRadius = SELECTION_BADGE_DP / 2f
        assertEquals(THUMB_CORNER_DP, inset + badgeRadius, 0f)
        assertTrue(badgeRadius < THUMB_CORNER_DP - SELECTION_STROKE_DP)
    }
}
