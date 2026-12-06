package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerPoseTest {

    @Test
    fun flightRectAndAspectMatchCellAndFitAtEndpoints() {
        val cell = ViewerRect(10f, 20f, 110f, 120f)
        val photoAspect = 2f
        val fit = aspectFitRect(400f, 800f, photoAspect)
        val start = flightRect(cell, fit, photoAspect, 0f)
        val end = flightRect(cell, fit, photoAspect, 1f)
        assertRect(cell, start)
        assertRect(fit, end)
        assertEquals(1f, flightContentAspect(photoAspect, 0f), 0.0001f)
        assertEquals(photoAspect, flightContentAspect(photoAspect, 1f), 0.0001f)
        assertEquals(1f, start.aspect, 0.0001f)
        assertEquals(photoAspect, end.aspect, 0.0001f)
        val mid = flightRect(cell, fit, photoAspect, 0.5f)
        assertEquals(1.5f, mid.aspect, 0.0001f)
        assertEquals(lerpUnit(cell.centerX, fit.centerX, 0.5f), mid.centerX, 0.01f)
        assertEquals(lerpUnit(cell.centerY, fit.centerY, 0.5f), mid.centerY, 0.01f)
    }

    @Test
    fun centerCropIsSquareAtStartAndFullPhotoAtEnd() {
        val landscape = 2f
        val start = centerCropWindow(landscape, flightContentAspect(landscape, 0f))
        assertEquals(0.25f, start.left, 0.0001f)
        assertEquals(0.75f, start.right, 0.0001f)
        assertEquals(0f, start.top, 0.0001f)
        assertEquals(1f, start.bottom, 0.0001f)
        assertFalse(start.coversFullPhoto)
        val end = centerCropWindow(landscape, flightContentAspect(landscape, 1f))
        assertTrue(end.coversFullPhoto)

        val portrait = 0.5f
        val portraitStart = centerCropWindow(portrait, flightContentAspect(portrait, 0f))
        assertEquals(0f, portraitStart.left, 0.0001f)
        assertEquals(1f, portraitStart.right, 0.0001f)
        assertEquals(0.25f, portraitStart.top, 0.0001f)
        assertFalse(portraitStart.coversFullPhoto)
        assertTrue(centerCropWindow(portrait, flightContentAspect(portrait, 1f)).coversFullPhoto)
    }

    @Test
    fun flightFromGesturePoseMeetsTheFingerAndTheCell() {
        val cell = ViewerRect(0f, 0f, 100f, 100f)
        val fit = aspectFitRect(1000f, 2000f, 2f)
        val pose = dismissPose(fit, translationX = 0f, translationY = 400f, rangePx = 60f).onScreenRect()
        assertEquals(2f, pose.aspect, 0.01f)
        assertRect(pose, flightRect(cell, pose, 2f, 1f))
        assertRect(cell, flightRect(cell, pose, 2f, 0f))
    }

    @Test
    fun neighborPagesFadeWithTheGestureInsteadOfPoppingOff() {
        assertEquals(1f, neighborPageAlpha(closing = false, predictiveProgress = 0f, dismissProgress = 0f), 0.0001f)
        assertEquals(0f, neighborPageAlpha(closing = true, predictiveProgress = 0f, dismissProgress = 0f), 0.0001f)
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
        assertEquals(4f, pose.cornerRadiusDp, 0.0001f)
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
}
