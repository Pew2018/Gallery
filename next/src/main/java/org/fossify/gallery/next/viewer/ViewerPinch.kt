package org.fossify.gallery.next.viewer

const val PINCH_MIN_SCALE = 1f
const val PINCH_MAX_SCALE = 10f

/**
 * Applies a pinch increment. Values outside [[PINCH_MIN_SCALE], [PINCH_MAX_SCALE]]
 * are discarded rather than clamped. The floor is fit (1×): a pinch cannot
 * shrink the photo smaller than the screen, and it never closes the viewer.
 */
fun stepScale(
    current: Float,
    zoomChange: Float,
    min: Float = PINCH_MIN_SCALE,
    max: Float = PINCH_MAX_SCALE,
): Float {
    val next = current * zoomChange
    return if (next < min || next > max) current else next
}
