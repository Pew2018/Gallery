package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionGestureTest {

    @Test
    fun pressingAnUnselectedItemAdds() {
        assertEquals(SelectionGesture.Adding, modeFor(pressedSelected = false))
    }

    @Test
    fun pressingASelectedItemRemoves() {
        assertEquals(SelectionGesture.Removing, modeFor(pressedSelected = true))
    }

    @Test
    fun dragThresholdIsInclusive() {
        assertFalse(dragPassedThreshold(totalDx = 10f, totalDy = 0f, modeSlopPx = 24f))
        assertTrue(dragPassedThreshold(totalDx = 24f, totalDy = 0f, modeSlopPx = 24f))
        assertTrue(dragPassedThreshold(totalDx = 0f, totalDy = -30f, modeSlopPx = 24f))
    }

    @Test
    fun edgeScrollIsFastestAtTheEdgeAndZeroOutsideTheStrip() {
        assertEquals(14f, edgeScrollStep(distanceFromEdgePx = 0f, stripPx = 56f, maxPx = 14f), 0.01f)
        assertEquals(7f, edgeScrollStep(distanceFromEdgePx = 28f, stripPx = 56f, maxPx = 14f), 0.01f)
        assertEquals(0f, edgeScrollStep(distanceFromEdgePx = 56f, stripPx = 56f, maxPx = 14f), 0.01f)
        assertEquals(0f, edgeScrollStep(distanceFromEdgePx = 400f, stripPx = 56f, maxPx = 14f), 0.01f)
    }

    @Test
    fun slotAtMapsRowsAndColumns() {
        // 3 columns, 100px cells, 10px gaps, grid starting at y=0, row 2 visible first.
        val slot = slotAt(
            pointerY = 220f,
            gridTop = 0f,
            cellHeightPx = 100f,
            rowsSpacingPx = 10f,
            firstVisibleRow = 2,
            columns = 3,
            columnAtPointer = 1,
        )
        // 220 / 110 = 2 rows down from row 2 -> row 4 -> slot 4*3+1
        assertEquals(13, slot)
    }

    @Test
    fun slotAtClampsTheColumn() {
        val slot = slotAt(
            pointerY = 0f,
            gridTop = 0f,
            cellHeightPx = 100f,
            rowsSpacingPx = 0f,
            firstVisibleRow = 0,
            columns = 3,
            columnAtPointer = 9,
        )
        assertEquals(2, slot)
    }
}

class BatchRenameTest {

    @Test
    fun singleItemKeepsItsName() {
        val names = batchRenameNames(listOf("/a/holiday.jpg"), "summer")
        assertEquals(listOf("/a/holiday.jpg" to "summer.jpg"), names)
    }

    @Test
    fun batchAppendsRunningNumbersAndKeepsExtensions() {
        val names = batchRenameNames(
            listOf("/a/one.jpg", "/a/two.png", "/a/three"),
            "trip",
        )
        assertEquals("trip.jpg", names[0].second)
        assertEquals("trip-2.png", names[1].second)
        assertEquals("trip-3", names[2].second)
    }

    @Test
    fun uiPrefillWithoutExtensionRoundTripsToOneExtension() {
        val path = "/a/holiday.jpg"
        val prefill = renameBaseName(path)
        assertEquals("holiday", prefill)
        assertEquals("holiday.jpg", batchRenameNames(listOf(path), prefill).single().second)
        // The helper's contract stays "base name". Passing the full filename doubles it,
        // which is why the field must not be prefilled with holiday.jpg.
        assertEquals("holiday.jpg.jpg", batchRenameNames(listOf(path), "holiday.jpg").single().second)
    }

    @Test
    fun blankNameLeavesEveryItemAlone() {
        val names = batchRenameNames(listOf("/a/one.jpg"), "   ")
        assertEquals("", names.single().second)
    }
}

class FontTierTest {

    @Test
    fun tiersFollowTheSystemFontScale() {
        assertEquals(org.fossify.gallery.next.ui.FontTier.Compact, org.fossify.gallery.next.ui.fontTierFor(0.85f))
        assertEquals(org.fossify.gallery.next.ui.FontTier.Compact, org.fossify.gallery.next.ui.fontTierFor(1.0f))
        assertEquals(org.fossify.gallery.next.ui.FontTier.Comfortable, org.fossify.gallery.next.ui.fontTierFor(1.3f))
        assertEquals(org.fossify.gallery.next.ui.FontTier.Comfortable, org.fossify.gallery.next.ui.fontTierFor(1.49f))
        assertEquals(org.fossify.gallery.next.ui.FontTier.Large, org.fossify.gallery.next.ui.fontTierFor(1.5f))
        assertEquals(org.fossify.gallery.next.ui.FontTier.Large, org.fossify.gallery.next.ui.fontTierFor(2.0f))
    }

    @Test
    fun rowsGrowButNeverShrink() {
        val tiers = listOf(
            org.fossify.gallery.next.ui.FontTier.Compact,
            org.fossify.gallery.next.ui.FontTier.Comfortable,
            org.fossify.gallery.next.ui.FontTier.Large,
        )
        val heights = tiers.map { org.fossify.gallery.next.ui.pickerRowHeightFor(it).value }
        assertEquals(heights.sorted(), heights)
        assertEquals(heights.distinct(), heights)
    }

    @Test
    fun onlyTheLargestTierStacksLabels() {
        assertFalse(org.fossify.gallery.next.ui.FontTier.Comfortable.stacksText)
        assertTrue(org.fossify.gallery.next.ui.FontTier.Large.stacksText)
    }
}
