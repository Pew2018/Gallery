package org.fossify.gallery.next.viewer

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Thumbnail / grid-cell / album-cover corner radius, in dp.
 *
 * Single source of truth shared by the grid, list rows, album covers, and the
 * viewer's open/close flight rectangle so the flight's landing corner always
 * matches the cell it returns to.
 *
 * 16dp matches the documented `photos_theme_rounded_corner_radius` (§4.1/§13).
 * This is the "media" radius family; container chrome (nav pill 22/28dp, search
 * FAB circle, cards) deliberately stays on the legacy 8dp family and is NOT
 * governed by this token — see docs/decisions.md D021.
 */
const val THUMB_CORNER_DP = 16f

/** Back-compat alias; prefer [THUMB_CORNER_DP]. */
const val CELL_CORNER_DP = THUMB_CORNER_DP

/** Scale lost at dismiss progress 1 (1 → 0.85). */
const val SWIPE_DISMISS_SCALE_DROP = 0.15f

/** Hypot(tx, ty) that maps dismiss progress to 1. Convert to px at the UI edge. */
const val DISMISS_RANGE_DP = 60f

/** Commit swipe/pinch dismiss once progress reaches this value (~30dp at 60dp range). */
const val DISMISS_COMMIT_PROGRESS = 0.5f

/** Finger-committed dismiss flight and swipe restore duration. */
const val DISMISS_SETTLE_MS = 150

/** |v| above this (in dp/s, converted at density) picks the fast settle bezier. */
const val DISMISS_FAST_VELOCITY_DP = 150f

/** Double-tap, 1:1, and undershoot-to-fit duration. */
const val ZOOM_ANIM_MS = 300

/** Near-zero-velocity pan clamp duration. */
const val PAN_CLAMP_MS = 165

/** Pinch nearer than this to 1 springs back to the resting pose. */
const val ZOOM_SETTLE_SCALE = 1.02f

/**
 * Pinch release at or below this scale settles back to fit when there is no
 * fling intent (D030). 1.0–1.25 is where the eye reads "basically default size",
 * but the previous `ClampPan` kept the scale, leaving a 3–25% zoom and lopsided
 * letterbox. Above this the scale is kept and only the pan is clamped.
 */
const val FIT_SNAP_SCALE = 1.25f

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
 * Same size, moved by [dx] and [dy].
 *
 * The viewer's docked bars live outside the media viewport, and a page starts below the
 * top one. A flight rect is computed in viewer space, so a page has to shift it into its
 * own space before drawing it; the fit rect is shifted the other way when it leaves the
 * page. Both directions are the same function.
 */
fun ViewerRect.offsetBy(dx: Float, dy: Float): ViewerRect =
    if (dx == 0f && dy == 0f) {
        this
    } else {
        ViewerRect(left + dx, top + dy, right + dx, bottom + dy)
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

/** Live swipe-down translation. [y] is clamped to >= 0 at the UI edge. */
data class DismissDrag(val x: Float = 0f, val y: Float = 0f) {
    val active: Boolean get() = x != 0f || y > 0f

    companion object {
        val Zero = DismissDrag()
    }
}

/** Visible region of the source photo, in 0..1, used by center-crop. */
data class CropWindow(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    val coversFullPhoto: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f

    companion object {
        /** The whole photo: what a settled page draws. */
        val Full = CropWindow(0f, 0f, 1f, 1f)
    }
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
 * Smallest fraction of a cell that is still "on screen".
 *
 * The close flight keeps a cell at or above this ([heroStartRect]) and the grid
 * refuses to scroll it to the window centre. Below it the cell is treated as
 * off-screen: the flight substitutes a centred square, and the list moves the
 * real cell to the window centre.
 */
const val MIN_IN_PLACE_VISIBLE_FRACTION = 0.5f

/** True when [visibleFraction] is high enough to leave the grid where it is. */
fun shouldKeepGridScroll(visibleFraction: Float): Boolean =
    visibleFraction >= MIN_IN_PLACE_VISIBLE_FRACTION

/** True when this rect lies entirely inside [outer], edges included. */
fun ViewerRect.isFullyInside(outer: ViewerRect): Boolean {
    if (width <= 0f || height <= 0f || outer.width <= 0f || outer.height <= 0f) return false
    return left >= outer.left && top >= outer.top && right <= outer.right && bottom <= outer.bottom
}

/**
 * Start rect for an open flight, clamped into the viewport.
 *
 * If the source cell is missing (not composed / recycled by the lazy grid) or
 * mostly off-screen, the photo starts from a thumbnail-sized square centered on
 * screen instead of flying in from an edge or corner, then grows to its fit rect.
 */
fun heroStartRect(
    cell: ViewerRect?,
    viewport: ViewerRect,
    minVisibleFraction: Float = MIN_IN_PLACE_VISIBLE_FRACTION,
    /** Side of a real thumbnail, so the fallback square matches the cells behind it. */
    fallbackSidePx: Float = 0f,
): ViewerRect {
    val vw = viewport.width
    val vh = viewport.height
    if (vw <= 0f || vh <= 0f) return cell ?: ViewerRect.Zero
    if (cell == null) return centeredThumbRect(viewport, fallbackSidePx)
    val visible = ViewerRect(
        left = max(cell.left, viewport.left),
        top = max(cell.top, viewport.top),
        right = min(cell.right, viewport.right),
        bottom = min(cell.bottom, viewport.bottom),
    )
    val cellArea = (cell.width * cell.height).coerceAtLeast(1f)
    val visibleArea = max(0f, visible.width) * max(0f, visible.height)
    return if (visibleArea / cellArea >= minVisibleFraction) {
        cell
    } else {
        centeredThumbRect(viewport, fallbackSidePx)
    }
}

private fun centeredThumbRect(viewport: ViewerRect, fallbackSidePx: Float): ViewerRect {
    val third = min(viewport.width, viewport.height) / 3f
    val side = if (fallbackSidePx > 1f) fallbackSidePx else third
    val cx = viewport.centerX
    val cy = viewport.centerY
    return ViewerRect(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f)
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

/**
 * One frame of the thumbnail → full screen flight, and of its reverse.
 *
 * [rect] is where the photo box is drawn; [crop] is the part of the source that fills
 * it. Keeping the two apart is what lets the flight start on the cell itself: a square
 * cell draws a square center crop, and the window opens as the box grows. Interpolating
 * the rect alone forced the start rect to be normalised to the photo's aspect, so the
 * first frame snapped from the cell's crop to a letterboxed thumbnail (D065).
 */
data class FlightFrame(
    val rect: ViewerRect,
    val crop: CropWindow,
)

/**
 * Flight pose at [t]: 0 is the cell, 1 is the full-screen fit rect.
 *
 * All four edges lerp, so t = 0 is exactly [cell] and t = 1 is exactly [fit]. The crop
 * is the centered window whose pixel aspect matches the rect, so the photo is never
 * stretched; it only opens. At t = 0 that window is the cell's own `ContentScale.Crop`
 * window, i.e. the first frame is the thumbnail the user tapped.
 */
fun flightFrame(
    cell: ViewerRect,
    fit: ViewerRect,
    photoAspect: Float,
    t: Float,
): FlightFrame {
    val p = t.coerceIn(0f, 1f)
    val rect = ViewerRect(
        left = lerpUnit(cell.left, fit.left, p),
        top = lerpUnit(cell.top, fit.top, p),
        right = lerpUnit(cell.right, fit.right, p),
        bottom = lerpUnit(cell.bottom, fit.bottom, p),
    )
    val aspect = if (rect.width > 0.01f && rect.height > 0.01f) rect.aspect else photoAspect
    return FlightFrame(rect = rect, crop = centerCropWindow(photoAspect, aspect))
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
 * How long the close matte takes to leave, in nanoseconds.
 *
 * Independent of the spatial spring. That spring is front-loaded, so driving the
 * matte with its `t` clears the letterbox in the first ~80ms while the photo is
 * still large (D073). A fixed linear window is long enough not to be a one-frame
 * cut and short enough that the grid — and the closing cell's placeholder — is
 * visible for the rest of the flight (D075).
 */
const val CLOSE_MATTE_FADE_NANOS = 160_000_000L

/**
 * Matte alpha while a close flight is running.
 *
 * [start] is whatever is already on screen when the flight takes over: 1 for a
 * back press, the gesture's remaining veil for a swipe. [elapsedNanos] is time
 * since that hand-off, not the spring's progress.
 */
fun closeMatteAlpha(
    start: Float,
    elapsedNanos: Long,
    fadeNanos: Long = CLOSE_MATTE_FADE_NANOS,
): Float {
    val from = start.coerceIn(0f, 1f)
    if (from == 0f || fadeNanos <= 0L || elapsedNanos >= fadeNanos) return 0f
    if (elapsedNanos <= 0L) return from
    val u = elapsedNanos.toFloat() / fadeNanos.toFloat()
    return (from * (1f - u)).coerceIn(0f, 1f)
}

/**
 * Alpha for pager pages that are not current.
 * Closing continues from [closeFade] (the gesture's current fade) down to 0.
 * Predictive-back and swipe-down fade them with the gesture instead of popping
 * from 0 at a hairline threshold.
 */
fun neighborPageAlpha(
    closing: Boolean,
    predictiveProgress: Float,
    dismissProgress: Float,
    closeFade: Float = 0f,
): Float {
    if (closing) return closeFade.coerceIn(0f, 1f)
    val predictive = if (predictiveProgress > 0f) {
        (1f - predictiveProgress).coerceIn(0f, 1f)
    } else {
        1f
    }
    val dismiss = (1f - dismissProgress).coerceIn(0f, 1f)
    return (predictive * dismiss).coerceIn(0f, 1f)
}

fun shouldCommitSwipeDismiss(progress: Float): Boolean = shouldCommitDismiss(progress)

fun dismissProgress(dx: Float, dy: Float, rangePx: Float): Float {
    if (rangePx <= 0f) return 0f
    return (hypot(dx, dy) / rangePx).coerceIn(0f, 1f)
}

fun shouldCommitDismiss(progress: Float): Boolean = progress >= DISMISS_COMMIT_PROGRESS

fun dismissPose(
    fitRect: ViewerRect,
    translationX: Float,
    translationY: Float,
    rangePx: Float,
    cellCornerDp: Float = CELL_CORNER_DP,
): ViewerPose {
    val ty = translationY.coerceAtLeast(0f)
    val p = dismissProgress(translationX, ty, rangePx)
    return ViewerPose(
        translationX = translationX,
        translationY = ty,
        scale = 1f - SWIPE_DISMISS_SCALE_DROP * p,
        cornerRadiusDp = cellCornerDp * p,
        scrimAlpha = (1f - p).coerceIn(0f, 1f),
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
    // Full-screen surface predictive back: scale 1-0.10p, shift width/20-8dp, radius 28dp.
    // Hierarchical shell dismiss uses 0.15 (HorizontalSharedAxis); the viewer stays on 0.10.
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
 * Scale is about the fit-rect center, the same pivot as [ViewerPose.onScreenRect].
 * Edge shift and corner radius stay on the predictive formulas.
 * This is the commit start — it is not snapped back to the resting fit rect.
 */
fun predictiveOnScreenRect(
    fitRect: ViewerRect,
    viewportWidth: Float,
    viewportHeight: Float,
    progress: Float,
    fromRightEdge: Boolean,
    eightDpPx: Float = 0f,
): ViewerRect {
    if (viewportWidth <= 0f || viewportHeight <= 0f || fitRect.width <= 0f) return fitRect
    val pose = predictiveGesturePose(
        fitRect = fitRect,
        viewportWidth = viewportWidth,
        progress = progress,
        fromRightEdge = fromRightEdge,
        eightDpPx = eightDpPx,
    )
    return transformAbout(
        pivotX = fitRect.centerX,
        pivotY = fitRect.centerY,
        rect = fitRect,
        scale = pose.scale,
        translationX = pose.translationX,
        translationY = pose.translationY,
    )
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
