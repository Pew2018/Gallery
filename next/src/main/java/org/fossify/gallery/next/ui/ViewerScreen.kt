package org.fossify.gallery.next.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.WindowManager
import android.widget.ImageView
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.caverock.androidsvg.SVG
import com.github.penfeizhou.animation.apng.APNGDrawable
import com.github.penfeizhou.animation.avif.AVIFDrawable
import com.github.penfeizhou.animation.webp.WebPDrawable
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.fossify.gallery.next.R
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.viewer.DETAILS_SHEET_HALF
import org.fossify.gallery.next.viewer.DETAILS_SHEET_SETTLE_MS
import org.fossify.gallery.next.viewer.DecodeKind
import org.fossify.gallery.next.viewer.MediaDetails
import org.fossify.gallery.next.viewer.ViewerOffset
import org.fossify.gallery.next.viewer.ViewerPose
import org.fossify.gallery.next.viewer.ViewerSession
import org.fossify.gallery.next.viewer.ViewerViewModel
import org.fossify.gallery.next.viewer.SlideshowAnimation
import org.fossify.gallery.next.viewer.VIDEO_SPEED_CHOICES
import org.fossify.gallery.next.viewer.applyCutoutPreference
import org.fossify.gallery.next.viewer.beginHold2x
import org.fossify.gallery.next.viewer.CELL_CORNER_DP
import org.fossify.gallery.next.viewer.ZOOM_ANIM_MS
import org.fossify.gallery.next.viewer.ZOOM_SETTLE_SCALE
import org.fossify.gallery.next.viewer.DISMISS_FAST_VELOCITY_DP
import org.fossify.gallery.next.viewer.DISMISS_RANGE_DP
import org.fossify.gallery.next.viewer.DISMISS_SETTLE_MS
import org.fossify.gallery.next.viewer.DismissDrag
import org.fossify.gallery.next.viewer.PAN_CLAMP_MS
import org.fossify.gallery.next.viewer.ViewerGestureMode
import org.fossify.gallery.next.viewer.ViewerRect
import org.fossify.gallery.next.viewer.ViewerReleaseAction
import org.fossify.gallery.next.viewer.ZoomRelease
import org.fossify.gallery.next.viewer.centeredFitRect
import org.fossify.gallery.next.viewer.chromeAlphaForPagerOffset
import org.fossify.gallery.next.viewer.clampPanOffset
import org.fossify.gallery.next.viewer.classifyViewerGesture
import org.fossify.gallery.next.viewer.classifyViewerRelease
import org.fossify.gallery.next.viewer.classifyZoomRelease
import org.fossify.gallery.next.viewer.computeOneToOneScale
import org.fossify.gallery.next.viewer.decelerate
import org.fossify.gallery.next.viewer.accelerateDecelerate
import org.fossify.gallery.next.viewer.PROGRAMMATIC_PAGE_MS
import org.fossify.gallery.next.viewer.KEN_BURNS_MS
import org.fossify.gallery.next.viewer.kenBurnsScale
import org.fossify.gallery.next.viewer.kenBurnsPivot
import org.fossify.gallery.next.viewer.decodeKindFor
import org.fossify.gallery.next.viewer.dismissPose
import org.fossify.gallery.next.viewer.dismissProgress
import org.fossify.gallery.next.viewer.dismissProgressVelocity
import org.fossify.gallery.next.viewer.doubleTapTargetScale
import org.fossify.gallery.next.viewer.flightRect as morphFlightRect
import org.fossify.gallery.next.viewer.flingDistancePx
import org.fossify.gallery.next.viewer.flingDurationMs
import org.fossify.gallery.next.viewer.lerpUnit
import org.fossify.gallery.next.viewer.lerpRect
import org.fossify.gallery.next.viewer.neighborPageAlpha
import org.fossify.gallery.next.viewer.endHold2x
import org.fossify.gallery.next.viewer.heroStartRect
import org.fossify.gallery.next.viewer.holdPlaybackSpeed
import org.fossify.gallery.next.viewer.loadMediaDetails
import org.fossify.gallery.next.viewer.offsetAfterZoomAbout
import org.fossify.gallery.next.viewer.onScreenRect
import org.fossify.gallery.next.viewer.pinchDismissChrome
import org.fossify.gallery.next.viewer.pointerSpan
import org.fossify.gallery.next.viewer.predictiveOnScreenRect
import org.fossify.gallery.next.viewer.FastSettleBezier
import org.fossify.gallery.next.viewer.SlowSettleBezier
import org.fossify.gallery.next.viewer.settleBezier
import org.fossify.gallery.next.viewer.freezeCloseLanding
import org.fossify.gallery.next.viewer.settleFlightProgress
import org.fossify.gallery.next.viewer.stepScale
import org.fossify.gallery.next.viewer.orientationFlag
import org.fossify.gallery.next.viewer.restoreCutoutMode
import org.fossify.gallery.next.viewer.rubberBandPanOffset
import org.fossify.gallery.next.viewer.settleSheetTarget
import org.fossify.gallery.next.viewer.nestedScrollChain
import org.fossify.gallery.next.viewer.closeElevationDp
import org.fossify.gallery.next.viewer.PINCH_MAX_SCALE
import org.fossify.gallery.next.viewer.volumeAfterVerticalDrag
import pl.droidsonroids.gif.GifDrawable

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViewerScreen(
    viewModel: ViewerViewModel,
    session: ViewerSession,
    itemsById: Map<String, MediaItem>,
    prefs: ViewerPrefs,
    onEdit: (MediaItem) -> Unit,
    onClose: () -> Unit,
    onShare: (List<String>) -> Unit = {},
    onDelete: (List<String>) -> Unit = {},
    onToggleFavorite: (List<String>) -> Unit = {},
    favoriteIds: Set<String> = emptySet(),
    predictiveBackEnabled: Boolean = true,
) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val scope = rememberCoroutineScope()
    val rotations by viewModel.rotations.collectAsStateWithLifecycle()
    val slideshowActive by viewModel.isSlideshowActive.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(
        initialPage = session.index,
        pageCount = { session.ids.size },
    )
    var details by remember { mutableStateOf<MediaDetails?>(null) }
    var detailsError by remember { mutableStateOf(false) }
    var mapUnavailable by remember { mutableStateOf(false) }
    var pageZoomed by remember { mutableStateOf(false) }
    var slideshowDrivenPageChange by remember { mutableStateOf(false) }
    var oneToOneTick by remember { mutableIntStateOf(0) }
    var chromeVisible by remember { mutableStateOf(true) }
    var closing by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var sheetFraction by remember { mutableFloatStateOf(0f) }
    var dismiss by remember { mutableStateOf(DismissDrag.Zero) }
    var pinchDismissProgress by remember { mutableFloatStateOf(0f) }
    var transitionSettled by remember { mutableStateOf(false) }
    var fitReady by remember { mutableStateOf(false) }
    var liveScrim by remember { mutableFloatStateOf(0f) }
    var clipRadius by remember { mutableFloatStateOf(CELL_CORNER_DP) }
    var closeElevation by remember { mutableFloatStateOf(0f) }
    var flightRect by remember { mutableStateOf<ViewerRect?>(null) }
    var orientedSize by remember { mutableStateOf(IntSize.Zero) }
    var photoAlpha by remember { mutableFloatStateOf(1f) }
    var heroProgress by remember { mutableFloatStateOf(1f) }
    var heroFit by remember { mutableStateOf<ViewerRect?>(null) }
    val predictive = remember { Animatable(0f) }
    var predictiveFromRight by remember { mutableStateOf(false) }
    var predictiveActive by remember { mutableStateOf(false) }
    val sharedOpen = LocalMediaSharedOpen.current
    val sharedScope = LocalSharedTransitionScope.current
    val gestureViewport = remember { FloatArray(5) }
    val fitHolder = remember { arrayOf(ViewerRect.Zero) }
    val openCellHolder = remember { arrayOf<ViewerRect?>(null) }
    val pendingEnsureId = remember { arrayOf<String?>(null) }
    val openJob = remember { arrayOf<Job?>(null) }
    fun viewportFallback(): ViewerRect {
        val width = gestureViewport[0]
        val height = gestureViewport[1]
        return if (width > 1f && height > 1f) ViewerRect(0f, 0f, width, height) else ViewerRect.Zero
    }
    fun photoAspect(size: IntSize, fallback: ViewerRect): Float {
        if (size.width > 0 && size.height > 0) return size.width.toFloat() / size.height.toFloat()
        return fallback.aspect.takeIf { it > 0.01f } ?: 1f
    }
    DisposableEffect(Unit) {
        onDispose {
            if (sharedScope != null) {
                val ensure = pendingEnsureId[0]
                pendingEnsureId[0] = null
                sharedOpen.viewerHolds = false
                sharedOpen.id = null
                // Reveal after the viewer leaves so the close flight never scrolls under itself.
                sharedOpen.ensureVisibleId = ensure
            }
        }
    }
    SideEffect {
        // Hero motion is the flight rect. Shared bounds only swap which side is
        // visible, so a visibility change cannot replay a second flight.
        if (sharedScope != null) sharedOpen.animate = false
    }
    LaunchedEffect(Unit) {
        val job = launch {
        val ready = withTimeoutOrNull(MEDIA_SHARED_DURATION_MS.toLong()) {
            snapshotFlow { fitReady }.first { it }
        }
        if (closing) return@launch
        val id = session.ids.getOrNull(pagerState.currentPage)
        if (sharedScope != null && id != null) {
            sharedOpen.id = id
            sharedOpen.closing = false
        }
        val fit = fitHolder[0].takeIf { it.width > 1f && it.height > 1f } ?: viewportFallback()
        val cell = if (ready == true && id != null) {
            sharedOpen.cellBounds[id] ?: run {
                withFrameNanos { }
                sharedOpen.cellBounds[id]
            }
        } else {
            null
        }
        val aspect = photoAspect(orientedSize, fit)
        openCellHolder[0] = cell?.takeIf { it.width > 1f && it.height > 1f }
        // Clamp the flight origin into the viewport. When the cell is off-screen or
        // missing, start from a centered thumbnail-sized rect so the photo does not
        // fly in from an edge.
        val start = if (ready == true) {
            val viewport = viewportFallback()
            if (viewport.width > 1f && viewport.height > 1f) {
                heroStartRect(openCellHolder[0], viewport)
            } else {
                openCellHolder[0]
            }
        } else {
            openCellHolder[0]
        }
        if (start != null && start.width > 1f && fit.width > 1f && !closing) {
            heroFit = fit
            heroProgress = 0f
            flightRect = morphFlightRect(start, fit, aspect, 0f)
            liveScrim = 0f
            clipRadius = CELL_CORNER_DP
            if (sharedScope != null) sharedOpen.viewerHolds = true
            animate(0f, 1f, animationSpec = sharedTween()) { t, _ ->
                if (closing) return@animate
                heroProgress = t
                flightRect = morphFlightRect(start, fit, aspect, t)
                liveScrim = t
                clipRadius = lerpUnit(CELL_CORNER_DP, 0f, t)
            }
            if (!closing) {
                heroProgress = 1f
                flightRect = null
            }
        } else if (!closing) {
            heroFit = fit.takeIf { it.width > 1f }
            if (sharedScope != null) sharedOpen.viewerHolds = true
            animate(liveScrim, 1f, animationSpec = sharedTween()) { value, _ ->
                if (!closing) liveScrim = value
            }
            animate(clipRadius, 0f, animationSpec = sharedTween()) { value, _ ->
                if (!closing) clipRadius = value
            }
            heroProgress = 1f
        }
        if (!closing) transitionSettled = true
        }
        openJob[0] = job
        try {
            job.join()
        } catch (e: CancellationException) {
            if (!closing) throw e
        }
    }
    LaunchedEffect(slideshowActive) {
        if (slideshowActive) chromeVisible = false
    }
    LaunchedEffect(pagerState, session.ids, transitionSettled) {
        snapshotFlow {
            Triple(pagerState.isScrollInProgress, pagerState.currentPage, closing)
        }.collect { (scrolling, page, isClosing) ->
            if (isClosing || !transitionSettled) return@collect
            val fit = fitHolder[0]
            if (!scrolling && fit.width > 1f && fit.height > 1f) heroFit = fit
            if (scrolling || sharedScope == null) return@collect
            val pageId = session.ids.getOrNull(page) ?: return@collect
            if (pageId == sharedOpen.id) return@collect
            // The shared key stays off the moving page. Snap it only once the
            // pager has settled, so the overlay does not ride the swipe.
            sharedOpen.animate = false
            sharedOpen.id = pageId
            sharedOpen.viewerHolds = true
            openCellHolder[0] = sharedOpen.cellBounds[pageId]
                ?.takeIf { bounds -> bounds.width > 1f && bounds.height > 1f }
        }
    }
    fun requestClose(
        scrimFrom: Float? = null,
        posed: ViewerRect? = null,
        corner: Float? = null,
        durationMs: Int = MEDIA_SHARED_DURATION_MS,
        easing: Easing = MediaSharedEasing,
        velocityPxPerSec: Float = 0f,
    ) {
        if (closing) return
        val pageId = session.ids.getOrNull(pagerState.currentPage)
        val fit = fitHolder[0].takeIf { it.width > 1f && it.height > 1f } ?: viewportFallback()
        val rangePx = gestureViewport[3].takeIf { it > 0f } ?: 1f
        val liveDismiss = if (dismiss.active) {
            dismissPose(fit, dismiss.x, dismiss.y, rangePx)
        } else {
            null
        }
        // The scrim starts from what is actually on screen right now and fades to
        // zero over the flight. Multiplying by predictive/dismiss again here would
        // zero it in one frame on a committed back gesture (the black→white flash).
        val visualScrim = (scrimFrom ?: liveScrim).coerceIn(0f, 1f)
        val startCorner = corner ?: if (predictive.value > 0f) {
            predictiveDismissCornerRadiusDp(predictive.value)
        } else {
            liveDismiss?.cornerRadiusDp ?: 0f
        }
        val gestureStart = posed?.takeIf { it.width > 1f && it.height > 1f }
        val currentFit = fit.takeIf { it.width > 1f && it.height > 1f }
        val flightEnd = gestureStart ?: currentFit ?: heroFit ?: fit
        val aspect = photoAspect(orientedSize, flightEnd)
        val fromProgress = if (gestureStart != null) 1f else heroProgress.coerceIn(0f, 1f)
        closing = true
        predictiveActive = false
        dismiss = DismissDrag.Zero
        pinchDismissProgress = 0f
        liveScrim = visualScrim
        val closeSpec = tween<Float>(durationMs, easing = easing)
        if (gestureStart != null) {
            flightRect = gestureStart
            clipRadius = startCorner
        } else if (flightRect == null && flightEnd.width > 1f) {
            flightRect = flightEnd
        }
        if (sharedScope != null && pageId != null) {
            sharedOpen.animate = false
            sharedOpen.id = pageId
            sharedOpen.viewerHolds = true
            sharedOpen.closing = true
        }
        openJob[0]?.cancel()
        val progressVelocity = dismissProgressVelocity(velocityPxPerSec, rangePx)
        val liveCell = pageId?.let { id -> sharedOpen.cellBounds[id] }
        val landing = freezeCloseLanding(liveCell, openCellHolder[0])
        pendingEnsureId[0] = pageId
        scope.launch {
            // Keep the predictive progress until dispose. Closing already drives
            // from [flightRect] / [visualScrim]; snapping to 0 would flash fit size.
            if (landing != null && flightEnd.width > 1f) {
                val duration = durationMs.coerceAtLeast(1)
                val startNanos = withFrameNanos { it }
                val durationNs = duration * 1_000_000L
                while (true) {
                    val playNs = withFrameNanos { it } - startNanos
                    val t = settleFlightProgress(
                        from = fromProgress,
                        elapsedMs = playNs / 1_000_000f,
                        durationMs = duration,
                        easing = easing::transform,
                        velocityPerSec = progressVelocity,
                    )
                    flightRect = morphFlightRect(landing, flightEnd, aspect, t)
                    clipRadius = lerpUnit(CELL_CORNER_DP, startCorner, t)
                    closeElevation = closeElevationDp(playNs / 1_000_000f)
                    liveScrim = visualScrim * (t / fromProgress.coerceAtLeast(0.001f))
                    if (playNs >= durationNs) break
                }
                flightRect = morphFlightRect(landing, flightEnd, aspect, 0f)
                closeElevation = 0f
                liveScrim = 0f
            } else {
                val fromAlpha = photoAlpha
                animate(
                    initialValue = 1f,
                    targetValue = 0f,
                    initialVelocity = progressVelocity,
                    animationSpec = closeSpec,
                ) { t, _ ->
                    val remain = 1f - t
                    photoAlpha = fromAlpha * remain
                    liveScrim = visualScrim * remain
                }
            }
            onClose()
        }
    }
    PredictiveBackHandler(enabled = predictiveBackEnabled && !closing) { progress ->
        val sheetOpen = sheetFraction > 0.05f
        val sheetStart = sheetFraction
        try {
            if (sheetOpen) {
                progress.collect { event ->
                    sheetFraction = sheetStart * (1f - event.progress)
                }
                sheetFraction = 0f
            } else {
                progress.collect { event ->
                    predictiveFromRight = event.swipeEdge == BackEventCompat.EDGE_RIGHT
                    predictive.snapTo(event.progress)
                    if (!predictiveActive && event.progress > 0.02f) predictiveActive = true
                }
                val p = predictive.value
                val viewportW = gestureViewport[0]
                val viewportH = gestureViewport[1]
                val eightDp = gestureViewport[2]
                val fit = fitHolder[0].takeIf { it.width > 1f } ?: viewportFallback()
                val posed = if (viewportW > 0f && viewportH > 0f && fit.width > 1f) {
                    predictiveOnScreenRect(
                        fitRect = fit,
                        viewportWidth = viewportW,
                        viewportHeight = viewportH,
                        progress = p,
                        fromRightEdge = predictiveFromRight,
                        eightDpPx = eightDp,
                    )
                } else {
                    null
                }
                requestClose(
                    scrimFrom = (liveScrim * (1f - p).coerceIn(0f, 1f)).coerceIn(0f, 1f),
                    posed = posed,
                    corner = predictiveDismissCornerRadiusDp(p),
                )
            }
        } catch (e: CancellationException) {
            if (sheetOpen && sheetFraction < sheetStart) {
                val restoreFrom = sheetFraction
                scope.launch {
                    animate(
                        restoreFrom,
                        sheetStart,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) { value, _ ->
                        sheetFraction = value
                    }
                }
            } else if (predictive.value > 0f) {
                scope.launch {
                    predictive.animateTo(0f, animationSpec = sharedTween())
                    predictiveActive = false
                }
            } else {
                predictiveActive = false
            }
            throw e
        }
    }
    fun toggleChrome() {
        if (!closing && sheetFraction < 0.05f) chromeVisible = !chromeVisible
    }

    LaunchedEffect(pagerState.currentPage) {
        viewModel.setIndex(pagerState.currentPage)
        pageZoomed = false
        if (slideshowDrivenPageChange) {
            slideshowDrivenPageChange = false
        } else if (slideshowActive) {
            // User swiped to another page — stop the slideshow.
            viewModel.stopSlideshow()
        }
    }

    var slideshowFadeAlpha by remember { mutableFloatStateOf(1f) }

    // Ken Burns：连续三角波推进（10s 一轮），只在幻灯片 KenBurns 模式下运行
    var kenBurnsProgress by remember { mutableFloatStateOf(0f) }
    var kenBurnsSeed by remember { mutableIntStateOf(0) }
    LaunchedEffect(slideshowActive, prefs.slideshow.animation) {
        if (!slideshowActive || prefs.slideshow.animation != SlideshowAnimation.KenBurns) {
            kenBurnsProgress = 0f
            return@LaunchedEffect
        }
        val startNanos = withFrameNanos { it }
        while (true) {
            val elapsedMs = (withFrameNanos { it } - startNanos) / 1_000_000f
            kenBurnsProgress = (elapsedMs % KEN_BURNS_MS) / KEN_BURNS_MS
        }
    }
    // 每次换页重新掷焦点，避免整轮幻灯片用同一个 pivot
    LaunchedEffect(slideshowActive, pagerState.currentPage) {
        if (slideshowActive) kenBurnsSeed = kotlin.random.Random.nextInt()
    }
    val kenBurnsActive = slideshowActive &&
        prefs.slideshow.animation == SlideshowAnimation.KenBurns &&
        !pageZoomed && !closing

    LaunchedEffect(slideshowActive, prefs.slideshow) {
        if (!slideshowActive) {
            slideshowFadeAlpha = 1f
            return@LaunchedEffect
        }
        while (true) {
            delay(prefs.slideshow.intervalMs.coerceIn(1_000L, 60_000L))
            val advanced = viewModel.advanceSlideshow(itemsById, prefs.slideshow)
            if (!advanced) break
            val next = viewModel.session.value?.index ?: break
            slideshowDrivenPageChange = true
            when (prefs.slideshow.animation) {
                SlideshowAnimation.None -> pagerState.scrollToPage(next)
                // 文档 §11.1：程序化翻页 600ms + AccelerateDecelerate（不是 pager 默认 spring）
                SlideshowAnimation.Slide,
                SlideshowAnimation.KenBurns,
                -> pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(PROGRAMMATIC_PAGE_MS, easing = AccelerateDecelerateEasing),
                )
                SlideshowAnimation.Fade -> {
                    slideshowFadeAlpha = 0f
                    delay(160)
                    pagerState.scrollToPage(next)
                    slideshowFadeAlpha = 1f
                }
            }
        }
    }

    DisposableEffect(prefs.orientation, pagerState.currentPage, session.ids) {
        val previous = activity?.requestedOrientation
        val item = itemsById[session.ids.getOrNull(pagerState.currentPage)]
        var width = 0
        var height = 0
        if (item != null && prefs.orientation == ViewerOrientationMode.AspectRatio) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(item.id, options)
            width = options.outWidth
            height = options.outHeight
        }
        activity?.requestedOrientation = orientationFlag(prefs.orientation, width, height)
        onDispose {
            if (previous != null) activity?.requestedOrientation = previous
            else activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(prefs.maxBrightness, prefs.keepScreenOn, prefs.showInCutout) {
        val window = activity?.window
        val layout = window?.attributes
        val oldBrightness = layout?.screenBrightness
        val previousCutout = window?.let { applyCutoutPreference(it, prefs.showInCutout) }
        if (prefs.maxBrightness && layout != null && window != null) {
            layout.screenBrightness = 1f
            window.attributes = layout
        }
        if (prefs.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (layout != null && window != null && oldBrightness != null) {
                layout.screenBrightness = oldBrightness
                window.attributes = layout
            }
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (window != null) restoreCutoutMode(window, previousCutout)
        }
    }

    val currentItem = itemsById[session.ids.getOrNull(pagerState.currentPage)]
    val whenMs = currentItem?.takenAt?.takeIf { it > 0L } ?: currentItem?.modifiedAt
    val favorited = currentItem != null && currentItem.id in favoriteIds

    LaunchedEffect(currentItem?.id, sheetFraction) {
        val item = currentItem ?: return@LaunchedEffect
        if (sheetFraction <= 0.05f) return@LaunchedEffect
        details = withContext(Dispatchers.IO) { loadMediaDetails(context, item) }
        detailsError = details?.readError == true
    }

    fun applyDismissDrag(dx: Float, dy: Float, viewportH: Float) {
        if (pageZoomed || viewportH <= 0f) return
        if (dismiss.active) {
            dismiss = DismissDrag(dismiss.x + dx, (dismiss.y + dy).coerceAtLeast(0f))
            return
        }
        val next = sheetFraction - dy / viewportH
        if (next < 0f && dy > 0f) {
            sheetFraction = 0f
            if (prefs.allowSwipeDownClose) {
                dismiss = DismissDrag(dx, (-next * viewportH).coerceAtLeast(0f))
            }
        } else {
            sheetFraction = next.coerceIn(0f, DETAILS_SHEET_HALF)
        }
    }

    fun commitDismiss(rect: ViewerRect, cornerDp: Float, scrimFraction: Float, velocityPxPerSec: Float) {
        val threshold = gestureViewport[4]
        val bezier = settleBezier(velocityPxPerSec, threshold)
        requestClose(
            scrimFrom = liveScrim * scrimFraction.coerceIn(0f, 1f),
            posed = rect,
            corner = cornerDp,
            durationMs = DISMISS_SETTLE_MS,
            easing = if (bezier == FastSettleBezier) FastDismissEasing else SlowDismissEasing,
            velocityPxPerSec = velocityPxPerSec,
        )
    }

    fun settleVerticalDrag(velocityPxPerSec: Float = 0f) {
        scope.launch {
            val dismissStart = dismiss
            if (dismissStart.active) {
                animate(
                    0f,
                    1f,
                    animationSpec = tween(DISMISS_SETTLE_MS, easing = SlowDismissEasing),
                ) { t, _ ->
                    dismiss = DismissDrag(
                        lerpUnit(dismissStart.x, 0f, t),
                        lerpUnit(dismissStart.y, 0f, t),
                    )
                }
                dismiss = DismissDrag.Zero
            }
            val start = sheetFraction
            // 文档 §8：|v| < 10px/s 按 fraction 吸附，≥10 按方向吸附。
            val target = settleSheetTarget(velocityPxPerSec, start)
            if (start != target) {
                animate(
                    start,
                    target,
                    animationSpec = tween(DETAILS_SHEET_SETTLE_MS, easing = FastDismissEasing),
                ) { value, _ ->
                    sheetFraction = value
                }
            }
        }
    }

    fun openDetailsSheet() {
        val item = currentItem ?: return
        scope.launch {
            details = withContext(Dispatchers.IO) { loadMediaDetails(context, item) }
            detailsError = details?.readError == true
            val start = sheetFraction
            animate(
                start,
                DETAILS_SHEET_HALF,
                animationSpec = tween(DETAILS_SHEET_SETTLE_MS, easing = FastDismissEasing),
            ) { value, _ ->
                sheetFraction = value
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (sharedScope == null) {
                    Modifier.graphicsLayer {
                        alpha = liveScrim
                        val scale = 0.38f + 0.62f * liveScrim
                        scaleX = scale
                        scaleY = scale
                    }
                } else {
                    Modifier
                },
            )
    ) {
        val viewportW = constraints.maxWidth.toFloat()
        val viewportH = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val eightDpPx = with(density) { 8.dp.toPx() }
        val dismissRangePx = with(density) { DISMISS_RANGE_DP.dp.toPx() }
        val dismissFastPx = with(density) { DISMISS_FAST_VELOCITY_DP.dp.toPx() }
        gestureViewport[0] = viewportW
        gestureViewport[1] = viewportH
        gestureViewport[2] = eightDpPx
        gestureViewport[3] = dismissRangePx
        gestureViewport[4] = dismissFastPx
        val fitNow = centeredFitRect(
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            imageWidthPx = orientedSize.width,
            imageHeightPx = orientedSize.height,
        )
        // 尺寸/内边距变化时，fit 从旧值 165ms 过渡到新值（文档 §6.2），避免瞬间跳位。
        // 仅在不飞行、不关闭、非预测返回时启用，否则直接 snap，防止与飞行矩形争用。
        LaunchedEffect(viewportW, viewportH, orientedSize.width, orientedSize.height) {
            val target = fitNow.takeIf { it.width > 1f && it.height > 1f } ?: return@LaunchedEffect
            val start = fitHolder[0].takeIf { it.width > 1f && it.height > 1f }
            if (start == null || (abs(start.width - target.width) < 0.5f && abs(start.height - target.height) < 0.5f)) {
                fitHolder[0] = target
                return@LaunchedEffect
            }
            if (flightRect != null || closing || predictiveActive) {
                fitHolder[0] = target
                return@LaunchedEffect
            }
            val startNanos = withFrameNanos { it }
            val durationNs = PAN_CLAMP_MS * 1_000_000L
            while (true) {
                val playNs = withFrameNanos { it } - startNanos
                val t = (playNs.toFloat() / durationNs).coerceIn(0f, 1f)
                fitHolder[0] = lerpRect(start, target, decelerate(t))
                if (playNs >= durationNs) break
            }
            fitHolder[0] = target
        }
        val gestureFit = fitNow.takeIf { it.width > 1f && it.height > 1f }
        val swipeP = if (closing) 0f else dismissProgress(dismiss.x, dismiss.y, dismissRangePx)
        val dismissP = max(swipeP, if (closing) 0f else pinchDismissProgress)
        val liveSwipePose = if (!closing && dismiss.active && gestureFit != null) {
            dismissPose(gestureFit, dismiss.x, dismiss.y, dismissRangePx)
        } else {
            null
        }
        val posed = when {
            !closing && predictive.value > 0f && gestureFit != null -> predictiveOnScreenRect(
                fitRect = gestureFit,
                viewportWidth = viewportW,
                viewportHeight = viewportH,
                progress = predictive.value,
                fromRightEdge = predictiveFromRight,
                eightDpPx = eightDpPx,
            )
            liveSwipePose != null -> liveSwipePose.onScreenRect()
            else -> flightRect
        }
        val poseCorner = when {
            !closing && predictive.value > 0f -> predictiveDismissCornerRadiusDp(predictive.value)
            liveSwipePose != null -> liveSwipePose.cornerRadiusDp
            else -> clipRadius
        }
        val neighborAlpha = neighborPageAlpha(
            closing = closing,
            predictiveProgress = if (closing) 0f else predictive.value,
            dismissProgress = dismissP,
            closeFade = liveScrim,
        )
        val pagerFade = chromeAlphaForPagerOffset(pagerState.currentPageOffsetFraction)
        val chromeInteractive = chromeVisible && !closing && !predictiveActive && pagerFade > 0.95f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val predictiveFade = if (!closing && predictive.value > 0f) {
                        (1f - predictive.value).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    val dismissFade = (1f - dismissP).coerceIn(0f, 1f)
                    alpha = (liveScrim * predictiveFade * dismissFade).coerceIn(0f, 1f)
                }
                .background(MaterialTheme.colorScheme.surface),
        )
        LaunchedEffect(pagerState.currentPage, session.ids) {
            val around = listOf(-1, 0, 1).mapNotNull { delta ->
                session.ids.getOrNull(pagerState.currentPage + delta)
            }
            around.forEach { id ->
                val item = itemsById[id] ?: return@forEach
                prefetchCoverThumbnail(
                    resolver = context.contentResolver,
                    path = item.id,
                    mediaStoreId = item.mediaStoreId,
                    video = item.kind == MediaKind.Video,
                )
            }
        }
        val pagerMoving = slideshowFadeAlpha < 0.999f || abs(sheetFraction) > 0.001f
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (pagerMoving) {
                        Modifier.graphicsLayer {
                            alpha = slideshowFadeAlpha
                            translationY = -sheetFraction * viewportH / 2f
                        }
                    } else {
                        Modifier
                    },
                ),
            userScrollEnabled = !pageZoomed && sheetFraction < 0.05f && !closing &&
                transitionSettled && !predictiveActive && !dismiss.active && pinchDismissProgress <= 0f,
            key = { session.ids[it] },
            beyondViewportPageCount = 1,
        ) { page ->
            val id = session.ids[page]
            val item = itemsById[id]
            val isCurrent = page == pagerState.currentPage
            val pageAlpha = if (isCurrent) photoAlpha else neighborAlpha
            val pageModifier = Modifier
                .fillMaxSize()
                .then(
                    if (pageAlpha < 0.999f) {
                        Modifier.graphicsLayer { alpha = pageAlpha }
                    } else {
                        Modifier
                    },
                )
                .then(
                    // Ken Burns 只作用于当前页；用 graphicsLayer 驱动，避免每帧重组
                    if (isCurrent && kenBurnsActive) {
                        val (px, py) = kenBurnsPivot(kenBurnsSeed)
                        Modifier.graphicsLayer {
                            val s = kenBurnsScale(kenBurnsProgress)
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(px, py)
                        }
                    } else {
                        Modifier
                    },
                )
            val pagePose = if (isCurrent) posed else null
            val revealMedia = pagePose != null || transitionSettled || sharedScope == null
            if (item == null) {
                MissingPage(modifier = pageModifier)
            } else if (item.kind == MediaKind.Video) {
                VideoPage(
                    item = item,
                    prefs = prefs,
                    viewModel = viewModel,
                    isCurrent = isCurrent,
                    playback = isCurrent && transitionSettled && !closing && pagePose == null,
                    chromeVisible = chromeVisible && chromeInteractive,
                    onToggleChrome = ::toggleChrome,
                    flightRect = pagePose,
                    clipRadiusDp = if (isCurrent) poseCorner else 0f,
                    shadowElevationDp = if (isCurrent) closeElevation else 0f,
                    reveal = revealMedia,
                    onOrientedSize = { size ->
                        if (isCurrent) orientedSize = size
                    },
                    onFitReady = {
                        if (isCurrent) fitReady = true
                    },
                    modifier = pageModifier,
                )
            } else {
                ImagePage(
                    item = item,
                    rotation = rotations[id] ?: 0,
                    prefs = prefs,
                    isCurrent = isCurrent,
                    oneToOneTick = oneToOneTick,
                    dismiss = if (isCurrent) dismiss else DismissDrag.Zero,
                    dismissRangePx = dismissRangePx,
                    flightRect = pagePose,
                    clipRadiusDp = if (isCurrent) poseCorner else 0f,
                    shadowElevationDp = if (isCurrent) closeElevation else 0f,
                    reveal = revealMedia,
                    crossfadeDecoded = transitionSettled && posed == null,
                    onOrientedSize = { size ->
                        if (isCurrent) orientedSize = size
                    },
                    onFitReady = {
                        if (isCurrent) fitReady = true
                    },
                    onZoomedChanged = { zoomed ->
                        if (isCurrent) pageZoomed = zoomed
                    },
                    onToggleChrome = ::toggleChrome,
                    onFitDrag = { dx, dy ->
                        if (isCurrent) applyDismissDrag(dx, dy, viewportH)
                    },
                    onPinchDismissProgress = { progress ->
                        if (isCurrent) pinchDismissProgress = progress
                    },
                    onCommitDismiss = ::commitDismiss,
                    onFitDragEnd = ::settleVerticalDrag,
                    onFitDragCancel = {
                        scope.launch {
                            val start = dismiss
                            if (start.active) {
                                animate(
                                    0f,
                                    1f,
                                    animationSpec = tween(DISMISS_SETTLE_MS, easing = SlowDismissEasing),
                                ) { t, _ ->
                                    dismiss = DismissDrag(
                                        lerpUnit(start.x, 0f, t),
                                        lerpUnit(start.y, 0f, t),
                                    )
                                }
                            }
                            dismiss = DismissDrag.Zero
                            pinchDismissProgress = 0f
                            sheetFraction = settleSheetTarget(0f, sheetFraction)
                        }
                    },
                    modifier = pageModifier,
                )
            }
        }

        run {
            fun chromeFade(): Modifier = Modifier.graphicsLayer {
                val predictiveFade = if (!closing && predictive.value > 0f) {
                    (1f - predictive.value).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val dismissFade = (1f - dismissP).coerceIn(0f, 1f)
                val latch = if (chromeVisible) 1f else 0f
                alpha = (latch * liveScrim * pagerFade * predictiveFade * dismissFade).coerceIn(0f, 1f)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .then(chromeFade())
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::requestClose, enabled = chromeInteractive) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.viewer_close),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = if (whenMs != null) formatEpochMillis(whenMs) else "",
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = {
                        val item = currentItem ?: return@IconButton
                        onToggleFavorite(listOf(item.id))
                    },
                    enabled = chromeInteractive,
                ) {
                    Icon(
                        imageVector = if (favorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = stringResource(
                            if (favorited) R.string.action_unfavorite else R.string.action_favorite,
                        ),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, enabled = chromeInteractive) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (slideshowActive) {
                                            R.string.viewer_stop_slideshow
                                        } else {
                                            R.string.viewer_slideshow
                                        },
                                    ),
                                )
                            },
                            onClick = {
                                menuOpen = false
                                if (slideshowActive) viewModel.stopSlideshow()
                                else viewModel.startSlideshow(prefs.slideshow)
                            },
                        )
                        if (prefs.allowOneToOne) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.viewer_one_to_one)) },
                                onClick = {
                                    menuOpen = false
                                    oneToOneTick++
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.viewer_rotate)) },
                            enabled = prefs.allowRotate,
                            onClick = {
                                menuOpen = false
                                if (prefs.allowRotate) viewModel.rotateCurrent(90)
                            },
                        )
                        if (currentItem?.kind == MediaKind.Video) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(R.string.viewer_play_system)) },
                                onClick = {
                                    menuOpen = false
                                    openSystemVideo(context, currentItem, prefs)
                                },
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(chromeFade())
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerAction(
                    painter = painterResource(R.drawable.photos_share_symbols_20dp),
                    label = stringResource(R.string.action_share),
                    enabled = chromeInteractive,
                    onClick = {
                        val item = currentItem ?: return@ViewerAction
                        onShare(listOf(item.id))
                    },
                )
                ViewerAction(
                    painter = painterResource(R.drawable.photos_edit_symbols_20dp),
                    label = stringResource(R.string.edit_title),
                    enabled = chromeInteractive,
                    onClick = { if (currentItem != null) onEdit(currentItem) },
                )
                ViewerAction(
                    painter = rememberVectorPainter(Icons.Filled.Info),
                    label = stringResource(R.string.viewer_details),
                    enabled = chromeInteractive,
                    onClick = { openDetailsSheet() },
                )
                ViewerAction(
                    painter = rememberVectorPainter(Icons.Filled.Delete),
                    label = stringResource(R.string.action_delete),
                    enabled = chromeInteractive,
                    onClick = { if (currentItem != null) confirmDelete = true },
                )
            }
        }

        if (sheetFraction > 0.001f) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(sheetFraction),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = { settleVerticalDrag() },
                                    onDragCancel = {
                                        dismiss = DismissDrag.Zero
                                        sheetFraction = settleSheetTarget(0f, sheetFraction)
                                    },
                                    onVerticalDrag = { _, amount ->
                                        applyDismissDrag(0f, amount, viewportH)
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.12f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                        )
                    }
                    val d = details
                    if (d == null) {
                        Text(
                            text = stringResource(R.string.viewer_details_unavailable),
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .nestedScroll(remember(sheetFraction) {
                                    object : NestedScrollConnection {
                                        override fun onPostScroll(
                                            consumed: Offset,
                                            available: Offset,
                                            source: NestedScrollSource,
                                        ): Offset {
                                            // 内容滚到底后，剩余上滑量转给面板收起（文档 §8 嵌套滚动）
                                            val handed = nestedScrollChain(
                                                contentCanScroll = available.y != 0f && available.y < 0f,
                                                dy = -available.y,
                                            )
                                            if (handed > 0f) {
                                                applyDismissDrag(0f, handed, viewportH)
                                            }
                                            return Offset.Zero
                                        }
                                    }
                                })
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .navigationBarsPadding(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DetailLine(stringResource(R.string.viewer_detail_name), d.displayName)
                            DetailLine(stringResource(R.string.viewer_detail_path), d.path)
                            DetailLine(stringResource(R.string.viewer_detail_size), "${d.sizeBytes} B")
                            DetailLine(
                                stringResource(R.string.viewer_detail_resolution),
                                if (d.width != null && d.height != null) "${d.width}×${d.height}" else "—",
                            )
                            DetailLine(stringResource(R.string.viewer_detail_modified), formatEpochMillis(d.modifiedAt))
                            DetailLine(
                                stringResource(R.string.viewer_detail_taken),
                                d.takenAt?.let { formatEpochMillis(it) } ?: "—",
                            )
                            DetailLine(stringResource(R.string.viewer_detail_camera), d.camera ?: "—")
                            DetailLine(stringResource(R.string.viewer_detail_exposure), d.exposure ?: "—")
                            DetailLine(stringResource(R.string.viewer_detail_aperture), d.aperture ?: "—")
                            DetailLine(stringResource(R.string.viewer_detail_iso), d.iso ?: "—")
                            DetailLine(stringResource(R.string.viewer_detail_focal), d.focalLength ?: "—")
                            DetailLine(stringResource(R.string.viewer_detail_duration), d.durationMs?.toString() ?: "—")
                            DetailLine(stringResource(R.string.viewer_detail_artist), d.artist ?: "—")
                            DetailLine(stringResource(R.string.viewer_detail_album), d.album ?: "—")
                            if (d.latitude != null && d.longitude != null) {
                                TextButton(onClick = {
                                    val uri = Uri.parse("geo:${d.latitude},${d.longitude}")
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    } catch (_: ActivityNotFoundException) {
                                        mapUnavailable = true
                                    }
                                }) {
                                    Text(text = stringResource(R.string.viewer_open_map))
                                }
                            }
                            if (detailsError) {
                                Text(text = stringResource(R.string.viewer_details_partial_error))
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text = stringResource(R.string.action_delete_confirm_title)) },
            text = {
                Text(text = stringResource(R.string.action_delete_confirm_message, 1))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val item = currentItem
                        confirmDelete = false
                        if (item != null) {
                            onDelete(listOf(item.id))
                            requestClose()
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }

    if (mapUnavailable) {
        AlertDialog(
            onDismissRequest = { mapUnavailable = false },
            confirmButton = {
                TextButton(onClick = { mapUnavailable = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
            text = { Text(text = stringResource(R.string.viewer_map_unavailable)) },
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Text(text = "$label：$value", style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MissingPage(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.viewer_missing),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ImagePage(
    item: MediaItem,
    rotation: Int,
    prefs: ViewerPrefs,
    isCurrent: Boolean,
    oneToOneTick: Int,
    dismiss: DismissDrag,
    dismissRangePx: Float,
    flightRect: ViewerRect?,
    clipRadiusDp: Float,
    shadowElevationDp: Float,
    reveal: Boolean,
    crossfadeDecoded: Boolean,
    onOrientedSize: (IntSize) -> Unit,
    onFitReady: () -> Unit,
    onZoomedChanged: (Boolean) -> Unit,
    onToggleChrome: () -> Unit,
    onFitDrag: (Float, Float) -> Unit,
    onPinchDismissProgress: (Float) -> Unit,
    onCommitDismiss: (ViewerRect, Float, Float, Float) -> Unit,
    onFitDragEnd: (Float) -> Unit,
    onFitDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scale = remember(item.id) { Animatable(1f) }
    val offsetX = remember(item.id) { Animatable(0f) }
    val offsetY = remember(item.id) { Animatable(0f) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var viewSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
    var imageSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val zoomJob = remember { arrayOf<Job?>(null) }
    val gesturePose = remember {
        object {
            var rect: ViewerRect = ViewerRect.Zero
            var dismiss: DismissDrag = DismissDrag.Zero
            var rangePx: Float = 1f
        }
    }
    val fitted = if (viewSize.width > 0 && imageSize.width > 0) {
        centeredFitRect(
            viewportWidth = viewSize.width.toFloat(),
            viewportHeight = viewSize.height.toFloat(),
            imageWidthPx = imageSize.width,
            imageHeightPx = imageSize.height,
        )
    } else {
        ViewerRect.Zero
    }
    val photoRect = when {
        flightRect != null -> flightRect
        reveal -> fitted
        else -> ViewerRect.Zero
    }
    gesturePose.rect = photoRect
    gesturePose.dismiss = dismiss
    gesturePose.rangePx = dismissRangePx

    fun animateZoom(targetScale: Float, target: ViewerOffset, durationMs: Int, easing: Easing) {
        zoomJob[0]?.cancel()
        zoomJob[0] = scope.launch {
            val startScale = scale.value
            val startX = offsetX.value
            val startY = offsetY.value
            if (durationMs <= 0) {
                scale.snapTo(targetScale)
                offsetX.snapTo(target.x)
                offsetY.snapTo(target.y)
                return@launch
            }
            val anim = TargetBasedAnimation(
                animationSpec = tween(durationMs, easing = easing),
                typeConverter = Float.VectorConverter,
                initialValue = 0f,
                targetValue = 1f,
            )
            val startNanos = withFrameNanos { it }
            while (true) {
                val playTime = withFrameNanos { it } - startNanos
                val p = anim.getValueFromNanos(playTime)
                scale.snapTo(lerpUnit(startScale, targetScale, p))
                offsetX.snapTo(lerpUnit(startX, target.x, p))
                offsetY.snapTo(lerpUnit(startY, target.y, p))
                if (anim.isFinishedFromNanos(playTime)) break
            }
        }
    }

    fun pageFocal(page: Offset, box: ViewerRect, zoom: Float, panX: Float, panY: Float): Offset {
        val cx = box.centerX + panX
        val cy = box.centerY + panY
        val safeZoom = zoom.coerceAtLeast(0.01f)
        return Offset(
            x = box.width / 2f + (page.x - cx) / safeZoom,
            y = box.height / 2f + (page.y - cy) / safeZoom,
        )
    }

    LaunchedEffect(item.id) {
        val size = withContext(Dispatchers.IO) { readOrientedImageSize(item.id) }
        if (size != null) {
            val next = IntSize(size.first, size.second)
            imageSize = next
            if (isCurrent) onOrientedSize(next)
        }
    }

    LaunchedEffect(isCurrent, imageSize) {
        if (isCurrent && imageSize.width > 0 && imageSize.height > 0) onFitReady()
    }

    LaunchedEffect(item.id, isCurrent) {
        if (!isCurrent) return@LaunchedEffect
        snapshotFlow { scale.value > 1.05f }.collect { zoomed -> onZoomedChanged(zoomed) }
    }

    LaunchedEffect(oneToOneTick, isCurrent, imageSize, viewSize) {
        if (!isCurrent || oneToOneTick == 0 || !prefs.allowOneToOne) return@LaunchedEffect
        if (photoRect.width <= 0f || photoRect.height <= 0f) return@LaunchedEffect
        val target = computeOneToOneScale(
            imageWidthPx = imageSize.width,
            imageHeightPx = imageSize.height,
            viewWidthPx = photoRect.width,
            viewHeightPx = photoRect.height,
        ).coerceIn(1f, PINCH_MAX_SCALE)
        val zoomed = offsetAfterZoomAbout(
            currentScale = scale.value.coerceAtLeast(0.01f),
            targetScale = target,
            offset = ViewerOffset(offsetX.value, offsetY.value),
            focalX = photoRect.width / 2f,
            focalY = photoRect.height / 2f,
            viewWidthPx = photoRect.width,
            viewHeightPx = photoRect.height,
        )
        val clamped = clampPanOffset(
            offset = zoomed,
            scale = target,
            imageWidthPx = imageSize.width,
            imageHeightPx = imageSize.height,
            viewWidthPx = photoRect.width,
            viewHeightPx = photoRect.height,
        )
        animateZoom(target, clamped, ZOOM_ANIM_MS, ZoomDecelerateEasing)
    }

    Box(
        modifier = modifier
            .onSizeChanged { viewSize = it }
            .pointerInput(item.id, imageSize, prefs.allowZoom, prefs.allowDoubleTap, prefs.allowSwipeDownClose, isCurrent, dismissRangePx) {
                if (!isCurrent) return@pointerInput
                val slop = viewConfiguration.touchSlop
                val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
                var pendingTap: Job? = null
                var lastTapTime = 0L
                var lastTap = Offset.Zero
                val zoomUpdates = Channel<suspend () -> Unit>(Channel.UNLIMITED)
                coroutineScope {
                launch {
                    for (op in zoomUpdates) op()
                }
                try {
                awaitEachGesture {
                    zoomJob[0]?.cancel()
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var liveScale = scale.value
                    var liveX = offsetX.value
                    var liveY = offsetY.value
                    val startedZoomed = liveScale > ZOOM_SETTLE_SCALE
                    fun pushZoom() {
                        val nextScale = liveScale
                        val nextX = liveX
                        val nextY = liveY
                        zoomUpdates.trySend {
                            scale.snapTo(nextScale)
                            offsetX.snapTo(nextX)
                            offsetY.snapTo(nextY)
                        }
                    }
                    fun applyPinchScale(next: Float, centroid: Offset, box: ViewerRect) {
                        if (next == liveScale || centroid == Offset.Unspecified || box.width <= 0f) {
                            liveScale = next
                            return
                        }
                        val focal = pageFocal(centroid, box, liveScale, liveX, liveY)
                        val zoomedOffset = offsetAfterZoomAbout(
                            currentScale = liveScale.coerceAtLeast(0.01f),
                            targetScale = next,
                            offset = ViewerOffset(liveX, liveY),
                            focalX = focal.x,
                            focalY = focal.y,
                            viewWidthPx = box.width,
                            viewHeightPx = box.height,
                        )
                        liveScale = next
                        if (next <= 1f) {
                            liveX = 0f
                            liveY = 0f
                        } else {
                            liveX = zoomedOffset.x
                            liveY = zoomedOffset.y
                        }
                    }
                    zoomUpdates.trySend {
                        scale.stop()
                        offsetX.stop()
                        offsetY.stop()
                    }
                    val origin = down.position
                    var mode = ViewerGestureMode.Undecided
                    var zooming = false
                    var verticalDrag = false
                    var handedToPager = false
                    var movedPastSlop = false
                    var startSpan = 0f
                    var lastSpan = 0f
                    val tracker = VelocityTracker()
                    tracker.addPointerInputChange(down)
                    val minFling = viewConfiguration.minimumFlingVelocity
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        val box = gesturePose.rect
                        if (pressed.size >= 2 && prefs.allowZoom && box.width > 0f) {
                            val span = pointerSpan(
                                pressed[0].position.x,
                                pressed[0].position.y,
                                pressed[1].position.x,
                                pressed[1].position.y,
                            )
                            if (startSpan <= 0f) {
                                startSpan = span
                                lastSpan = span
                            }
                            val classified = classifyViewerGesture(
                                pointerCount = pressed.size,
                                spanDeltaPx = span - startSpan,
                                slopPx = slop,
                                dx = 0f,
                                dy = 0f,
                                zoomed = startedZoomed,
                                allowClose = prefs.allowSwipeDownClose,
                                swipeInProgress = mode == ViewerGestureMode.SwipeDismiss ||
                                    gesturePose.dismiss.active,
                            )
                            if (classified == ViewerGestureMode.CancelSwipe) {
                                if (mode != ViewerGestureMode.CancelSwipe) {
                                    verticalDrag = false
                                    mode = ViewerGestureMode.CancelSwipe
                                    onFitDragCancel()
                                }
                                startSpan = span
                                lastSpan = span
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                                continue
                            }
                            if (classified == ViewerGestureMode.Ignore) {
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                                lastSpan = span
                                continue
                            }
                            if (classified == ViewerGestureMode.Undecided) {
                                lastSpan = span
                                continue
                            }
                            if (mode != classified) {
                                lastSpan = span
                                mode = classified
                            }
                            val zoomChange = if (lastSpan > 0.01f) span / lastSpan else 1f
                            lastSpan = span
                            val centroid = event.calculateCentroid()
                            if (classified == ViewerGestureMode.PinchDismiss) {
                                zooming = true
                                val next = stepScale(liveScale, zoomChange)
                                applyPinchScale(next, centroid, box)
                                onPinchDismissProgress(1f - pinchDismissChrome(liveScale))
                                pushZoom()
                            } else if (classified == ViewerGestureMode.Zoom) {
                                zooming = true
                                val next = stepScale(liveScale, zoomChange)
                                applyPinchScale(next, centroid, box)
                                val pan = event.calculatePan()
                                if (pan != Offset.Zero && liveScale > ZOOM_SETTLE_SCALE) {
                                    val raw = ViewerOffset(liveX + pan.x, liveY + pan.y)
                                    val band = rubberBandPanOffset(
                                        offset = raw,
                                        scale = liveScale,
                                        imageWidthPx = imageSize.width,
                                        imageHeightPx = imageSize.height,
                                        viewWidthPx = box.width,
                                        viewHeightPx = box.height,
                                    )
                                    liveX = band.x
                                    liveY = band.y
                                }
                                pushZoom()
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        } else if (pressed.size == 1 && !zooming) {
                            val change = pressed.first()
                            tracker.addPointerInputChange(change)
                            val dx = change.position.x - origin.x
                            val dy = change.position.y - origin.y
                            val liveZoomed = liveScale > ZOOM_SETTLE_SCALE
                            if (liveZoomed && box.width > 0f) {
                                if (abs(dx) > slop || abs(dy) > slop) movedPastSlop = true
                                val pan = event.calculatePan()
                                val raw = ViewerOffset(liveX + pan.x, liveY + pan.y)
                                val band = rubberBandPanOffset(
                                    offset = raw,
                                    scale = liveScale,
                                    imageWidthPx = imageSize.width,
                                    imageHeightPx = imageSize.height,
                                    viewWidthPx = box.width,
                                    viewHeightPx = box.height,
                                )
                                liveX = band.x
                                liveY = band.y
                                pushZoom()
                                if (change.positionChanged()) change.consume()
                            } else if (!handedToPager && !verticalDrag) {
                                val classified = classifyViewerGesture(
                                    pointerCount = 1,
                                    spanDeltaPx = 0f,
                                    slopPx = slop,
                                    dx = dx,
                                    dy = dy,
                                    zoomed = startedZoomed,
                                    allowClose = prefs.allowSwipeDownClose,
                                    swipeInProgress = false,
                                )
                                when (classified) {
                                    ViewerGestureMode.Pager -> handedToPager = true
                                    ViewerGestureMode.SwipeDismiss -> {
                                        verticalDrag = true
                                        mode = ViewerGestureMode.SwipeDismiss
                                    }
                                    ViewerGestureMode.Undecided -> {
                                        if (abs(dy) > abs(dx) && dy < 0f &&
                                            (abs(dx) > slop || abs(dy) > slop)
                                        ) {
                                            verticalDrag = true
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                            if (verticalDrag) {
                                val pan = event.calculatePan()
                                val allowDown = prefs.allowSwipeDownClose || gesturePose.dismiss.active
                                if (pan.y < 0f || allowDown) onFitDrag(pan.x, pan.y)
                                if (change.positionChanged()) change.consume()
                            }
                        }
                        if (pressed.isEmpty()) {
                            val now = down.uptimeMillis
                            val isDouble = pendingTap != null &&
                                now - lastTapTime <= doubleTapTimeout &&
                                (origin - lastTap).getDistance() < slop * 2
                            val tapRelease = classifyZoomRelease(
                                pinch = zooming,
                                moved = movedPastSlop,
                                handedToPager = handedToPager,
                                verticalDrag = verticalDrag,
                                liveScale = liveScale,
                                doubleTap = isDouble && box.width > 0f,
                                allowDoubleTap = prefs.allowDoubleTap,
                            )
                            if (tapRelease == ZoomRelease.Reset ||
                                tapRelease == ZoomRelease.ZoomAbout ||
                                tapRelease == ZoomRelease.ArmTap ||
                                tapRelease == ZoomRelease.ToggleChrome
                            ) {
                                when (tapRelease) {
                                    ZoomRelease.Reset -> {
                                        pendingTap?.cancel()
                                        pendingTap = null
                                        animateZoom(1f, ViewerOffset.Zero, ZOOM_ANIM_MS, ZoomDecelerateEasing)
                                    }
                                    ZoomRelease.ZoomAbout -> {
                                        pendingTap?.cancel()
                                        pendingTap = null
                                        val focal = pageFocal(origin, box, liveScale, liveX, liveY)
                                        val target = doubleTapTargetScale(
                                            computeOneToOneScale(
                                                imageWidthPx = imageSize.width,
                                                imageHeightPx = imageSize.height,
                                                viewWidthPx = box.width,
                                                viewHeightPx = box.height,
                                            ),
                                        ).coerceIn(1f, PINCH_MAX_SCALE)
                                        val zoomedOffset = offsetAfterZoomAbout(
                                            currentScale = liveScale.coerceAtLeast(0.01f),
                                            targetScale = target,
                                            offset = ViewerOffset(liveX, liveY),
                                            focalX = focal.x,
                                            focalY = focal.y,
                                            viewWidthPx = box.width,
                                            viewHeightPx = box.height,
                                        )
                                        val clamped = clampPanOffset(
                                            offset = zoomedOffset,
                                            scale = target,
                                            imageWidthPx = imageSize.width,
                                            imageHeightPx = imageSize.height,
                                            viewWidthPx = box.width,
                                            viewHeightPx = box.height,
                                        )
                                        animateZoom(target, clamped, ZOOM_ANIM_MS, ZoomDecelerateEasing)
                                    }
                                    ZoomRelease.ArmTap -> {
                                        lastTapTime = now
                                        lastTap = origin
                                        pendingTap?.cancel()
                                        pendingTap = scope.launch {
                                            delay(doubleTapTimeout)
                                            onToggleChrome()
                                        }
                                    }
                                    ZoomRelease.ToggleChrome -> onToggleChrome()
                                    else -> Unit
                                }
                                break
                            }
                            val velocity = tracker.calculateVelocity()
                            val speed = hypot(velocity.x, velocity.y)
                            val pinchDismissing = mode == ViewerGestureMode.PinchDismiss
                            val swipeDismissing = mode == ViewerGestureMode.SwipeDismiss ||
                                gesturePose.dismiss.active
                            val progress = if (pinchDismissing) {
                                1f - pinchDismissChrome(liveScale)
                            } else {
                                dismissProgress(
                                    gesturePose.dismiss.x,
                                    gesturePose.dismiss.y,
                                    gesturePose.rangePx,
                                )
                            }
                            when (
                                classifyViewerRelease(
                                    scale = liveScale,
                                    zoomed = startedZoomed || liveScale > ZOOM_SETTLE_SCALE,
                                    velocityPxPerSec = speed,
                                    minFlingVelocityPxPerSec = minFling,
                                    dismissProgress = progress,
                                    dismissActive = pinchDismissing || swipeDismissing,
                                )
                            ) {
                                ViewerReleaseAction.Fling -> {
                                    val dist = flingDistancePx(speed)
                                    val end = if (speed > 0.01f) {
                                        ViewerOffset(
                                            liveX + velocity.x / speed * dist,
                                            liveY + velocity.y / speed * dist,
                                        )
                                    } else {
                                        ViewerOffset(liveX, liveY)
                                    }
                                    val clamped = clampPanOffset(
                                        offset = end,
                                        scale = liveScale,
                                        imageWidthPx = imageSize.width,
                                        imageHeightPx = imageSize.height,
                                        viewWidthPx = box.width,
                                        viewHeightPx = box.height,
                                    )
                                    animateZoom(
                                        liveScale,
                                        clamped,
                                        flingDurationMs(speed).roundToInt(),
                                        ZoomDecelerateEasing,
                                    )
                                }
                                ViewerReleaseAction.ClampPan -> {
                                    val end = clampPanOffset(
                                        offset = ViewerOffset(liveX, liveY),
                                        scale = liveScale,
                                        imageWidthPx = imageSize.width,
                                        imageHeightPx = imageSize.height,
                                        viewWidthPx = box.width,
                                        viewHeightPx = box.height,
                                    )
                                    animateZoom(liveScale, end, PAN_CLAMP_MS, ZoomDecelerateEasing)
                                }
                                ViewerReleaseAction.RestoreToFit -> {
                                    onPinchDismissProgress(0f)
                                    animateZoom(1f, ViewerOffset.Zero, ZOOM_ANIM_MS, ZoomDecelerateEasing)
                                }
                                ViewerReleaseAction.DismissToCell -> {
                                    val pose = if (pinchDismissing) {
                                        ViewerPose(
                                            translationX = liveX,
                                            translationY = liveY,
                                            scale = liveScale,
                                            cornerRadiusDp = CELL_CORNER_DP * progress,
                                            scrimAlpha = (1f - progress).coerceIn(0f, 1f),
                                            photoRect = box,
                                        )
                                    } else {
                                        null
                                    }
                                    onCommitDismiss(
                                        pose?.onScreenRect() ?: gesturePose.rect,
                                        pose?.cornerRadiusDp ?: clipRadiusDp,
                                        pose?.scrimAlpha ?: (1f - progress).coerceIn(0f, 1f),
                                        speed,
                                    )
                                }
                                ViewerReleaseAction.RestoreDismiss -> {
                                    if (pinchDismissing) {
                                        onPinchDismissProgress(0f)
                                        animateZoom(
                                            1f,
                                            ViewerOffset.Zero,
                                            DISMISS_SETTLE_MS,
                                            SlowDismissEasing,
                                        )
                                    } else {
                                        onFitDragEnd(speed)
                                    }
                                }
                                ViewerReleaseAction.None -> {
                                    if (verticalDrag) onFitDragEnd(speed)
                                }
                            }
                            break
                        }
                    }
                }
                } catch (e: CancellationException) {
                    if (gesturePose.dismiss.active) onFitDragCancel()
                    throw e
                } finally {
                    zoomUpdates.close()
                }
                }
            },
    ) {
        if (photoRect.width > 1f && photoRect.height > 1f) {
            val flying = flightRect != null
            Box(
                modifier = Modifier
                    .offset { IntOffset(photoRect.left.roundToInt(), photoRect.top.roundToInt()) }
                    .size(
                        width = with(density) { photoRect.width.toDp() },
                        height = with(density) { photoRect.height.toDp() },
                    )
                    .graphicsLayer {
                        val zoom = if (flying) 1f else scale.value
                        scaleX = zoom
                        scaleY = zoom
                        translationX = if (flying) 0f else offsetX.value
                        translationY = if (flying) 0f else offsetY.value
                        rotationZ = rotation.toFloat()
                        val radius = clipRadiusDp
                        if (radius > 0.5f) {
                            shape = RoundedCornerShape(radius.dp)
                            clip = true
                        }
                        if (shadowElevationDp > 0f) {
                            shadowElevation = shadowElevationDp.dp.toPx()
                        }
                    },
            ) {
                CoverThumbnail(
                    path = item.id,
                    mediaStoreId = item.mediaStoreId,
                    video = false,
                    contentScale = if (flying) ContentScale.Fit else ContentScale.Crop,
                    cornerRadius = 0.dp,
                    drawPlaceholder = false,
                    modifier = Modifier.fillMaxSize(),
                )
                if (failed) {
                    Text(
                        text = stringResource(R.string.viewer_decode_failed),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    DecodedMedia(
                        item = item,
                        isCurrent = isCurrent,
                        crossfade = crossfadeDecoded,
                        modifier = Modifier.fillMaxSize(),
                        onFailed = { failed = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun DecodedMedia(
    item: MediaItem,
    isCurrent: Boolean,
    crossfade: Boolean,
    modifier: Modifier = Modifier,
    onFailed: () -> Unit,
) {
    val kind = remember(item.id, item.mime) { decodeKindFor(item.id, item.mime) }
    val context = LocalContext.current
    val decodeTarget = remember(context) {
        val metrics = context.resources.displayMetrics
        minOf(maxOf(metrics.widthPixels, metrics.heightPixels), 2048)
    }
    when (kind) {
        DecodeKind.PlatformBitmap, DecodeKind.RawPlatform -> {
            var bitmap by remember(item.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(item.id) {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching { decodeViewerBitmap(item.id, decodeTarget) }.getOrNull()
                }
                bitmap = decoded
                if (decoded == null) onFailed()
            }
            RevealedCropBitmap(
                bitmap = bitmap,
                contentDescription = item.displayName,
                crossfade = crossfade,
                modifier = modifier,
            )
        }
        DecodeKind.Gif, DecodeKind.Apng, DecodeKind.AnimatedWebp, DecodeKind.AnimatedAvif, DecodeKind.Svg -> {
            val drawable = remember(item.id, kind) {
                runCatching { animatedDrawableFor(kind, item.id) }.getOrNull()
            }
            LaunchedEffect(drawable) {
                if (drawable == null) onFailed()
            }
            DisposableEffect(drawable) {
                onDispose { releaseAnimatedDrawable(drawable) }
            }
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        adjustViewBounds = true
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                },
                update = { view ->
                    if (drawable != null && view.drawable !== drawable) {
                        view.setImageDrawable(drawable)
                    }
                    if (!isCurrent) {
                        (drawable as? GifDrawable)?.stop()
                    } else if (drawable is GifDrawable && !drawable.isRunning) {
                        drawable.start()
                    }
                },
                modifier = modifier.fillMaxSize(),
            )
        }
        DecodeKind.JpegXl -> {
            var bitmap by remember(item.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(item.id) {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching { decodeViewerBitmap(item.id, decodeTarget) }.getOrNull()
                }
                bitmap = decoded
                if (decoded == null) onFailed()
            }
            RevealedCropBitmap(
                bitmap = bitmap,
                contentDescription = item.displayName,
                crossfade = crossfade,
                modifier = modifier,
            )
        }
        DecodeKind.Unsupported -> {
            LaunchedEffect(Unit) { onFailed() }
        }
    }
}

@Composable
private fun RevealedCropBitmap(
    bitmap: android.graphics.Bitmap?,
    contentDescription: String,
    crossfade: Boolean,
    modifier: Modifier,
) {
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(image, crossfade) {
        if (image == null || reveal.value >= 1f) return@LaunchedEffect
        // A fade during the flight swaps the thumb for the decode mid-morph.
        // Snap it on while the rect is moving; crossfade only after the pose settles.
        if (crossfade) reveal.animateTo(1f, tween(150)) else reveal.snapTo(1f)
    }
    val current = image
    if (current != null && reveal.value > 0f) {
        ContainImage(
            bitmap = current,
            contentDescription = contentDescription,
            alpha = reveal.value,
            modifier = modifier,
        )
    }
}

@Composable
private fun ContainImage(
    bitmap: ImageBitmap,
    contentDescription: String,
    alpha: Float,
    modifier: Modifier,
) {
    Canvas(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .semantics { this.contentDescription = contentDescription },
    ) {
        if (size.width <= 1f || size.height <= 1f || bitmap.width <= 0 || bitmap.height <= 0) return@Canvas
        val imageAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
        val viewAspect = size.width / size.height
        val dstW: Float
        val dstH: Float
        if (viewAspect > imageAspect) {
            dstH = size.height
            dstW = dstH * imageAspect
        } else {
            dstW = size.width
            dstH = dstW / imageAspect
        }
        val left = ((size.width - dstW) / 2f).roundToInt()
        val top = ((size.height - dstH) / 2f).roundToInt()
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(dstW.roundToInt().coerceAtLeast(1), dstH.roundToInt().coerceAtLeast(1)),
        )
    }
}

private fun animatedDrawableFor(kind: DecodeKind, path: String): android.graphics.drawable.Drawable? {
    return when (kind) {
        DecodeKind.Gif -> GifDrawable(path)
        DecodeKind.Apng -> APNGDrawable.fromFile(path)
        DecodeKind.AnimatedWebp -> WebPDrawable.fromFile(path)
        DecodeKind.AnimatedAvif -> AVIFDrawable.fromFile(path)
        DecodeKind.Svg -> {
            val svg = SVG.getFromInputStream(File(path).inputStream())
            val picture = svg.renderToPicture()
            android.graphics.drawable.PictureDrawable(picture)
        }
        else -> null
    }
}

private fun releaseAnimatedDrawable(drawable: android.graphics.drawable.Drawable?) {
    when (drawable) {
        is GifDrawable -> drawable.stop()
        is APNGDrawable -> drawable.stop()
        is WebPDrawable -> drawable.stop()
        is AVIFDrawable -> drawable.stop()
    }
    drawable?.callback = null
}

@Composable
private fun VideoPage(
    item: MediaItem,
    prefs: ViewerPrefs,
    viewModel: ViewerViewModel,
    isCurrent: Boolean,
    playback: Boolean,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    flightRect: ViewerRect?,
    clipRadiusDp: Float,
    shadowElevationDp: Float,
    reveal: Boolean,
    onOrientedSize: (IntSize) -> Unit,
    onFitReady: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    LaunchedEffect(item.id, isCurrent) {
        val size = withContext(Dispatchers.IO) { readOrientedVideoSize(item.id) }
        if (!isCurrent) return@LaunchedEffect
        if (size != null) onOrientedSize(IntSize(size.first, size.second))
        onFitReady()
    }
    Box(modifier = modifier) {
    if (!reveal) return@Box
    val frame = flightRect
    val framed = if (frame != null && frame.width > 1f && frame.height > 1f) {
        val rect = frame
        Modifier
            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
            .size(
                width = with(density) { rect.width.toDp() },
                height = with(density) { rect.height.toDp() },
            )
            .graphicsLayer {
                if (clipRadiusDp > 0.5f) {
                    shape = RoundedCornerShape(clipRadiusDp.dp)
                    clip = true
                }
                if (shadowElevationDp > 0f) {
                    shadowElevation = shadowElevationDp.dp.toPx()
                }
            }
    } else {
        Modifier.fillMaxSize()
    }
    if (!playback) {
        CoverThumbnail(
            path = item.id,
            mediaStoreId = item.mediaStoreId,
            video = true,
            contentScale = ContentScale.Fit,
            cornerRadius = 0.dp,
            drawPlaceholder = false,
            modifier = framed,
        )
        return@Box
    }
    if (prefs.useSystemVideoPlayer) {
        Box(
            modifier = framed.pointerInput(item.id) {
                detectTapGestures(onTap = { onToggleChrome() })
            },
            contentAlignment = Alignment.Center,
        ) {
            CoverThumbnail(
                path = item.id,
                mediaStoreId = item.mediaStoreId,
                video = true,
                contentScale = ContentScale.Fit,
                cornerRadius = 0.dp,
                drawPlaceholder = false,
                modifier = Modifier.fillMaxSize(),
            )
            if (chromeVisible) {
                TextButton(onClick = { openSystemVideo(context, item, prefs) }) {
                    Text(text = stringResource(R.string.viewer_play_system))
                }
            }
        }
        return@Box
    }
    val progressMap by viewModel.videoProgress.collectAsStateWithLifecycle()
    val player = remember(item.id) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = if (prefs.videoLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            volume = if (prefs.videoMuted) 0f else 1f
            val media = if (item.mediaStoreId != null) {
                ExoMediaItem.fromUri(
                    Uri.withAppendedPath(
                        android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        item.mediaStoreId.toString(),
                    ),
                )
            } else {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    File(item.id),
                )
                ExoMediaItem.fromUri(uri)
            }
            setMediaItem(media)
            prepare()
            val start = progressMap[item.id] ?: 0L
            if (start > 0) {
                // First frame after a resume seek is not ready yet; keep the cover up.
                seekTo(start)
            }
            playWhenReady = prefs.videoAutostart && isCurrent
        }
    }
    DisposableEffect(item.id) {
        onDispose {
            viewModel.saveVideoProgress(item.id, player.currentPosition)
            player.release()
        }
    }
    LaunchedEffect(isCurrent, prefs.videoAutostart) {
        player.playWhenReady = prefs.videoAutostart && isCurrent
        if (!isCurrent) player.pause()
    }
    var selectedSpeed by remember(item.id) { mutableFloatStateOf(1f) }
    var holdState by remember(item.id) { mutableStateOf(beginHold2x(1f).let { endHold2x(it) }) }
    var positionMs by remember(item.id) { mutableLongStateOf(0L) }
    var durationMs by remember(item.id) { mutableLongStateOf(0L) }
    var volume by remember(item.id) {
        mutableFloatStateOf(if (prefs.videoMuted) 0f else 1f)
    }
    var playing by remember(item.id) { mutableStateOf(player.isPlaying) }
    var frameReady by remember(item.id) { mutableStateOf(false) }
    fun seekVideo(position: Long) {
        frameReady = false
        player.seekTo(position)
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onRenderedFirstFrame() {
                frameReady = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val width = (videoSize.width * videoSize.pixelWidthHeightRatio).roundToInt()
                val height = videoSize.height
                if (width > 0 && height > 0 && isCurrent) {
                    onOrientedSize(IntSize(width, height))
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(item, prefs.videoMuted) {
        if (prefs.videoMuted) {
            player.volume = 0f
            volume = 0f
        } else {
            player.volume = volume
        }
    }

    LaunchedEffect(player, isCurrent) {
        while (isCurrent) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    LaunchedEffect(selectedSpeed, holdState) {
        player.setPlaybackSpeed(holdPlaybackSpeed(holdState.copy(baseSpeed = selectedSpeed)))
    }

    Box(modifier = framed) {
        if (!frameReady) {
            CoverThumbnail(
                path = item.id,
                mediaStoreId = item.mediaStoreId,
                video = true,
                contentScale = ContentScale.Fit,
                cornerRadius = 0.dp,
                // Dark hashed placeholder until the cover decode lands — never a void black frame.
                drawPlaceholder = true,
                modifier = Modifier.fillMaxSize(),
            )
        }
        AndroidView(
            factory = { ctx ->
                android.view.LayoutInflater.from(ctx)
                    .inflate(R.layout.viewer_player_view, null, false)
                    .let { it as PlayerView }
                    .apply {
                        this.player = player
                        useController = false
                        isClickable = false
                        isFocusable = false
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.alpha = if (frameReady) 1f else 0f
            },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(item.id) {
                    detectTapGestures(
                        onTap = { onToggleChrome() },
                    )
                }
                .pointerInput(item.id) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val timedOut = withTimeoutOrNull(500) {
                            waitForUpOrCancellation()
                        }
                        if (timedOut == null) {
                            holdState = beginHold2x(selectedSpeed)
                            player.setPlaybackSpeed(holdPlaybackSpeed(holdState))
                            waitForUpOrCancellation()
                            holdState = endHold2x(holdState)
                            player.setPlaybackSpeed(holdPlaybackSpeed(holdState))
                        }
                    }
                }
                .pointerInput(item.id, prefs.videoMuted) {
                    if (prefs.videoMuted) return@pointerInput
                    detectVerticalDragGestures { _, dragAmount ->
                        volume = volumeAfterVerticalDrag(volume, dragAmount)
                        player.volume = volume
                    }
                },
        )
        // Cover (with placeholder) or the first frame is always under the controls.
        if (chromeVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 80.dp)
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (durationMs > 0L) {
                    Slider(
                        value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                        onValueChange = { value ->
                            positionMs = value.toLong()
                            seekVideo(positionMs)
                        },
                        valueRange = 0f..durationMs.toFloat().coerceAtLeast(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        VIDEO_SPEED_CHOICES.forEach { speed ->
                            TextButton(
                                onClick = {
                                    selectedSpeed = speed
                                    if (!holdState.holding) {
                                        holdState = endHold2x(beginHold2x(speed))
                                    }
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.viewer_video_speed, speed),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    ViewerAction(
                        painter = rememberVectorPainter(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow),
                        label = stringResource(
                            if (playing) R.string.viewer_pause else R.string.viewer_play,
                        ),
                        onClick = {
                            if (player.isPlaying) player.pause() else player.play()
                        },
                    )
                    TextButton(onClick = { openSystemVideo(context, item, prefs) }) {
                        Text(
                            text = stringResource(R.string.viewer_play_system),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
    }
}

private fun sharedTween() = tween<Float>(MEDIA_SHARED_DURATION_MS, easing = MediaSharedEasing)

private val ZoomDecelerateEasing = Easing { fraction -> decelerate(fraction) }

private val FastDismissEasing = CubicBezierEasing(
    FastSettleBezier.x1,
    FastSettleBezier.y1,
    FastSettleBezier.x2,
    FastSettleBezier.y2,
)

private val SlowDismissEasing = CubicBezierEasing(
    SlowSettleBezier.x1,
    SlowSettleBezier.y1,
    SlowSettleBezier.x2,
    SlowSettleBezier.y2,
)

/** 程序化翻页曲线（文档 §11.1）。 */
private val AccelerateDecelerateEasing = Easing { accelerateDecelerate(it) }

@Composable
private fun ViewerAction(
    painter: Painter,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Icon(painter = painter, contentDescription = label, tint = tint)
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun openSystemVideo(
    context: android.content.Context,
    item: MediaItem,
    prefs: ViewerPrefs,
) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        if (item.mediaStoreId != null) {
            setDataAndType(
                Uri.withAppendedPath(
                    android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    item.mediaStoreId.toString(),
                ),
                item.mime.ifBlank { "video/*" },
            )
        } else {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(item.id),
            )
            setDataAndType(uri, item.mime.ifBlank { "video/*" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // ignore
    }
    @Suppress("UNUSED_VARIABLE")
    val ignored = prefs
}
