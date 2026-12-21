package org.fossify.gallery.next.viewer

/**
 * Where the video picture sits inside its stage for pinch/pan math: aspect-fit and
 * centred, in stage-local coordinates. Before the clip reports its size the stage itself
 * is used so a pinch still has a box to zoom about.
 */
fun videoStageRect(
    videoWidthPx: Int,
    videoHeightPx: Int,
    stageWidthPx: Float,
    stageHeightPx: Float,
): ViewerRect {
    if (stageWidthPx <= 0f || stageHeightPx <= 0f) return ViewerRect.Zero
    if (videoWidthPx <= 0 || videoHeightPx <= 0) {
        return ViewerRect(0f, 0f, stageWidthPx, stageHeightPx)
    }
    return centeredFitRect(stageWidthPx, stageHeightPx, videoWidthPx, videoHeightPx)
}

/**
 * Gesture focal mapped into the fitted picture's local coordinates, matching a
 * `graphicsLayer` that scales about the picture centre and then translates by the pan.
 * [pageX]/[pageY] are in stage coordinates; [box] is [videoStageRect] for that stage.
 */
fun videoPageFocal(
    pageX: Float,
    pageY: Float,
    box: ViewerRect,
    zoom: Float,
    panX: Float,
    panY: Float,
): ViewerOffset {
    val cx = box.centerX + panX
    val cy = box.centerY + panY
    val safeZoom = zoom.coerceAtLeast(0.01f)
    return ViewerOffset(
        x = box.width / 2f + (pageX - cx) / safeZoom,
        y = box.height / 2f + (pageY - cy) / safeZoom,
    )
}

/**
 * Keeps a zoomed video picture covering its stage after a release: scale below the
 * settle threshold returns to fit, anything else clamps the pan to the stage bounds.
 */
fun settleVideoZoom(
    scale: Float,
    offset: ViewerOffset,
    videoWidthPx: Int,
    videoHeightPx: Int,
    stageWidthPx: Float,
    stageHeightPx: Float,
): Pair<Float, ViewerOffset> {
    if (scale <= ZOOM_SETTLE_SCALE || stageWidthPx <= 0f || stageHeightPx <= 0f) {
        return 1f to ViewerOffset.Zero
    }
    return scale to clampPanOffset(
        offset = offset,
        scale = scale,
        imageWidthPx = videoWidthPx,
        imageHeightPx = videoHeightPx,
        viewWidthPx = stageWidthPx,
        viewHeightPx = stageHeightPx,
    )
}
