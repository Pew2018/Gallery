package org.fossify.gallery.next.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Scale for a hierarchical layer being predictively dismissed (progress 0..1). */
fun predictiveDismissScale(progress: Float): Float =
    1f - 0.10f * progress.coerceIn(0f, 1f)

/**
 * Alpha for a hierarchical layer being predictively dismissed (progress 0..1).
 * Kept nearly opaque so the destination underlay is revealed around the card
 * without ghosting double chrome through the foreground.
 */
fun predictiveDismissAlpha(progress: Float): Float =
    1f - 0.02f * progress.coerceIn(0f, 1f)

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

/** Corner radius in dp for the dismissing card (progress 0..1). */
fun predictiveDismissCornerRadiusDp(progress: Float): Float =
    28f * progress.coerceIn(0f, 1f)

private val PredictiveBackSettleSpring = spring<Float>()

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
        val radius = predictiveDismissCornerRadiusDp(p)
        shape = RoundedCornerShape(radius.dp)
        clip = true
        shadowElevation = (6f * p).dp.toPx()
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
 * Full-screen hierarchical layer that scrubs scale/translation with the
 * system back gesture, restores on cancel, settles to the end on commit,
 * then invokes [onDismiss].
 *
 * [onProgress] mirrors the animated progress so hosts can keep a real underlay
 * composed while this layer shrinks.
 */
@Composable
fun PredictiveBackDismissBox(
    enabled: Boolean = true,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onProgress: (Float) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var fromRightEdge by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun publish(value: Float) {
        onProgress(value)
    }

    PredictiveBackHandler(enabled = enabled) { events: Flow<BackEventCompat> ->
        try {
            events.collect { event ->
                fromRightEdge = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                val next = event.progress.coerceIn(0f, 1f)
                progress.snapTo(next)
                publish(next)
            }
            progress.animateTo(1f, animationSpec = PredictiveBackSettleSpring)
            publish(progress.value)
            onDismiss()
            progress.snapTo(0f)
            publish(0f)
        } catch (e: CancellationException) {
            scope.launch {
                progress.animateTo(0f, animationSpec = PredictiveBackSettleSpring)
                publish(progress.value)
            }
            throw e
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .predictiveBackLayer(progress.value, fromRightEdge)
            .background(MaterialTheme.colorScheme.surface),
        content = content,
    )
}

/**
 * Keeps the navigate-up destination composed underneath the current one while
 * a predictive back gesture scrubs and settles, so the reveal is real UI rather
 * than a black/empty window.
 */
@Composable
fun PredictiveBackDestinationLayers(
    destination: GalleryDestination,
    history: List<GalleryDestination>,
    enabled: Boolean,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (destination: GalleryDestination) -> Unit,
) {
    var progress by remember { mutableFloatStateOf(0f) }
    val parent = remember(destination, history) {
        resolveNavigateUp(destination, history)?.first
    }
    val underlay = parent?.takeIf { progress > 0.001f }

    Box(modifier = modifier.fillMaxSize()) {
        if (underlay != null) {
            Box(Modifier.fillMaxSize()) {
                content(underlay)
            }
        }
        PredictiveBackDismissBox(
            enabled = enabled,
            onDismiss = onNavigateUp,
            onProgress = { progress = it },
        ) {
            content(destination)
        }
    }
}
