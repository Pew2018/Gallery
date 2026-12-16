package org.fossify.gallery.next.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.fossify.gallery.next.viewer.CropWindow
import org.fossify.gallery.next.viewer.ViewerRect
import org.fossify.gallery.next.viewer.flightFrame
import org.fossify.gallery.next.viewer.offsetBy
import org.fossify.gallery.next.viewer.lerpUnit

/**
 * Open and close flight driven from the draw phase.
 *
 * [driving] flips when a flight starts and ends. Progress, scrim and corner are
 * read inside graphicsLayer and Canvas, so a frame does not recompose the viewer.
 */
internal class FlightClock {
    val progress = Animatable(1f)
    val scrim = Animatable(1f)
    val corner = Animatable(0f)
    var cell: ViewerRect = ViewerRect.Zero
    var fit: ViewerRect = ViewerRect.Zero
    var aspect: Float = 1f
    var driving by mutableStateOf(false)

    /**
     * Open flights fade the matte and the corner with [progress]. Close flights
     * write [scrim] and [corner] themselves, because the matte follows the clock
     * and not the spring.
     */
    var scrimFromProgress: Boolean = false
    var openCornerStart: Float = 0f

    fun layoutRect(contentTopPx: Float): ViewerRect = fit.offsetBy(0f, -contentTopPx)

    /** Scale and translation that map the laid-out fit box onto this frame. Draw only. */
    fun drawPose(contentTopPx: Float): FlightDrawPose {
        val laid = layoutRect(contentTopPx)
        val posed = flightFrame(cell, fit, aspect, progress.value)
        val anim = posed.rect.offsetBy(0f, -contentTopPx)
        val scaleX = if (laid.width > 1f) anim.width / laid.width else 1f
        val scaleY = if (laid.height > 1f) anim.height / laid.height else 1f
        val cornerDp = if (scrimFromProgress) {
            lerpUnit(openCornerStart, 0f, progress.value)
        } else {
            corner.value
        }
        return FlightDrawPose(
            scaleX = scaleX,
            scaleY = scaleY,
            translationX = anim.centerX - laid.centerX,
            translationY = anim.centerY - laid.centerY,
            crop = posed.crop,
            cornerDp = cornerDp,
        )
    }

    fun drawnScrim(settled: Float): Float {
        if (!driving) return settled
        return if (scrimFromProgress) progress.value else scrim.value
    }

    fun drawnCrop(): CropWindow = flightFrame(cell, fit, aspect, progress.value).crop
}

internal data class FlightDrawPose(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val crop: CropWindow,
    val cornerDp: Float,
)
