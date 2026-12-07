package org.fossify.gallery.next.viewer

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerPoseTest {

    @Test
    fun flightKeepsPhotoAspectAndCoversTheFullPhoto() {
        val cell = ViewerRect(10f, 20f, 110f, 120f)
        val photoAspect = 2f
        val fit = aspectFitRect(400f, 800f, photoAspect)
        val start = flightRect(cell, fit, photoAspect, 0f)
        val end = flightRect(cell, fit, photoAspect, 1f)
        assertRect(containRect(cell, photoAspect), start)
        assertRect(fit, end)
        val contained = containRect(cell, photoAspect)
        assertEquals(photoAspect, start.aspect, 0.02f)
        assertTrue(start.width < cell.width || start.height < cell.height)
        for (t in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val rect = flightRect(cell, fit, photoAspect, t)
            assertEquals(photoAspect, rect.aspect, 0.02f)
            assertTrue(centerCropWindow(photoAspect, rect.aspect).coversFullPhoto)
        }
        val mid = flightRect(cell, fit, photoAspect, 0.5f)
        assertEquals(lerpUnit(contained.centerX, fit.centerX, 0.5f), mid.centerX, 0.05f)
        assertEquals(lerpUnit(contained.centerY, fit.centerY, 0.5f), mid.centerY, 0.05f)
        assertEquals(lerpUnit(contained.width, fit.width, 0.5f), mid.width, 0.05f)

        val portrait = 0.5f
        val portraitCell = ViewerRect(0f, 0f, 100f, 100f)
        val portraitFit = aspectFitRect(400f, 800f, portrait)
        for (t in listOf(0f, 0.5f, 1f)) {
            val rect = flightRect(portraitCell, portraitFit, portrait, t)
            assertEquals(portrait, rect.aspect, 0.02f)
            assertTrue(centerCropWindow(portrait, rect.aspect).coversFullPhoto)
        }
        val wide = 4f
        val wideFit = aspectFitRect(400f, 800f, wide)
        val wideMid = flightRect(portraitCell, wideFit, wide, 0.5f)
        assertEquals(wide, wideMid.aspect, 0.02f)
        assertTrue(centerCropWindow(wide, wideMid.aspect).coversFullPhoto)
    }

    @Test
    fun flightFromGesturePoseMeetsTheFinger() {
        val cell = ViewerRect(0f, 0f, 100f, 100f)
        val fit = aspectFitRect(1000f, 2000f, 2f)
        val pose = dismissPose(fit, translationX = 0f, translationY = 400f, rangePx = 60f).onScreenRect()
        assertEquals(2f, pose.aspect, 0.01f)
        assertRect(pose, flightRect(cell, pose, 2f, 1f))
        assertRect(containRect(cell, 2f), flightRect(cell, pose, 2f, 0f))
        assertTrue(centerCropWindow(2f, flightRect(cell, pose, 2f, 0.3f).aspect).coversFullPhoto)
    }

    @Test
    fun neighborPagesFadeWithTheGestureInsteadOfPoppingOff() {
        assertEquals(1f, neighborPageAlpha(closing = false, predictiveProgress = 0f, dismissProgress = 0f), 0.0001f)
        assertEquals(0f, neighborPageAlpha(closing = true, predictiveProgress = 0f, dismissProgress = 0f, closeFade = 0f), 0.0001f)
        assertEquals(
            0.4f,
            neighborPageAlpha(closing = true, predictiveProgress = 0f, dismissProgress = 0f, closeFade = 0.4f),
            0.0001f,
        )
        assertEquals(0.5f, neighborPageAlpha(closing = false, predictiveProgress = 0.5f, dismissProgress = 0f), 0.0001f)
        val hairline = neighborPageAlpha(
            closing = false,
            predictiveProgress = 0f,
            dismissProgress = 0.001f,
        )
        assertTrue(hairline > 0.99f)
    }

    @Test
    fun landscapeFitRectIsLetterboxedInsideTheViewport() {
        val fit = aspectFitRect(viewportWidth = 1000f, viewportHeight = 2000f, imageAspect = 2f)
        assertEquals(1000f, fit.width, 0.01f)
        assertEquals(500f, fit.height, 0.01f)
        assertEquals(0f, fit.left, 0.01f)
        assertEquals(750f, fit.top, 0.01f)
        assertFalse(fit == ViewerRect(0f, 0f, 1000f, 2000f))
    }

    @Test
    fun swipeCommitsOnProgressNotVelocity() {
        assertFalse(shouldCommitSwipeDismiss(0f))
        assertFalse(shouldCommitSwipeDismiss(0.49f))
        assertTrue(shouldCommitSwipeDismiss(0.5f))
        assertTrue(shouldCommitSwipeDismiss(dismissProgress(0f, 30f, rangePx = 60f)))
        assertFalse(shouldCommitSwipeDismiss(dismissProgress(0f, 29f, rangePx = 60f)))
    }

    @Test
    fun swipePoseScalesTowardCellAndFadesScrim() {
        val fit = aspectFitRect(1000f, 2000f, 1.5f)
        val pose = dismissPose(fit, translationX = 40f, translationY = 30f, rangePx = 60f)
        val p = dismissProgress(40f, 30f, 60f)
        assertEquals(40f, pose.translationX, 0.01f)
        assertEquals(30f, pose.translationY, 0.01f)
        assertEquals(1f - SWIPE_DISMISS_SCALE_DROP * p, pose.scale, 0.0001f)
        assertEquals(CELL_CORNER_DP * p, pose.cornerRadiusDp, 0.0001f)
        assertEquals(1f - p, pose.scrimAlpha, 0.0001f)
        val full = dismissPose(fit, translationX = 0f, translationY = 60f, rangePx = 60f)
        assertEquals(0.85f, full.scale, 0.0001f)
        assertEquals(0f, full.scrimAlpha, 0.0001f)
        val screen = full.onScreenRect()
        assertTrue(screen.width < fit.width)
        assertTrue(screen.centerY > fit.centerY)
        assertEquals(fit.centerX, screen.centerX, 0.5f)
    }

    @Test
    fun predictiveCommitRectIsNotFullscreenOrRestingFit() {
        val viewport = ViewerRect(0f, 0f, 1000f, 2000f)
        val fit = aspectFitRect(viewport.width, viewport.height, 2f)
        val resting = predictiveOnScreenRect(
            fitRect = fit,
            viewportWidth = viewport.width,
            viewportHeight = viewport.height,
            progress = 0f,
            fromRightEdge = false,
        )
        assertRect(fit, resting)
        assertNotEquals(viewport, resting)

        val committed = predictiveOnScreenRect(
            fitRect = fit,
            viewportWidth = viewport.width,
            viewportHeight = viewport.height,
            progress = 0.5f,
            fromRightEdge = false,
        )
        assertNotEquals(fit, committed)
        assertNotEquals(viewport, committed)
        assertTrue(committed.width < fit.width)
        assertTrue(committed.centerX > fit.centerX)
        val pose = predictiveGesturePose(fit, viewport.width, 0.5f, fromRightEdge = false)
        assertEquals(0.95f, pose.scale, 0.0001f)
        assertEquals(14f, pose.cornerRadiusDp, 0.0001f)
        assertEquals(25f, pose.translationX, 0.01f)
        assertEquals(0.5f, pose.scrimAlpha, 0.0001f)

        // Close flight starts on the commit rect and moves toward the cell, not back to fit.
        val cell = ViewerRect(80f, 160f, 280f, 360f)
        val first = flightRect(cell, committed, 2f, 1f)
        assertRect(committed, first)
        val next = flightRect(cell, committed, 2f, 0.85f)
        val firstDist = hypot(first.centerX - cell.centerX, first.centerY - cell.centerY)
        val nextDist = hypot(next.centerX - cell.centerX, next.centerY - cell.centerY)
        assertTrue(nextDist < firstDist)
        assertNotEquals(fit, next)
    }

    @Test
    fun predictiveAndDismissScaleAboutTheFitCenter() {
        val viewportW = 1000f
        val viewportH = 2000f
        val fit = ViewerRect(0f, 0f, 200f, 400f)
        val predicted = predictiveOnScreenRect(
            fitRect = fit,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            progress = 0.5f,
            fromRightEdge = false,
        )
        val scale = 0.95f
        val tx = viewportW / 20f * 0.5f
        val pivotX = fit.centerX
        val expectedLeft = pivotX + (fit.left - pivotX) * scale + tx
        val viewportLeft = viewportW / 2f + (fit.left - viewportW / 2f) * scale + tx
        assertEquals(expectedLeft, predicted.left, 0.05f)
        assertTrue(kotlin.math.abs(predicted.left - viewportLeft) > 1f)

        val dismissed = dismissPose(fit, translationX = 40f, translationY = 30f, rangePx = 60f)
        val screen = dismissed.onScreenRect()
        val dismissLeft = fit.centerX + (fit.left - fit.centerX) * dismissed.scale + dismissed.translationX
        assertEquals(dismissLeft, screen.left, 0.05f)
        assertEquals(fit.centerX + dismissed.translationX, screen.centerX, 0.05f)
    }

    @Test
    fun exifQuarterTurnSwapsSides() {
        assertEquals(400 to 200, pixelsAfterExifQuarterTurns(200, 400, clockwiseQuarterTurns = 1))
        assertEquals(200 to 400, pixelsAfterExifQuarterTurns(200, 400, clockwiseQuarterTurns = 2))
        assertEquals(400 to 200, pixelsAfterExifQuarterTurns(200, 400, clockwiseQuarterTurns = 3))
        assertEquals(200 to 400, pixelsAfterExifQuarterTurns(200, 400, clockwiseQuarterTurns = 0))
    }

    @Test
    fun dismissProgressIsDensityIndependentForTheSameDp() {
        assertEquals(0.5f, dismissProgress(0f, 30f, 60f), 0.0001f)
        assertEquals(0.5f, dismissProgress(0f, 60f, 120f), 0.0001f)
        assertEquals(0.5f, dismissProgress(0f, 90f, 180f), 0.0001f)
        assertEquals(1f, dismissProgress(0f, 60f, 60f), 0.0001f)
        assertEquals(0.5f, dismissProgress(18f, 24f, 60f), 0.0001f)
    }

    @Test
    fun dismissPoseAtThirtyDpCommitsHalfway() {
        val fit = aspectFitRect(1000f, 2000f, 1.5f)
        val pose = dismissPose(fit, translationX = 0f, translationY = 30f, rangePx = 60f)
        assertEquals(0.5f, dismissProgress(0f, 30f, 60f), 0.0001f)
        assertEquals(0.925f, pose.scale, 0.0001f)
        assertEquals(0.5f, pose.scrimAlpha, 0.0001f)
        assertEquals(CELL_CORNER_DP * 0.5f, pose.cornerRadiusDp, 0.0001f)
        assertFalse(shouldCommitDismiss(0.49f))
        assertTrue(shouldCommitDismiss(0.5f))
        assertTrue(shouldCommitDismiss(1f))
    }

    @Test
    fun chromeFadesAcrossPagerOffsetAndReturnsAtRest() {
        assertEquals(1f, chromeAlphaForPagerOffset(0f), 0.0001f)
        assertEquals(0f, chromeAlphaForPagerOffset(0.15f), 0.0001f)
        assertEquals(0f, chromeAlphaForPagerOffset(-0.4f), 0.0001f)
        assertEquals(0.5f, chromeAlphaForPagerOffset(0.075f), 0.02f)
    }

    private fun assertRect(expected: ViewerRect, actual: ViewerRect) {
        assertEquals(expected.left, actual.left, 0.05f)
        assertEquals(expected.top, actual.top, 0.05f)
        assertEquals(expected.right, actual.right, 0.05f)
        assertEquals(expected.bottom, actual.bottom, 0.05f)
    }

    @Test
    fun heroStartKeepsAnOnScreenCellAndClampsTheRest() {
        val viewport = ViewerRect(0f, 0f, 400f, 800f)

        // Fully visible cell is used as-is.
        val visible = ViewerRect(20f, 40f, 100f, 120f)
        assertRect(visible, heroStartRect(visible, viewport))

        // Mostly off-screen cell (top) is replaced by a centered thumbnail-sized square.
        val offTop = ViewerRect(20f, -70f, 100f, 10f)
        val clampedTop = heroStartRect(offTop, viewport)
        assertEquals(viewport.centerX, clampedTop.centerX, 0.05f)
        assertEquals(viewport.centerY, clampedTop.centerY, 0.05f)
        assertEquals(minOf(viewport.width, viewport.height) / 3f, clampedTop.width, 0.05f)
        assertTrue(clampedTop.left >= viewport.left && clampedTop.right <= viewport.right)
        assertTrue(clampedTop.top >= viewport.top && clampedTop.bottom <= viewport.bottom)

        // Missing cell → centered thumbnail-sized square.
        val fromNull = heroStartRect(null, viewport)
        assertEquals(viewport.centerX, fromNull.centerX, 0.05f)
        assertEquals(viewport.centerY, fromNull.centerY, 0.05f)
    }
}
