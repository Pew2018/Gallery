package org.fossify.gallery.next.viewer

import android.content.pm.ActivityInfo
import android.os.Build
import android.view.Window
import android.view.WindowManager
import org.fossify.gallery.next.userdata.ViewerOrientationMode

/**
 * Maps orientation preference to an ActivityInfo constant.
 * [AspectRatio] uses media pixel size when known; falls back to unspecified.
 */
fun orientationFlag(
    mode: ViewerOrientationMode,
    imageWidthPx: Int? = null,
    imageHeightPx: Int? = null,
): Int = when (mode) {
    ViewerOrientationMode.FollowSystem -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    ViewerOrientationMode.FollowDevice -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
    ViewerOrientationMode.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    ViewerOrientationMode.Landscape -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    ViewerOrientationMode.ReverseLandscape -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
    ViewerOrientationMode.AspectRatio -> {
        val w = imageWidthPx ?: return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val h = imageHeightPx ?: return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (w <= 0 || h <= 0) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else if (w > h) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
}

data class CutoutLayoutSnapshot(
    val mode: Int,
)

fun readCutoutMode(window: Window): CutoutLayoutSnapshot? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
    return CutoutLayoutSnapshot(window.attributes.layoutInDisplayCutoutMode)
}

fun applyCutoutPreference(window: Window, showInCutout: Boolean): CutoutLayoutSnapshot? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
    val previous = readCutoutMode(window) ?: return null
    val attrs = window.attributes
    attrs.layoutInDisplayCutoutMode = if (showInCutout) {
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    } else {
        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
    }
    window.attributes = attrs
    return previous
}

fun restoreCutoutMode(window: Window, previous: CutoutLayoutSnapshot?) {
    if (previous == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    val attrs = window.attributes
    attrs.layoutInDisplayCutoutMode = previous.mode
    window.attributes = attrs
}
