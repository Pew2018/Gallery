package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerGestureTest {

    @Test
    fun twoFingersUndecidedUntilSpanPastSlop() {
        assertEquals(
            ViewerGestureMode.Undecided,
            classifyViewerGesture(
                pointerCount = 2,
                spanDeltaPx = -4f,
                slopPx = 8f,
                dx = 0f,
                dy = 0f,
                zoomed = false,
                allowClose = true,
                swipeInProgress = false,
            ),
        )
    }

    @Test
    fun fitSpanShrinkPastSlopPinchDismissesWhenAllowed() {
        assertEquals(
            ViewerGestureMode.PinchDismiss,
            classifyViewerGesture(2, -12f, 8f, 0f, 0f, zoomed = false, allowClose = true, swipeInProgress = false),
        )
    }

    @Test
    fun fitSpanShrinkIsIgnoredWhenCloseDisabled() {
        assertEquals(
            ViewerGestureMode.Ignore,
            classifyViewerGesture(2, -12f, 8f, 0f, 0f, zoomed = false, allowClose = false, swipeInProgress = false),
        )
    }

    @Test
    fun zoomedSpanEitherWayPastSlopZooms() {
        assertEquals(
            ViewerGestureMode.Zoom,
            classifyViewerGesture(2, -12f, 8f, 0f, 0f, zoomed = true, allowClose = true, swipeInProgress = false),
        )
        assertEquals(
            ViewerGestureMode.Zoom,
            classifyViewerGesture(2, 12f, 8f, 0f, 0f, zoomed = true, allowClose = false, swipeInProgress = false),
        )
    }

    @Test
    fun oneFingerDownPastSlopIsSwipeDismiss() {
        assertEquals(
            ViewerGestureMode.SwipeDismiss,
            classifyViewerGesture(1, 0f, 8f, dx = 3f, dy = 20f, zoomed = false, allowClose = true, swipeInProgress = false),
        )
    }

    @Test
    fun oneFingerHorizontalHandsToPager() {
        assertEquals(
            ViewerGestureMode.Pager,
            classifyViewerGesture(1, 0f, 8f, dx = 20f, dy = 3f, zoomed = false, allowClose = true, swipeInProgress = false),
        )
    }

    @Test
    fun secondFingerDuringSwipeCancels() {
        assertEquals(
            ViewerGestureMode.CancelSwipe,
            classifyViewerGesture(2, 0f, 8f, 0f, 0f, zoomed = false, allowClose = true, swipeInProgress = true),
        )
    }

    @Test
    fun zoomedReleaseUsesFlingOrClamp() {
        assertEquals(
            ViewerReleaseAction.Fling,
            classifyViewerRelease(
                scale = 2f,
                zoomed = true,
                velocityPxPerSec = 50f,
                minFlingVelocityPxPerSec = 50f,
                dismissProgress = 0f,
                dismissActive = false,
            ),
        )
        assertEquals(
            ViewerReleaseAction.ClampPan,
            classifyViewerRelease(
                scale = 2f,
                zoomed = true,
                velocityPxPerSec = 49f,
                minFlingVelocityPxPerSec = 50f,
                dismissProgress = 0f,
                dismissActive = false,
            ),
        )
    }

    @Test
    fun scaleBelowFitRestoresWithoutFlingOrDismiss() {
        assertEquals(
            ViewerReleaseAction.RestoreToFit,
            classifyViewerRelease(
                scale = 0.8f,
                zoomed = true,
                velocityPxPerSec = 4000f,
                minFlingVelocityPxPerSec = 50f,
                dismissProgress = 0.9f,
                dismissActive = false,
            ),
        )
    }

    @Test
    fun fitReleaseCommitsAtHalfProgress() {
        assertEquals(
            ViewerReleaseAction.DismissToCell,
            classifyViewerRelease(
                scale = 1f,
                zoomed = false,
                velocityPxPerSec = 0f,
                minFlingVelocityPxPerSec = 50f,
                dismissProgress = 0.5f,
                dismissActive = true,
            ),
        )
        assertEquals(
            ViewerReleaseAction.RestoreDismiss,
            classifyViewerRelease(
                scale = 1f,
                zoomed = false,
                velocityPxPerSec = 8000f,
                minFlingVelocityPxPerSec = 50f,
                dismissProgress = 0.49f,
                dismissActive = true,
            ),
        )
    }
}
