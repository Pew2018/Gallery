package org.fossify.gallery.next.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
 * Max horizontal shift in px (platform-like: width/20 − 8dp).
 * [eightDpPx] is 8.dp converted by the caller; 0 keeps a pure width/20 for tests.
 */
fun predictiveDismissMaxShiftPx(widthPx: Float, eightDpPx: Float = 0f): Float =
    (widthPx / 20f - eightDpPx).coerceAtLeast(0f)

/**
 * Horizontal translation in px per Android predictive-back docs:
 * EDGE_LEFT → +X (slide right); EDGE_RIGHT → −X (slide left).
 */
fun predictiveDismissTranslationX(
    progress: Float,
    widthPx: Float,
    fromRightEdge: Boolean,
    eightDpPx: Float = 0f,
): Float {
    val dir = if (fromRightEdge) -1f else 1f
    return dir * predictiveDismissMaxShiftPx(widthPx, eightDpPx) * progress.coerceIn(0f, 1f)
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
        translationX = predictiveDismissTranslationX(
            progress = p,
            widthPx = size.width,
            fromRightEdge = fromRightEdge,
            eightDpPx = 8.dp.toPx(),
        )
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
 *
 * After commit the layer stays settled (progress = 1) until removed by the host —
 * do not snap back to identity, which flashes a frame before the destination swap.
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

    PredictiveBackHandler(enabled = enabled && progress.value < 0.999f) { events: Flow<BackEventCompat> ->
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
            // Keep settled transform; host removes this overlay after navigate.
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
 *
 * [bottomBar] stays outside the dismiss transform so chrome does not scale away
 * with the leaving hierarchical page. Underlay is non-interactive to cut dual-tree cost.
 */
@Composable
fun PredictiveBackDestinationLayers(
    destination: GalleryDestination,
    history: List<GalleryDestination>,
    enabled: Boolean,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBar: (@Composable (chromeDestination: GalleryDestination) -> Unit)? = null,
    content: @Composable (destination: GalleryDestination, interactive: Boolean) -> Unit,
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var overlayGone by remember { mutableStateOf(false) }
    val parent = remember(destination, history) {
        resolveNavigateUp(destination, history)?.first
    }

    LaunchedEffect(destination) {
        progress = 0f
        overlayGone = false
    }

    val scrubbing = progress > 0.001f
    val underlayDestination = when {
        overlayGone -> destination
        scrubbing -> parent
        else -> null
    }
    val showOverlay = !overlayGone
    val chromeDestination = when {
        overlayGone -> destination
        scrubbing && parent != null -> parent
        else -> destination
    }

    val body = @Composable {
        Box(modifier = Modifier.fillMaxSize()) {
            if (underlayDestination != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(underlayDestination) {
                            // Absorb input so the underlay is display-only.
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        },
                ) {
                    content(underlayDestination, false)
                }
            }
            if (showOverlay) {
                PredictiveBackDismissBox(
                    enabled = enabled,
                    onDismiss = {
                        // Drop the settled card first; underlay (already visible) becomes the UI.
                        // Avoid snapTo(0) which expands the leaving page for a hitch frame.
                        overlayGone = true
                        onNavigateUp()
                    },
                    onProgress = { progress = it },
                ) {
                    content(destination, true)
                }
            } else if (underlayDestination == null) {
                content(destination, true)
            }
        }
    }

    if (bottomBar != null) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            bottomBar = { bottomBar(chromeDestination) },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                body()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            body()
        }
    }
}
