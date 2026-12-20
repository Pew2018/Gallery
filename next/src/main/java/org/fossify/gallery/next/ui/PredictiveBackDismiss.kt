package org.fossify.gallery.next.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/**
 * Bridge between the toolbar up arrow and the predictive-dismiss card.
 * The box binds the request while it is composed; the arrow calls [dismiss].
 */
class HierarchicalDismissController {
    private var request: (() -> Unit)? = null

    internal fun bind(block: (() -> Unit)?) {
        request = block
    }

    /** Returns false when the card is not composed, so callers can fall back. */
    fun dismiss(): Boolean {
        val block = request ?: return false
        block()
        return true
    }
}

/** Non-null only on destinations whose up arrow should play the card exit. */
val LocalHierarchicalDismissController =
    staticCompositionLocalOf<HierarchicalDismissController?> { null }

/**
 * Scale for a hierarchical layer being predictively dismissed (progress 0..1).
 * Matches the platform predictive-back surface (90% at full progress, D026).
 * Material 3's in-app shared-axis uses 0.15, but Google Photos' album exit is
 * the system 90% card; the smaller scale made our card look like it shrank too
 * far next to the reference recording.
 */
fun predictiveDismissScale(progress: Float): Float =
    1f - 0.10f * progress.coerceIn(0f, 1f)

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

/**
 * How far a bottom-bar sibling slides while the edge gesture scrubs.
 * Both pages travel a full width in the same direction. [exitSign] is +1 when
 * this page leaves toward +X. The page underneath uses [siblingUnderlayTranslationX].
 */
fun siblingTabTranslationX(progress: Float, widthPx: Float, exitSign: Int): Float {
    val dir = if (exitSign < 0) -1f else 1f
    return dir * widthPx * progress.coerceIn(0f, 1f)
}

/**
 * Translation of the page revealed under a sibling. At progress 0 it sits one
 * full width offscreen; at progress 1 it has arrived. Same direction as the page leaving.
 */
fun siblingUnderlayTranslationX(progress: Float, widthPx: Float, exitSign: Int): Float {
    val dir = if (exitSign < 0) -1f else 1f
    return dir * widthPx * (progress.coerceIn(0f, 1f) - 1f)
}

/** Sibling pages stay opaque. A fade on top of the slide reads as a second animation. */
fun siblingTabAlpha(@Suppress("UNUSED_PARAMETER") progress: Float): Float = 1f

/**
 * Card is a modal sheet (search, editor, lock). It may fade on commit.
 * SiblingSlide is two bottom-bar items on one level.
 * ActivityShift is the opaque hierarchical card: folders. Travel 0 is full bleed,
 * 1 is the preview, 2 is off screen.
 */
enum class BackDismissStyle { Card, SiblingSlide, ActivityShift }

/**
 * Scrim over the page behind the card. Google Photos dims the parent by a few
 * percent while the card is lifted; the scrim must fade with the card so the
 * last frame does not pop from dimmed to bright.
 */
internal fun predictiveScrimAlpha(progress: Float, cardAlpha: Float): Float =
    0.08f * progress.coerceIn(0f, 1f) * cardAlpha.coerceIn(0f, 1f)

private val PredictiveBackSettle = tween<Float>(durationMillis = 160, easing = LinearOutSlowInEasing)

/** Card fade after the settle; Google Photos takes about 180 ms. */
private val PredictiveBackFade = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)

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
 * The card stays fully opaque while the finger moves: a translucent layer
 * washes every thumbnail gray. The fade happens only on commit.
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
    touchY: () -> Float,
    verticalLock: () -> Float,
    style: BackDismissStyle,
    siblingExitSign: () -> Int,
    layoutSign: () -> Int,
): Modifier = graphicsLayer {
    when (style) {
        BackDismissStyle.SiblingSlide -> {
            val p = progress.value
            this.alpha = alpha.value * siblingTabAlpha(p)
            translationX = siblingTabTranslationX(p, size.width, siblingExitSign())
        }
        BackDismissStyle.ActivityShift -> applyActivityShiftFrame(
            travel = progress.value,
            exitSign = hierarchicalExitSign(layoutSign()),
            touchY = touchY(),
            verticalLock = verticalLock(),
        )
        BackDismissStyle.Card -> {
            this.alpha = alpha.value
            applyPredictiveDismiss(progress.value, fromRightEdge())
        }
    }
}

/**
 * One card pose for the finger, the toolbar, and the enter.
 * Travel 0 is full bleed, 1 is the platform preview, 2 is off screen.
 * The exit direction comes from [exitSign] alone: both edges and the toolbar
 * play the same reverse of the enter, the way the system activity card does.
 * The surface stays opaque; [hierarchicalAlpha] does not follow the old fade.
 */
internal fun GraphicsLayerScope.applyActivityShiftFrame(
    travel: Float,
    exitSign: Int,
    touchY: Float = Float.NaN,
    /** Progress at which vertical drift froze. NaN while the finger still owns it. */
    verticalLock: Float = Float.NaN,
) {
    val t = travel.coerceIn(0f, HIERARCHICAL_TRAVEL_END)
    this.alpha = hierarchicalAlpha(t)
    val scale = hierarchicalScale(t)
    scaleX = scale
    scaleY = scale
    val marginPx = 8.dp.toPx()
    translationX = hierarchicalTranslationX(
        t = t,
        widthPx = size.width,
        towardNegativeX = exitSign < 0,
        eightDpPx = marginPx,
        marginPx = HIERARCHICAL_LEAVE_MARGIN_DP.dp.toPx(),
    )
    val yProgress = if (verticalLock.isNaN()) hierarchicalPeek(t) else verticalLock.coerceIn(0f, 1f)
    translationY = predictiveSurfaceTranslationY(touchY, size.height, marginPx) * yProgress
    val radius = hierarchicalCornerDp(t)
    if (radius > 0.5f) {
        shape = RoundedCornerShape(radius.dp)
        clip = true
    } else {
        clip = false
        shape = RoundedCornerShape(0.dp)
    }
    shadowElevation = 8.dp.toPx() * hierarchicalEdge(t)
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
    shadowElevation = 8.dp.toPx() * p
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
 *
 * [controller] lets the toolbar up arrow drive the same card exit as the
 * gesture. Without it the arrow would call the destination callback directly
 * and the page would swap in one frame.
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
     * Leave false on hierarchical cards: those travel off screen instead of fading.
     * Also leave false on thumbnail grids, where a fresh graphics layer can blank them.
     */
    fadeButtonBack: Boolean = false,
    controller: HierarchicalDismissController? = null,
    /**
     * Bottom-bar siblings slide a full width together. Folders use one opaque
     * card for the finger, the toolbar, and the enter.
     * Search and modal sheets keep [BackDismissStyle.Card].
     */
    style: BackDismissStyle = BackDismissStyle.Card,
    siblingExitSign: Int = 1,
    /** +1 when the page entered from +X. Right-edge back flips the close. */
    layoutSign: Int = 1,
    onFromRightEdge: (Boolean) -> Unit = {},
    /** Finger Y in screen px, for the vertical drift of an activity-shift seek. */
    onTouchY: (Float) -> Unit = {},
    /**
     * Progress frozen for the vertical drift once the finger lifts.
     * NaN while the finger is still down.
     */
    onVerticalLock: (Float) -> Unit = {},
    /**
     * False when the caller draws [BackDismissStyle.ActivityShift] itself, so the
     * open animation and the gesture do not each apply the translation.
     */
    drawTransform: Boolean = true,
    /**
     * Shared with the caller when the enter has to start at [HIERARCHICAL_TRAVEL_END].
     * Null keeps a private clock (sheets, editor, settings home).
     */
    sharedProgress: Animatable<Float, AnimationVector1D>? = null,
    /**
     * Start value of the private clock. Hierarchical enter passes
     * [HIERARCHICAL_TRAVEL_END] so the card begins off screen. Ignored when
     * [sharedProgress] is set.
     */
    initialTravel: Float = 0f,
    /** Fade clock for a caller that draws [BackDismissStyle.Card] itself. */
    sharedAlpha: Animatable<Float, AnimationVector1D>? = null,
    /** True from the start of the back callback until it returns, so disabling the handler cannot cancel the commit. */
    onOwnsBack: (Boolean) -> Unit = {},
    /**
     * Draw the card surface here. The gallery passes false because its pages
     * already paint surface inside the movable wrapper; a full-screen surface
     * here would cover the bottom bar on primary pages.
     */
    surfaceBackground: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val ownedProgress = remember(resetKey) { Animatable(initialTravel) }
    val progress = sharedProgress ?: ownedProgress
    val ownedAlpha = remember(resetKey) { Animatable(1f) }
    val dismissAlpha = sharedAlpha ?: ownedAlpha
    var fromRightEdge by remember(resetKey) { mutableStateOf(false) }
    var touchY by remember(resetKey) { mutableFloatStateOf(Float.NaN) }
    var verticalLock by remember(resetKey) { mutableFloatStateOf(Float.NaN) }
    var scrubbing by remember(resetKey) { mutableStateOf(false) }
    var settled by remember(resetKey) { mutableStateOf(false) }
    var dismissing by remember(resetKey) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun setScrubbing(next: Boolean) {
        if (scrubbing == next) return
        scrubbing = next
        onScrubbing(next)
    }

    fun publishVerticalLock(next: Float) {
        verticalLock = next
        onVerticalLock(next)
    }

    // Enter plays travel 2 → 0. A finger snapTo cancels this and the effect does
    // not restart, so the gesture keeps the clock.
    LaunchedEffect(resetKey) {
        if (style != BackDismissStyle.ActivityShift) return@LaunchedEffect
        if (progress.value <= 0.001f) return@LaunchedEffect
        progress.animateTo(0f, HierarchicalTravelSpec)
    }

    suspend fun commitDismiss() {
        if (settled || dismissing) return
        dismissing = true
        setScrubbing(true)
        try {
            if (style == BackDismissStyle.ActivityShift) {
                // Hold the vertical drift, then slide the opaque card off screen.
                // The same spring as the enter, over the same distance, so back is
                // the exact reverse of forward instead of a second hand-tuned ramp.
                val released = progress.value
                publishVerticalLock(released.coerceIn(0f, 1f))
                progress.animateTo(HIERARCHICAL_TRAVEL_END, HierarchicalTravelSpec)
            } else {
                if (progress.value < 1f) {
                    progress.animateTo(1f, animationSpec = PredictiveBackSettle)
                }
                if (style == BackDismissStyle.Card && controller != null) {
                    dismissAlpha.animateTo(0f, animationSpec = PredictiveBackFade)
                }
            }
            settled = true
            onDismiss()
        } finally {
            dismissing = false
        }
    }

    DisposableEffect(controller, resetKey) {
        controller?.bind { scope.launch { commitDismiss() } }
        onDispose { controller?.bind(null) }
    }

    PredictiveBackHandler(enabled = enabled && !settled) { events: Flow<BackEventCompat> ->
        onOwnsBack(true)
        try {
            publishVerticalLock(Float.NaN)
            var gestured = false
            events.collect { event ->
                gestured = true
                val edge = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                if (fromRightEdge != edge) {
                    fromRightEdge = edge
                    onFromRightEdge(edge)
                }
                touchY = event.touchY
                onTouchY(event.touchY)
                val next = event.progress.coerceIn(0f, 1f)
                // snapTo, not animateTo. The next sample arrives before a spring
                // frame, so a chase stays at 0 and the page ignores the finger.
                // Sibling pages travel a full width; they have to match this sample.
                progress.snapTo(next)
                dismissAlpha.snapTo(1f)
                setScrubbing(next > 0.001f)
            }
            if (gestured) {
                commitDismiss()
            } else if (fadeButtonBack) {
                setScrubbing(true)
                dismissAlpha.animateTo(0f, animationSpec = shellTween())
                settled = true
                onDismiss()
            } else {
                // Button back without gesture samples: play the same card from 0.
                commitDismiss()
            }
        } catch (e: CancellationException) {
            // A commit already changed the page. Reversing the slide here is a second animation.
            if (!settled) {
                publishVerticalLock(Float.NaN)
                val restore = if (style == BackDismissStyle.ActivityShift) {
                    // Same spring back to full bleed: a cancelled gesture and an
                    // enter are the same move, so they share one spec.
                    HierarchicalTravelSpec
                } else {
                    PredictiveBackSettle
                }
                scope.launch {
                    coroutineScope {
                        launch { progress.animateTo(0f, animationSpec = restore) }
                        launch { dismissAlpha.animateTo(1f, animationSpec = restore) }
                    }
                    setScrubbing(false)
                }
            }
            throw e
        } finally {
            onOwnsBack(false)
        }
    }

    val active = scrubbing || fadeButtonBack || settled || dismissing
    // A second press inside the exit flight used to reach the dispatcher after this page
    // had already left, and the only handler left was the activity's, which finishes.
    // Swallow presses for the length of the exit; the next one lands on the revealed page.
    BackHandler(enabled = dismissing) { }
    val scrimPage = style == BackDismissStyle.ActivityShift ||
        (style == BackDismissStyle.Card && controller != null)
    Box(modifier = modifier.fillMaxSize()) {
        // Outside the scaled card, so the dimming stays on the parent. Alpha is
        // read in draw; composing it from progress would rebuild the page per sample.
        if (scrimPage) {
            val scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (style == BackDismissStyle.ActivityShift) {
                            hierarchicalScrim(progress.value)
                        } else {
                            predictiveScrimAlpha(progress.value, dismissAlpha.value)
                        }
                    }
                    .background(scrimColor),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    // Activity pages keep the layer up so the first finger sample
                    // draws on this frame. Adding it only after scrubbing recomposes
                    // pops the card in at whatever progress has already arrived.
                    if (drawTransform && (active || style == BackDismissStyle.ActivityShift)) {
                        // Keep the layer through settle. Dropping it when scrubbing
                        // flips false remeasures the grid at full width for one frame
                        // before onDismiss removes this box.
                        Modifier.predictiveDismissDraw(
                            progress,
                            dismissAlpha,
                            { fromRightEdge },
                            { touchY },
                            { verticalLock },
                            style,
                            { siblingExitSign },
                            { layoutSign },
                        )
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (surfaceBackground) {
                        Modifier.background(MaterialTheme.colorScheme.surface)
                    } else {
                        Modifier
                    },
                ),
            content = content,
        )
    }
}

/**
 * Keeps the navigate-up destination composed underneath the current one while
 * a predictive back gesture scrubs and settles, so the reveal is real UI rather
 * than a black/empty window.
 *
 * The bottom bar is drawn between the parent and the card: it belongs to the
 * parent, so the card covers it and the bar is revealed as the card shrinks.
 * Underlay is non-interactive.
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

/**
 * True when [animated] must not be drawn.
 * A snap handoff still has the page that just slid away, and a finished exit
 * is removed only after one frame without its fade/slide layer (D033).
 */
internal fun hideDepartingDestination(
    animated: GalleryDestination,
    snapFrom: GalleryDestination?,
    snapTo: GalleryDestination?,
    current: GalleryDestination,
    exitState: EnterExitState,
): Boolean = (snapFrom == animated && snapTo == current) || exitState == EnterExitState.PostExit

/**
 * Folders are the in-app card: the parent grid stays composed underneath, and the
 * card travels from off screen to full bleed on one clock (D039).
 * The config list, the editor, and search are their own activities and finish with
 * the system predictive-back animation. The photo grid is a bottom-bar sibling and
 * slides with the other tabs.
 */
internal fun GalleryDestination.usesCardExit(
    @Suppress("UNUSED_PARAMETER") history: List<GalleryDestination> = emptyList(),
): Boolean = this is GalleryDestination.Folder

@Composable
fun PredictiveBackDestinationLayers(
    destination: GalleryDestination,
    history: List<GalleryDestination>,
    enabled: Boolean,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    navOrder: List<HomeNavSlot> = DEFAULT_NAV_SLOTS,
    /**
     * Page the leftmost slot shows. Photos passes the browsed config, so the
     * gesture reveals that grid instead of the config list.
     */
    home: GalleryDestination = leftmostTab(navOrder),
    /** Bottom-bar item that opened this branch, used when [history] is empty. */
    hostTab: GalleryDestination? = null,
    bottomBar: (@Composable (chromeDestination: GalleryDestination) -> Unit)? = null,
    content: @Composable (destination: GalleryDestination, interactive: Boolean) -> Unit,
) {
    var scrubbing by remember { mutableStateOf(false) }
    // Keep the back callback until its lambda returns. Dropping `enabled` on the
    // leftmost page in the middle of commit cancels the gesture and lets the
    // platform draw its own arrow on top of the slide.
    var ownsBack by remember { mutableStateOf(false) }
    // Latched for the whole AnimatedContent segment. A one-shot boolean is cleared
    // on the first transitionSpec call, and the following recomposition then plays
    // the shared-axis slide a second time.
    val snapEnds = remember { arrayOfNulls<GalleryDestination>(2) }
    var recentDestinations by remember { mutableStateOf(listOf(destination)) }
    var previousDestination by remember { mutableStateOf(destination) }
    val parent = remember(destination, history, navOrder, hostTab, home) {
        resolveNavigateUp(destination, history, navOrder, hostTab, home)?.first
    }
    val cardExit = destination.usesCardExit(history)
    val openedForward = previousDestination != destination && cardExit && parent == previousDestination
    val siblingProgress = remember(destination) {
        Animatable(if (openedForward) HIERARCHICAL_TRAVEL_END else 0f)
    }
    // The leftmost tab is the only page with no parent: system back leaves the app.
    // Every other page, including a non-leftmost tab, keeps its back target underneath
    // so the edge gesture reveals that page instead of the home screen.
    val underlayParent = parent
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val siblingParent = parent?.takeIf {
        destination.isBarSibling(history) && it.isBarSibling(emptyList())
    }
    val dismissStyle = when {
        siblingParent != null -> BackDismissStyle.SiblingSlide
        cardExit -> BackDismissStyle.ActivityShift
        else -> BackDismissStyle.Card
    }
    val siblingExit = if (siblingParent != null) {
        siblingTabExitSign(destination, siblingParent, navOrder, rtl)
    } else {
        1
    }
    // How the bar sits relative to pages. When it is in flow, each non-card page reserves
    // the measured bar height below itself so the bar can never paint over or steal touches
    // from grid content, albums or the right-edge scrubber. Folder cards stay full-screen
    // and cover the bar; their parent underlay keeps the same reserved strip so opening a
    // card does not reflow the grid behind it.
    val barPlacement = galleryBottomBarPlacement(
        style = LocalThemeStyle.current,
        floatingBottomBar = LocalFloatingBottomBar.current,
    )
    val barOverlaysContent = barPlacement == BottomBarPlacement.Overlay
    // Reset the measured height when the bar changes placement so a floating capsule's
    // height is never reused as a docked strip (or the other way round).
    var navHeight by remember(barPlacement) { mutableStateOf(0.dp) }
    val movableKeys = (
        listOf(destination) +
            listOfNotNull(underlayParent) +
            recentDestinations
        ).distinct()
    val movables = rememberDestinationMovables(
        destinations = movableKeys,
        bottomInset = if (barOverlaysContent) 0.dp else navHeight,
        content = content,
    )
    SideEffect {
        val nextRecent = (listOf(destination) + recentDestinations).distinct().take(4)
        if (nextRecent != recentDestinations) recentDestinations = nextRecent
        if (previousDestination != destination) previousDestination = destination
    }
    // The latch only covers the segment that ends on its target. Once the user moves
    // anywhere else it must go, otherwise the next A→B transition (e.g. back to the
    // leftmost tab after visiting another tab) would snap with no animation at all.
    SideEffect {
        val latchedFrom = snapEnds[0]
        if (latchedFrom != null && destination != snapEnds[1]) {
            snapEnds[0] = null
            snapEnds[1] = null
        }
    }
    // Card pages reveal the parent's bar. Sibling tabs keep the leaving page's
    // icon until the gesture commits, then the new destination selects itself.
    // For a sibling-slide back, switch the bar's selection to the revealed tab
    // as soon as the gesture starts so the capsule morphs in sync with the page
    // instead of popping after the page has landed (D031).
    val chromeDestination = if (cardExit && parent != null) {
        parent
    } else if (scrubbing && siblingParent != null) {
        siblingParent
    } else {
        destination
    }
    // Sibling handoff still skips the underlay while AnimatedContent holds that
    // page. A hierarchical card keeps its parent underneath for the whole visit;
    // the content lambda below does not compose that same movable.
    val leaving = recentDestinations.firstOrNull()?.takeIf { it != destination }
    val revealedParent = underlayParent?.takeIf {
        dismissStyle == BackDismissStyle.ActivityShift || scrubbing || it != leaving
    }
    val composeForeground = shouldComposeDismissForeground(destination, revealedParent)
    val dismissController = remember { HierarchicalDismissController() }
    val density = LocalDensity.current

    CompositionLocalProvider(
        LocalHierarchicalDismissController provides dismissController.takeIf { cardExit },
        // Overlay clearance only: grids add it to contentPadding so media can draw
        // under a floating pill. Docked pages already end above the bar, so this stays
        // zero and must not be added a second time inside the page.
        LocalFloatingNavBottomInset provides if (barOverlaysContent) navHeight else 0.dp,
    ) {
        // The status-bar band above this padded box shows this frame colour. M2 pages
        // use the MD2 top-bar surface there so the strip matches the white (light) /
        // #121212 (dark) top bar instead of the #FAFAFA page background.
        val frameColor = if (LocalThemeStyle.current == ThemeStyle.Material2) {
            LocalM2Roles.current.topBar
        } else {
            MaterialTheme.colorScheme.surface
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                // Paint the full window (status + gesture bands) so transparent
                // system bars never show the platform dark windowBackground.
                .background(frameColor)
                // Replaces the top inset the old Scaffold used to provide; the
                // bottom is either a floating overlay or a reserved strip inside
                // each movable page, read through LocalFloatingNavBottomInset.
                .statusBarsPadding()
                .clipToBounds(),
        ) {
            val nav: @Composable BoxScope.() -> Unit = {
                val bar = bottomBar
                if (bar != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            // Card pages draw the bar between parent and card, so
                            // the card covers it. Every other page keeps it on top,
                            // which also avoids a first-frame flash before navHeight
                            // is measured.
                            .zIndex(if (cardExit) 0f else 2f)
                            .onSizeChanged { navHeight = with(density) { it.height.toDp() } }
                            .then(if (cardExit) Modifier.consumePointerEvents() else Modifier),
                    ) {
                        bar(chromeDestination)
                    }
                }
            }
            if (revealedParent != null) {
                val underlay = revealedParent
                PredictiveBackUnderlay(
                    destination = underlay,
                    // Sibling pages keep the revealed page composed underneath an opaque
                    // page; it must not take taps until the gesture actually reveals it.
                    blockTouches = cardExit || scrubbing || destination.isBarSibling(history),
                    modifier = if (dismissStyle == BackDismissStyle.SiblingSlide) {
                        Modifier.graphicsLayer {
                            translationX = siblingUnderlayTranslationX(
                                siblingProgress.value,
                                size.width,
                                siblingExit,
                            )
                        }
                    } else {
                        Modifier
                    },
                    content = { interactive ->
                        // A revealed parent can be dropped from `movables` in the same frame
                        // the gesture starts (a delete took its folder away). getValue would
                        // throw from composition, which is a process kill, not a frame.
                        movables[underlay]?.invoke(interactive)
                    },
                )
            }
            // One slot for the bar; zIndex decides whether the card covers it
            // (card pages) or it floats above the page (everything else). Keeping
            // one slot avoids recreating the bar when a folder opens/closes.
            nav()
            if (composeForeground) {
                PredictiveBackDismissBox(
                    enabled = enabled || ownsBack,
                    resetKey = destination,
                    modifier = Modifier.zIndex(1f),
                    controller = dismissController.takeIf { cardExit },
                    surfaceBackground = false,
                    style = dismissStyle,
                    siblingExitSign = siblingExit,
                    layoutSign = slideSignForLayout(1, rtl),
                    sharedProgress = siblingProgress,
                    onOwnsBack = { ownsBack = it },
                    onDismiss = {
                        // Snap this segment only. Later recompositions of the same
                        // segment must keep returning snap, or the shared axis starts.
                        snapEnds[0] = destination
                        snapEnds[1] = parent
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
                            val snap = snapEnds[0] == initialState && snapEnds[1] == targetState
                            if (!snap) {
                                snapEnds[0] = null
                                snapEnds[1] = null
                            }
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
                        // D033: the frame that drops the fade/slide layer, and the
                        // snap handoff, both paint this page opaque at the origin.
                        val hideDeparting = hideDepartingDestination(
                            animated = animatedDest,
                            snapFrom = snapEnds[0],
                            snapTo = snapEnds[1],
                            current = destination,
                            exitState = transition.currentState,
                        )
                        // The underlay owns this page. Composing the movable here as well
                        // would pull it out of the parent layer for a frame.
                        val ownedByUnderlay = revealedParent != null && animatedDest == revealedParent
                        if (!hideDeparting && !ownedByUnderlay) {
                            movables[animatedDest]?.invoke(animatedDest == destination)
                        }
                    }
                }
            }
        }
    }
}

/** Consume taps on the bar while an opaque folder card is in front of it. */
private fun Modifier.consumePointerEvents(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        }
    }
}

@Composable
private fun rememberDestinationMovables(
    destinations: List<GalleryDestination>,
    bottomInset: Dp,
    content: @Composable (GalleryDestination, Boolean) -> Unit,
): Map<GalleryDestination, @Composable (Boolean) -> Unit> {
    val latest = rememberUpdatedState(content)
    // Read at composition time inside each movable: the bar height arrives after its
    // first measure and must resize the already-remembered page wrapper in place.
    val latestInset = rememberUpdatedState(bottomInset)
    val movables = HashMap<GalleryDestination, @Composable (Boolean) -> Unit>(destinations.size)
    destinations.distinct().forEach { dest ->
        key(dest) {
            movables[dest] = remember(dest) {
                // Full-bleed for folder cards and overlay bars. A docked bar gives the
                // page itself a shorter bottom edge, so every child (grid, scrubber,
                // album lists, empty states) is clipped above the bar by layout instead
                // of scrolling underneath it.
                val cardPage = dest.usesCardExit()
                movableContentOf { interactive: Boolean ->
                    val reserve = if (cardPage) 0.dp else latestInset.value
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = reserve)
                            .background(MaterialTheme.colorScheme.surface),
                    ) {
                        latest.value(dest, interactive)
                    }
                }
            }
        }
    }
    return movables
}

@Composable
private fun PredictiveBackUnderlay(
    destination: GalleryDestination,
    blockTouches: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(0f)
            .then(
                if (blockTouches) {
                    Modifier.pointerInput(destination) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content(false)
    }
}
