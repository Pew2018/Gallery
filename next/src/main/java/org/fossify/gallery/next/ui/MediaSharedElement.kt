package org.fossify.gallery.next.ui

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import kotlin.math.abs
import org.fossify.gallery.next.viewer.ViewerRect

const val MEDIA_SHARED_DURATION_MS = 320

/** Emphasized decelerate: leaves quickly, settles softly. */
val MediaSharedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

class MediaSharedOpenState {
    var id by mutableStateOf<String?>(null)
    var animate by mutableStateOf(true)

    /**
     * True while the viewer is the shared element on screen.
     * False on the way out, so the grid cell is the element that remains.
     */
    var viewerHolds by mutableStateOf(false)

    /**
     * True while the viewer is playing the close flight. The grid keeps the
     * landing cell visible so the shrinking photo never leaves a hole; the
     * hero draws above the thumbnail and covers it on arrival.
     */
    var closing by mutableStateOf(false)

    /**
     * Media the viewer wants composed after the close flight.
     * The grid only scrolls when that cell is off-screen, then sets
     * [ensuredVisibleId]. Already-visible cells stay put.
     */
    var ensureVisibleId by mutableStateOf<String?>(null)
    var ensuredVisibleId by mutableStateOf<String?>(null)

    /** Thumbnail slot in root coordinates, for the cells currently composed. */
    val cellBounds = mutableStateMapOf<String, ViewerRect>()

    fun reportCell(id: String, rect: ViewerRect) {
        val current = cellBounds[id]
        if (
            current != null &&
            abs(current.left - rect.left) < 0.5f &&
            abs(current.top - rect.top) < 0.5f &&
            abs(current.right - rect.right) < 0.5f &&
            abs(current.bottom - rect.bottom) < 0.5f
        ) {
            return
        }
        cellBounds[id] = rect
    }

    fun clearCell(id: String) {
        cellBounds.remove(id)
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalMediaSharedOpen = staticCompositionLocalOf { MediaSharedOpenState() }

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.mediaSharedBounds(itemId: String, visible: Boolean): Modifier = composed {
    val scope = LocalSharedTransitionScope.current
    val open = LocalMediaSharedOpen.current
    if (scope == null) {
        this
    } else {
        with(scope) {
            sharedElementWithCallerManagedVisibility(
                sharedContentState = rememberSharedContentState(key = itemId),
                visible = visible,
                boundsTransform = BoundsTransform { _, _ ->
                    if (open.animate) {
                        tween(MEDIA_SHARED_DURATION_MS, easing = MediaSharedEasing)
                    } else {
                        snap()
                    }
                },
            )
        }
    }
}
