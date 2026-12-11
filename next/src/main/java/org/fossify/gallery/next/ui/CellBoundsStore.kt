package org.fossify.gallery.next.ui

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import org.fossify.gallery.next.viewer.ViewerRect
import kotlin.math.max
import kotlin.math.min

/**
 * Live thumbnail bounds for the content under a viewer overlay.
 * Keys are media ids. Values are root-space rects matching [ViewerScreen]'s viewport.
 *
 * It also holds the scroll container's own visible area per page, which is what the
 * close path measures visibility against (D066).
 */
class CellBoundsStore {
    private val bounds: SnapshotStateMap<String, ViewerRect> = mutableStateMapOf()
    private val viewports: SnapshotStateMap<String, ViewerRect> = mutableStateMapOf()

    fun update(id: String, coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        bounds[id] = coordinates.boundsInRoot().toViewerRect()
    }

    /**
     * Drops a cell that left the composition.
     *
     * Without this the store kept the last rect of every recycled cell, and a stale rect
     * that happened to sit inside the viewport made both the visibility test and the
     * close landing point wrong.
     */
    fun remove(id: String) {
        bounds.remove(id)
    }

    fun get(id: String): ViewerRect? = bounds[id]

    /**
     * The scroll container's visible area for [pageKey], in root space.
     *
     * [bottomInsetPx] is the floating navigation bar: a cell under it is on screen but
     * not readable, so counting it as visible would skip a recentre the user needs.
     */
    fun setViewport(pageKey: String, coordinates: LayoutCoordinates, bottomInsetPx: Float = 0f) {
        if (!coordinates.isAttached) return
        val rect = coordinates.boundsInRoot().toViewerRect()
        viewports[pageKey] = if (bottomInsetPx > 0f) {
            ViewerRect(rect.left, rect.top, rect.right, rect.bottom - bottomInsetPx)
        } else {
            rect
        }
    }

    fun clearViewport(pageKey: String) {
        viewports.remove(pageKey)
    }

    fun viewportOf(pageKey: String): ViewerRect? = viewports[pageKey]

    /** How much of the cell for [id] is inside the page's viewport, 0..1. */
    fun visibleFraction(pageKey: String, id: String): Float {
        val viewport = viewports[pageKey] ?: return 0f
        val cell = bounds[id] ?: return 0f
        return visibleFractionOf(cell, viewport)
    }
}

/** Visible area of [item] inside [viewport], 0..1. */
fun visibleFractionOf(item: ViewerRect, viewport: ViewerRect): Float {
    if (viewport.width <= 1f || viewport.height <= 1f) return 0f
    val area = item.width * item.height
    if (area <= 1f) return 0f
    val overlapWidth = (min(item.right, viewport.right) - max(item.left, viewport.left)).coerceAtLeast(0f)
    val overlapHeight = (min(item.bottom, viewport.bottom) - max(item.top, viewport.top)).coerceAtLeast(0f)
    return ((overlapWidth * overlapHeight) / area).coerceIn(0f, 1f)
}

private fun Rect.toViewerRect(): ViewerRect =
    ViewerRect(left = left, top = top, right = right, bottom = bottom)
