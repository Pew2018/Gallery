package org.fossify.gallery.next.viewer

/**
 * Geometry for the viewer → editor container transform.
 *
 * The photo keeps its aspect. [lerpRect] clamps progress, which would swallow
 * the expressive spatial spring's overshoot, so this flight uses [lerpRectFree].
 */

data class EditorEnterPose(
    val rect: ViewerRect,
    val rotationDegrees: Float,
)

/**
 * Layout rect of the fitted photo, after scale-about-center and pan.
 *
 * Matches a graphicsLayer whose transform origin is the center: translation is
 * in pixels and is not multiplied by the scale.
 */
fun zoomedPhotoRect(fit: ViewerRect, scale: Float, panX: Float, panY: Float): ViewerRect {
    if (fit.width <= 0f || fit.height <= 0f) return ViewerRect.Zero
    val s = if (scale.isFinite() && scale > 0f) scale else 1f
    val width = fit.width * s
    val height = fit.height * s
    val cx = fit.centerX + panX
    val cy = fit.centerY + panY
    return ViewerRect(cx - width / 2f, cy - height / 2f, cx + width / 2f, cy + height / 2f)
}

/** Aspect-fit photo inside [stage], in the same coordinate space as [stage]. */
fun editorPhotoRect(stage: ViewerRect, imageAspect: Float): ViewerRect {
    if (stage.width <= 0f || stage.height <= 0f || imageAspect <= 0f) return ViewerRect.Zero
    return aspectFitRect(stage.width, stage.height, imageAspect).offsetBy(stage.left, stage.top)
}

/** Like [lerpRect], but [t] may pass 0 and 1 so a spatial spring can overshoot. */
fun lerpRectFree(start: ViewerRect, end: ViewerRect, t: Float): ViewerRect {
    fun lerp(a: Float, b: Float) = a + (b - a) * t
    return ViewerRect(
        left = lerp(start.left, end.left),
        top = lerp(start.top, end.top),
        right = lerp(start.right, end.right),
        bottom = lerp(start.bottom, end.bottom),
    )
}
