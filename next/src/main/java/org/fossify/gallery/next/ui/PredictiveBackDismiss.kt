package org.fossify.gallery.next.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Scale for a hierarchical layer being predictively dismissed (progress 0..1). */
fun predictiveDismissScale(progress: Float): Float =
    1f - 0.10f * progress.coerceIn(0f, 1f)

/** Alpha for a hierarchical layer being predictively dismissed (progress 0..1). */
fun predictiveDismissAlpha(progress: Float): Float =
    1f - 0.40f * progress.coerceIn(0f, 1f)

/**
 * Horizontal translation in px. Positive when the gesture starts from the right edge
 * (content slides right); negative from the left edge.
 */
fun predictiveDismissTranslationX(
    progress: Float,
    widthPx: Float,
    fromRightEdge: Boolean,
): Float {
    val dir = if (fromRightEdge) 1f else -1f
    return dir * 0.12f * widthPx * progress.coerceIn(0f, 1f)
}

/** Applies the shared predictive-dismiss transform for [progress]. */
fun Modifier.predictiveBackLayer(
    progress: Float,
    fromRightEdge: Boolean = false,
): Modifier {
    if (progress <= 0f) return this
    return graphicsLayer {
        val p = progress.coerceIn(0f, 1f)
        val scale = predictiveDismissScale(p)
        scaleX = scale
        scaleY = scale
        alpha = predictiveDismissAlpha(p)
        translationX = predictiveDismissTranslationX(p, size.width, fromRightEdge)
    }
}

/**
 * Registers a predictive-aware back callback that ignores scrub progress and
 * runs [onCommit] when the gesture finishes (or on button back).
 *
 * Prefer [PredictiveBackDismissBox] for hierarchical layers that should
 * visually follow the gesture. Keep this for light actions (e.g. clear selection).
 */
@Composable
fun PredictiveBackCommit(
    enabled: Boolean = true,
    onCommit: () -> Unit,
) {
    PredictiveBackHandler(enabled = enabled) { progress ->
        try {
            progress.collect { }
            onCommit()
        } catch (e: CancellationException) {
            throw e
        }
    }
}

/**
 * Full-screen hierarchical layer that scrubs scale/alpha/translation with the
 * system back gesture, restores on cancel, and invokes [onDismiss] on commit.
 */
@Composable
fun PredictiveBackDismissBox(
    enabled: Boolean = true,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var fromRightEdge by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    PredictiveBackHandler(enabled = enabled) { events: Flow<BackEventCompat> ->
        try {
            events.collect { event ->
                fromRightEdge = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                progress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            onDismiss()
        } catch (e: CancellationException) {
            scope.launch {
                progress.animateTo(0f, animationSpec = spring())
            }
            throw e
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .predictiveBackLayer(progress.value, fromRightEdge),
        content = content,
    )
}
