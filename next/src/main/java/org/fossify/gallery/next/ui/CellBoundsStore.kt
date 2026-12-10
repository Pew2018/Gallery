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
 */
class CellBoundsStore {
    private val bounds: SnapshotStateMap<String, ViewerRect> = mutableStateMapOf()

    fun update(id: String, coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        bounds[id] = coordinates.boundsInRoot().toViewerRect()
    }

    fun remove(id: String) {
        bounds.remove(id)
    }

    fun get(id: String): ViewerRect? = bounds[id]
}

private fun Rect.toViewerRect(): ViewerRect =
    ViewerRect(left = left, top = top, right = right, bottom = bottom)
