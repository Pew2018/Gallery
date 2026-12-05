package org.fossify.gallery.next.viewer

/**
 * Scale factor relative to ContentScale.Fit such that one image pixel maps to one
 * device pixel inside [viewWidthPx] x [viewHeightPx].
 */
fun computeOneToOneScale(
    imageWidthPx: Int,
    imageHeightPx: Int,
    viewWidthPx: Float,
    viewHeightPx: Float,
): Float {
    if (imageWidthPx <= 0 || imageHeightPx <= 0 || viewWidthPx <= 0f || viewHeightPx <= 0f) {
        return 1f
    }
    val imageAspect = imageWidthPx.toFloat() / imageHeightPx.toFloat()
    val viewAspect = viewWidthPx / viewHeightPx
    val fittedWidth = if (viewAspect > imageAspect) {
        viewHeightPx * imageAspect
    } else {
        viewWidthPx
    }
    if (fittedWidth <= 0f) return 1f
    return (imageWidthPx / fittedWidth).coerceIn(0.05f, 32f)
}
