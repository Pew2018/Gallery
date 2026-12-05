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
 * Keeps [focalX]/[focalY] (view coordinates) glued while scale changes around the view center,
 * matching Compose `graphicsLayer` translation-then-scale-about-center.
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
    val ratio = targetScale / currentScale.coerceAtLeast(0.01f)
    return ViewerOffset(
        x = (focalX - cx) * (1f - ratio) + offset.x * ratio,
        y = (focalY - cy) * (1f - ratio) + offset.y * ratio,
    )
}

fun doubleTapTargetScale(oneToOneScale: Float, minZoom: Float = 2f): Float {
    val one = oneToOneScale.coerceIn(0.05f, 8f)
    return if (one > 1.15f) one else minZoom
}
