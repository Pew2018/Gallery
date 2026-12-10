package org.fossify.gallery.next.viewer

import kotlin.math.abs
import kotlin.math.sign

const val VIEWER_CHROME_HIDE_OFFSET = 0.02f
const val PAN_RUBBER_BAND = 0.35f

data class ViewerOffset(val x: Float, val y: Float) {
    companion object {
        val Zero = ViewerOffset(0f, 0f)
    }
}

fun chromeHiddenByPagerOffset(
    offsetFraction: Float,
    threshold: Float = VIEWER_CHROME_HIDE_OFFSET,
): Boolean = abs(offsetFraction) > threshold

fun fittedImageSize(
    imageWidthPx: Int,
    imageHeightPx: Int,
    viewWidthPx: Float,
    viewHeightPx: Float,
): Pair<Float, Float> {
    if (imageWidthPx <= 0 || imageHeightPx <= 0 || viewWidthPx <= 0f || viewHeightPx <= 0f) {
        return 0f to 0f
    }
    val imageAspect = imageWidthPx.toFloat() / imageHeightPx.toFloat()
    val viewAspect = viewWidthPx / viewHeightPx
    return if (viewAspect > imageAspect) {
        val width = viewHeightPx * imageAspect
        width to viewHeightPx
    } else {
        viewWidthPx to (viewWidthPx / imageAspect)
    }
}

fun maxPanExtent(fittedPx: Float, viewPx: Float, scale: Float): Float =
    ((fittedPx * scale - viewPx) / 2f).coerceAtLeast(0f)

/**
 * Keeps the photo covering the viewport. [viewWidthPx] / [viewHeightPx] are the
 * visible page size, not the fitted rect: on a letterboxed axis the photo may be
 * shorter than the screen, and the only correct pan room there is zero. Passing
 * the fitted rect instead lets a pinch leave an off-centre pose at low zoom.
 */
fun clampPanOffset(
    offset: ViewerOffset,
    scale: Float,
    imageWidthPx: Int,
    imageHeightPx: Int,
    viewWidthPx: Float,
    viewHeightPx: Float,
): ViewerOffset {
    val (fittedW, fittedH) = fittedImageSize(
        imageWidthPx,
        imageHeightPx,
        viewWidthPx,
        viewHeightPx,
    )
    val maxX = maxPanExtent(fittedW, viewWidthPx, scale)
    val maxY = maxPanExtent(fittedH, viewHeightPx, scale)
    return ViewerOffset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY),
    )
}

fun rubberBand1d(value: Float, limit: Float, stiffness: Float = PAN_RUBBER_BAND): Float {
    val max = limit.coerceAtLeast(0f)
    val magnitude = abs(value)
    if (magnitude <= max) return value
    return sign(value) * (max + (magnitude - max) * stiffness)
}

fun rubberBandPanOffset(
    offset: ViewerOffset,
    scale: Float,
    imageWidthPx: Int,
    imageHeightPx: Int,
    viewWidthPx: Float,
    viewHeightPx: Float,
): ViewerOffset {
    val (fittedW, fittedH) = fittedImageSize(
        imageWidthPx,
        imageHeightPx,
        viewWidthPx,
        viewHeightPx,
    )
    val maxX = maxPanExtent(fittedW, viewWidthPx, scale)
    val maxY = maxPanExtent(fittedH, viewHeightPx, scale)
    return ViewerOffset(
        x = rubberBand1d(offset.x, maxX),
        y = rubberBand1d(offset.y, maxY),
    )
}

/**
 * Keeps the content point ([focalX], [focalY]) glued while scale changes.
 * Matches a `graphicsLayer` that scales about the view center and then translates:
 * screen = (p - center) * scale + center + offset.
 */
fun offsetAfterZoomAbout(
    currentScale: Float,
    targetScale: Float,
    offset: ViewerOffset,
    focalX: Float,
    focalY: Float,
    viewWidthPx: Float,
    viewHeightPx: Float,
): ViewerOffset {
    val cx = viewWidthPx / 2f
    val cy = viewHeightPx / 2f
    val scaleDelta = currentScale - targetScale
    return ViewerOffset(
        x = (focalX - cx) * scaleDelta + offset.x,
        y = (focalY - cy) * scaleDelta + offset.y,
    )
}

/**
 * Offset that puts the content point ([focalX], [focalY]) in the middle of the
 * screen at [targetScale], instead of keeping it under the finger.
 *
 * A double-tap is about "show me this detail", so the tapped detail becomes the
 * centre of the zoom; a pinch keeps using [offsetAfterZoomAbout] so the content
 * stays glued between the fingers. Both take the focal in the fitted rect's
 * local space, whose centre is the transform pivot.
 */
fun offsetCenteringFocal(
    targetScale: Float,
    focalX: Float,
    focalY: Float,
    viewWidthPx: Float,
    viewHeightPx: Float,
): ViewerOffset {
    val cx = viewWidthPx / 2f
    val cy = viewHeightPx / 2f
    return ViewerOffset(
        x = (cx - focalX) * targetScale,
        y = (cy - focalY) * targetScale,
    )
}

/** How a finger-up on the viewer photo should resolve. */
enum class ZoomRelease {
    /** Pinch, or a pan while zoomed: settle the pose. */
    Settle,
    /** Double-tap while zoomed: animate back to fit. */
    Reset,
    /** Double-tap at fit, including after a zoom has returned to fit. */
    ZoomAbout,
    /** First tap when double-tap is armed. */
    ArmTap,
    /** Tap with double-tap disabled. */
    ToggleChrome,
    /** Pager handoff or a vertical drag. The caller decides. */
    Unhandled,
}

/**
 * Classifies finger-up. A stationary double-tap wins over zoom settle, including when
 * [liveScale] is already above 1. A pinch or a real pan still settles.
 */
fun classifyZoomRelease(
    pinch: Boolean,
    moved: Boolean,
    handedToPager: Boolean,
    verticalDrag: Boolean,
    liveScale: Float,
    doubleTap: Boolean,
    allowDoubleTap: Boolean,
    zoomedAbove: Float = ZOOM_SETTLE_SCALE,
): ZoomRelease {
    val tap = !pinch && !moved && !handedToPager && !verticalDrag
    if (tap && doubleTap && allowDoubleTap) {
        return if (liveScale > zoomedAbove) ZoomRelease.Reset else ZoomRelease.ZoomAbout
    }
    if (tap && allowDoubleTap) return ZoomRelease.ArmTap
    if (tap) return ZoomRelease.ToggleChrome
    if (pinch || (moved && liveScale > zoomedAbove)) return ZoomRelease.Settle
    return ZoomRelease.Unhandled
}

/** Android's double-tap slop is 100dp. Touch slop (~8dp) rejects a normal second tap. */
const val DOUBLE_TAP_SLOP_DP = 100f

fun doubleTapSlopPx(touchSlopPx: Float, density: Float): Float {
    val wide = DOUBLE_TAP_SLOP_DP * density.coerceAtLeast(0.5f)
    return maxOf(touchSlopPx * 2f, wide)
}

/** True when the second press is close enough and soon enough to be the same double-tap. */
fun isWithinDoubleTap(
    distancePx: Float,
    elapsedMs: Long,
    slopPx: Float,
    timeoutMs: Long,
): Boolean = elapsedMs in 0..timeoutMs && distancePx <= slopPx

fun doubleTapTargetScale(oneToOneScale: Float, minZoom: Float = 2f): Float {
    val one = oneToOneScale.coerceIn(0.05f, PINCH_MAX_SCALE)
    return if (one > 1.15f) one else minZoom
}

/**
 * The single decision for "does this pinch release settle back to fit" (D030).
 * Near-fit poses — at or below [FIT_SNAP_SCALE] — spring back to `1f` only when
 * the release has no fling intent; a clear fling keeps the current scale so it
 * can coast and clamp. Past [FIT_SNAP_SCALE] the scale is always kept.
 *
 * The caller only reaches this from a release classified `ClampPan` (velocity
 * below [minFlingVelocityPxPerSec]), so in practice the fling guard is always
 * true there; it stays explicit so the function is a self-contained rule.
 */
fun settleZoomTarget(
    scale: Float,
    flingVelocityPxPerSec: Float,
    minFlingVelocityPxPerSec: Float,
): Float =
    if (scale <= FIT_SNAP_SCALE && abs(flingVelocityPxPerSec) < minFlingVelocityPxPerSec) 1f else scale
