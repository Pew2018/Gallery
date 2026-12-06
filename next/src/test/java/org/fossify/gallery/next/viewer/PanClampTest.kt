package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanClampTest {
    @Test
    fun chromeHidesAsSoonAsPagerMoves() {
        assertFalse(chromeHiddenByPagerOffset(0f))
        assertFalse(chromeHiddenByPagerOffset(0.019f))
        assertTrue(chromeHiddenByPagerOffset(0.021f))
        assertTrue(chromeHiddenByPagerOffset(-0.5f))
    }

    @Test
    fun detailsSheetSettlesToHalfOrClosed() {
        assertEquals(0f, settleDetailsSheetFraction(0.1f), 0f)
        assertEquals(0.5f, settleDetailsSheetFraction(0.3f), 0f)
        assertEquals(0.5f, settleDetailsSheetFraction(0.5f), 0f)
    }

    @Test
    fun panAtFitScaleIsZero() {
        val clamped = clampPanOffset(
            offset = ViewerOffset(80f, 40f),
            scale = 1f,
            imageWidthPx = 1000,
            imageHeightPx = 1000,
            viewWidthPx = 1000f,
            viewHeightPx = 1000f,
        )
        assertEquals(0f, clamped.x, 0.01f)
        assertEquals(0f, clamped.y, 0.01f)
    }

    @Test
    fun panClampedToZoomedBounds() {
        // Square image filling a 1000 view, scale 2 → max pan 500
        val clamped = clampPanOffset(
            offset = ViewerOffset(900f, -20f),
            scale = 2f,
            imageWidthPx = 1000,
            imageHeightPx = 1000,
            viewWidthPx = 1000f,
            viewHeightPx = 1000f,
        )
        assertEquals(500f, clamped.x, 0.01f)
        assertEquals(-20f, clamped.y, 0.01f)
    }

    @Test
    fun rubberBandSoftensOverscroll() {
        val raw = rubberBand1d(700f, limit = 500f, stiffness = 0.35f)
        assertEquals(500f + 200f * 0.35f, raw, 0.01f)
        assertEquals(100f, rubberBand1d(100f, limit = 500f), 0.01f)
    }

    @Test
    fun zoomAboutFocalStaysPutWhenAlreadyZoomed() {
        val next = offsetAfterZoomAbout(
            currentScale = 2f,
            targetScale = 4f,
            offset = ViewerOffset(100f, 0f),
            focalX = 250f,
            focalY = 500f,
            viewWidthPx = 1000f,
            viewHeightPx = 1000f,
        )
        // (250-500)*(2-4) + 100 = 600; vertical focal is the center.
        assertEquals(600f, next.x, 0.01f)
        assertEquals(0f, next.y, 0.01f)
    }

    @Test
    fun doubleTapWhileZoomedResetsInsteadOfSettling() {
        assertEquals(
            ZoomRelease.Reset,
            classifyZoomRelease(
                pinch = false,
                moved = false,
                handedToPager = false,
                verticalDrag = false,
                liveScale = 2f,
                doubleTap = true,
                allowDoubleTap = true,
            ),
        )
        assertEquals(
            ZoomRelease.Settle,
            classifyZoomRelease(
                pinch = true,
                moved = false,
                handedToPager = false,
                verticalDrag = false,
                liveScale = 2f,
                doubleTap = true,
                allowDoubleTap = true,
            ),
        )
        assertEquals(
            ZoomRelease.Settle,
            classifyZoomRelease(
                pinch = false,
                moved = true,
                handedToPager = false,
                verticalDrag = false,
                liveScale = 2f,
                doubleTap = true,
                allowDoubleTap = true,
            ),
        )
        assertEquals(
            ZoomRelease.ZoomAbout,
            classifyZoomRelease(
                pinch = false,
                moved = false,
                handedToPager = false,
                verticalDrag = false,
                liveScale = 1f,
                doubleTap = true,
                allowDoubleTap = true,
            ),
        )
        assertEquals(
            ZoomRelease.Unhandled,
            classifyZoomRelease(
                pinch = false,
                moved = true,
                handedToPager = false,
                verticalDrag = true,
                liveScale = 1f,
                doubleTap = false,
                allowDoubleTap = true,
            ),
        )
    }

    @Test
    fun zoomAboutTapKeepsFocal() {
        val next = offsetAfterZoomAbout(
            currentScale = 1f,
            targetScale = 2f,
            offset = ViewerOffset.Zero,
            focalX = 0f,
            focalY = 500f,
            viewWidthPx = 1000f,
            viewHeightPx = 1000f,
        )
        // Center is (500,500); focal left edge → offset.x = (0-500)*(1-2) = 500
        assertEquals(500f, next.x, 0.01f)
        assertEquals(0f, next.y, 0.01f)
    }

    @Test
    fun doubleTapUsesOneToOneWhenLargerThanFit() {
        val one = computeOneToOneScale(4000, 2000, 1000f, 1000f)
        assertEquals(4f, doubleTapTargetScale(one), 0.01f)
        assertEquals(2f, doubleTapTargetScale(1f), 0.01f)
    }
}
