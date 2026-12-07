package org.fossify.gallery.next.viewer

const val PINCH_MIN_SCALE = 0.7f
const val PINCH_MAX_SCALE = 10f
const val PINCH_DISMISS_SPAN = 0.35f

/**
 * Applies a pinch increment. Values outside [[PINCH_MIN_SCALE], [PINCH_MAX_SCALE]]
 * are discarded rather than clamped.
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

/** Chrome remaining while pinching closed from fit. Scale 1 → 1, 0.825 → 0.5, 0.65 → 0. */
fun pinchDismissChrome(scale: Float, span: Float = PINCH_DISMISS_SPAN): Float {
    val distance = span.coerceAtLeast(0.0001f)
    return (1f - ((1f - scale) / distance).coerceIn(0f, 1f)).coerceIn(0f, 1f)
}
