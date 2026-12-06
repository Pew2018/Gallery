package org.fossify.gallery.next.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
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

private val PredictiveBackSettle = tween<Float>(durationMillis = 140, easing = LinearOutSlowInEasing)

/**
 * Applies the shared predictive-dismiss transform.
 * Scale and translation update in the draw phase so the page underneath
 * is not recomposed on every gesture sample.
 * The card stays fully opaque: a translucent layer washes every thumbnail gray.
 */
fun Modifier.predictiveBackLayer(
    progress: Animatable<Float, AnimationVector1D>,
    fromRightEdge: () -> Boolean,
): Modifier = graphicsLayer {
    applyPredictiveDismiss(progress.value, fromRightEdge())
}

/** Applies the shared predictive-dismiss transform for [progress]. */
fun Modifier.predictiveBackLayer(
    progress: Float,
    fromRightEdge: Boolean = false,
): Modifier {
    if (progress <= 0f) return this
    return graphicsLayer {
        applyPredictiveDismiss(progress, fromRightEdge)
    }
}

private fun GraphicsLayerScope.applyPredictiveDismiss(progress: Float, fromRightEdge: Boolean) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0f) return
    val scale = predictiveDismissScale(p)
    scaleX = scale
    scaleY = scale
    translationX = predictiveDismissTranslationX(
        progress = p,
        widthPx = size.width,
        fromRightEdge = fromRightEdge,
        eightDpPx = 8.dp.toPx(),
    )
    val radius = predictiveDismissCornerRadiusDp(p)
    if (radius > 0.5f) {
        shape = RoundedCornerShape(radius.dp)
        clip = true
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
 * [onScrubbing] flips only when the gesture becomes active or idle, so the
 * host can reveal an underlay without recomposing it on every sample.
 *
 * The transform itself is drawn from the [Animatable] and does not recompose
 * [content] while the finger moves.
 */
@Composable
fun PredictiveBackDismissBox(
    enabled: Boolean = true,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any? = null,
    onScrubbing: (Boolean) -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    val progress = remember(resetKey) { Animatable(0f) }
    var fromRightEdge by remember(resetKey) { mutableStateOf(false) }
    var scrubbing by remember(resetKey) { mutableStateOf(false) }
    var settled by remember(resetKey) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun setScrubbing(next: Boolean) {
        if (scrubbing == next) return
        scrubbing = next
        onScrubbing(next)
    }

    PredictiveBackHandler(enabled = enabled && !settled) { events: Flow<BackEventCompat> ->
        try {
            events.collect { event ->
                fromRightEdge = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                val next = event.progress.coerceIn(0f, 1f)
                progress.snapTo(next)
                setScrubbing(next > 0.001f)
            }
            if (progress.value < 1f) {
                progress.animateTo(1f, animationSpec = PredictiveBackSettle)
            }
            settled = true
            onDismiss()
        } catch (e: CancellationException) {
            scope.launch {
                progress.animateTo(0f, animationSpec = PredictiveBackSettle)
                setScrubbing(false)
            }
            throw e
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (scrubbing) {
                    // Layer only while the gesture is moving. A permanent layer
                    // around the grid blanks thumbnails on some GPUs.
                    Modifier.predictiveBackLayer(progress) { fromRightEdge }
                } else {
                    Modifier
                },
            )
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
 * with the leaving hierarchical page. Underlay is non-interactive.
 *
 * The revealed page is [movableContentOf] the same composition that was the
 * underlay, so committing the gesture does not rebuild the grid (the hitch
 * where every thumbnail flashes back to its placeholder).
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
    var scrubbing by remember { mutableStateOf(false) }
    var snapTransition by remember { mutableStateOf(false) }
    var recentDestinations by remember { mutableStateOf(listOf(destination)) }
    val parent = remember(destination, history) {
        resolveNavigateUp(destination, history)?.first
    }
    // Primary bottom-nav roots finish the activity; do not keep a parent under them.
    val underlayParent = if (destination.isPrimaryTab()) null else parent
    val movableKeys = (
        listOf(destination) +
            listOfNotNull(underlayParent) +
            recentDestinations
        ).distinct()
    val movables = rememberDestinationMovables(
        destinations = movableKeys,
        content = content,
    )
    SideEffect {
        val nextRecent = (listOf(destination) + recentDestinations).distinct().take(4)
        if (nextRecent != recentDestinations) recentDestinations = nextRecent
        snapTransition = false
    }
    val chromeDestination = if (scrubbing && parent != null) parent else destination
    // The page we just left is still in AnimatedContent for this frame. Skip the
    // underlay until that handoff finishes so the same movable is not composed twice.
    val leaving = recentDestinations.firstOrNull()?.takeIf { it != destination }
    val revealedParent = underlayParent?.takeIf { scrubbing || it != leaving }

    val body = @Composable {
        Box(modifier = Modifier.fillMaxSize()) {
            if (revealedParent != null) {
                PredictiveBackUnderlay(
                    destination = revealedParent,
                    content = movables.getValue(revealedParent),
                )
            }
            PredictiveBackDismissBox(
                enabled = enabled,
                resetKey = destination,
                modifier = Modifier.zIndex(1f),
                onDismiss = {
                    snapTransition = true
                    scrubbing = false
                    onNavigateUp()
                },
                onScrubbing = { scrubbing = it },
            ) {
                val snap = snapTransition
                AnimatedContent(
                    modifier = Modifier.fillMaxSize(),
                    targetState = destination,
                    contentAlignment = Alignment.TopCenter,
                    transitionSpec = {
                        destinationChangeTransform(
                            initial = initialState,
                            target = targetState,
                            snap = snap,
                        )
                    },
                    label = "galleryDestination",
                ) { animatedDest ->
                    movables.getValue(animatedDest)(animatedDest == destination)
                }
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

@Composable
private fun rememberDestinationMovables(
    destinations: List<GalleryDestination>,
    content: @Composable (GalleryDestination, Boolean) -> Unit,
): Map<GalleryDestination, @Composable (Boolean) -> Unit> {
    val latest = rememberUpdatedState(content)
    val movables = HashMap<GalleryDestination, @Composable (Boolean) -> Unit>(destinations.size)
    destinations.distinct().forEach { dest ->
        key(dest) {
            movables[dest] = remember(dest) {
                movableContentOf { interactive: Boolean ->
                    latest.value(dest, interactive)
                }
            }
        }
    }
    return movables
}

private fun destinationChangeTransform(
    initial: GalleryDestination,
    target: GalleryDestination,
    snap: Boolean,
): ContentTransform {
    if (snap) return noDestinationTransform()
    val enterSearch = target == GalleryDestination.Search && initial != GalleryDestination.Search
    val leaveSearch = initial == GalleryDestination.Search && target != GalleryDestination.Search
    val primaryCrossfade = initial.isPrimaryTab() && target.isPrimaryTab()
    val fade = tween<Float>(DESTINATION_FADE_MS)
    val searchMove = tween<IntSize>(SEARCH_TRANSITION_MS)
    val searchFade = tween<Float>(SEARCH_TRANSITION_MS)
    return when {
        enterSearch -> {
            (fadeIn(searchFade) + expandVertically(searchMove, expandFrom = Alignment.Top))
                .togetherWith(ExitTransition.None)
        }
        leaveSearch -> {
            fadeIn(searchFade).togetherWith(
                fadeOut(searchFade) + shrinkVertically(searchMove, shrinkTowards = Alignment.Top),
            )
        }
        primaryCrossfade -> fadeIn(fade).togetherWith(fadeOut(fade))
        else -> noDestinationTransform()
    }
}

private fun noDestinationTransform(): ContentTransform = ContentTransform(
    targetContentEnter = EnterTransition.None,
    initialContentExit = ExitTransition.None,
    sizeTransform = null,
)

private const val SEARCH_TRANSITION_MS = 220
private const val DESTINATION_FADE_MS = 150

@Composable
private fun PredictiveBackUnderlay(
    destination: GalleryDestination,
    content: @Composable (Boolean) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(0f)
            .pointerInput(destination) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        content(false)
    }
}
