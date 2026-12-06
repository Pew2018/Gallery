package org.fossify.gallery.next.viewer

import kotlin.math.abs
import kotlin.math.hypot

enum class ViewerGestureMode {
    Undecided,
    PinchDismiss,
    Ignore,
    Zoom,
    SwipeDismiss,
    Pager,
    CancelSwipe,
}

enum class ViewerReleaseAction {
    Fling,
    ClampPan,
    RestoreToFit,
    DismissToCell,
    RestoreDismiss,
    None,
}

/**
 * Classifies an in-progress pointer sample. [spanDeltaPx] is currentSpan - startSpan
 * (negative = shrink). [zoomed] is the pose at gesture start, not the live pinch scale.
 */
fun classifyViewerGesture(
    pointerCount: Int,
    spanDeltaPx: Float,
    slopPx: Float,
    dx: Float,
    dy: Float,
    zoomed: Boolean,
    allowClose: Boolean,
    swipeInProgress: Boolean,
): ViewerGestureMode {
    if (pointerCount >= 2 && swipeInProgress) return ViewerGestureMode.CancelSwipe
    if (pointerCount >= 2) {
        if (abs(spanDeltaPx) < slopPx) return ViewerGestureMode.Undecided
        if (zoomed) return ViewerGestureMode.Zoom
        if (spanDeltaPx < 0f) {
            return if (allowClose) ViewerGestureMode.PinchDismiss else ViewerGestureMode.Ignore
        }
        return ViewerGestureMode.Zoom
    }
    if (pointerCount == 1) {
        if (abs(dx) <= slopPx && abs(dy) <= slopPx) return ViewerGestureMode.Undecided
        if (abs(dx) > abs(dy)) return ViewerGestureMode.Pager
        if (dy > 0f) return ViewerGestureMode.SwipeDismiss
    }
    return ViewerGestureMode.Undecided
}

fun pointerSpan(ax: Float, ay: Float, bx: Float, by: Float): Float = hypot(ax - bx, ay - by)

/**
 * Classifies finger-up. [dismissActive] covers swipe-down and pinch-dismiss from fit.
 * Scale below 1 after an already-zoomed pinch restores to fit and never dismisses.
 */
fun classifyViewerRelease(
    scale: Float,
    zoomed: Boolean,
    velocityPxPerSec: Float,
    minFlingVelocityPxPerSec: Float,
    dismissProgress: Float,
    dismissActive: Boolean,
): ViewerReleaseAction {
    if (dismissActive) {
        return if (shouldCommitDismiss(dismissProgress)) {
            ViewerReleaseAction.DismissToCell
        } else {
            ViewerReleaseAction.RestoreDismiss
        }
    }
    if (scale < 1f) return ViewerReleaseAction.RestoreToFit
    if (zoomed) {
        return if (abs(velocityPxPerSec) >= minFlingVelocityPxPerSec) {
            ViewerReleaseAction.Fling
        } else {
            ViewerReleaseAction.ClampPan
        }
    }
    return ViewerReleaseAction.None
}
