package org.fossify.gallery.next.ui

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import org.fossify.gallery.next.viewer.ViewerRect

/**
 * Live thumbnail bounds for the content under a viewer overlay.
 * Keys are media ids. Values are root-space rects matching [ViewerScreen]'s viewport.
 *
 * The rect is the thumbnail itself, not the whole cell: the label under a grid cell and
 * the row a list thumbnail sits in both make a cell taller than the picture, and the
 * close flight has to land on the picture (D067).
 */
class CellBoundsStore {
    private val bounds: SnapshotStateMap<String, ViewerRect> = mutableStateMapOf()

    fun update(id: String, coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        bounds[id] = coordinates.boundsInRoot().toViewerRect()
    }

    /**
     * Drops a cell that left the composition.
     *
     * Without this the store kept the last rect of every recycled cell, and a stale rect
     * made both the "is it already centred" test and the close landing point wrong.
     */
    fun remove(id: String) {
        bounds.remove(id)
    }

    fun get(id: String): ViewerRect? = bounds[id]

    /**
     * Side of the last measured thumbnail, for the close flight's fallback square when the
     * target cell is gone. Every cell on a page is the same size, so the most recent one
     * is representative and no layout maths is needed.
     */
    fun representativeCellSide(): Float {
        val last = bounds.values.lastOrNull() ?: return 0f
        return if (last.height > 1f) last.height else 0f
    }
}

private fun Rect.toViewerRect(): ViewerRect =
    ViewerRect(left = left, top = top, right = right, bottom = bottom)
