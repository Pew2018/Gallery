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
    fun collapsedSheetLeavesSixteenByNineBandInPortrait() {
        // 竖屏 1080 高：16:9 预览带 ≈ 607.5，收起锚点 top = 1080 − round(1080/1.7778)
        val top = collapsedSheetTopPx(portrait = true, viewWidthPx = 0f, viewHeightPx = 1080f)
        assertEquals(1080f - 608f, top, 1f)
    }

    @Test
    fun collapsedSheetUsesThirdHeightInLandscape() {
        val top = collapsedSheetTopPx(portrait = false, viewWidthPx = 0f, viewHeightPx = 900f)
        // 横屏：band = round(900*0.3333) ≈ 300，top = 900 − 300 = 600
        assertEquals(600f, top, 1f)
    }

    @Test
    fun collapsedSheetNeverGoesNegative() {
        // 高度极小时 band 可能超过 height，结果必须 clamp 到 0，不能为负。
        assertEquals(0f, collapsedSheetTopPx(portrait = true, viewWidthPx = 0f, viewHeightPx = 1f), 0f)
        // 正常高度下返回正值（100 高 → band=56，top=44）
        assertEquals(44f, collapsedSheetTopPx(portrait = true, viewWidthPx = 0f, viewHeightPx = 100f), 0f)
    }

    @Test
    fun expandedSheetCapsAtParentMinusSheet() {
        // 展开 = min(collapsed, parent − sheetView)。sheet 很高时被 parent 限制。
        assertEquals(200f, expandedSheetTopPx(collapsedTopPx = 600f, parentHeightPx = 1000f, sheetViewHeightPx = 800f), 0f)
        // sheet 矮时取 collapsed
        assertEquals(600f, expandedSheetTopPx(collapsedTopPx = 600f, parentHeightPx = 1000f, sheetViewHeightPx = 200f), 0f)
    }

    @Test
    fun sheetSnapUsesVelocityThresholdAtTenPxPerSec() {
        // 低于 10px/s：按 fraction 吸附
        assertEquals(0f, settleSheetTarget(velocityPxPerSec = 5f, fraction = 0.4f), 0f)
        assertEquals(1f, settleSheetTarget(velocityPxPerSec = 5f, fraction = 0.6f), 0f)
        // 达到/超过 10px/s：按方向吸附（上滑 v>0 → 展开，下滑 v<0 → 收起）
        assertEquals(1f, settleSheetTarget(velocityPxPerSec = 10f, fraction = 0.1f), 0f)
        assertEquals(0f, settleSheetTarget(velocityPxPerSec = -10f, fraction = 0.9f), 0f)
        assertEquals(1f, settleSheetTarget(velocityPxPerSec = 100f, fraction = 0f), 0f)
        assertEquals(0f, settleSheetTarget(velocityPxPerSec = -100f, fraction = 1f), 0f)
    }

    @Test
    fun nestedScrollChainHandsOffWhenContentCannotScroll() {
        // 内容还能滚 → 全给内容，面板拿到 0
        assertEquals(0f, nestedScrollChain(contentCanScroll = true, dy = 30f), 0f)
        // 内容滚不动 → 结转给面板
        assertEquals(30f, nestedScrollChain(contentCanScroll = false, dy = 30f), 0f)
        assertEquals(-20f, nestedScrollChain(contentCanScroll = false, dy = -20f), 0f)
        assertEquals(0f, nestedScrollChain(contentCanScroll = false, dy = 0f), 0f)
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
        // 双指放大后的倍率同样走双击回适应屏幕，不另设一条动画。
        assertEquals(
            ZoomRelease.Reset,
            classifyZoomRelease(
                pinch = false,
                moved = false,
                handedToPager = false,
                verticalDrag = false,
                liveScale = 3.5f,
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

    @Test
    fun doubleTapAcceptsAFingerWidthApartAndStillResetsAfterPinch() {
        val density = 2.5f
        val slop = doubleTapSlopPx(touchSlopPx = 8f * density, density = density)
        assertTrue(slop >= DOUBLE_TAP_SLOP_DP * density)
        assertTrue(isWithinDoubleTap(40f * density, elapsedMs = 200L, slopPx = slop, timeoutMs = 300L))
        assertFalse(isWithinDoubleTap(140f * density, elapsedMs = 200L, slopPx = slop, timeoutMs = 300L))
        assertFalse(isWithinDoubleTap(10f, elapsedMs = 400L, slopPx = slop, timeoutMs = 300L))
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
            ZoomRelease.Reset,
            classifyZoomRelease(
                pinch = false,
                moved = false,
                handedToPager = false,
                verticalDrag = false,
                liveScale = 3f,
                doubleTap = true,
                allowDoubleTap = true,
            ),
        )
    }
}
