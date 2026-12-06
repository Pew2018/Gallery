package org.fossify.gallery.next.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot

/**
 * Scale for a hierarchical layer being predictively dismissed (progress 0..1).
 * Matches Material 3 HorizontalSharedAxisNavigationTransitions
 * (ScaleProgressMultiplier = 0.15).
 */
fun predictiveDismissScale(progress: Float): Float =
    1f - 0.15f * progress.coerceIn(0f, 1f)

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
 * Gesture commit keeps the scaled card opaque and snaps the destination.
 * Fading the whole page to 0 ghosts folder thumbnails over the album grid.
 */
internal const val PREDICTIVE_COMMIT_FADES_FOREGROUND = false

/**
 * One-shot fade and short rise used when an overlay first appears.
 * The layer is removed after the motion so it does not stay on the grid.
 */
@Composable
fun Modifier.shellEnter(): Modifier {
    val progress = remember { Animatable(0f) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = shellTween())
        finished = true
    }
    if (finished) return this
    val shiftPx = with(LocalDensity.current) { 16.dp.toPx() }
    return graphicsLayer {
        val t = progress.value
        alpha = t
        translationY = (1f - t) * shiftPx
    }
}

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

private fun Modifier.predictiveDismissDraw(
    progress: Animatable<Float, AnimationVector1D>,
    alpha: Animatable<Float, AnimationVector1D>,
    fromRightEdge: () -> Boolean,
): Modifier = graphicsLayer {
    this.alpha = alpha.value
    applyPredictiveDismiss(progress.value, fromRightEdge())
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
    /**
     * Button back (no gesture samples) fades the layer before [onDismiss].
     * Leave false on thumbnail grids: a fresh graphics layer can blank them,
     * and D018 snaps button back immediately instead.
     * Gesture commits settle scale then snap; they do not fade the card.
     */
    fadeButtonBack: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val progress = remember(resetKey) { Animatable(0f) }
    val dismissAlpha = remember(resetKey) { Animatable(1f) }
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
            var gestured = false
            events.collect { event ->
                gestured = true
                fromRightEdge = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                val next = event.progress.coerceIn(0f, 1f)
                progress.snapTo(next)
                setScrubbing(next > 0.001f)
            }
            if (gestured) {
                if (progress.value < 1f) {
                    progress.animateTo(1f, animationSpec = PredictiveBackSettle)
                }
                // Reveal the parent in the margins around the 85% card, then snap.
                // Do not fade the card translucent — that ghosts chrome through thumbnails.
            } else if (fadeButtonBack) {
                setScrubbing(true)
                dismissAlpha.animateTo(0f, animationSpec = shellTween())
            }
            // Button back (no gesture samples): snap immediately. An invisible
            // progress settle never draws because the graphics layer is off.
            settled = true
            onDismiss()
        } catch (e: CancellationException) {
            scope.launch {
                coroutineScope {
                    launch { progress.animateTo(0f, animationSpec = PredictiveBackSettle) }
                    launch { dismissAlpha.animateTo(1f, animationSpec = PredictiveBackSettle) }
                }
                setScrubbing(false)
            }
            throw e
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (scrubbing || fadeButtonBack || settled) {
                    // Keep the layer through settle. Dropping it when scrubbing
                    // flips false remeasures the grid at full width for one frame
                    // before onDismiss removes this box.
                    Modifier.predictiveDismissDraw(progress, dismissAlpha) { fromRightEdge }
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
/**
 * Foreground dismiss layer stays up only while it is not the same page as the
 * underlay. After a predictive commit, [destination] becomes the revealed parent;
 * drawing both would stack two grids for a frame.
 */
internal fun shouldComposeDismissForeground(
    destination: GalleryDestination,
    revealedParent: GalleryDestination?,
): Boolean = revealedParent == null || revealedParent != destination

@Composable
fun PredictiveBackDestinationLayers(
    destination: GalleryDestination,
    history: List<GalleryDestination>,
    enabled: Boolean,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    navOrder: List<HomeNavSlot> = DEFAULT_NAV_SLOTS,
    bottomBar: (@Composable (chromeDestination: GalleryDestination) -> Unit)? = null,
    content: @Composable (destination: GalleryDestination, interactive: Boolean) -> Unit,
) {
    var scrubbing by remember { mutableStateOf(false) }
    // Ref, not state: clearing must not recompose AnimatedContent into a second
    // Hierarchical crossfade after the snap was already consumed.
    val pendingSnap = remember { booleanArrayOf(false) }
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
    }
    val chromeDestination = if (scrubbing && parent != null) parent else destination
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The page we just left is still in AnimatedContent for this frame. Skip the
    // underlay until that handoff finishes so the same movable is not composed twice.
    val leaving = recentDestinations.firstOrNull()?.takeIf { it != destination }
    val revealedParent = underlayParent?.takeIf { scrubbing || it != leaving }
    val composeForeground = shouldComposeDismissForeground(destination, revealedParent)

    val body = @Composable {
        Box(modifier = Modifier.fillMaxSize()) {
            if (revealedParent != null) {
                PredictiveBackUnderlay(
                    destination = revealedParent,
                    content = movables.getValue(revealedParent),
                )
            }
            if (composeForeground) {
                PredictiveBackDismissBox(
                    enabled = enabled,
                    resetKey = destination,
                    modifier = Modifier.zIndex(1f),
                    onDismiss = {
                        // Gesture settle left an opaque scaled card; snap so the
                        // underlay is not crossfaded onto itself.
                        pendingSnap[0] = true
                        scrubbing = false
                        onNavigateUp()
                    },
                    onScrubbing = { scrubbing = it },
                ) {
                    AnimatedContent(
                        modifier = Modifier.fillMaxSize(),
                        targetState = destination,
                        contentAlignment = Alignment.TopCenter,
                        transitionSpec = {
                            val snap = pendingSnap[0]
                            pendingSnap[0] = false
                            destinationChangeTransform(
                                initial = initialState,
                                target = targetState,
                                snap = snap,
                                navOrder = navOrder,
                                rtl = rtl,
                            )
                        },
                        label = "galleryDestination",
                    ) { animatedDest ->
                        movables.getValue(animatedDest)(animatedDest == destination)
                    }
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
