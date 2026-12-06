package org.fossify.gallery.next.viewer

import kotlin.math.abs
import kotlin.math.sign

const val VIEWER_CHROME_HIDE_OFFSET = 0.02f
const val DETAILS_SHEET_HALF = 0.5f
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

fun settleDetailsSheetFraction(
    fraction: Float,
    half: Float = DETAILS_SHEET_HALF,
): Float = if (fraction >= half * 0.5f) half else 0f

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

/** How a finger-up on the viewer photo should resolve. */
enum class ZoomRelease {
    /** Pinch, or a pan while zoomed: spring to the clamped scale. */
    Settle,
    /** Double-tap while zoomed: spring back to 1×. */
    Reset,
    /** Double-tap at rest: zoom about the focal point. */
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

fun doubleTapTargetScale(oneToOneScale: Float, minZoom: Float = 2f): Float {
    val one = oneToOneScale.coerceIn(0.05f, 8f)
    return if (one > 1.15f) one else minZoom
}
