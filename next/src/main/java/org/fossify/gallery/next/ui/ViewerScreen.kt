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
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.withTimeoutOrNull
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.caverock.androidsvg.SVG
import com.github.penfeizhou.animation.apng.APNGDrawable
import com.github.penfeizhou.animation.avif.AVIFDrawable
import com.github.penfeizhou.animation.webp.WebPDrawable
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.R
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.viewer.DETAILS_SHEET_HALF
import org.fossify.gallery.next.viewer.DecodeKind
import org.fossify.gallery.next.viewer.MediaDetails
import org.fossify.gallery.next.viewer.ViewerOffset
import org.fossify.gallery.next.viewer.ViewerSession
import org.fossify.gallery.next.viewer.ViewerViewModel
import org.fossify.gallery.next.viewer.SlideshowAnimation
import org.fossify.gallery.next.viewer.VIDEO_SPEED_CHOICES
import org.fossify.gallery.next.viewer.applyCutoutPreference
import org.fossify.gallery.next.viewer.beginHold2x
import org.fossify.gallery.next.viewer.chromeHiddenByPagerOffset
import org.fossify.gallery.next.viewer.clampPanOffset
import org.fossify.gallery.next.viewer.computeOneToOneScale
import org.fossify.gallery.next.viewer.decodeKindFor
import org.fossify.gallery.next.viewer.doubleTapTargetScale
import org.fossify.gallery.next.viewer.endHold2x
import org.fossify.gallery.next.viewer.holdPlaybackSpeed
import org.fossify.gallery.next.viewer.loadMediaDetails
import org.fossify.gallery.next.viewer.offsetAfterZoomAbout
import org.fossify.gallery.next.viewer.orientationFlag
import org.fossify.gallery.next.viewer.restoreCutoutMode
import org.fossify.gallery.next.viewer.rubberBandPanOffset
import org.fossify.gallery.next.viewer.settleDetailsSheetFraction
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
    var dismissDragY by remember { mutableFloatStateOf(0f) }
    var entered by remember { mutableStateOf(false) }
    var transitionSettled by remember { mutableStateOf(false) }
    val predictive = remember { Animatable(0f) }
    var predictiveFromRight by remember { mutableStateOf(false) }
    var predictiveActive by remember { mutableStateOf(false) }
    val sharedOpen = LocalMediaSharedOpen.current
    val sharedScope = LocalSharedTransitionScope.current
    LaunchedEffect(Unit) { entered = true }
    DisposableEffect(Unit) {
        onDispose {
            sharedOpen.viewerHolds = false
            sharedOpen.id = null
        }
    }
    LaunchedEffect(Unit) {
        delay(MEDIA_SHARED_DURATION_MS.toLong())
        transitionSettled = true
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPageOffsetFraction }
            .collect { offset ->
                if (chromeHiddenByPagerOffset(offset)) {
                    chromeVisible = false
                }
            }
    }
    LaunchedEffect(slideshowActive) {
        if (slideshowActive) chromeVisible = false
    }
    LaunchedEffect(closing) {
        if (!closing) return@LaunchedEffect
        delay(MEDIA_SHARED_DURATION_MS.toLong())
        sharedOpen.viewerHolds = false
        sharedOpen.id = null
        onClose()
    }
    LaunchedEffect(pagerState.currentPage) {
        val pageId = session.ids.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        if (closing || pageId == sharedOpen.id) return@LaunchedEffect
        // Paging is a different item, not a bounds flight. Snap, then arm the next close.
        sharedOpen.animate = false
        sharedOpen.id = pageId
        sharedOpen.viewerHolds = true
        delay(32)
        if (!closing) sharedOpen.animate = true
    }
    fun requestClose() {
        if (closing) return
        sharedOpen.animate = true
        sharedOpen.id = session.ids.getOrNull(pagerState.currentPage)
        // Keep the viewer as the drawn shared element so the photo flies back
        // into the cell. The cell is revealed when the flight ends.
        sharedOpen.viewerHolds = true
        closing = true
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
                // Continue into the shared-element return instead of springing the
                // card to a 10% scale and then popping it off (the hitch at release).
                predictiveActive = false
                predictive.snapTo(0f)
                requestClose()
            }
        } catch (e: CancellationException) {
            if (sheetOpen && sheetFraction < sheetStart) {
                val restoreFrom = sheetFraction
                scope.launch {
                    animate(restoreFrom, sheetStart, animationSpec = spring()) { value, _ ->
                        sheetFraction = value
                    }
                }
            } else if (predictive.value > 0f) {
                scope.launch {
                    predictive.animateTo(
                        0f,
                        animationSpec = tween(MEDIA_SHARED_DURATION_MS, easing = MediaSharedEasing),
                    )
                    predictiveActive = false
                }
            } else {
                predictiveActive = false
            }
            throw e
        }
    }
    val appear by animateFloatAsState(
        targetValue = when {
            closing -> 0f
            entered -> 1f
            else -> 0f
        },
        animationSpec = tween(MEDIA_SHARED_DURATION_MS, easing = MediaSharedEasing),
        label = "viewerAppear",
    )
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
                SlideshowAnimation.Slide -> pagerState.animateScrollToPage(page = next)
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

    fun applyVerticalDrag(amount: Float, viewportH: Float) {
        if (pageZoomed || viewportH <= 0f) return
        if (dismissDragY > 0f) {
            dismissDragY = (dismissDragY + amount).coerceAtLeast(0f)
            return
        }
        val next = sheetFraction - amount / viewportH
        if (next < 0f && amount > 0f) {
            sheetFraction = 0f
            if (prefs.allowSwipeDownClose) {
                dismissDragY = (-next * viewportH).coerceAtLeast(0f)
            }
        } else {
            sheetFraction = next.coerceIn(0f, DETAILS_SHEET_HALF)
        }
    }

    fun settleVerticalDrag() {
        scope.launch {
            if (dismissDragY > SWIPE_DISMISS_PX) {
                requestClose()
                return@launch
            }
            val dismissStart = dismissDragY
            if (dismissStart > 0f) {
                animate(dismissStart, 0f, animationSpec = spring()) { value, _ ->
                    dismissDragY = value
                }
            }
            val start = sheetFraction
            val target = settleDetailsSheetFraction(start)
            if (start != target) {
                animate(start, target, animationSpec = spring()) { value, _ ->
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
            animate(start, DETAILS_SHEET_HALF, animationSpec = spring()) { value, _ ->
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
                        alpha = appear
                        val scale = 0.38f + 0.62f * appear
                        scaleX = scale
                        scaleY = scale
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (predictiveActive) {
                    Modifier.predictiveBackLayer(predictive) { predictiveFromRight }
                } else {
                    Modifier
                },
            ),
    ) {
        val viewportH = constraints.maxHeight.toFloat()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Draw-phase: gesture samples must not recompose the pager.
                    alpha = (appear * (1f - predictive.value)).coerceIn(0f, 1f)
                }
                .background(MaterialTheme.colorScheme.scrim),
        )
        val hideAdjacentPages = predictiveActive || closing || !transitionSettled
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = slideshowFadeAlpha
                    translationY = -sheetFraction * viewportH / 2f
                },
            userScrollEnabled = !pageZoomed && sheetFraction < 0.05f && !hideAdjacentPages,
            key = { session.ids[it] },
            // Hide neighboring pages during shared open/close and predictive dismiss.
            beyondViewportPageCount = if (hideAdjacentPages) 0 else 1,
        ) { page ->
            val id = session.ids[page]
            val item = itemsById[id]
            val isCurrent = page == pagerState.currentPage
            val pageModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Keep non-current pages fully hidden while transitioning.
                    alpha = if (!isCurrent && hideAdjacentPages) 0f else 1f
                }
                .then(
                    if (isCurrent) {
                        Modifier.mediaSharedBounds(
                            id,
                            visible = sharedOpen.viewerHolds,
                        )
                    } else {
                        Modifier
                    },
                )
            if (item == null) {
                MissingPage(modifier = pageModifier)
            } else if (item.kind == MediaKind.Video) {
                VideoPage(
                    item = item,
                    prefs = prefs,
                    viewModel = viewModel,
                    isCurrent = isCurrent,
                    playback = isCurrent && transitionSettled && !closing,
                    chromeVisible = chromeVisible,
                    onToggleChrome = ::toggleChrome,
                    modifier = pageModifier,
                )
            } else {
                ImagePage(
                    item = item,
                    rotation = rotations[id] ?: 0,
                    prefs = prefs,
                    isCurrent = isCurrent,
                    presentFull = isCurrent && transitionSettled,
                    oneToOneTick = oneToOneTick,
                    dismissDragY = if (isCurrent) dismissDragY else 0f,
                    onZoomedChanged = { zoomed ->
                        if (isCurrent) pageZoomed = zoomed
                    },
                    onToggleChrome = ::toggleChrome,
                    onFitVerticalDrag = { amount -> applyVerticalDrag(amount, viewportH) },
                    onFitVerticalDragEnd = ::settleVerticalDrag,
                    onFitVerticalDragCancel = {
                        dismissDragY = 0f
                        sheetFraction = settleDetailsSheetFraction(sheetFraction)
                    },
                    modifier = pageModifier,
                )
            }
        }

        if (chromeVisible && !predictiveActive && !closing) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = appear }
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::requestClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.viewer_close),
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
                Text(
                    text = if (whenMs != null) formatEpochMillis(whenMs) else "",
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.inverseOnSurface,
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
                ) {
                    Icon(
                        imageVector = if (favorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = stringResource(
                            if (favorited) R.string.action_unfavorite else R.string.action_favorite,
                        ),
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                            tint = MaterialTheme.colorScheme.inverseOnSurface,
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
                    .graphicsLayer { alpha = appear }
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f))
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerAction(
                    icon = Icons.Filled.Share,
                    label = stringResource(R.string.action_share),
                    onClick = {
                        val item = currentItem ?: return@ViewerAction
                        onShare(listOf(item.id))
                    },
                )
                ViewerAction(
                    icon = Icons.Filled.Edit,
                    label = stringResource(R.string.edit_title),
                    onClick = { if (currentItem != null) onEdit(currentItem) },
                )
                ViewerAction(
                    icon = Icons.Filled.Info,
                    label = stringResource(R.string.viewer_details),
                    onClick = { openDetailsSheet() },
                )
                ViewerAction(
                    icon = Icons.Filled.Delete,
                    label = stringResource(R.string.action_delete),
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
                                        dismissDragY = 0f
                                        sheetFraction = settleDetailsSheetFraction(sheetFraction)
                                    },
                                    onVerticalDrag = { _, amount ->
                                        applyVerticalDrag(amount, viewportH)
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
    presentFull: Boolean,
    oneToOneTick: Int,
    dismissDragY: Float,
    onZoomedChanged: (Boolean) -> Unit,
    onToggleChrome: () -> Unit,
    onFitVerticalDrag: (Float) -> Unit,
    onFitVerticalDragEnd: () -> Unit,
    onFitVerticalDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(ViewerOffset.Zero) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var viewSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
    var imageSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()

    fun springOffsetToBounds() {
        val start = offset
        val end = clampPanOffset(
            offset = start,
            scale = scale,
            imageWidthPx = imageSize.width,
            imageHeightPx = imageSize.height,
            viewWidthPx = viewSize.width.toFloat(),
            viewHeightPx = viewSize.height.toFloat(),
        )
        if (start == end) return
        scope.launch {
            animate(0f, 1f, animationSpec = spring()) { t, _ ->
                offset = ViewerOffset(
                    x = start.x + (end.x - start.x) * t,
                    y = start.y + (end.y - start.y) * t,
                )
            }
        }
    }

    fun applyScaleAbout(targetScale: Float, focalX: Float, focalY: Float) {
        val nextScale = targetScale.coerceIn(1f, 8f)
        val viewW = viewSize.width.toFloat()
        val viewH = viewSize.height.toFloat()
        if (nextScale <= 1.05f) {
            scale = 1f
            offset = ViewerOffset.Zero
            return
        }
        val zoomed = offsetAfterZoomAbout(
            currentScale = scale.coerceAtLeast(0.01f),
            targetScale = nextScale,
            offset = offset,
            focalX = focalX,
            focalY = focalY,
            viewWidthPx = viewW,
            viewHeightPx = viewH,
        )
        scale = nextScale
        offset = clampPanOffset(
            offset = zoomed,
            scale = nextScale,
            imageWidthPx = imageSize.width,
            imageHeightPx = imageSize.height,
            viewWidthPx = viewW,
            viewHeightPx = viewH,
        )
    }

    LaunchedEffect(item.id) {
        imageSize = withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(item.id, options)
            IntSize(options.outWidth.coerceAtLeast(0), options.outHeight.coerceAtLeast(0))
        }
    }

    LaunchedEffect(oneToOneTick, isCurrent) {
        if (!isCurrent || oneToOneTick == 0 || !prefs.allowOneToOne) return@LaunchedEffect
        if (viewSize.width <= 0 || viewSize.height <= 0) return@LaunchedEffect
        val target = computeOneToOneScale(
            imageWidthPx = imageSize.width,
            imageHeightPx = imageSize.height,
            viewWidthPx = viewSize.width.toFloat(),
            viewHeightPx = viewSize.height.toFloat(),
        )
        applyScaleAbout(target, viewSize.width / 2f, viewSize.height / 2f)
    }

    LaunchedEffect(scale, isCurrent) {
        if (isCurrent) onZoomedChanged(scale > 1.05f)
    }

    Box(
        modifier = modifier
            .onSizeChanged { viewSize = it }
            .pointerInput(item.id, prefs.allowZoom) {
                if (!prefs.allowZoom) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (scale > 1.05f) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid()
                            val nextScale = (scale * zoomChange).coerceIn(1f, 8f)
                            if (abs(zoomChange - 1f) > 0.001f) {
                                applyScaleAbout(nextScale, centroid.x, centroid.y)
                            }
                            if (nextScale <= 1.05f) {
                                scale = 1f
                                offset = ViewerOffset.Zero
                            } else {
                                val raw = ViewerOffset(offset.x + panChange.x, offset.y + panChange.y)
                                offset = rubberBandPanOffset(
                                    offset = raw,
                                    scale = scale,
                                    imageWidthPx = imageSize.width,
                                    imageHeightPx = imageSize.height,
                                    viewWidthPx = viewSize.width.toFloat(),
                                    viewHeightPx = viewSize.height.toFloat(),
                                )
                            }
                            event.changes.forEach {
                                if (it.positionChanged()) it.consume()
                            }
                            if (event.changes.none { it.pressed }) break
                        }
                        springOffsetToBounds()
                    } else {
                        var zoom = 1f
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                zoom *= event.calculateZoom()
                                if (abs(1f - zoom) > 0.02f) {
                                    event.changes.forEach {
                                        if (it.positionChanged()) it.consume()
                                    }
                                    val centroid = event.calculateCentroid()
                                    applyScaleAbout(zoom.coerceIn(1f, 8f), centroid.x, centroid.y)
                                }
                            }
                            if (pressed == 0) break
                        }
                    }
                }
            }
            .pointerInput(item.id, prefs.allowDoubleTap) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tap ->
                        if (!prefs.allowDoubleTap) return@detectTapGestures
                        if (scale > 1.1f) {
                            applyScaleAbout(1f, tap.x, tap.y)
                        } else {
                            val one = computeOneToOneScale(
                                imageWidthPx = imageSize.width,
                                imageHeightPx = imageSize.height,
                                viewWidthPx = viewSize.width.toFloat(),
                                viewHeightPx = viewSize.height.toFloat(),
                            )
                            applyScaleAbout(doubleTapTargetScale(one), tap.x, tap.y)
                        }
                    },
                )
            }
            .pointerInput(item.id, prefs.allowSwipeDownClose, isCurrent, scale > 1.05f) {
                if (!isCurrent || scale > 1.05f) return@pointerInput
                if (!prefs.allowSwipeDownClose) {
                    detectVerticalDragGestures(
                        onDragEnd = { onFitVerticalDragEnd() },
                        onDragCancel = { onFitVerticalDragCancel() },
                        onVerticalDrag = { _, amount ->
                            if (amount < 0f) onFitVerticalDrag(amount)
                        },
                    )
                } else {
                    detectVerticalDragGestures(
                        onDragEnd = { onFitVerticalDragEnd() },
                        onDragCancel = { onFitVerticalDragCancel() },
                        onVerticalDrag = { _, amount -> onFitVerticalDrag(amount) },
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        CoverThumbnail(
            path = item.id,
            mediaStoreId = item.mediaStoreId,
            video = false,
            contentScale = ContentScale.Fit,
            cornerRadius = 0.dp,
            modifier = Modifier.fillMaxSize(),
        )
        if (failed) {
            Text(
                text = stringResource(R.string.viewer_decode_failed),
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else if (presentFull) {
            DecodedMedia(
                item = item,
                isCurrent = isCurrent,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y + dismissDragY
                    rotationZ = rotation.toFloat()
                    alpha = (1f - dismissDragY / 900f).coerceIn(0.45f, 1f)
                },
                onFailed = { failed = true },
            )
        }
    }
}

@Composable
private fun DecodedMedia(
    item: MediaItem,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    onFailed: () -> Unit,
) {
    val kind = remember(item.id, item.mime) { decodeKindFor(item.id, item.mime) }
    when (kind) {
        DecodeKind.PlatformBitmap, DecodeKind.RawPlatform -> {
            var bitmap by remember(item.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(item.id) {
                bitmap = withContext(Dispatchers.IO) {
                    runCatching { decodeViewerBitmap(item.id, 2048) }.getOrNull()
                }
                if (bitmap == null) onFailed()
            }
            val bmp = bitmap
            if (bmp != null) {
                androidx.compose.foundation.Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = item.displayName,
                    modifier = modifier.fillMaxSize(),
                )
            }
        }
        DecodeKind.Gif, DecodeKind.Apng, DecodeKind.AnimatedWebp, DecodeKind.AnimatedAvif, DecodeKind.Svg -> {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        adjustViewBounds = true
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }
                },
                update = { view ->
                    try {
                        val drawable = when (kind) {
                            DecodeKind.Gif -> GifDrawable(item.id)
                            DecodeKind.Apng -> APNGDrawable.fromFile(item.id)
                            DecodeKind.AnimatedWebp -> WebPDrawable.fromFile(item.id)
                            DecodeKind.AnimatedAvif -> AVIFDrawable.fromFile(item.id)
                            DecodeKind.Svg -> {
                                val svg = SVG.getFromInputStream(File(item.id).inputStream())
                                val picture = svg.renderToPicture()
                                android.graphics.drawable.PictureDrawable(picture)
                            }
                            else -> null
                        }
                        view.setImageDrawable(drawable)
                        if (!isCurrent) {
                            (drawable as? GifDrawable)?.stop()
                        }
                    } catch (_: Exception) {
                        onFailed()
                    }
                },
                modifier = modifier.fillMaxSize(),
            )
        }
        DecodeKind.JpegXl -> {
            var bitmap by remember(item.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(item.id) {
                bitmap = withContext(Dispatchers.IO) {
                    runCatching { decodeViewerBitmap(item.id, 2048) }.getOrNull()
                }
                if (bitmap == null) onFailed()
            }
            val bmp = bitmap
            if (bmp != null) {
                androidx.compose.foundation.Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = item.displayName,
                    modifier = modifier.fillMaxSize(),
                )
            }
        }
        DecodeKind.Unsupported -> {
            LaunchedEffect(Unit) { onFailed() }
        }
    }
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    if (!playback) {
        CoverThumbnail(
            path = item.id,
            mediaStoreId = item.mediaStoreId,
            video = true,
            contentScale = ContentScale.Fit,
            cornerRadius = 0.dp,
            modifier = modifier,
        )
        return
    }
    if (prefs.useSystemVideoPlayer) {
        Box(
            modifier = modifier.pointerInput(item.id) {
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
                modifier = Modifier.fillMaxSize(),
            )
            if (chromeVisible) {
                TextButton(onClick = { openSystemVideo(context, item, prefs) }) {
                    Text(text = stringResource(R.string.viewer_play_system))
                }
            }
        }
        return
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
            if (start > 0) seekTo(start)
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
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onRenderedFirstFrame() {
                frameReady = true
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

    Box(modifier = modifier) {
        if (!frameReady) {
            CoverThumbnail(
                path = item.id,
                mediaStoreId = item.mediaStoreId,
                video = true,
                contentScale = ContentScale.Fit,
                cornerRadius = 0.dp,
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
                            player.seekTo(positionMs)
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
                                    color = MaterialTheme.colorScheme.inverseOnSurface,
                                )
                            }
                        }
                    }
                    ViewerAction(
                        icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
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
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                        )
                    }
                }
            }
        }
    }
}

private const val SWIPE_DISMISS_PX = 160f

@Composable
private fun ViewerAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.inverseOnSurface
    } else {
        MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.38f)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint)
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
