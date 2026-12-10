package org.fossify.gallery.next.browse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridChromeTest {

    @Test
    fun pinchOutReducesColumnsAndPinchInIncreasesThem() {
        assertEquals(2, columnsForPinch(startColumns = 4, zoom = 2f))
        assertEquals(6, columnsForPinch(startColumns = 3, zoom = 0.4f))
        assertEquals(4, columnsForPinch(startColumns = 4, zoom = 1f))
        assertEquals(3, columnsForPinch(startColumns = 4, zoom = 1.4f))
        assertEquals(2, columnsForPinch(startColumns = 2, zoom = 3f))
        assertEquals(4, columnsForPinch(startColumns = 4, zoom = Float.NaN))
    }

    @Test
    fun firstVisibleSlotWalksBackToGroupKey() {
        val slots = lazySlots(
            groups = listOf(
                GroupSpan(key = "2024-11-25", count = 2),
                GroupSpan(key = "2024-11-26", count = 1),
            ),
            showHeaders = true,
        )
        assertEquals(5, slots.size)
        assertEquals("2024-11-25", dateKeyForFirstVisible(slots, firstVisibleIndex = 2))
        assertEquals("2024-11-26", dateKeyForFirstVisible(slots, firstVisibleIndex = 3))
        assertNull(dateKeyForFirstVisible(emptyList(), 0))
    }

    @Test
    fun flatScrubMapsFractionToItemIndex() {
        assertEquals(0, flatIndexForScrub(0f, 5))
        assertEquals(4, flatIndexForScrub(1f, 5))
        assertEquals(2, flatIndexForScrub(0.5f, 5))
        assertEquals(0, flatIndexForScrub(Float.NaN, 5))
        assertEquals(0, flatIndexForScrub(0.5f, 0))
        assertEquals(0, flatIndexForScrub(0.9f, 1))
    }

    @Test
    fun scrubScaleUsesGroupsOnlyWhenDateGroupedAndSeveral() {
        assertEquals(true, scrubUsesGroupScale(dateGrouped = true, groupCount = 2))
        assertEquals(false, scrubUsesGroupScale(dateGrouped = true, groupCount = 1))
        assertEquals(false, scrubUsesGroupScale(dateGrouped = true, groupCount = 0))
        assertEquals(false, scrubUsesGroupScale(dateGrouped = false, groupCount = 3))
    }

    @Test
    fun flatScrubIndexSkipsHeaders() {
        val groups = listOf(
            GroupSpan(key = "a", count = 2),
            GroupSpan(key = "b", count = 1),
        )
        val flat = flatIndexForScrub(1f, itemCount = 3)
        assertEquals(2, flat)
        assertEquals(4, lazyIndexForFlatMedia(groups, showHeaders = true, flatIndex = flat))
        assertEquals(2, lazyIndexForFlatMedia(groups, showHeaders = false, flatIndex = flat))
    }

    @Test
    fun scrubMapsFractionToGroupAndLazyIndex() {
        val groups = listOf(
            GroupSpan(key = "2024-01", count = 3),
            GroupSpan(key = "2024-02", count = 2),
            GroupSpan(key = "2024-03", count = 1),
        )
        assertEquals(0, groupIndexForScrub(0f, groups.size))
        assertEquals(2, groupIndexForScrub(1f, groups.size))
        assertEquals(1, groupIndexForScrub(0.5f, groups.size))
        assertEquals(0, lazyIndexForGroup(groups, groupIndex = 0, showHeaders = true))
        assertEquals(4, lazyIndexForGroup(groups, groupIndex = 1, showHeaders = true))
        assertEquals(3, lazyIndexForGroup(groups, groupIndex = 1, showHeaders = false))
    }

    @Test
    fun flatMediaIndexSkipsHeaders() {
        val groups = listOf(
            GroupSpan(key = "a", count = 2),
            GroupSpan(key = "b", count = 1),
        )
        assertEquals(1, lazyIndexForFlatMedia(groups, showHeaders = true, flatIndex = 0))
        assertEquals(2, lazyIndexForFlatMedia(groups, showHeaders = true, flatIndex = 1))
        assertEquals(4, lazyIndexForFlatMedia(groups, showHeaders = true, flatIndex = 2))
        assertNull(lazyIndexForFlatMedia(groups, showHeaders = true, flatIndex = 3))
        assertNull(lazyIndexForFlatMedia(groups, showHeaders = true, flatIndex = -1))
        assertEquals(0, lazyIndexForFlatMedia(groups, showHeaders = false, flatIndex = 0))
        assertEquals(2, lazyIndexForFlatMedia(groups, showHeaders = false, flatIndex = 2))
        val blank = listOf(GroupSpan(key = "", count = 2))
        assertEquals(0, lazyIndexForFlatMedia(blank, showHeaders = true, flatIndex = 0))
    }

    @Test
    fun revealItemOnScreenDetectsPartialAndFullVisibility() {
        assertEquals(true, revealItemOnScreen(800, 200, 1000))
        assertEquals(true, revealItemOnScreen(400, 200, 1000))
        assertEquals(true, revealItemOnScreen(900, 200, 1000))
        assertEquals(false, revealItemOnScreen(1100, 200, 1000))
        assertEquals(false, revealItemOnScreen(-400, 200, 1000))
        assertEquals(false, revealItemOnScreen(0, 0, 1000))
    }

    @Test
    fun revealCentersOffScreenTargetsAndClampsEdges() {
        // Callers skip revealCenterDelta when revealItemOnScreen is true.
        // Off-center but on-screen math still returns a delta for the helper.
        assertEquals(
            400,
            revealCenterDelta(
                itemStartPx = 800,
                itemSizePx = 200,
                viewportSizePx = 1000,
                maxScrollBackwardPx = 5000,
                maxScrollForwardPx = 5000,
            ),
        )
        assertEquals(
            0,
            revealCenterDelta(
                itemStartPx = 0,
                itemSizePx = 200,
                viewportSizePx = 1000,
                maxScrollBackwardPx = 0,
                maxScrollForwardPx = 5000,
            ),
        )
        assertEquals(
            20,
            revealCenterDelta(
                itemStartPx = 1100,
                itemSizePx = 200,
                viewportSizePx = 1000,
                maxScrollBackwardPx = 5000,
                maxScrollForwardPx = 20,
            ),
        )
        assertEquals(
            0,
            revealCenterDelta(
                itemStartPx = 400,
                itemSizePx = 200,
                viewportSizePx = 1000,
                maxScrollBackwardPx = 5000,
                maxScrollForwardPx = 5000,
            ),
        )
        assertEquals(0, revealCenterDelta(0, 0, 1000, 10, 10))
    }

    @Test
    fun dateModesAreOnlyDayAndMonth() {
        assertEquals(true, isDateGroupMode(ContentGroupGranularity.Day))
        assertEquals(true, isDateGroupMode(ContentGroupGranularity.Month))
        assertEquals(true, isDateGroupMode(ContentGroupGranularity.Year))
        assertEquals(false, isDateGroupMode(ContentGroupGranularity.None))
    }

    @Test
    fun scrubPrefetchCoversAboutFourRows() {
        assertEquals(12, scrubPrefetchLimit(columns = 3))
        assertEquals(8, scrubPrefetchLimit(columns = 2, rows = 4))
        assertEquals(4, scrubPrefetchLimit(columns = 0, rows = 4))
    }
}
