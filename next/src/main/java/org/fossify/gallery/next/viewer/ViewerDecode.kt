package org.fossify.gallery.next.viewer

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Decode sizing for the viewer.
 *
 * The page is shown fit-to-screen, so the base decode only has to cover the
 * short edge with a little headroom for a light pinch. Asking for the screen's
 * long edge (the old 2048) made a 12 MP photo decode at full size: 4000x3000
 * ARGB_8888 is ~48 MB, and three pages of that is what made swiping heavy.
 *
 * Above [VIEWER_HIRES_ZOOM_SCALE] the base starts to soften, and the current
 * page re-decodes at [viewerHiResDecodeTarget] once.
 */

/** Below this a fit-to-screen page is visibly soft. */
const val VIEWER_BASE_DECODE_MIN = 960

/**
 * Above this the power-of-two sampler stops halving a 4K photo, so the bitmap
 * would jump to full size; keep the base under it.
 */
const val VIEWER_BASE_DECODE_MAX = 2048

/** Used when the viewport is not measured yet. */
const val VIEWER_BASE_DECODE_FALLBACK = 1600

/** Zoom at which the page swaps in the high-resolution decode. */
const val VIEWER_HIRES_ZOOM_SCALE = 1.6f

const val VIEWER_HIRES_DECODE_MIN = 1280
const val VIEWER_HIRES_DECODE_MAX = 4096

/** Long-edge target for the base decode of a page shown in [viewportWidthPx] x [viewportHeightPx]. */
fun viewerDecodeTarget(viewportWidthPx: Int, viewportHeightPx: Int): Int {
    if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return VIEWER_BASE_DECODE_FALLBACK
    val shortEdge = min(viewportWidthPx, viewportHeightPx)
    return (shortEdge * 1.5f).roundToInt().coerceIn(VIEWER_BASE_DECODE_MIN, VIEWER_BASE_DECODE_MAX)
}

/**
 * Largest power of two whose long edge still fits in [target].
 *
 * [sampleSize] in the thumbnail decoder refuses to halve when the result would
 * land a few pixels under the target, so a 4032px photo asked for 2048 stays
 * full size. The viewer uses this instead, and leaves thumbnail sampling alone.
 */
fun viewerSampleSize(width: Int, height: Int, target: Int): Int {
    if (width <= 0 || height <= 0 || target <= 0) return 1
    var sample = 1
    val longest = max(width, height)
    while (longest / sample > target) {
        val next = sample * 2
        if (next <= sample || longest / next < 1) break
        sample = next
    }
    return sample
}

/** Long-edge target used once the user zooms past [VIEWER_HIRES_ZOOM_SCALE]. */
fun viewerHiResDecodeTarget(viewportWidthPx: Int, viewportHeightPx: Int): Int {
    val longEdge = max(viewportWidthPx, viewportHeightPx)
    return longEdge.coerceIn(VIEWER_HIRES_DECODE_MIN, VIEWER_HIRES_DECODE_MAX)
}

/**
 * High-resolution decode for a committed zoom.
 *
 * The long edge is the viewport's long edge times [scale], and never past the
 * file's own long edge. A small pinch therefore does not decode the whole file.
 */
fun viewerHiResDecodeTarget(
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    scale: Float,
    fileLongEdge: Int,
): Int {
    val viewportLong = max(viewportWidthPx, viewportHeightPx).coerceAtLeast(1)
    val zoomed = (viewportLong * scale.coerceAtLeast(1f)).roundToInt()
    val limited = if (fileLongEdge > 0) min(fileLongEdge, zoomed) else zoomed
    return limited.coerceIn(VIEWER_HIRES_DECODE_MIN, VIEWER_HIRES_DECODE_MAX)
}
