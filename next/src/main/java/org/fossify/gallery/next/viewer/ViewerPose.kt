package org.fossify.gallery.next.viewer

import kotlin.math.abs

/** Square grid cell corner, in dp. */
const val CELL_CORNER_DP = 8f

/** Commit a downward drag once it travels this far. */
const val SWIPE_DISMISS_DISTANCE_PX = 160f

/**
 * Commit a short drag when the finger is still moving down at least this fast
 * (pixels per second). Upward velocity never commits.
 */
const val SWIPE_DISMISS_VELOCITY = 1800f

/** Scale lost across one viewport of downward drag (1 → 0.85). */
const val SWIPE_DISMISS_SCALE_DROP = 0.15f

/** Pager offset at which viewer chrome is fully faded. */
const val VIEWER_CHROME_FADE_OFFSET = 0.15f

/** Pinch nearer than this to 1 springs back to the resting pose. */
const val ZOOM_SETTLE_SCALE = 1.02f

data class ViewerRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    val aspect: Float
        get() = if (height <= 0f) 0f else width / height

    companion object {
        val Zero = ViewerRect(0f, 0f, 0f, 0f)
    }
}

/**
 * One photo pose. Gestures only change these fields.
 * [photoRect] is the aspect-fit rectangle, not the full screen.
 */
data class ViewerPose(
    val translationX: Float = 0f,
    val translationY: Float = 0f,
    val scale: Float = 1f,
    val cornerRadiusDp: Float = 0f,
    val scrimAlpha: Float = 1f,
    val photoRect: ViewerRect,
)

/** Visible region of the source photo, in 0..1, used by center-crop. */
data class CropWindow(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val coversFullPhoto: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

fun lerpUnit(start: Float, end: Float, t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    return start + (end - start) * p
}

fun lerpRect(start: ViewerRect, end: ViewerRect, t: Float): ViewerRect {
    return ViewerRect(
        left = lerpUnit(start.left, end.left, t),
        top = lerpUnit(start.top, end.top, t),
        right = lerpUnit(start.right, end.right, t),
        bottom = lerpUnit(start.bottom, end.bottom, t),
    )
}

/**
 * Aspect-fit rectangle of [imageAspect] (width/height) centered in the viewport.
 * Black letterbox sits outside this rect.
 */
fun aspectFitRect(viewportWidth: Float, viewportHeight: Float, imageAspect: Float): ViewerRect {
    if (viewportWidth <= 0f || viewportHeight <= 0f || imageAspect <= 0f) return ViewerRect.Zero
    val viewAspect = viewportWidth / viewportHeight
    val width: Float
    val height: Float
    if (viewAspect > imageAspect) {
        height = viewportHeight
        width = viewportHeight * imageAspect
    } else {
        width = viewportWidth
        height = viewportWidth / imageAspect
    }
    val left = (viewportWidth - width) / 2f
    val top = (viewportHeight - height) / 2f
    return ViewerRect(left, top, left + width, top + height)
}

fun centeredFitRect(
    viewportWidth: Float,
    viewportHeight: Float,
    imageWidthPx: Int,
    imageHeightPx: Int,
): ViewerRect {
    if (imageWidthPx <= 0 || imageHeightPx <= 0) return ViewerRect.Zero
    return aspectFitRect(
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        imageAspect = imageWidthPx.toFloat() / imageHeightPx.toFloat(),
    )
}

/** Content aspect at flight progress t: square cell → photo aspect. */
fun flightContentAspect(photoAspect: Float, t: Float): Float {
    return lerpUnit(1f, photoAspect.coerceAtLeast(0.0001f), t)
}

/**
 * Flying photo rect. Width and center follow the cell→fit interpolation, and
 * the height is derived from [flightContentAspect] so the rect's aspect is the
 * interpolated aspect. Endpoints match the cell and the fit rect when the cell
 * is square and the fit rect has [photoAspect].
 */
fun flightRect(
    cell: ViewerRect,
    fit: ViewerRect,
    photoAspect: Float,
    t: Float,
): ViewerRect {
    val aspect = flightContentAspect(photoAspect, t)
    val left = lerpUnit(cell.left, fit.left, t)
    val right = lerpUnit(cell.right, fit.right, t)
    val width = (right - left).coerceAtLeast(0f)
    val height = if (aspect > 0f) width / aspect else 0f
    val cy = lerpUnit(cell.centerY, fit.centerY, t)
    return ViewerRect(left, cy - height / 2f, right, cy + height / 2f)
}

/**
 * Center-crop of a photo with [photoAspect] into a window of [contentAspect].
 * At content aspect 1 this is the grid's square crop. When the aspects match,
 * the window is the full photo.
 */
fun centerCropWindow(photoAspect: Float, contentAspect: Float): CropWindow {
    val photo = photoAspect.coerceAtLeast(0.0001f)
    val content = contentAspect.coerceAtLeast(0.0001f)
    return if (content > photo) {
        val visibleH = (photo / content).coerceIn(0f, 1f)
        val inset = (1f - visibleH) / 2f
        CropWindow(0f, inset, 1f, 1f - inset)
    } else {
        val visibleW = (content / photo).coerceIn(0f, 1f)
        val inset = (1f - visibleW) / 2f
        CropWindow(inset, 0f, 1f - inset, 1f)
    }
}

/** Swap width and height after an EXIF quarter-turn (90° or 270°). */
fun pixelsAfterExifQuarterTurns(width: Int, height: Int, clockwiseQuarterTurns: Int): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return 0 to 0
    val turns = ((clockwiseQuarterTurns % 4) + 4) % 4
    return if (turns == 1 || turns == 3) height to width else width to height
}

/**
 * Alpha for pager pages that are not current.
 * Closing hides them. Predictive-back and swipe-down fade them with the gesture
 * instead of popping from 0 at a hairline threshold.
 */
fun neighborPageAlpha(
    closing: Boolean,
    predictiveProgress: Float,
    dismissDragY: Float,
    viewportHeight: Float,
): Float {
    if (closing) return 0f
    val predictive = if (predictiveProgress > 0f) {
        (1f - predictiveProgress).coerceIn(0f, 1f)
    } else {
        1f
    }
    val dismiss = if (dismissDragY > 0f) {
        swipeDismissScrimAlpha(dismissDragY, viewportHeight)
    } else {
        1f
    }
    return (predictive * dismiss).coerceIn(0f, 1f)
}

fun chromeAlphaForPagerOffset(
    offsetFraction: Float,
    fadeDistance: Float = VIEWER_CHROME_FADE_OFFSET,
): Float {
    val distance = fadeDistance.coerceAtLeast(0.0001f)
    return (1f - abs(offsetFraction) / distance).coerceIn(0f, 1f)
}

fun shouldCommitSwipeDismiss(
    dragY: Float,
    velocityY: Float,
    distancePx: Float = SWIPE_DISMISS_DISTANCE_PX,
    velocityPxPerSec: Float = SWIPE_DISMISS_VELOCITY,
): Boolean {
    if (dragY <= 0f) return false
    return dragY >= distancePx || velocityY >= velocityPxPerSec
}

fun swipeDismissScale(dragY: Float, viewportHeight: Float): Float {
    val p = swipeFraction(dragY, viewportHeight)
    return 1f - SWIPE_DISMISS_SCALE_DROP * p
}

fun swipeDismissCornerRadiusDp(
    dragY: Float,
    viewportHeight: Float,
    cellCornerDp: Float = CELL_CORNER_DP,
): Float = cellCornerDp * swipeFraction(dragY, viewportHeight)

fun swipeDismissScrimAlpha(dragY: Float, viewportHeight: Float): Float {
    return (1f - swipeFraction(dragY, viewportHeight)).coerceIn(0f, 1f)
}

fun swipeDragPose(
    fitRect: ViewerRect,
    dragY: Float,
    viewportHeight: Float,
): ViewerPose {
    val drag = dragY.coerceAtLeast(0f)
    return ViewerPose(
        translationX = 0f,
        translationY = drag,
        scale = swipeDismissScale(drag, viewportHeight),
        cornerRadiusDp = swipeDismissCornerRadiusDp(drag, viewportHeight),
        scrimAlpha = swipeDismissScrimAlpha(drag, viewportHeight),
        photoRect = fitRect,
    )
}

/**
 * Scale about the rect center, then translate. Matches a graphicsLayer on the
 * photo box (centered fit rect): scale-about-center, then translation.
 */
fun ViewerPose.onScreenRect(): ViewerRect {
    return transformAbout(
        pivotX = photoRect.centerX,
        pivotY = photoRect.centerY,
        rect = photoRect,
        scale = scale,
        translationX = translationX,
        translationY = translationY,
    )
}

/**
 * In-gesture predictive pose. Scale, translation, and corner use the existing
 * predictive-dismiss formulas. Scrim fades with progress. The photo rect stays
 * the fit rect until commit.
 */
fun predictiveGesturePose(
    fitRect: ViewerRect,
    viewportWidth: Float,
    progress: Float,
    fromRightEdge: Boolean,
    eightDpPx: Float = 0f,
): ViewerPose {
    val p = progress.coerceIn(0f, 1f)
    // Same in-gesture source as PredictiveBackDismiss: scale 1-0.10p, shift width/20-8dp, radius 28dp.
    val dir = if (fromRightEdge) -1f else 1f
    val shift = (viewportWidth / 20f - eightDpPx).coerceAtLeast(0f) * p
    return ViewerPose(
        translationX = dir * shift,
        translationY = 0f,
        scale = 1f - 0.10f * p,
        cornerRadiusDp = 28f * p,
        scrimAlpha = (1f - p).coerceIn(0f, 1f),
        photoRect = fitRect,
    )
}

/**
 * On-screen photo rect at the current predictive progress.
 * The layer is the full viewport, so scale is about the viewport center.
 * This is the commit start — it is not snapped back to the fit rect or the screen.
 */
fun predictiveOnScreenRect(
    fitRect: ViewerRect,
    viewportWidth: Float,
    viewportHeight: Float,
    progress: Float,
    fromRightEdge: Boolean,
    eightDpPx: Float = 0f,
): ViewerRect {
    val pose = predictiveGesturePose(
        fitRect = fitRect,
        viewportWidth = viewportWidth,
        progress = progress,
        fromRightEdge = fromRightEdge,
        eightDpPx = eightDpPx,
    )
    return transformAbout(
        pivotX = viewportWidth / 2f,
        pivotY = viewportHeight / 2f,
        rect = fitRect,
        scale = pose.scale,
        translationX = pose.translationX,
        translationY = pose.translationY,
    )
}

private fun swipeFraction(dragY: Float, viewportHeight: Float): Float {
    if (viewportHeight <= 0f) return 0f
    return (dragY.coerceAtLeast(0f) / viewportHeight).coerceIn(0f, 1f)
}

private fun transformAbout(
    pivotX: Float,
    pivotY: Float,
    rect: ViewerRect,
    scale: Float,
    translationX: Float,
    translationY: Float,
): ViewerRect {
    fun mapX(x: Float) = pivotX + (x - pivotX) * scale + translationX
    fun mapY(y: Float) = pivotY + (y - pivotY) * scale + translationY
    return ViewerRect(
        left = mapX(rect.left),
        top = mapY(rect.top),
        right = mapX(rect.right),
        bottom = mapY(rect.bottom),
    )
}
