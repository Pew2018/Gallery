package org.fossify.gallery.next.ui

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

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
