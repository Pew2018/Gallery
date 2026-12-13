package org.fossify.gallery.next.browse

import org.fossify.gallery.next.viewer.MIN_IN_PLACE_VISIBLE_FRACTION
import org.fossify.gallery.next.viewer.shouldKeepGridScroll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GridChromeTest {

    /** Float comparison through the double overload, which every JUnit 4 has. */
    private fun assertClose(expected: Float, actual: Float, delta: Float = 0.0001f) {
        assertEquals(expected.toDouble(), actual.toDouble(), delta.toDouble())
    }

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
    fun scrubDragIsRelativeToWhereTheThumbWasGrabbed() {
        // Track 1000px, a 100px thumb: 900px of travel. Grabbing 50px into the thumb means
        // the thumb top is at 0px, and dragging to 450px puts it halfway down.
        val travel = scrubThumbTravel(trackPx = 1000f, thumbPx = 100f)
        assertClose(900f, travel)
        assertClose(0.5f, scrubFractionForDrag(pointerY = 500f, grabOffsetPx = 50f, travelPx = travel))
        // Holding still at the grab point does not move the content.
        assertClose(0f, scrubFractionForDrag(pointerY = 50f, grabOffsetPx = 50f, travelPx = travel))
        // Past the ends it clamps instead of overshooting.
        assertClose(1f, scrubFractionForDrag(pointerY = 5000f, grabOffsetPx = 50f, travelPx = travel))
        assertClose(0f, scrubFractionForDrag(pointerY = -5000f, grabOffsetPx = 50f, travelPx = travel))
        // A track that is all thumb still answers instead of dividing by zero.
        assertClose(1f, scrubThumbTravel(trackPx = 10f, thumbPx = 10f))
        assertClose(0f, scrubFractionForDrag(pointerY = 10f, grabOffsetPx = 0f, travelPx = 0f))
    }

    @Test
    fun scrubOnlyClaimsPressesNearTheThumb() {
        // Thumb 12..112 with a 14px band: the handle plus a margin is grabbable.
        assertTrue(isInScrubGrabBand(pointerY = 50f, thumbTopPx = 12f, thumbPx = 100f, bandPx = 14f))
        assertTrue(isInScrubGrabBand(pointerY = 0f, thumbTopPx = 12f, thumbPx = 100f, bandPx = 14f))
        assertTrue(isInScrubGrabBand(pointerY = 124f, thumbTopPx = 12f, thumbPx = 100f, bandPx = 14f))
        // The track above and below the handle belongs to the grid.
        assertFalse(isInScrubGrabBand(pointerY = 200f, thumbTopPx = 12f, thumbPx = 100f, bandPx = 14f))
        assertFalse(isInScrubGrabBand(pointerY = -3f, thumbTopPx = 12f, thumbPx = 100f, bandPx = 14f))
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
    fun scrubTargetIndexLandsInsideTheScrollableRange() {
        // 50 slots, 10 visible -> the first slot can travel 0..40.
        assertEquals(0, scrubTargetIndex(0f, totalSlotCount = 50, visibleSlotCount = 10))
        assertEquals(40, scrubTargetIndex(1f, totalSlotCount = 50, visibleSlotCount = 10))
        assertEquals(20, scrubTargetIndex(0.5f, totalSlotCount = 50, visibleSlotCount = 10))
        assertEquals(0, scrubTargetIndex(Float.NaN, totalSlotCount = 50, visibleSlotCount = 10))
        // Content that fits: nothing to travel, always the top.
        assertEquals(0, scrubTargetIndex(0.9f, totalSlotCount = 8, visibleSlotCount = 8))
        // Degenerate windows stay at the top instead of throwing.
        assertEquals(0, scrubTargetIndex(0.5f, totalSlotCount = 0, visibleSlotCount = 0))
        assertEquals(0, scrubTargetIndex(0.5f, totalSlotCount = 3, visibleSlotCount = 9))
    }

    @Test
    fun scrubWindowKeepsTheThumbInsideTheTrack() {
        assertEquals(ScrubWindow.Full, scrubWindow(0, 0, 0))
        assertEquals(ScrubWindow.Full, scrubWindow(0, 10, 10))
        val top = scrubWindow(firstVisibleIndex = 0, visibleSlotCount = 10, totalSlotCount = 100)
        assertClose(0f, top.top)
        assertClose(0.1f, top.length)
        val middle = scrubWindow(firstVisibleIndex = 45, visibleSlotCount = 10, totalSlotCount = 100)
        assertClose(0.45f, middle.top)
        assertClose(0.1f, middle.length)
        val end = scrubWindow(firstVisibleIndex = 90, visibleSlotCount = 10, totalSlotCount = 100)
        assertClose(1f - middle.length, end.top)
        // A very long album still gets a grabbable thumb.
        val long = scrubWindow(firstVisibleIndex = 0, visibleSlotCount = 10, totalSlotCount = 10000)
        assertClose(MIN_SCRUB_THUMB_FRACTION, long.length)
    }

    @Test
    fun flatIndexForSlotSkipsHeaders() {
        val groups = listOf(
            GroupSpan(key = "a", count = 2),
            GroupSpan(key = "b", count = 1),
        )
        // Slot 0 is header "a", 1..2 are its items, 3 is header "b", 4 is its item.
        assertNull(flatIndexForSlot(groups, showHeaders = true, slot = 0))
        assertEquals(0, flatIndexForSlot(groups, showHeaders = true, slot = 1))
        assertEquals(1, flatIndexForSlot(groups, showHeaders = true, slot = 2))
        assertNull(flatIndexForSlot(groups, showHeaders = true, slot = 3))
        assertEquals(2, flatIndexForSlot(groups, showHeaders = true, slot = 4))
        assertNull(flatIndexForSlot(groups, showHeaders = true, slot = 5))
        assertNull(flatIndexForSlot(groups, showHeaders = true, slot = -1))
        // Without headers the slot index is already the flat index.
        assertEquals(0, flatIndexForSlot(groups, showHeaders = false, slot = 0))
        assertEquals(2, flatIndexForSlot(groups, showHeaders = false, slot = 2))
        // An unkeyed single group never spends a slot on a header.
        val blank = listOf(GroupSpan(key = "", count = 2))
        assertEquals(1, flatIndexForSlot(blank, showHeaders = true, slot = 1))
    }

    @Test
    fun centeringShiftIsZeroInsideTheDeadband() {
        // A thumbnail already on the window centre must not jog the list.
        assertEquals(0f, centeringShiftPx(itemCenterY = 1000f, targetCenterY = 1000f))
        assertEquals(0f, centeringShiftPx(itemCenterY = 1000.9f, targetCenterY = 1000f))
        assertEquals(0f, centeringShiftPx(itemCenterY = 999.1f, targetCenterY = 1000f))
        // Exactly one pixel is still inside: the deadband is inclusive.
        assertEquals(0f, centeringShiftPx(itemCenterY = 1001f, targetCenterY = 1000f))
    }

    @Test
    fun aCellJustSnappedToTheTopNeedsTheFullUpwardShift() {
        // The bug this pins: the shift used to be computed from the cell's *pre-scroll*
        // centre, which sits near the window centre, so it came out as ~0 and the grid
        // stayed wherever the snap left it — the top of the list (D070).
        assertEquals(-850f, centeringShiftPx(itemCenterY = 350f, targetCenterY = 1200f), 0.01f)
        assertEquals(850f, centeringShiftPx(itemCenterY = 2050f, targetCenterY = 1200f), 0.01f)
    }

    @Test
    fun verticalVisibleFractionMeasuresTheOverlapWithTheViewport() {
        // Fully inside a 0..800 viewport.
        assertClose(1f, verticalVisibleFraction(100f, 100f, 0f, 800f))
        // Exactly half: the shared in-place bar. At the bar the list stays put.
        val half = verticalVisibleFraction(0f, 100f, 50f, 800f)
        assertClose(0.5f, half)
        assertEquals(0.5f, MIN_IN_PLACE_VISIBLE_FRACTION, 0.0001f)
        assertTrue(shouldKeepGridScroll(half))
        // Just under half still recentres.
        val under = verticalVisibleFraction(0f, 100f, 51f, 800f)
        assertTrue(under < MIN_IN_PLACE_VISIBLE_FRACTION)
        assertFalse(shouldKeepGridScroll(under))
        // Completely above the viewport, and a degenerate item, are not on screen.
        assertClose(0f, verticalVisibleFraction(-200f, 100f, 0f, 800f))
        assertClose(0f, verticalVisibleFraction(100f, 0f, 0f, 800f))
        assertClose(0f, verticalVisibleFraction(100f, 100f, 800f, 0f))
    }

    @Test
    fun centeringShiftCarriesDirectionOutsideTheDeadband() {
        // Below the centre: positive, which scrolls the item up.
        assertEquals(40f, centeringShiftPx(itemCenterY = 1040f, targetCenterY = 1000f))
        // Above the centre: negative, which scrolls the item down.
        assertEquals(-40f, centeringShiftPx(itemCenterY = 960f, targetCenterY = 1000f))
        assertEquals(1.5f, centeringShiftPx(itemCenterY = 1001.5f, targetCenterY = 1000f))
        assertEquals(0f, centeringShiftPx(itemCenterY = 1040f, targetCenterY = 1000f, deadbandPx = 64f))
    }

    @Test
    fun slotOfFlatIndexInvertsFlatIndexForSlot() {
        val groups = listOf(
            GroupSpan(key = "2026-01", count = 3),
            GroupSpan(key = "2026-02", count = 2),
        )
        // Slots: 0 header, 1..3 items, 4 header, 5..6 items.
        assertEquals(1, slotOfFlatIndex(groups, showHeaders = true, flatIndex = 0))
        assertEquals(3, slotOfFlatIndex(groups, showHeaders = true, flatIndex = 2))
        assertEquals(5, slotOfFlatIndex(groups, showHeaders = true, flatIndex = 3))
        assertEquals(6, slotOfFlatIndex(groups, showHeaders = true, flatIndex = 4))
        assertNull(slotOfFlatIndex(groups, showHeaders = true, flatIndex = 5))
        assertNull(slotOfFlatIndex(groups, showHeaders = true, flatIndex = -1))

        // Without headers the flat index is the slot index.
        for (flat in 0..4) {
            assertEquals(flat, slotOfFlatIndex(groups, showHeaders = false, flatIndex = flat))
        }

        // Round trip against the other direction, headers included.
        for (flat in 0..4) {
            val slot = slotOfFlatIndex(groups, showHeaders = true, flatIndex = flat)!!
            assertEquals(flat, flatIndexForSlot(groups, showHeaders = true, slot = slot))
        }

        // An unkeyed group spends no slot on a header.
        val blank = listOf(GroupSpan(key = "", count = 2))
        assertEquals(1, slotOfFlatIndex(blank, showHeaders = true, flatIndex = 1))
        assertNull(slotOfFlatIndex(blank, showHeaders = true, flatIndex = 2))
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

    @Test
    fun scrubExclusionCoversTheThumbAndItsGrabBand() {
        // 100px thumb at y=400 on a 1000px track, 20px grab band, cap far above that.
        val middle = scrubExclusion(
            trackPx = 1000f,
            thumbTopFraction = 0.4f,
            thumbLengthFraction = 0.1f,
            minThumbPx = 28f,
            grabBandPx = 20f,
            maxHeightPx = 400f,
        )
        assertClose(380f, middle.topPx)
        assertClose(140f, middle.heightPx)

        // Band above the top of the track is clipped, not pushed onto the thumb.
        val top = scrubExclusion(
            trackPx = 1000f,
            thumbTopFraction = 0f,
            thumbLengthFraction = 0.1f,
            minThumbPx = 28f,
            grabBandPx = 20f,
            maxHeightPx = 400f,
        )
        assertClose(0f, top.topPx)
        assertClose(120f, top.heightPx)
    }

    @Test
    fun scrubExclusionStaysUnderTheSystemCap() {
        // A thumb taller than the cap keeps the middle 180px, not the whole track.
        // The system drops an exclusion taller than about 200dp for the entire edge.
        val tall = scrubExclusion(
            trackPx = 2000f,
            thumbTopFraction = 0f,
            thumbLengthFraction = 0.5f,
            minThumbPx = 28f,
            grabBandPx = 20f,
            maxHeightPx = 180f,
        )
        assertClose(180f, tall.heightPx)
        assertClose(410f, tall.topPx)
        assertTrue(tall.topPx >= 0f)
        assertTrue(tall.topPx + tall.heightPx <= 2000f)

        val empty = scrubExclusion(
            trackPx = 0f,
            thumbTopFraction = 0f,
            thumbLengthFraction = 1f,
            minThumbPx = 28f,
            grabBandPx = 14f,
            maxHeightPx = 180f,
        )
        assertClose(0f, empty.heightPx)
        val nan = scrubExclusion(
            trackPx = 1000f,
            thumbTopFraction = Float.NaN,
            thumbLengthFraction = Float.NaN,
            minThumbPx = 28f,
            grabBandPx = 14f,
            maxHeightPx = 180f,
        )
        assertTrue(nan.topPx >= 0f)
        assertTrue(nan.heightPx <= 180f)
    }
}
