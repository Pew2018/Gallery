package org.fossify.gallery.next.viewer

const val PINCH_MIN_SCALE = 1f
const val PINCH_MAX_SCALE = 10f

/**
 * Applies a pinch increment.
 * Growing past [max] is discarded. Shrinking through [min] stops on [min]
 * so a pinch-out from a zoomed photo can land on fit. Already at [min],
 * a further shrink is discarded and never closes the viewer.
 */
fun stepScale(
    current: Float,
    zoomChange: Float,
    min: Float = PINCH_MIN_SCALE,
    max: Float = PINCH_MAX_SCALE,
): Float {
    val next = current * zoomChange
    if (next > max) return current
    if (next < min) return if (current > min) min else current
    return next
}
