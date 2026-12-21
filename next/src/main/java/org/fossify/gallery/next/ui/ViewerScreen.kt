package org.fossify.gallery.next.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.SystemClock
import android.view.WindowManager
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.PlayerView
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.caverock.androidsvg.SVG
import com.github.penfeizhou.animation.apng.APNGDrawable
import com.github.penfeizhou.animation.avif.AVIFDrawable
import com.github.penfeizhou.animation.webp.WebPDrawable
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.fossify.gallery.next.R
import org.fossify.gallery.next.files.exportVideoFrame
import org.fossify.gallery.next.files.isUnderRecycle
import org.fossify.gallery.next.files.readVideoFrameTimestamps
import org.fossify.gallery.next.launchSettings
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.ui.settings.LocalDarkTheme
import org.fossify.gallery.next.userdata.MediaBackgroundMode
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.viewer.DecodeKind
import org.fossify.gallery.next.viewer.FrameNotice
import org.fossify.gallery.next.viewer.PinnedFrameClock
import org.fossify.gallery.next.viewer.canStepToNextFrame
import org.fossify.gallery.next.viewer.canStepToPreviousFrame
import org.fossify.gallery.next.viewer.frameActionsEnabled
import org.fossify.gallery.next.viewer.frameIndexAtOrBefore
import org.fossify.gallery.next.viewer.frameSeekPositionMs
import org.fossify.gallery.next.viewer.nearestFrameIndex
import org.fossify.gallery.next.viewer.MediaDetails
import org.fossify.gallery.next.viewer.ViewerOffset
import org.fossify.gallery.next.viewer.ViewerSession
import org.fossify.gallery.next.viewer.ViewerViewModel
import org.fossify.gallery.next.viewer.VideoPlayAction
import org.fossify.gallery.next.viewer.nextPlayAction
import org.fossify.gallery.next.viewer.VIDEO_SPEED_CHOICES
import org.fossify.gallery.next.viewer.applyCutoutPreference
import org.fossify.gallery.next.viewer.HOLD_2X_MS
import org.fossify.gallery.next.viewer.beginHold2x
import org.fossify.gallery.next.viewer.hold2xStarts
import org.fossify.gallery.next.viewer.scrubbedPosition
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
import org.fossify.gallery.next.viewer.clampPanOffset
import org.fossify.gallery.next.viewer.classifyViewerGesture
import org.fossify.gallery.next.viewer.classifyViewerRelease
import org.fossify.gallery.next.viewer.classifyZoomRelease
import org.fossify.gallery.next.browse.centeringShiftPx
import org.fossify.gallery.next.viewer.computeOneToOneScale
import org.fossify.gallery.next.viewer.decelerate
import org.fossify.gallery.next.viewer.decodeKindFor
import org.fossify.gallery.next.viewer.viewerDecodeTarget
import org.fossify.gallery.next.viewer.viewerHiResDecodeTarget
import org.fossify.gallery.next.viewer.VIEWER_HIRES_ZOOM_SCALE
import org.fossify.gallery.next.viewer.dismissPose
import org.fossify.gallery.next.viewer.dismissProgress
import org.fossify.gallery.next.viewer.dismissProgressVelocity
import org.fossify.gallery.next.viewer.doubleTapSlopPx
import org.fossify.gallery.next.viewer.closeMatteAlpha
import org.fossify.gallery.next.viewer.flightFrame
import org.fossify.gallery.next.viewer.FlightFrame
import org.fossify.gallery.next.viewer.CropWindow
import org.fossify.gallery.next.viewer.heroStartRect
import org.fossify.gallery.next.viewer.isFullyInside
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import org.fossify.gallery.next.viewer.doubleTapTargetScale
import org.fossify.gallery.next.viewer.flingDistancePx
import org.fossify.gallery.next.viewer.flingDurationMs
import org.fossify.gallery.next.viewer.lerpUnit
import org.fossify.gallery.next.viewer.lerpRect
import org.fossify.gallery.next.viewer.neighborPageAlpha
import org.fossify.gallery.next.viewer.endHold2x
import org.fossify.gallery.next.viewer.holdPlaybackSpeed
import org.fossify.gallery.next.viewer.loadMediaDetails
import org.fossify.gallery.next.viewer.offsetAfterZoomAbout
import org.fossify.gallery.next.viewer.offsetCenteringFocal
import org.fossify.gallery.next.viewer.onScreenRect
import org.fossify.gallery.next.viewer.offsetBy
import org.fossify.gallery.next.viewer.pointerSpan
import org.fossify.gallery.next.viewer.FastSettleBezier
import org.fossify.gallery.next.viewer.SlowSettleBezier
import org.fossify.gallery.next.viewer.useFastSettle
import org.fossify.gallery.next.viewer.stepScale
import org.fossify.gallery.next.viewer.orientationFlag
import org.fossify.gallery.next.viewer.restoreCutoutMode
import org.fossify.gallery.next.viewer.rubberBandPanOffset
import org.fossify.gallery.next.viewer.EditorEnterPose
import org.fossify.gallery.next.viewer.settleZoomTarget
import org.fossify.gallery.next.viewer.zoomedPhotoRect
import org.fossify.gallery.next.viewer.PINCH_MAX_SCALE
import org.fossify.gallery.next.viewer.volumeAfterVerticalDrag
import org.fossify.gallery.next.viewer.videoStageRect
import org.fossify.gallery.next.viewer.videoPageFocal
import org.fossify.gallery.next.viewer.settleVideoZoom
import pl.droidsonroids.gif.GifDrawable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalConfiguration
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/** Page a fling is heading for, otherwise the page that is settled. */
internal fun viewerActionPage(scrollInProgress: Boolean, targetPage: Int, currentPage: Int): Int =
    if (scrollInProgress) targetPage else currentPage

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun ViewerScreen(
    viewModel: ViewerViewModel,
    session: ViewerSession,
    itemsById: Map<String, MediaItem>,
    prefs: ViewerPrefs,
    mediaBackground: MediaBackgroundMode = MediaBackgroundMode.FollowTheme,
    onViewerPrefs: (ViewerPrefs) -> Unit = {},
    /** A save finished. The viewer is already back on screen; refresh the file. */
    onEditorSaved: () -> Unit = {},
    onClose: () -> Unit,
    /**
     * A back press that arrives while the close flight is running. The viewer cannot act
     * on it (it is already leaving) and dropping it made the activity finish instead, so
     * the host is told and pops one level once this overlay is gone.
     */
    onBackWhileClosing: () -> Unit = {},
    onShare: (List<String>) -> Unit = {},
    onDelete: (List<String>) -> Unit = {},
    onDeletePermanent: (List<String>) -> Unit = {},
    recycleRoot: String? = null,
    onToggleFavorite: (List<String>) -> Unit = {},
    favoriteIds: Set<String> = emptySet(),
    /** Live cell bounds in root space for the close flight after the grid scrolls. */
    resolveCell: (String) -> ViewerRect? = { null },
    /**
     * Side, in px, of a thumbnail on the grid this viewer opened over.
     *
     * Only used when the close has no cell to land on: the flight then falls back to a
     * square in the middle of the screen, and using the real cell size keeps it from
     * changing size when the cell appears (D067).
     */
    fallbackCellSide: () -> Float = { 0f },
) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val scope = rememberCoroutineScope()
    // Any viewer entry (grid, search results, favorites, external VIEW) dismisses the
    // IME and drops focus here, so the keyboard can never sit on top of fullscreen media.
    val dismissIme = rememberImeDismisser()
    LaunchedEffect(Unit) { dismissIme() }
    val frameSnackbar = remember { SnackbarHostState() }
    fun showFrameNotice(notice: FrameNotice) {
        scope.launch {
            when (notice) {
                is FrameNotice.Exported ->
                    frameSnackbar.showSnackbar(context.getString(R.string.viewer_frame_exported))
                FrameNotice.NeedsSetup -> {
                    val result = frameSnackbar.showSnackbar(
                        message = context.getString(R.string.viewer_frame_needs_setup),
                        actionLabel = context.getString(R.string.viewer_frame_open_settings),
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        context.launchSettings(SettingsPage.View)
                    }
                }
                FrameNotice.Unwritable ->
                    frameSnackbar.showSnackbar(context.getString(R.string.viewer_frame_unwritable))
                FrameNotice.Failed ->
                    frameSnackbar.showSnackbar(context.getString(R.string.viewer_frame_failed))
                FrameNotice.WrongSize ->
                    frameSnackbar.showSnackbar(context.getString(R.string.viewer_frame_wrong_size))
                FrameNotice.IndexFailed ->
                    frameSnackbar.showSnackbar(context.getString(R.string.viewer_frame_index_failed))
            }
        }
    }
    // Motion tokens for every flight in this screen. Read once here: the animation
    // lambdas are launched coroutines, not composition, so they cannot read the
    // theme themselves. D041.
    val motion = MaterialTheme.motionScheme
    val mediaBackdrop = rememberMediaBackdrop(mediaBackground)
    val viewerStyle = LocalThemeStyle.current
    val material2 = viewerStyle == ThemeStyle.Material2
    val fluent = viewerStyle == ThemeStyle.Fluent
    val themeIsDark = LocalDarkTheme.current
    val m2Roles = LocalM2Roles.current
    val fluentRoles = LocalFluentRoles.current
    // A dark matte under a light M2/Fluent theme still needs dark bars: reuse the dark
    // palette's roles instead of the M3 bridge's surfaceContainer/outlineVariant tokens.
    val viewerM2Roles = if (material2 && mediaBackdrop.isDark && !themeIsDark) {
        rememberM2ThemePalette(darkTheme = true).roles
    } else {
        m2Roles
    }
    val viewerFluentRoles = if (fluent && mediaBackdrop.isDark && !themeIsDark) {
        rememberFluentThemePalette(darkTheme = true).roles
    } else {
        fluentRoles
    }
    // Chrome follows the matte: a dark stage needs dark bars with light content, even
    // when the app theme itself is light.
    val chromeScheme = mediaBackdrop.chromeScheme ?: MaterialTheme.colorScheme
    // Docked chrome (D051): the bar is an opaque band, not a translucent pill, and the
    // media is fitted between the bars. Nothing is ever drawn over the picture, so the
    // scrim ramps the floating version needed are gone.
    val chromeSurface = when {
        material2 -> viewerM2Roles.viewerChrome
        fluent -> viewerFluentRoles.viewerChrome
        else -> chromeScheme.surfaceContainer
    }
    // Larger system fonts get a taller bar instead of a clipped label (D059).
    val barHeight = viewerBarHeight(rememberFontTier())
    val bottomBarHeight = barHeight
    val chromeContent = when {
        material2 -> viewerM2Roles.onTopBar
        fluent -> viewerFluentRoles.onTopBar
        else -> chromeScheme.onSurface
    }
    /** Docked bars separate from the media with a hairline, not with a shadow (D051). */
    val chromeDivider = when {
        material2 -> viewerM2Roles.divider
        fluent -> viewerFluentRoles.divider
        else -> chromeScheme.outlineVariant.copy(alpha = 0.6f)
    }
    // The status/nav icons follow the matte, not only the theme: a black stage under a light
    // theme would otherwise hide them. NextTheme owns the window flags; publishing the
    // override here keeps the viewer and the theme from fighting over the last write.
    val systemBars = LocalSystemBarAppearance.current
    DisposableEffect(mediaBackdrop.isDark) {
        systemBars.backdropDark = mediaBackdrop.isDark
        onDispose {
            if (systemBars.backdropDark == mediaBackdrop.isDark) {
                systemBars.backdropDark = null
            }
        }
    }
    val rotations by viewModel.rotations.collectAsStateWithLifecycle()
    // Oriented size per page, not just for the current one: closing right after a swipe
    // needs the size of the photo being closed on, and that page may not have reported
    // as "current" yet (D066).
    val pageSizes = remember { mutableStateMapOf<String, IntSize>() }
    // A delete from the viewer takes the row its page is drawing, a frame or two into the
    // close flight. The last copy is kept so the flight finishes on the photo the user is
    // looking at instead of on a "missing file" label (D073).
    val lastShownItems = remember { mutableStateMapOf<String, MediaItem>() }
    val pagerState = rememberPagerState(
        initialPage = session.index,
        pageCount = { session.ids.size },
    )
    var details by remember { mutableStateOf<MediaDetails?>(null) }
    var detailsError by remember { mutableStateOf(false) }
    var detailsLoading by remember { mutableStateOf(false) }
    var mapUnavailable by remember { mutableStateOf(false) }
    var pageZoomed by remember { mutableStateOf(false) }
    var oneToOneTick by remember { mutableIntStateOf(0) }
    var chromeVisible by remember { mutableStateOf(true) }
    var closing by remember { mutableStateOf(false) }
    var backWhileClosing by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var deleteSurface by remember { mutableStateOf(DeleteSurface.None) }
    var deleteStep by remember { mutableStateOf(DeleteCommit.None) }
    var deleteBeat by remember { mutableIntStateOf(0) }
    var deleteIds by remember { mutableStateOf<List<String>>(emptyList()) }
    // Id of the in-app video that is actually playing, if any. Keyed by id so a
    // neighbour page leaving the pager cannot clear the page that is on screen.
    var playingVideoId by remember { mutableStateOf<String?>(null) }
    val videoHoldingScreen = playingVideoId != null
    var detailsOpen by remember { mutableStateOf(false) }
    var livePhotoRect by remember { mutableStateOf(ViewerRect.Zero) }
    var livePhotoRotation by remember { mutableFloatStateOf(0f) }
    var editorItem by remember { mutableStateOf<MediaItem?>(null) }
    var editorPose by remember { mutableStateOf(EditorEnterPose(ViewerRect.Zero, 0f)) }
    var editorRevealViewer by remember { mutableStateOf(false) }
    var dismiss by remember { mutableStateOf(DismissDrag.Zero) }
    /** The page the viewer opened on: only that one may fall back to `heroCell`. */
    val openedPage = remember { session.index }
    // Null when the viewer is not over a grid (external VIEW, or a host that has none).
    val handOff = LocalViewerLanding.current
    // The window in root space: what "the middle of the screen" means for the close (D067).
    val windowBounds = LocalWindowBounds.current
    val openWithHero = session.heroCell != null
    val cellCornerDp = session.heroCornerDp
    var transitionSettled by remember { mutableStateOf(!openWithHero) }
    var fitReady by remember { mutableStateOf(false) }
    var liveScrim by remember { mutableFloatStateOf(if (openWithHero) 0f else 1f) }
    var clipRadius by remember { mutableFloatStateOf(if (openWithHero) cellCornerDp else 0f) }
    var closeElevation by remember { mutableFloatStateOf(0f) }
    // The flight is a rect plus the source window that fills it (D065). The corner radius
    // stays a separate animation: the gesture path starts it from the finger's radius,
    // while the button path starts it from the cell's.
    var flight by remember { mutableStateOf<FlightFrame?>(null) }
    val flightClock = remember { FlightClock() }
    var orientedSize by remember { mutableStateOf(IntSize.Zero) }
    var photoAlpha by remember { mutableFloatStateOf(1f) }
    var heroFit by remember { mutableStateOf<ViewerRect?>(null) }
    var viewerOrigin by remember { mutableStateOf(Offset.Zero) }
    // [0] width, [1] height, [2] 8dp, [3] dismiss range, [4] dismiss velocity,
    // [5] top of the media viewport (the docked top bar above it).
    val gestureViewport = remember { FloatArray(6) }
    val fitHolder = remember { arrayOf(ViewerRect.Zero) }
    // Latest target fit (follows the animated video expansion). The close flight reads
    // this so closing while controls are hidden takes off from the enlarged picture.
    val liveFitHolder = remember { arrayOf(ViewerRect.Zero) }
    fun viewportFallback(): ViewerRect {
        val width = gestureViewport[0]
        val height = gestureViewport[1]
        val top = gestureViewport[5]
        return if (width > 1f && height > 1f) {
            ViewerRect(0f, top, width, top + height)
        } else {
            ViewerRect.Zero
        }
    }
    fun photoAspect(size: IntSize, fallback: ViewerRect): Float {
        if (size.width > 0 && size.height > 0) return size.width.toFloat() / size.height.toFloat()
        return fallback.aspect.takeIf { it > 0.01f } ?: 1f
    }
    /** Aspect of the photo on [pageId], falling back to whatever the viewer last saw. */
    fun aspectOf(pageId: String?, fallback: ViewerRect): Float {
        val size = pageId?.let { pageSizes[it] }
        if (size != null && size.width > 0 && size.height > 0) {
            return size.width.toFloat() / size.height.toFloat()
        }
        return photoAspect(orientedSize, fallback)
    }
    fun toViewerSpace(root: ViewerRect?): ViewerRect? {
        if (root == null) return null
        return ViewerRect(
            left = root.left - viewerOrigin.x,
            top = root.top - viewerOrigin.y,
            right = root.right - viewerOrigin.x,
            bottom = root.bottom - viewerOrigin.y,
        )
    }
    fun currentViewport(): ViewerRect {
        val width = gestureViewport[0]
        val height = gestureViewport[1]
        val top = gestureViewport[5]
        return if (width > 1f && height > 1f) {
            ViewerRect(0f, top, width, top + height)
        } else {
            ViewerRect.Zero
        }
    }
    /**
     * Where the close flight should land, in viewer space.
     *
     * [resolved] is what the grid answered after it scrolled (root space); it wins over
     * the live cell lookup because the grid has just placed the cell and knows the final
     * rect. [session.heroCell] is only a fallback for the photo the viewer opened on: it
     * is the *first* page's rect, so using it after paging would fly the close onto the
     * wrong cell (D066).
     */
    fun landingCell(resolved: ViewerRect?): ViewerRect {
        val page = pagerState.currentPage
        val id = session.ids.getOrNull(page)
        val root = resolved ?: id?.let(resolveCell) ?: session.heroCell.takeIf { page == openedPage }
        return heroStartRect(
            cell = toViewerSpace(root),
            viewport = currentViewport(),
            fallbackSidePx = fallbackCellSide(),
        )
    }

    /**
     * The page this close commits to.
     *
     * During a fling `currentPage` and `session.index` both lag: they name the page
     * leaving the screen, not the one the viewer is settling on. `targetPage` is where
     * the fling is heading, which is what the user reads as "the photo I am on".
     */
    suspend fun closingPage(): Int {
        val page = viewerActionPage(
            pagerState.isScrollInProgress,
            pagerState.targetPage,
            pagerState.currentPage,
        )
        if (page != pagerState.currentPage) pagerState.scrollToPage(page)
        // Keep the session in step before the flight reads it, instead of waiting for
        // the pager's LaunchedEffect one frame later.
        viewModel.setIndex(page)
        return page
    }

    /**
     * Ask the grid to bring [id] into view before the flight starts.
     *
     * Returns the cell rect the flight should land on. A cell already on the window
     * centre, or fully inside the window, is not asked: it was on screen, and closing
     * must not slide the list just to park it in the middle. A sliver or a cell the
     * grid has not placed still goes through the hand-off. That hand-off leaves a cell
     * at least half visible where it is, and recentres anything less. The wait is
     * bounded: a close must never be held hostage by a grid that is not there.
     */
    suspend fun land(id: String?, scrollNow: Boolean): ViewerRect? {
        val landing = handOff ?: return null
        if (id == null) return null
        // Already on the window centre: leave the grid untouched. Only the vertical axis
        // is testable, because a multi-column grid cannot centre a thumbnail across.
        val cell = resolveCell(id)
        val window = windowBounds
        val centreY = window?.centerY
        if (cell != null && centreY != null && centeringShiftPx(cell.centerY, centreY) == 0f) {
            return cell
        }
        // Fully on screen, just not centred. The flight lands on this rect; asking the
        // grid would scroll every other visible thumbnail to the middle.
        if (cell != null && window != null && cell.isFullyInside(window)) {
            return cell
        }
        return withTimeoutOrNull(LANDING_WAIT_MS) {
            landing.request(session.folderKey, id, scrollNow)
        }
    }
    LaunchedEffect(pagerState, session.ids, transitionSettled) {
        snapshotFlow {
            Triple(pagerState.isScrollInProgress, pagerState.currentPage, closing)
        }.collect { (scrolling, page, isClosing) ->
            if (isClosing || !transitionSettled) return@collect
            val fit = fitHolder[0]
            if (!scrolling && fit.width > 1f && fit.height > 1f) heroFit = fit
        }
    }
    fun finishClose() {
        dismiss = DismissDrag.Zero
        onClose()
    }

    /**
     * Terminal state of the open flight: the overlay is fully on screen, the
     * page is revealed, and pager/playback are unlocked. Every open path must
     * reach it, including a cancelled or timed-out flight — otherwise the
     * overlay stays at alpha 0 and silently eats every tap.
     */
    fun settleOpenFlight() {
        flight = null
        liveScrim = 1f
        clipRadius = 0f
        transitionSettled = true
    }

    /**
     * Shrink [from] onto [cell] and let the matte leave on a clock, not on the spring.
     *
     * The departure pose is published before [animate] so the first drawn frame is
     * still the photo the user is looking at. The matte then fades by elapsed time
     * ([closeMatteAlpha]): tying it to the spatial spring cleared the letterbox in
     * one step while the photo was still large (D073, D075).
     */
    suspend fun runCloseFlight(
        cell: ViewerRect,
        from: ViewerRect,
        aspect: Float,
        startCorner: Float,
        spec: AnimationSpec<Float>,
    ) {
        val scrimStart = liveScrim
        flightClock.cell = cell
        flightClock.fit = from
        flightClock.aspect = aspect
        flightClock.scrimFromProgress = false
        flightClock.progress.snapTo(1f)
        flightClock.scrim.snapTo(scrimStart)
        flightClock.corner.snapTo(startCorner)
        flight = null
        flightClock.driving = true
        val started = System.nanoTime()
        try {
            coroutineScope {
                launch {
                    flightClock.progress.animateTo(0f, spec)
                }
                launch {
                    while (flightClock.progress.value > 0.001f) {
                        val t = (1f - flightClock.progress.value).coerceIn(0f, 1f)
                        flightClock.corner.snapTo(lerpUnit(startCorner, cellCornerDp, t))
                        flightClock.scrim.snapTo(closeMatteAlpha(scrimStart, System.nanoTime() - started))
                        withFrameNanos { }
                    }
                }
            }
        } finally {
            flightClock.progress.snapTo(0f)
            flightClock.corner.snapTo(cellCornerDp)
            flightClock.scrim.snapTo(0f)
            liveScrim = 0f
            clipRadius = cellCornerDp
        }
        // The spring stops inside its threshold. The last drawn frame is the cell
        // the grid will show.
        val landing = handOff
        if (landing != null) {
            // The cell has been this photo's placeholder for the whole flight. Restore
            // the thumbnail while the flight still covers it, and let that frame draw,
            // before the viewer is removed. Doing both in the frame the overlay leaves
            // swaps the crop as the placeholder disappears.
            landing.clearingLandingCell = false
            withFrameNanos { }
            withFrameNanos { }
        }
    }

    fun requestClose() {
        if (closing) return
        // Same frame as `closing`: the cell the photo came from empties before the flight
        // has a frame, so the thumbnail is never "still there" once the animation is
        // running. The emptied cell paints that photo's own placeholder (D074, D075).
        handOff?.clearingLandingCell = true
        closing = true
        dismiss = DismissDrag.Zero
        chromeVisible = false
        // The sheet stays up while the grid re-centres: that scroll must not be seen (D066).
        val scrollNow = liveScrim >= 0.98f
        scope.launch {
            try {
                val page = closingPage()
                // A cell that is off screen is recentred before the flight. The scrim is
                // opaque for the whole wait, so that move stays invisible and the flight
                // lands on the cell the user will be looking at. A cell already on screen
                // is left where it is (D066).
                val landed = land(
                    id = session.ids.getOrNull(page),
                    scrollNow = scrollNow,
                )
                val viewport = currentViewport()
                val fit = liveFitHolder[0].takeIf { it.width > 1f }
                    ?: fitHolder[0].takeIf { it.width > 1f }
                    ?: viewport
                val cell = landingCell(landed)
                val aspect = aspectOf(session.ids.getOrNull(page), fit)
                runCloseFlight(
                    cell = cell,
                    from = fit,
                    aspect = aspect,
                    startCorner = clipRadius,
                    spec = CloseFlightSpec,
                )
            } finally {
                // A cancelled close flight must still dismiss, or `closing` stays
                // true and both the back handler and the overlay lock up.
                finishClose()
            }
        }
    }

    // Disk work waits until the confirm window has finished tearing down. See
    // [awaitDialogWindowGone]. The id is the one the tap captured, not whichever
    // page is current two frames later.
    LaunchedEffect(deleteBeat) {
        if (deleteBeat == 0) return@LaunchedEffect
        val step = deleteStep
        val ids = deleteIds
        if (step != DeleteCommit.ToRecycle && step != DeleteCommit.Permanent) return@LaunchedEffect
        awaitDialogWindowGone()
        if (ids.isEmpty()) return@LaunchedEffect
        if (step == DeleteCommit.ToRecycle) onDelete(ids) else onDeletePermanent(ids)
        requestClose()
    }
    // Enabled for the whole lifetime of the overlay, including the close flight. Disabling
    // it while `closing` left a window with no enabled back callback at all — the host's
    // destination handler is off while a session exists — so a second press finished the
    // activity and the app dropped to the home screen.
    BackHandler(enabled = editorItem == null) {
        if (closing) {
            if (!backWhileClosing) {
                backWhileClosing = true
                onBackWhileClosing()
            }
            return@BackHandler
        }
        requestClose()
    }
    fun toggleChrome() {
        if (!closing && !detailsOpen) chromeVisible = !chromeVisible
    }

    LaunchedEffect(pagerState.currentPage) {
        viewModel.setIndex(pagerState.currentPage)
        pageZoomed = false
    }

    /**
     * Keeps an off-screen page's thumbnail under the photo.
     *
     * Every time the pager settles on a cell that is not already on screen, that
     * thumbnail is moved to the window centre behind an opaque scrim. A cell that was
     * already visible stays put, so closing later does not find the list already
     * recentred. The page the viewer opened on is dropped: opening a photo must not
     * move the list (D067).
     */
    LaunchedEffect(session.folderKey, handOff) {
        val landing = handOff ?: return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }
            .drop(1)
            .collect { page ->
                if (closing || !transitionSettled) return@collect
                val id = session.ids.getOrNull(page) ?: return@collect
                landing.publish(session.folderKey, id)
            }
    }

    // The grid keeps its thumbnail visible until this flips: from then on the flight is
    // drawing the same pixels, so the hand-over is invisible (D068).
    //
    // Opening only. A close clears the cell through `clearingLandingCell` instead, which
    // lands in the same frame the close starts: this flag is driven by a rendered frame, so
    // it is always one frame late and the thumbnail would linger into the animation (D074).
    LaunchedEffect(flight != null, flightClock.driving, closing) {
        handOff?.flightVisible = (flight != null || flightClock.driving) && !closing
    }
    DisposableEffect(Unit) {
        onDispose { handOff?.flightVisible = false }
    }
    // A fresh session starts with its cell visible. The flag is only ever set by a close,
    // but the bridge outlives the viewer, so a session that somehow ends without a close
    // must not leave the next one's cell blank.
    LaunchedEffect(Unit) {
        handOff?.clearingLandingCell = false
    }
    DisposableEffect(Unit) {
        onDispose { handOff?.clearingLandingCell = false }
    }

    // Restore the window orientation once, when the viewer leaves.
    DisposableEffect(prefs.orientation) {
        val previous = activity?.requestedOrientation
        onDispose {
            if (previous != null) activity?.requestedOrientation = previous
            else activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // The size probe used to run on the main thread inside the page effect above,
    // i.e. a disk read on every swipe. It now runs off the main thread and only
    // writes the orientation when the value actually changes.
    LaunchedEffect(prefs.orientation, pagerState.currentPage) {
        val host = activity ?: return@LaunchedEffect
        val item = itemsById[session.ids.getOrNull(pagerState.currentPage)]
        val size = if (item != null && prefs.orientation == ViewerOrientationMode.AspectRatio) {
            withContext(Dispatchers.IO) { runCatching { readOrientedImageSize(item.id) }.getOrNull() }
        } else {
            null
        }
        val next = orientationFlag(prefs.orientation, size?.first ?: 0, size?.second ?: 0)
        if (host.requestedOrientation != next) host.requestedOrientation = next
    }

    DisposableEffect(prefs.maxBrightness, prefs.keepScreenOn, prefs.showInCutout, videoHoldingScreen) {
        val window = activity?.window
        val layout = window?.attributes
        val oldBrightness = layout?.screenBrightness
        val previousCutout = window?.let { applyCutoutPreference(it, prefs.showInCutout) }
        if (prefs.maxBrightness && layout != null && window != null) {
            layout.screenBrightness = 1f
            window.attributes = layout
        }
        // Playback holds the screen on its own. The preference still does, for stills too.
        if (prefs.keepScreenOn || videoHoldingScreen) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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

    // Docked chrome geometry (D051). The bars own the letterbox: the pager is inset by
    // their height and the media is fitted in what is left, so a bar never covers a pixel
    // and no scrim is needed. The inset belongs to the viewer, not to the bars'
    // visibility: hiding them fades them out and leaves their slots in place, so a tap
    // never resizes or shifts the picture (D080). That also holds through the close
    // flight, which is measured against this same viewport.
    val insetDensity = LocalDensity.current
    val statusInset = with(insetDensity) { WindowInsets.statusBars.getTop(this).toDp() }
    val navInset = with(insetDensity) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val hasVideoPage = currentItem?.kind == MediaKind.Video
    val topInset = ViewerTopBarHeight + statusInset
    // Only the action bar is reserved here. The transport band is drawn by the video page
    // at its own bottom edge and reserves itself there, so swiping to a photo does not
    // leave a video-sized hole in the chrome.
    val bottomInset = barHeight + navInset

    LaunchedEffect(detailsOpen, currentItem?.id) {
        val item = currentItem ?: return@LaunchedEffect
        if (!detailsOpen) return@LaunchedEffect
        details = null
        detailsError = false
        detailsLoading = true
        try {
            details = withContext(Dispatchers.IO) { loadMediaDetails(context, item) }
            detailsError = details?.readError == true
        } finally {
            detailsLoading = false
        }
    }

    fun applyDismissDrag(dx: Float, dy: Float, viewportH: Float) {
        if (pageZoomed || viewportH <= 0f) return
        if (dismiss.active) {
            dismiss = DismissDrag(dismiss.x + dx, (dismiss.y + dy).coerceAtLeast(0f))
            return
        }
        // Only a downward drag can close the viewer. An upward drag is not a
        // second surface: the details live behind the toolbar action now.
        if (dy > 0f && prefs.allowSwipeDownClose) {
            dismiss = DismissDrag(dx, dy.coerceAtLeast(0f))
            // Same frame as the first downward sample. The matte fades with the
            // finger, so the cell has to already be this photo's placeholder or
            // the thumbnail shows through beside the moving photo.
            handOff?.clearingLandingCell = true
        }
    }

    /**
     * Puts the thumbnail back after a swipe that did not close.
     *
     * [commitDismiss] also zeroes the drag, but by then [closing] is true and the
     * placeholder has to stay for the flight. Clearing it here on that path would
     * pop the thumbnail back under the shrinking photo.
     */
    fun restoreDismissPlaceholder() {
        if (!closing) handOff?.clearingLandingCell = false
    }

    suspend fun animateDismissBack(start: DismissDrag) {
        if (start.active) {
            animate(
                0f,
                1f,
                animationSpec = motion.slowSpatialSpec<Float>(),
            ) { t, _ ->
                dismiss = DismissDrag(
                    lerpUnit(start.x, 0f, t),
                    lerpUnit(start.y, 0f, t),
                )
            }
        }
        dismiss = DismissDrag.Zero
        restoreDismissPlaceholder()
    }

    fun commitDismiss(rect: ViewerRect, cornerDp: Float, scrimFraction: Float, velocityPxPerSec: Float) {
        if (closing) return
        handOff?.clearingLandingCell = true
        closing = true
        // The gesture pose is cleared below (`dismiss` goes to zero, which drops
        // `liveSwipePose`). The flight layer has to already be that rect in this
        // same snapshot, or the photo snaps back to the fit rect for however long
        // `land()` spends asking the grid (D075).
        flight = FlightFrame(rect, CropWindow.Full)
        // `dismissFade` is about to become 1. Keep the product equal to the veil
        // the finger already revealed, instead of flashing the matte back to opaque
        // and then cutting it off.
        liveScrim = scrimFraction.coerceIn(0f, 1f)
        dismiss = DismissDrag.Zero
        chromeVisible = false
        // A committed swipe already shows the grid behind the shrinking photo, so
        // scrolling now would be visible. The grid is asked to reveal the cell once this
        // overlay is gone instead (D066).
        val scrollNow = scrimFraction >= 0.98f
        scope.launch {
            try {
                val page = if (pagerState.isScrollInProgress) {
                    pagerState.currentPage.also { pagerState.scrollToPage(it) }
                } else {
                    pagerState.currentPage
                }
                val closingId = session.ids.getOrNull(page)
                val landed = land(closingId, scrollNow)
                val cell = landingCell(landed)
                val aspect = aspectOf(closingId, rect)
                val dismissFastPx = gestureViewport[4]
                val fastSettle = useFastSettle(velocityPxPerSec, dismissFastPx)
                // A fast fling still settles on a stiffer spring. Both are critically
                // damped, so neither one travels past the cell.
                runCloseFlight(
                    cell = cell,
                    from = rect,
                    aspect = aspect,
                    startCorner = cornerDp,
                    spec = if (fastSettle) CloseFlightFastSpec else CloseFlightSpec,
                )
            } finally {
                finishClose()
            }
        }
    }

    fun settleVerticalDrag(velocityPxPerSec: Float = 0f) {
        val dismissStart = dismiss
        scope.launch { animateDismissBack(dismissStart) }
    }

    fun openDetailsSheet() {
        if (currentItem == null) return
        details = null
        detailsError = false
        detailsOpen = true
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val root = coordinates.positionInRoot()
                viewerOrigin = Offset(root.x, root.y)
            },
    ) {
        val viewportW = constraints.maxWidth.toFloat()
        val viewportH = constraints.maxHeight.toFloat()
        val density = LocalDensity.current
        val eightDpPx = with(density) { 8.dp.toPx() }
        val dismissRangePx = with(density) { DISMISS_RANGE_DP.dp.toPx() }
        val dismissFastPx = with(density) { DISMISS_FAST_VELOCITY_DP.dp.toPx() }
        // Hiding the chrome on a video page reclaims the docked bars and the transport
        // band, so the picture refits the whole window instead of keeping their slots
        // (images still follow D080). The value is frozen once a close starts, so the
        // close flight keeps measuring the viewport it took off from.
        var frozenVideoExpand by remember { mutableFloatStateOf(0f) }
        val videoExpand by animateFloatAsState(
            targetValue = when {
                closing -> frozenVideoExpand
                hasVideoPage && transitionSettled && !chromeVisible -> 1f
                else -> 0f
            },
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "video-expand",
        )
        SideEffect { if (!closing) frozenVideoExpand = videoExpand }
        val expandFraction = videoExpand.coerceIn(0f, 1f)
        val videoTopInset = topInset * (1f - expandFraction)
        val videoBottomInset = bottomInset * (1f - expandFraction)
        val videoTransportDp = if (!prefs.useSystemVideoPlayer) {
            VideoTransportHeight * (1f - expandFraction)
        } else {
            0.dp
        }
        val currentTopInset = if (hasVideoPage) videoTopInset else topInset
        val currentBottomInset = if (hasVideoPage) videoBottomInset else bottomInset
        val currentTransportDp = if (hasVideoPage) videoTransportDp else 0.dp
        // The media viewport: the window minus the docked bars. Every rect that leaves this
        // screen (fit, flight, landing cell) is expressed in it, so the bars are simply not
        // part of the picture's world.
        val mediaTopPx = with(density) { currentTopInset.toPx() }
        val mediaBottomPx = with(density) { currentBottomInset.toPx() }
        val mediaHeight = (viewportH - mediaTopPx - mediaBottomPx).coerceAtLeast(1f)
        gestureViewport[0] = viewportW
        gestureViewport[1] = mediaHeight
        gestureViewport[2] = eightDpPx
        gestureViewport[3] = dismissRangePx
        gestureViewport[4] = dismissFastPx
        gestureViewport[5] = mediaTopPx
        // A video's picture stops above its transport band. The fit rect has to
        // match that, or the open flight lands too low and the picture jumps up
        // when the band takes its place (D076). The band shrinks with the chrome hide
        // animation so the picture grows into the reclaimed strip.
        val liveTransportPx = with(density) { currentTransportDp.toPx() }
        val pictureHeight = (mediaHeight - liveTransportPx).coerceAtLeast(1f)
        val fitNow = centeredFitRect(
            viewportWidth = viewportW,
            viewportHeight = pictureHeight,
            imageWidthPx = orientedSize.width,
            imageHeightPx = orientedSize.height,
        ).offsetBy(0f, mediaTopPx)
        liveFitHolder[0] = fitNow
        // Cell → fit open flight. Keyed on Unit, i.e. once per viewer entry, on
        // purpose: the previous version also keyed on fitReady/orientedSize, so
        // the page reporting its decoded size a frame into the flight restarted
        // the effect, cancelled `animate` mid-way, and left the overlay at alpha
        // 0. An alpha-0 overlay draws nothing but still consumes every tap —
        // which is exactly "tapping a photo does not open the viewer". Keeping
        // `session` out of the key also stops a page swipe (which rewrites the
        // session index) from replaying the flight.
        LaunchedEffect(Unit) {
            if (!openWithHero) {
                settleOpenFlight()
                return@LaunchedEffect
            }
            val hero = session.heroCell
            val heroItem = session.ids.getOrNull(openedPage)?.let { itemsById[it] }
            // Warm the hero cover while the page reports its size. A grid cell hit is
            // synchronous, a disk hit is a few ms; without this a cold video first
            // frame decoded too late and the open flight had nothing to fly.
            val coverWarm = if (heroItem != null) {
                launch {
                    prefetchCoverThumbnail(
                        resolver = context.contentResolver,
                        path = heroItem.id,
                        mediaStoreId = heroItem.mediaStoreId,
                        video = heroItem.kind == MediaKind.Video,
                        modifiedAt = heroItem.modifiedAt,
                        filesDir = context.filesDir,
                    )
                }
            } else {
                null
            }
            if (orientedSize.width <= 0) {
                val openedItem = session.ids.getOrNull(openedPage)?.let { itemsById[it] }
                if (openedItem != null && openedItem.kind != MediaKind.Video) {
                    val seeded = withContext(Dispatchers.IO) { readOrientedImageSize(openedItem.id) }
                    if (seeded != null && orientedSize.width <= 0 && !closing) {
                        orientedSize = IntSize(seeded.first, seeded.second)
                    }
                }
            }
            // Small bounded wait: the page reports its oriented size from disk.
            val ready = withTimeoutOrNull(OPEN_FLIGHT_WAIT_MS) {
                snapshotFlow { fitReady || orientedSize.width > 0 }.first { it }
            }
            // Back pressed while waiting: the close flight owns the scrim now.
            if (closing) return@LaunchedEffect
            if (coverWarm != null) {
                withTimeoutOrNull(OPEN_COVER_WAIT_MS) { coverWarm.join() }
                if (closing) return@LaunchedEffect
            }
            val viewport = ViewerRect(0f, mediaTopPx, viewportW, mediaTopPx + mediaHeight)
            // Read after the size wait: the opened page (not whichever page a swipe
            // has reached) decides whether the landing rect leaves room for the
            // transport band. That room is reserved whether or not the bars are up.
            val openedId = session.ids.getOrNull(openedPage)
            val reservePx = if (
                itemsById[openedId]?.kind == MediaKind.Video &&
                !prefs.useSystemVideoPlayer
            ) {
                with(density) { VideoTransportHeight.toPx() }
            } else {
                0f
            }
            val flightPictureHeight = (mediaHeight - reservePx).coerceAtLeast(1f)
            val fit = centeredFitRect(
                viewportWidth = viewportW,
                viewportHeight = flightPictureHeight,
                imageWidthPx = orientedSize.width,
                imageHeightPx = orientedSize.height,
            ).offsetBy(0f, mediaTopPx).takeIf { it.width > 1f && it.height > 1f } ?: viewport
            fitHolder[0] = fit
            if (ready == null || hero == null || viewport.width <= 1f) {
                // Undecodable file or unknown cell: show at once, never animate
                // from an invisible start.
                settleOpenFlight()
                return@LaunchedEffect
            }
            val cell = heroStartRect(
                cell = toViewerSpace(hero),
                viewport = viewport,
                fallbackSidePx = fallbackCellSide(),
            )
            val aspect = photoAspect(orientedSize, fit)
            flightClock.cell = cell
            flightClock.fit = fit
            flightClock.aspect = aspect
            flightClock.scrimFromProgress = true
            flightClock.openCornerStart = cellCornerDp
            try {
                flightClock.progress.snapTo(0f)
                flightClock.driving = true
                // Critically damped, same family as the close. The expressive spatial
                // spring travels past 1, and clamping that overshoot kicks the photo.
                flightClock.progress.animateTo(1f, CloseFlightSpec) {
                    if (closing) throw CancellationException()
                }
            } catch (_: CancellationException) {
                if (!closing) throw CancellationException()
            } finally {
                // Reached on completion AND on cancellation. Skipped when a close
                // flight already took over, so it cannot force the scrim back to 1.
                if (!closing) {
                    flightClock.driving = false
                    flightClock.scrimFromProgress = false
                    settleOpenFlight()
                }
            }
        }
        // 尺寸/内边距变化时，fit 从旧值 165ms 过渡到新值（文档 §6.2），避免瞬间跳位。
        // 仅在不飞行、不关闭、非预测返回时启用，否则直接 snap，防止与飞行矩形争用。
        LaunchedEffect(
            viewportW,
            viewportH,
            orientedSize.width,
            orientedSize.height,
            mediaTopPx,
            mediaBottomPx,
            liveTransportPx,
            hasVideoPage,
        ) {
            val target = fitNow.takeIf { it.width > 1f && it.height > 1f } ?: return@LaunchedEffect
            val start = fitHolder[0].takeIf { it.width > 1f && it.height > 1f }
            if (start == null || (abs(start.width - target.width) < 0.5f && abs(start.height - target.height) < 0.5f)) {
                fitHolder[0] = target
                return@LaunchedEffect
            }
            if (flight != null || closing || flightClock.driving) {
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
        val dismissP = if (closing) 0f else dismissProgress(dismiss.x, dismiss.y, dismissRangePx)
        val liveSwipePose = if (!closing && dismiss.active && gestureFit != null) {
            dismissPose(gestureFit, dismiss.x, dismiss.y, dismissRangePx, cellCornerDp = cellCornerDp)
        } else {
            null
        }
        val posed = liveSwipePose?.onScreenRect() ?: flight?.rect
        // The crop belongs to the flight only: a settled page and a live gesture both
        // draw the whole photo.
        val posedCrop = if (liveSwipePose != null) CropWindow.Full else flight?.crop
        val posedFrame = posed?.let { rect -> FlightFrame(rect, posedCrop ?: CropWindow.Full) }
        val poseCorner = liveSwipePose?.cornerRadiusDp ?: clipRadius
        val neighborAlpha = neighborPageAlpha(
            closing = closing,
            predictiveProgress = 0f,
            dismissProgress = dismissP,
            closeFade = if (flightClock.driving) 1f else liveScrim,
        )
        // Shared with the transport band, including the open scrim: the band
        // fades in with the other bars during the flight and is already opaque
        // when the picture lands. A fade that started after settle left an
        // empty slot under the video.
        val chromeAlpha by animateFloatAsState(
            targetValue = if (chromeVisible) 1f else 0f,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "viewer-chrome",
        )
        val chromeScrim = if (flightClock.driving) 1f else liveScrim
        val chromePaintAlpha =
            (chromeAlpha * chromeScrim * (1f - dismissP).coerceIn(0f, 1f)).coerceIn(0f, 1f)
        val chromeInteractive = chromeVisible && !closing
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val dismissFade = (1f - dismissP).coerceIn(0f, 1f)
                    val scrim = flightClock.drawnScrim(liveScrim)
                    alpha = (scrim * dismissFade).coerceIn(0f, 1f)
                }
                .background(mediaBackdrop.color),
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
                    modifiedAt = item.modifiedAt,
                    filesDir = context.filesDir,
                )
            }
        }
        HorizontalPager(
            state = pagerState,
            // The pager fills the window; each page reserves its own chrome insets so a
            // video can reclaim them when the controls hide without resizing stills.
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !pageZoomed && !closing &&
                transitionSettled && !dismiss.active && editorItem == null,
            key = { session.ids[it] },
            beyondViewportPageCount = 1,
        ) { page ->
            val id = session.ids[page]
            val liveItem = itemsById[id]
            SideEffect {
                if (liveItem != null && lastShownItems[id] !== liveItem) lastShownItems[id] = liveItem
            }
            val item = liveItem ?: lastShownItems[id]
            val isCurrent = page == pagerState.currentPage
            val pageAlpha = if (isCurrent) photoAlpha else neighborAlpha
            val pageFollowsClock = !isCurrent && closing && flightClock.driving
            val pageModifier = Modifier
                .fillMaxSize()
                .then(
                    if (pageAlpha < 0.999f || pageFollowsClock) {
                        Modifier.graphicsLayer {
                            val scrim = if (pageFollowsClock) flightClock.drawnScrim(liveScrim) else 1f
                            alpha = pageAlpha * scrim
                        }
                    } else {
                        Modifier
                    },
                )
            val pagePose = if (isCurrent) posedFrame else null
            val revealMedia = pagePose != null || transitionSettled || (isCurrent && flightClock.driving)
            val pageIsVideo = item?.kind == MediaKind.Video
            val pageTopInset = if (pageIsVideo) videoTopInset else topInset
            val pageBottomInset = if (pageIsVideo) videoBottomInset else bottomInset
            Box(
                modifier = pageModifier.padding(top = pageTopInset, bottom = pageBottomInset),
            ) {
                if (item == null) {
                    MissingPage(
                        modifier = Modifier.fillMaxSize(),
                        contentColor = chromeContent,
                    )
                } else if (item.kind == MediaKind.Video) {
                    VideoPage(
                        item = item,
                        prefs = prefs,
                        backdrop = mediaBackdrop,
                        onViewerPrefs = onViewerPrefs,
                        viewModel = viewModel,
                        isCurrent = isCurrent,
                        // Stay on the player until the flight frame exists. Tearing it down
                        // when `closing` flips, and only then waiting on the grid, swaps
                        // the surface for a cover while the matte is still up (D075).
                        playback = isCurrent && transitionSettled && pagePose == null && !flightClock.driving,
                        chromeVisible = chromeInteractive,
                        chromeAlpha = chromePaintAlpha,
                        onToggleChrome = ::toggleChrome,
                        contentTopPx = with(density) { pageTopInset.toPx() },
                        // Shrinks to zero as the chrome hides, so the stage grows into the
                        // transport band's strip instead of leaving an empty hole.
                        transportInset = if (!prefs.useSystemVideoPlayer) {
                            videoTransportDp
                        } else {
                            0.dp
                        },
                        flightFrame = pagePose,
                        flightClock = if (isCurrent) flightClock else null,
                        clipRadiusDp = if (isCurrent) poseCorner else 0f,
                        shadowElevationDp = if (isCurrent) closeElevation else 0f,
                        reveal = revealMedia,
                        onOrientedSize = { size ->
                            pageSizes[id] = size
                            if (isCurrent) orientedSize = size
                        },
                        onFitReady = {
                            if (isCurrent) fitReady = true
                        },
                        onHoldingScreen = { id, holding ->
                            playingVideoId = if (holding) id else playingVideoId.takeIf { it != id }
                        },
                        onZoomedChanged = { zoomed ->
                            if (isCurrent) pageZoomed = zoomed
                        },
                        onFrameNotice = ::showFrameNotice,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ImagePage(
                        item = item,
                        rotation = rotations[id] ?: 0,
                        prefs = prefs,
                        backdrop = mediaBackdrop,
                        isCurrent = isCurrent,
                        oneToOneTick = oneToOneTick,
                        dismiss = if (isCurrent) dismiss else DismissDrag.Zero,
                        dismissRangePx = dismissRangePx,
                        contentTopPx = with(density) { topInset.toPx() },
                        flightFrame = pagePose,
                        flightClock = if (isCurrent) flightClock else null,
                        clipRadiusDp = if (isCurrent) poseCorner else 0f,
                        shadowElevationDp = if (isCurrent) closeElevation else 0f,
                        reveal = revealMedia,
                        // A close already has the decoded photo on screen. The cover under
                        // it is a second crop of a different bitmap; the two disagree by
                        // a pixel as the window moves, which reads as flicker (D075).
                        drawCover = !(closing && (pagePose != null || flightClock.driving)),
                        crossfadeDecoded = transitionSettled && posed == null &&
                            !flightClock.driving && !pagerState.isScrollInProgress,
                        onOrientedSize = { size ->
                            pageSizes[id] = size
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
                            if (isCurrent) applyDismissDrag(dx, dy, mediaHeight)
                        },
                        onCommitDismiss = ::commitDismiss,
                        onFitDragEnd = ::settleVerticalDrag,
                        photoHidden = editorItem != null && !editorRevealViewer && isCurrent,
                        onVisualRect = { rect, rotation ->
                            if (isCurrent) {
                                if (rect != livePhotoRect) livePhotoRect = rect
                                if (rotation != livePhotoRotation) livePhotoRotation = rotation
                            }
                        },
                        onFitDragCancel = {
                            val start = dismiss
                            scope.launch { animateDismissBack(start) }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        AppSnackbarHost(
            hostState = frameSnackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    bottom = bottomBarHeight +
                        (if (hasVideoPage && !prefs.useSystemVideoPlayer) VideoTransportHeight else 0.dp) +
                        8.dp,
                ),
        )

        // Chrome fades instead of cutting: `chromeVisible` used to flip alpha in a single
        // frame, which read as a flash over a bright matte. The latch still keeps both
        // bars in sync while the pager moves. `chromeAlpha` is the same value the
        // transport band uses, so the three bars hide and show together.
        run {
            fun chromeFade(): Modifier = Modifier.graphicsLayer {
                val scrim = flightClock.drawnScrim(liveScrim)
                alpha = (chromeAlpha * scrim * (1f - dismissP).coerceIn(0f, 1f)).coerceIn(0f, 1f)
            }
            // D051: a docked band, not a floating pill. Full width, a 64dp content band,
            // the status inset outside the band but inside the surface, and a hairline on
            // the inner edge instead of a shadow. The pager is inset by the same height,
            // so the bar sits over the matte and never over the picture.
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .then(chromeFade())
                    .background(chromeSurface)
                    .statusBarsPadding()
                    .height(ViewerTopBarHeight)
                    .drawBehind {
                        val stroke = 1.dp.toPx()
                        drawLine(
                            color = chromeDivider,
                            start = Offset(0f, size.height - stroke / 2f),
                            end = Offset(size.width, size.height - stroke / 2f),
                            strokeWidth = stroke,
                        )
                    }
                    .then(if (chromeInteractive) Modifier.blockViewerDrags() else Modifier)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewerIconButton(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.viewer_close),
                    enabled = chromeInteractive,
                    // The other icons pass [chromeContent]. This one used to fall through to
                    // the app theme, so a light theme on a dark or black matte painted a
                    // dark arrow on the dark bar.
                    tint = chromeContent,
                    onClick = ::requestClose,
                )
                // The date strip is inert, but it consumes the tap: a miss between
                // the buttons used to fall through to the photo and hide the bar.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .then(
                            if (chromeInteractive) {
                                Modifier.pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        waitForUpOrCancellation()?.consume()
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // Paging changes the timestamp in place; a crossfade keeps it from
                    // reading as a hard title swap on every swipe.
                    Crossfade(
                        targetState = whenMs,
                        animationSpec = tween(180),
                        label = "viewer-date",
                    ) { stamp ->
                        Text(
                            text = if (stamp != null) formatEpochMillis(stamp) else "",
                            color = chromeContent,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ViewerIconButton(
                        imageVector = Icons.Filled.Share,
                        contentDescription = stringResource(R.string.action_share),
                        enabled = chromeInteractive,
                        tint = chromeContent,
                        onClick = {
                            val item = currentItem ?: return@ViewerIconButton
                            onShare(listOf(item.id))
                        },
                    )
                    Box {
                        ViewerIconButton(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.action_more),
                            enabled = chromeInteractive,
                            tint = chromeContent,
                            onClick = { menuOpen = true },
                        )
                        ExpressiveDropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            data class ViewerMenuAction(
                                val label: String,
                                val enabled: Boolean = true,
                                val onClick: () -> Unit,
                            )
                            val actions = buildList {
                                if (prefs.allowOneToOne) {
                                    add(
                                        ViewerMenuAction(label = stringResource(R.string.viewer_one_to_one)) {
                                            menuOpen = false
                                            oneToOneTick++
                                        },
                                    )
                                }
                                add(
                                    ViewerMenuAction(
                                        label = stringResource(R.string.viewer_rotate),
                                        enabled = prefs.allowRotate,
                                    ) {
                                        menuOpen = false
                                        if (prefs.allowRotate) viewModel.rotateCurrent(90)
                                    },
                                )
                                if (currentItem?.kind == MediaKind.Video) {
                                    add(
                                        ViewerMenuAction(label = stringResource(R.string.viewer_play_system)) {
                                            menuOpen = false
                                            openSystemVideo(context, currentItem, prefs)
                                        },
                                    )
                                }
                            }
                            ExpressiveMenuGroup(index = 0, count = 1) {
                                actions.forEachIndexed { index, action ->
                                    ExpressiveActionItem(
                                        onClick = action.onClick,
                                        text = action.label,
                                        icon = null,
                                        index = index,
                                        count = actions.size,
                                        enabled = action.enabled,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(chromeFade())
                    .background(chromeSurface)
                    .navigationBarsPadding()
                    .height(bottomBarHeight)
                    .drawBehind {
                        val stroke = 1.dp.toPx()
                        drawLine(
                            color = chromeDivider,
                            start = Offset(0f, stroke / 2f),
                            end = Offset(size.width, stroke / 2f),
                            strokeWidth = stroke,
                        )
                    }
                    .then(
                        if (chromeInteractive) {
                            // The bar owns every tap and drag in its strip while shown;
                            // hidden bars must not keep a dead hit area over an expanded video.
                            Modifier
                                .blockViewerDrags()
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        waitForUpOrCancellation()?.consume()
                                    }
                                }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(),
                ) {
                    ViewerAction(
                        painter = rememberVectorPainter(
                            if (favorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        ),
                        label = stringResource(
                            if (favorited) R.string.action_unfavorite else R.string.action_favorite,
                        ),
                        enabled = chromeInteractive,
                        // The filled star carries the accent. The label stays with the
                        // other actions so the row still reads as one bar.
                        contentColor = chromeContent,
                        iconTint = if (favorited) chromeScheme.primary else chromeContent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            val id = session.ids.getOrNull(
                                viewerActionPage(
                                    pagerState.isScrollInProgress,
                                    pagerState.targetPage,
                                    pagerState.currentPage,
                                ),
                            ) ?: return@ViewerAction
                            onToggleFavorite(listOf(id))
                        },
                    )
                    ViewerAction(
                        painter = painterResource(R.drawable.photos_edit_symbols_20dp),
                        label = stringResource(R.string.edit_title),
                        // The editor only handles stills: videos used to land on the
                        // "cannot edit video" screen, so the action is dimmed instead.
                        enabled = chromeInteractive && currentItem?.kind != MediaKind.Video,
                        contentColor = chromeContent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            val page = viewerActionPage(
                                pagerState.isScrollInProgress,
                                pagerState.targetPage,
                                pagerState.currentPage,
                            )
                            val item = itemsById[session.ids.getOrNull(page)] ?: return@ViewerAction
                            if (closing || livePhotoRect.width <= 1f || livePhotoRect.height <= 1f) {
                                return@ViewerAction
                            }
                            editorRevealViewer = false
                            editorPose = EditorEnterPose(livePhotoRect, livePhotoRotation)
                            editorItem = item
                        },
                    )
                    ViewerAction(
                        painter = rememberVectorPainter(Icons.Filled.Info),
                        label = stringResource(R.string.viewer_details),
                        enabled = chromeInteractive,
                        contentColor = chromeContent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { openDetailsSheet() },
                    )
                    ViewerAction(
                        painter = rememberVectorPainter(Icons.Outlined.Delete),
                        label = stringResource(R.string.action_delete),
                        enabled = chromeInteractive,
                        contentColor = chromeContent,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = {
                            val id = session.ids.getOrNull(
                                viewerActionPage(
                                    pagerState.isScrollInProgress,
                                    pagerState.targetPage,
                                    pagerState.currentPage,
                                ),
                            ) ?: return@ViewerAction
                            deleteIds = listOf(id)
                            deleteSurface = if (
                                recycleRoot != null && isUnderRecycle(id, recycleRoot)
                            ) {
                                DeleteSurface.RecycleConfirm
                            } else {
                                DeleteSurface.Choice
                            }
                        },
                    )
                }
            }
        }

        if (detailsOpen) {
            AppModalBottomSheet(
                onDismissRequest = { detailsOpen = false },
                shape = appSheetShape(),
                containerColor = appSheetContainerColor(MaterialTheme.colorScheme.surface),
                dragHandle = appSheetDragHandle(),
            ) {
                if (LocalThemeStyle.current == ThemeStyle.Material2) {
                    val d = details
                    M2ViewerDetailsContent(
                        loading = detailsLoading,
                        details = d,
                        error = detailsError,
                        onOpenMap = { item ->
                            val uri = Uri.parse("geo:${item.latitude},${item.longitude}")
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            } catch (_: ActivityNotFoundException) {
                                mapUnavailable = true
                            }
                        },
                    )
                } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.6f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppSheetTitle(text = stringResource(R.string.viewer_details))
                    val d = details
                    if (detailsLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppContainedLoadingIndicator()
                        }
                    } else if (d == null) {
                        Text(text = stringResource(R.string.viewer_details_unavailable))
                    } else {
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
                            AppTextButton(onClick = {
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

    if (deleteSurface != DeleteSurface.None) {
        val permanentStep = deleteSurface == DeleteSurface.Permanent
        val recycleOnly = deleteSurface == DeleteSurface.RecycleConfirm
        val unlock = deleteUnlockSession()
        val singleConfirm = permanentStep || recycleOnly
        fun commit(step: DeleteCommit) {
            val id = deleteIds.firstOrNull() ?: session.ids.getOrNull(
                viewerActionPage(
                    pagerState.isScrollInProgress,
                    pagerState.targetPage,
                    pagerState.currentPage,
                ),
            ) ?: return
            val run = {
                deleteIds = listOf(id)
                deleteStep = step
                deleteBeat += 1
                deleteSurface = DeleteSurface.None
            }
            if (unlock == null) run() else unlock.primary(run)
        }
        AppAlertDialog(
            onDismissRequest = { deleteSurface = DeleteSurface.None },
            title = {
                Text(
                    text = stringResource(
                        if (permanentStep || recycleOnly) {
                            R.string.action_delete_permanent_title
                        } else {
                            R.string.action_delete_confirm_title
                        },
                    ),
                )
            },
            text = if (recycleOnly && unlock == null) {
                null
            } else {
                {
                    Column {
                        if (!recycleOnly) {
                            Text(
                                text = if (permanentStep) {
                                    pluralStringResource(
                                        R.plurals.action_delete_permanent_warning,
                                        1,
                                        1,
                                    )
                                } else {
                                    stringResource(R.string.action_delete_choice_message)
                                },
                            )
                        }
                        if (unlock != null) {
                            if (!recycleOnly) Spacer(modifier = Modifier.height(12.dp))
                            UnlockCredential(unlock)
                        }
                    }
                }
            },
            confirmButton = {
                if (singleConfirm) {
                    AppDialogButton(
                        onClick = {
                            commit(if (recycleOnly) DeleteCommit.ToRecycle else DeleteCommit.Permanent)
                        },
                        enabled = unlock?.buttonEnabled != false,
                    ) {
                        Text(
                            text = if (unlock == null) {
                                stringResource(R.string.action_delete_permanent_action)
                            } else {
                                unlock.buttonLabel
                            },
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else if (unlock != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppDialogButton(
                            onClick = { commit(DeleteCommit.Permanent) },
                            enabled = unlock.buttonEnabled,
                        ) {
                            Text(
                                text = stringResource(R.string.action_delete_permanent),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        AppDialogButton(
                            onClick = { commit(DeleteCommit.ToRecycle) },
                            enabled = unlock.buttonEnabled,
                        ) {
                            Text(text = stringResource(R.string.action_delete_to_recycle))
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppDialogButton(onClick = { deleteSurface = DeleteSurface.Permanent }) {
                            Text(
                                text = stringResource(R.string.action_delete_permanent),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        AppDialogButton(onClick = { commit(DeleteCommit.ToRecycle) }) {
                            Text(text = stringResource(R.string.action_delete_to_recycle))
                        }
                    }
                }
            },
            dismissButton = if (permanentStep || recycleOnly) {
                {
                    AppDialogButton(onClick = { deleteSurface = DeleteSurface.None }) {
                        Text(text = stringResource(R.string.album_cancel))
                    }
                }
            } else {
                null
            },
        )
    }

    if (mapUnavailable) {
        AppAlertDialog(
            onDismissRequest = { mapUnavailable = false },
            confirmButton = {
                AppDialogButton(onClick = { mapUnavailable = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
            text = { Text(text = stringResource(R.string.viewer_map_unavailable)) },
        )
    }
    val editing = editorItem
    if (editing != null) {
        EditorEnterOverlay(
            item = editing,
            pose = editorPose,
            onDismiss = {
                editorItem = null
                editorRevealViewer = false
            },
            onSaved = onEditorSaved,
            onRevealViewer = { editorRevealViewer = true },
        )
    }
}

@Composable
private fun M2ViewerDetailsContent(
    loading: Boolean,
    details: MediaDetails?,
    error: Boolean,
    onOpenMap: (MediaDetails) -> Unit,
) {
    val colors = M2MaterialTheme.colors
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .verticalScroll(rememberScrollState()),
    ) {
        M2SheetHeader(title = stringResource(R.string.viewer_details))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 16.dp),
        ) {
            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppContainedLoadingIndicator()
                }
            } else if (details == null) {
                Text(
                    text = stringResource(R.string.viewer_details_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                M2DetailSection(
                    title = stringResource(R.string.viewer_detail_group_file),
                    rows = listOf(
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_name),
                            details.displayName,
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_path),
                            details.path,
                            maxLines = 2,
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_size),
                            "${details.sizeBytes} B",
                        ),
                    ),
                )
                M2DetailDivider()
                M2DetailSection(
                    title = stringResource(R.string.viewer_detail_group_image),
                    rows = listOf(
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_resolution),
                            if (details.width != null && details.height != null) {
                                "${details.width}×${details.height}"
                            } else {
                                "—"
                            },
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_camera),
                            details.camera ?: "—",
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_exposure),
                            details.exposure ?: "—",
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_aperture),
                            details.aperture ?: "—",
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_iso),
                            details.iso ?: "—",
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_focal),
                            details.focalLength ?: "—",
                        ),
                    ),
                )
                M2DetailDivider()
                M2DetailSection(
                    title = stringResource(R.string.viewer_detail_group_time),
                    rows = listOf(
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_modified),
                            formatEpochMillis(details.modifiedAt),
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_taken),
                            details.takenAt?.let { formatEpochMillis(it) } ?: "—",
                        ),
                    ),
                )
                M2DetailDivider()
                M2DetailSection(
                    title = stringResource(R.string.viewer_detail_group_media),
                    rows = listOf(
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_duration),
                            details.durationMs?.toString() ?: "—",
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_artist),
                            details.artist ?: "—",
                        ),
                        M2DetailItem(
                            stringResource(R.string.viewer_detail_album),
                            details.album ?: "—",
                        ),
                    ),
                )
                if (details.latitude != null && details.longitude != null) {
                    AppTextButton(
                        onClick = { onOpenMap(details) },
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.viewer_open_map))
                    }
                }
                if (error) {
                    Text(
                        text = stringResource(R.string.viewer_details_partial_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

private data class M2DetailItem(
    val label: String,
    val value: String,
    val maxLines: Int = 1,
)

@Composable
private fun M2DetailSection(
    title: String,
    rows: List<M2DetailItem>,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            // Same accent group-label role as the settings page headers.
            color = LocalM2Roles.current.accentText,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        )
        rows.forEach { row ->
            M2DetailRow(label = row.label, value = row.value, maxLines = row.maxLines)
        }
    }
}

@Composable
private fun M2DetailRow(label: String, value: String, maxLines: Int = 1) {
    val empty = value == "—"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium),
            modifier = Modifier.width(96.dp).padding(top = 2.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = M2MaterialTheme.colors.onSurface.copy(
                alpha = if (empty) M2Tokens.EmphasisDisabled else M2Tokens.EmphasisHigh,
            ),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun M2DetailDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(1.dp)
            .background(LocalM2Roles.current.divider),
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Text(text = "$label：$value", style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MissingPage(
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.viewer_missing),
            color = contentColor,
        )
    }
}

@Composable
private fun ImagePage(
    item: MediaItem,
    rotation: Int,
    prefs: ViewerPrefs,
    backdrop: MediaBackdrop,
    isCurrent: Boolean,
    oneToOneTick: Int,
    dismiss: DismissDrag,
    dismissRangePx: Float,
    /** Top of the page box inside the viewer: the docked top bar sits above it. */
    contentTopPx: Float,
    flightFrame: FlightFrame?,
    flightClock: FlightClock? = null,
    clipRadiusDp: Float,
    shadowElevationDp: Float,
    reveal: Boolean,
    /** False while a close flight is drawing the decoded photo on its own. */
    drawCover: Boolean = true,
    crossfadeDecoded: Boolean,
    onOrientedSize: (IntSize) -> Unit,
    onFitReady: () -> Unit,
    onZoomedChanged: (Boolean) -> Unit,
    onToggleChrome: () -> Unit,
    onFitDrag: (Float, Float) -> Unit,
    onCommitDismiss: (ViewerRect, Float, Float, Float) -> Unit,
    onFitDragEnd: (Float) -> Unit,
    onFitDragCancel: () -> Unit,
    photoHidden: Boolean = false,
    onVisualRect: (ViewerRect, Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    var layoutInRoot by remember { mutableStateOf(ViewerRect.Zero) }
    val scale = remember(item.id) { Animatable(1f) }
    val offsetX = remember(item.id) { Animatable(0f) }
    val offsetY = remember(item.id) { Animatable(0f) }
    var failed by remember(item.id) { mutableStateOf(false) }
    // True once the decoded photo is fully opaque on screen. From then on the cover
    // crop underneath is a second full-size draw of the same frame; keeping it for
    // transparent formats (PNG/WebP/SVG...) preserves their see-through backdrop.
    var decodedOpaque by remember(item.id) { mutableStateOf(false) }
    // Once the page is zoomed past the point where the base decode softens it
    // swaps in the high-resolution copy. Latched: zooming back out keeps it, so
    // a pinch in and out does not decode the same file twice.
    var hiRes by remember(item.id) { mutableStateOf(false) }
    // Decode starts when a zoom is committed, not while the pinch is still moving.
    var hiResRequested by remember(item.id) { mutableStateOf(false) }
    var hiResScale by remember(item.id) { mutableFloatStateOf(VIEWER_HIRES_ZOOM_SCALE) }
    var hiResBitmap by remember(item.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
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
    val clockFlying = flightClock?.driving == true && flightFrame == null
    val photoRect = when {
        // The flight is computed in viewer space; this page starts below the docked bar.
        flightFrame != null -> flightFrame.rect.offsetBy(0f, -contentTopPx)
        clockFlying -> flightClock?.layoutRect(contentTopPx) ?: ViewerRect.Zero
        reveal -> fitted
        else -> ViewerRect.Zero
    }
    gesturePose.rect = photoRect
    gesturePose.dismiss = dismiss
    gesturePose.rangePx = dismissRangePx

    // Pan room is measured against the visible page, never the fitted rect: with a
    // letterboxed axis the photo can be shorter than the screen, where the only
    // correct pan room is zero. The fitted rect would still allow fit × (s − 1) / 2.
    fun viewportWidth(fallback: Float): Float =
        if (viewSize.width > 0) viewSize.width.toFloat() else fallback

    fun viewportHeight(fallback: Float): Float =
        if (viewSize.height > 0) viewSize.height.toFloat() else fallback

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

    fun animateSettledPose(targetScale: Float, target: ViewerOffset) {
        animateZoom(targetScale, target, ZOOM_ANIM_MS, ZoomDecelerateEasing)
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
            // Reported for neighbours too: the host keeps a size per page, and a close
            // that happens right after a swipe needs the size of the photo it lands on,
            // not of the one that was current when the size was read (D066).
            onOrientedSize(next)
        }
    }

    LaunchedEffect(isCurrent, imageSize) {
        if (isCurrent && imageSize.width > 0 && imageSize.height > 0) {
            // A neighbour read its size while it was not current; the host's single
            // "current size" has to catch up the moment this page takes over, or the
            // viewer-level fit rect (close flight, dismiss) keeps the previous aspect.
            onOrientedSize(imageSize)
            onFitReady()
        }
    }

    LaunchedEffect(item.id, isCurrent) {
        if (!isCurrent) return@LaunchedEffect
        snapshotFlow { scale.value > 1.05f }.collect { zoomed -> onZoomedChanged(zoomed) }
    }

    LaunchedEffect(item.id, isCurrent) {
        if (!isCurrent) return@LaunchedEffect
        var seenZoom = false
        snapshotFlow { scale.value >= VIEWER_HIRES_ZOOM_SCALE }.collect { zoomed ->
            if (zoomed) seenZoom = true
            hiRes = zoomed
            if (!zoomed && seenZoom) {
                seenZoom = false
                hiResBitmap = null
                hiResRequested = false
            }
        }
    }

    LaunchedEffect(item.id, isCurrent, rotation, flightFrame != null, clockFlying) {
        if (!isCurrent) return@LaunchedEffect
        val flying = flightFrame != null || clockFlying
        // Scale and pan are read here, not during composition, so a pinch sample
        // updates the editor rect without recomposing the page.
        snapshotFlow {
            val layout = layoutInRoot
            if (layout.width <= 1f || layout.height <= 1f) {
                null
            } else {
                zoomedPhotoRect(
                    fit = layout,
                    scale = if (flying) 1f else scale.value,
                    panX = if (flying) 0f else offsetX.value,
                    panY = if (flying) 0f else offsetY.value,
                )
            }
        }.collect { rect ->
            if (rect != null) {
                onVisualRect(rect, if (flying) 0f else rotation.toFloat())
            }
        }
    }

    val context = LocalContext.current
    LaunchedEffect(item.id, hiResRequested, hiResScale) {
        if (!hiResRequested) return@LaunchedEffect
        val metrics = context.resources.displayMetrics
        val file = withContext(Dispatchers.IO) { readOrientedImageSize(item.id) }
        val fileLong = if (file == null) 0 else maxOf(file.first, file.second)
        val target = viewerHiResDecodeTarget(
            metrics.widthPixels,
            metrics.heightPixels,
            hiResScale,
            fileLong,
        )
        val decoded = loadViewerBitmap(item.id, target, cache = false) ?: return@LaunchedEffect
        val ready = withContext(Dispatchers.IO) { promoteViewerBitmap(decoded) }
        withFrameNanos { }
        if (hiResRequested) hiResBitmap = ready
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
        if (target >= VIEWER_HIRES_ZOOM_SCALE) {
            hiResScale = target
            hiResRequested = true
        }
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
            viewWidthPx = viewportWidth(photoRect.width),
            viewHeightPx = viewportHeight(photoRect.height),
        )
        animateSettledPose(target, clamped)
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
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Cancel the previous settle only after a new finger is actually
                    // down. awaitEachGesture re-enters this block the moment all
                    // pointers go up, so cancelling first also killed the animation
                    // the lift had just started — double-tap looked dead.
                    zoomJob[0]?.cancel()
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
                    var blockedTap = false
                    var verticalDrag = false
                    var handedToPager = false
                    var movedPastSlop = false
                    val doubleTapSlop = doubleTapSlopPx(slop, density.density)
                    val doubleTapArmed = pendingTap != null &&
                        down.uptimeMillis - lastTapTime <= doubleTapTimeout &&
                        (origin - lastTap).getDistance() < doubleTapSlop
                    var doubleTapHeld = doubleTapArmed
                    if (doubleTapArmed) {
                        // The first tap's chrome toggle must not run during the zoom.
                        // Consume the second down so the pager cannot turn it into a swipe,
                        // including when the photo is already zoomed by a pinch.
                        pendingTap?.cancel()
                        pendingTap = null
                        down.consume()
                    }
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
                                zoomed = liveScale > ZOOM_SETTLE_SCALE,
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
                                blockedTap = true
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
                            if (classified == ViewerGestureMode.Zoom) {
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
                                        viewWidthPx = viewportWidth(box.width),
                                        viewHeightPx = viewportHeight(box.height),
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
                            if (doubleTapHeld && (change.position - origin).getDistance() > doubleTapSlop) {
                                doubleTapHeld = false
                            }
                            val liveZoomed = liveScale > ZOOM_SETTLE_SCALE
                            if (doubleTapHeld) {
                                if (change.positionChanged()) change.consume()
                            } else if (liveZoomed && box.width > 0f) {
                                if (abs(dx) > slop || abs(dy) > slop) movedPastSlop = true
                                val pan = event.calculatePan()
                                val raw = ViewerOffset(liveX + pan.x, liveY + pan.y)
                                val band = rubberBandPanOffset(
                                    offset = raw,
                                    scale = liveScale,
                                    imageWidthPx = imageSize.width,
                                    imageHeightPx = imageSize.height,
                                    viewWidthPx = viewportWidth(box.width),
                                    viewHeightPx = viewportHeight(box.height),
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
                                    zoomed = liveScale > ZOOM_SETTLE_SCALE,
                                    swipeInProgress = false,
                                )
                                when (classified) {
                                    ViewerGestureMode.Pager -> handedToPager = true
                                    ViewerGestureMode.SwipeDismiss -> {
                                        verticalDrag = true
                                        mode = ViewerGestureMode.SwipeDismiss
                                    }
                                    ViewerGestureMode.Undecided -> {
                                        // An upward drag is inert. It used to open the
                                        // details sheet; now it must not become a tap
                                        // either, or the chrome would hide on release.
                                        if (abs(dx) > slop || abs(dy) > slop) {
                                            movedPastSlop = true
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
                            val isDouble = doubleTapHeld || (
                                pendingTap != null &&
                                    now - lastTapTime <= doubleTapTimeout &&
                                    (origin - lastTap).getDistance() < doubleTapSlop
                                )
                            val tapRelease = classifyZoomRelease(
                                pinch = zooming || blockedTap,
                                moved = if (doubleTapHeld) false else movedPastSlop,
                                handedToPager = if (doubleTapHeld) false else handedToPager,
                                verticalDrag = if (doubleTapHeld) false else verticalDrag,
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
                                        animateSettledPose(1f, ViewerOffset.Zero)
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
                                        // Double-tap is "show me this detail": bring the
                                        // tapped point to the middle, not just keep it under
                                        // the finger (at 1:1 that parks it in a corner).
                                        val centered = offsetCenteringFocal(
                                            targetScale = target,
                                            focalX = focal.x,
                                            focalY = focal.y,
                                            viewWidthPx = box.width,
                                            viewHeightPx = box.height,
                                        )
                                        val clamped = clampPanOffset(
                                            offset = centered,
                                            scale = target,
                                            imageWidthPx = imageSize.width,
                                            imageHeightPx = imageSize.height,
                                            viewWidthPx = viewportWidth(box.width),
                                            viewHeightPx = viewportHeight(box.height),
                                        )
                                        if (target >= VIEWER_HIRES_ZOOM_SCALE) {
                                            hiResScale = target
                                            hiResRequested = true
                                        }
                                        animateSettledPose(target, clamped)
                                    }
                                    ZoomRelease.ArmTap -> {
                                        // Anchor the window at finger-up like the platform:
                                        // the first tap's press duration must not eat into the
                                        // 300 ms budget for the second one.
                                        lastTapTime = SystemClock.uptimeMillis()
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
                            val swipeDismissing = mode == ViewerGestureMode.SwipeDismiss ||
                                gesturePose.dismiss.active
                            val progress = dismissProgress(
                                gesturePose.dismiss.x,
                                gesturePose.dismiss.y,
                                gesturePose.rangePx,
                            )
                            if (liveScale >= VIEWER_HIRES_ZOOM_SCALE) {
                                hiResScale = liveScale
                                hiResRequested = true
                            }
                            when (
                                classifyViewerRelease(
                                    scale = liveScale,
                                    zoomed = startedZoomed || liveScale > ZOOM_SETTLE_SCALE,
                                    velocityPxPerSec = speed,
                                    minFlingVelocityPxPerSec = minFling,
                                    dismissProgress = progress,
                                    dismissActive = swipeDismissing,
                                )
                            ) {
                                ViewerReleaseAction.Fling -> {
                                    if (liveScale <= ZOOM_SETTLE_SCALE) {
                                        animateSettledPose(1f, ViewerOffset.Zero)
                                        break
                                    }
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
                                        viewWidthPx = viewportWidth(box.width),
                                        viewHeightPx = viewportHeight(box.height),
                                    )
                                    animateZoom(
                                        liveScale,
                                        clamped,
                                        flingDurationMs(speed).roundToInt(),
                                        ZoomDecelerateEasing,
                                    )
                                }
                                ViewerReleaseAction.ClampPan -> {
                                    if (settleZoomTarget(liveScale, speed, minFling) == 1f) {
                                        animateSettledPose(1f, ViewerOffset.Zero)
                                        break
                                    }
                                    val end = clampPanOffset(
                                        offset = ViewerOffset(liveX, liveY),
                                        scale = liveScale,
                                        imageWidthPx = imageSize.width,
                                        imageHeightPx = imageSize.height,
                                        viewWidthPx = viewportWidth(box.width),
                                        viewHeightPx = viewportHeight(box.height),
                                    )
                                    animateZoom(liveScale, end, PAN_CLAMP_MS, ZoomDecelerateEasing)
                                }
                                ViewerReleaseAction.RestoreToFit -> {
                                    animateSettledPose(1f, ViewerOffset.Zero)
                                }
                                ViewerReleaseAction.DismissToCell -> {
                                    onCommitDismiss(
                                        // This page starts below the docked top bar; the
                                        // host measures flights in viewer space.
                                        gesturePose.rect.offsetBy(0f, contentTopPx),
                                        clipRadiusDp,
                                        (1f - progress).coerceIn(0f, 1f),
                                        speed,
                                    )
                                }
                                ViewerReleaseAction.RestoreDismiss -> onFitDragEnd(speed)
                                ViewerReleaseAction.None -> {
                                    if (verticalDrag) {
                                        onFitDragEnd(speed)
                                    } else if (
                                        abs(liveScale - 1f) > 0.001f ||
                                        abs(liveX) > 0.5f ||
                                        abs(liveY) > 0.5f
                                    ) {
                                        // A pinch that stopped just above fit sits below the
                                        // reset threshold but is not at rest; the floor cannot
                                        // shrink it further, so return it to fit here.
                                        animateSettledPose(1f, ViewerOffset.Zero)
                                    }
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
            val flying = flightFrame != null || clockFlying
            val cropSource: (() -> CropWindow)? = if (clockFlying && flightClock != null) {
                { flightClock.drawnCrop() }
            } else {
                null
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(photoRect.left.roundToInt(), photoRect.top.roundToInt()) }
                    .size(
                        width = with(density) { photoRect.width.toDp() },
                        height = with(density) { photoRect.height.toDp() },
                    )
                    .onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInRoot()
                        val next = ViewerRect(bounds.left, bounds.top, bounds.right, bounds.bottom)
                        if (next != layoutInRoot) layoutInRoot = next
                    }
                    .graphicsLayer {
                        alpha = if (photoHidden) 0f else 1f
                        transformOrigin = TransformOrigin.Center
                        val pose = if (clockFlying && flightClock != null) flightClock.drawPose(contentTopPx) else null
                        val zoom = if (flying) 1f else scale.value
                        scaleX = (pose?.scaleX ?: 1f) * zoom
                        scaleY = (pose?.scaleY ?: 1f) * zoom
                        translationX = pose?.translationX ?: if (flying) 0f else offsetX.value
                        translationY = pose?.translationY ?: if (flying) 0f else offsetY.value
                        rotationZ = rotation.toFloat()
                        val radius = pose?.cornerDp ?: clipRadiusDp
                        if (radius > 0.5f) {
                            shape = RoundedCornerShape(radius.dp)
                            clip = true
                        }
                        if (shadowElevationDp > 0f) {
                            shadowElevation = shadowElevationDp.dp.toPx()
                        }
                    },
            ) {
                // Open flights keep the cover: it is the cell's crop until the decode
                // snaps in. A close already has that decode, so a second crop under it
                // shimmers as the window moves (D075).
                val showCover = (drawCover && !decodedOpaque) || failed
                if (showCover) {
                    CoverThumbnail(
                        path = item.id,
                        mediaStoreId = item.mediaStoreId,
                        video = false,
                        // Same mtime|path key the grid cell used, so the flight starts on
                        // the bitmap that is already decoded instead of a fresh miss.
                        modifiedAt = item.modifiedAt,
                        // In flight the cover is drawn through the same source window as the
                        // decoded page, so the first frame is the cell's crop, not a letterbox.
                        contentScale = ContentScale.Crop,
                        crop = if (cropSource == null) flightFrame?.crop else null,
                        cropSource = cropSource,
                        cornerRadius = 0.dp,
                        drawPlaceholder = false,
                        // A hashed light placeholder would glare on a dark matte.
                        placeholderColor = backdrop.color,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (failed) {
                    Text(
                        text = stringResource(R.string.viewer_decode_failed),
                        color = backdrop.chromeScheme?.onSurface
                            ?: MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    DecodedMedia(
                        item = item,
                        isCurrent = isCurrent,
                        crossfade = crossfadeDecoded,
                        hiRes = hiRes,
                        hiResBitmap = hiResBitmap,
                        crop = if (flying && cropSource == null) flightFrame?.crop else null,
                        cropSource = if (flying) cropSource else null,
                        modifier = Modifier.fillMaxSize(),
                        onFailed = { failed = true },
                        onRevealed = if (isOpaqueViewerImage(item.id, item.mime)) {
                            { decodedOpaque = true }
                        } else {
                            null
                        },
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
    hiRes: Boolean,
    /** High-resolution decode, published on a frame boundary after a zoom starts. */
    hiResBitmap: android.graphics.Bitmap? = null,
    /** Source window while the page is flying; null when it is settled. */
    crop: CropWindow?,
    cropSource: (() -> CropWindow)? = null,
    modifier: Modifier = Modifier,
    onFailed: () -> Unit,
    /** Called once an opaque decode has finished fading in (lets the cover go). */
    onRevealed: (() -> Unit)? = null,
) {
    val kind = remember(item.id, item.mime) { decodeKindFor(item.id, item.mime) }
    val context = LocalContext.current
    val metrics = context.resources.displayMetrics
    val baseTarget = remember(metrics) {
        viewerDecodeTarget(metrics.widthPixels, metrics.heightPixels)
    }
    when (kind) {
        DecodeKind.PlatformBitmap, DecodeKind.RawPlatform -> {
            ViewerBitmapMedia(
                item = item,
                target = baseTarget,
                cache = true,
                isCurrent = isCurrent,
                displayed = if (hiRes) hiResBitmap else null,
                crossfade = crossfade,
                crop = crop,
                cropSource = cropSource,
                modifier = modifier,
                onFailed = onFailed,
                onRevealed = onRevealed,
            )
        }
        DecodeKind.Gif, DecodeKind.Apng, DecodeKind.AnimatedWebp, DecodeKind.AnimatedAvif, DecodeKind.Svg -> {
            // Parsing a GIF/WebP/APNG/SVG is file I/O and script work; it used to run
            // synchronously inside composition, stalling both the page being swiped to
            // and its pre-composed neighbours. The cover (drawCover) stays up until
            // the parsed drawable arrives and the platform view takes over.
            var drawable by remember(item.id, kind) {
                mutableStateOf<android.graphics.drawable.Drawable?>(null)
            }
            LaunchedEffect(item.id, kind) {
                var parsed: android.graphics.drawable.Drawable? = null
                try {
                    // Parsing cannot be interrupted; keep the result in a local so a
                    // page disposed mid-parse still releases the drawable's file handle.
                    withContext(NonCancellable + Dispatchers.IO) {
                        parsed = runCatching { animatedDrawableFor(kind, item.id) }.getOrNull()
                    }
                    if (!isActive) {
                        releaseAnimatedDrawable(parsed)
                        return@LaunchedEffect
                    }
                    drawable = parsed
                    if (parsed == null) onFailed()
                } catch (cancelled: CancellationException) {
                    releaseAnimatedDrawable(parsed)
                    throw cancelled
                }
            }
            DisposableEffect(drawable) {
                onDispose { releaseAnimatedDrawable(drawable) }
            }
            // A platform ImageView can only fit or fill, not take a source window, so
            // during a flight the (cropped) cover carries the motion and the animated
            // page snaps in on landing.
            if (crop == null && cropSource == null) {
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            adjustViewBounds = true
                            scaleType = ImageView.ScaleType.FIT_CENTER
                        }
                    },
                    update = { view ->
                        val shown = drawable
                        if (shown != null && view.drawable !== shown) {
                            view.setImageDrawable(shown)
                        }
                        if (!isCurrent) {
                            (shown as? GifDrawable)?.stop()
                        } else if (shown is GifDrawable && !shown.isRunning) {
                            shown.start()
                        }
                    },
                    modifier = modifier.fillMaxSize(),
                )
            }
        }
        DecodeKind.JpegXl -> {
            ViewerBitmapMedia(
                item = item,
                target = baseTarget,
                cache = true,
                isCurrent = isCurrent,
                displayed = if (hiRes) hiResBitmap else null,
                crossfade = crossfade,
                crop = crop,
                cropSource = cropSource,
                modifier = modifier,
                onFailed = onFailed,
            )
        }
        DecodeKind.Unsupported -> {
            LaunchedEffect(Unit) { onFailed() }
        }
    }
}

/**
 * One decoded page. The base bitmap stays put while a zoom is in progress.
 * [displayed] is the high-resolution decode, already on the GPU, and replaces
 * the base only after the page has crossed the zoom threshold.
 */
@Composable
private fun ViewerBitmapMedia(
    item: MediaItem,
    target: Int,
    cache: Boolean,
    isCurrent: Boolean,
    displayed: android.graphics.Bitmap?,
    crossfade: Boolean,
    crop: CropWindow?,
    cropSource: (() -> CropWindow)? = null,
    modifier: Modifier,
    onFailed: () -> Unit,
    onRevealed: (() -> Unit)? = null,
) {
    var bitmap by remember(item.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(item.id, target) {
        val decoded = loadViewerBitmap(
            item.id,
            target,
            cache = cache,
            urgent = isCurrent,
        )
        if (decoded != null) {
            bitmap = decoded
        } else if (bitmap == null) {
            onFailed()
        }
    }
    RevealedCropBitmap(
        bitmap = bitmap,
        contentDescription = item.displayName,
        crossfade = crossfade,
        crop = crop,
        cropSource = cropSource,
        modifier = modifier,
        onRevealed = onRevealed,
    )
    if (displayed != null) {
        RevealedCropBitmap(
            bitmap = displayed,
            contentDescription = item.displayName,
            crossfade = true,
            crop = crop,
            cropSource = cropSource,
            modifier = modifier,
        )
    }
}

@Composable
private fun RevealedCropBitmap(
    bitmap: android.graphics.Bitmap?,
    contentDescription: String,
    crossfade: Boolean,
    crop: CropWindow?,
    cropSource: (() -> CropWindow)? = null,
    modifier: Modifier,
    onRevealed: (() -> Unit)? = null,
) {
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    val reveal = remember { Animatable(0f) }
    // Read outside the effect: its block is a coroutine, not composition. D041.
    val revealFade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val latestOnRevealed by rememberUpdatedState(onRevealed)
    LaunchedEffect(image, crossfade) {
        if (image == null) return@LaunchedEffect
        if (reveal.value < 1f) {
            // A fade during the flight swaps the thumb for the decode mid-morph.
            // Snap it on while the rect is moving; crossfade only after the pose settles.
            if (crossfade) reveal.animateTo(1f, revealFade) else reveal.snapTo(1f)
        }
        latestOnRevealed?.invoke()
    }
    val current = image
    if (current != null) {
        ContainImage(
            bitmap = current,
            contentDescription = contentDescription,
            // Read inside the draw block: the fade invalidates draw, not composition,
            // and the alpha is folded into the draw call instead of a graphics layer.
            alpha = { reveal.value },
            crop = crop,
            cropSource = cropSource,
            modifier = modifier,
        )
    }
}

@Composable
private fun ContainImage(
    bitmap: ImageBitmap,
    contentDescription: String,
    alpha: () -> Float,
    /** Source window, or null to fit the whole photo inside the box. */
    crop: CropWindow?,
    cropSource: (() -> CropWindow)? = null,
    modifier: Modifier,
) {
    Canvas(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription },
    ) {
        val paintAlpha = alpha()
        if (paintAlpha <= 0f) return@Canvas
        if (size.width <= 1f || size.height <= 1f || bitmap.width <= 0 || bitmap.height <= 0) return@Canvas
        val window = cropSource?.invoke() ?: crop
        if (window != null) {
            // A crop always fills the box, so the letterbox is what moves during a
            // flight instead of the photo being squeezed (D065).
            drawImageCropped(bitmap, window, alpha = paintAlpha)
            return@Canvas
        }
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
            alpha = paintAlpha,
        )
    }
}

/**
 * Formats whose decoded pixels are always opaque, so the cover crop underneath can be
 * dropped once the decode has fully faded in. PNG/WebP/GIF/SVG/AVIF/JXL can carry an
 * alpha channel and keep their cover underneath.
 */
internal fun isOpaqueViewerImage(path: String, mime: String): Boolean {
    val ext = path.substringAfterLast('.', "").lowercase()
    if (ext in OPAQUE_VIEWER_EXTENSIONS) return true
    val m = mime.lowercase()
    return m == "image/jpeg" || m == "image/heic" || m == "image/heif" || m == "image/bmp"
}

private val OPAQUE_VIEWER_EXTENSIONS = setOf(
    "jpg", "jpeg", "jfif", "heic", "heif", "bmp",
    "dng", "nef", "cr2", "arw", "orf", "rw2", "raf", "pef", "srw",
)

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
private fun VideoTransportChrome(
    backdrop: MediaBackdrop,
    chromeAlpha: Float,
    positionMs: Long,
    durationMs: Long,
    selectedSpeed: Float,
    playing: Boolean,
    ended: Boolean,
    muted: Boolean,
    looping: Boolean,
    frameMode: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    exportEnabled: Boolean,
    onSeek: (Long) -> Unit,
    onSeekFinished: () -> Unit,
    onSpeed: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleMuted: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleFrameMode: () -> Unit,
    onPreviousFrame: () -> Unit,
    onNextFrame: () -> Unit,
    onExportFrame: () -> Unit,
    flightClock: FlightClock? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.graphicsLayer {
        val scrim = flightClock?.drawnScrim(1f) ?: 1f
        alpha = chromeAlpha * if (flightClock?.driving == true) scrim else 1f
    }) {
        val material2 = LocalThemeStyle.current == ThemeStyle.Material2
        val darkMatteInLight = material2 && backdrop.isDark && !LocalDarkTheme.current
        val darkM2Palette = if (darkMatteInLight) {
            rememberM2ThemePalette(darkTheme = true)
        } else {
            null
        }
        val playback: @Composable () -> Unit = {
            VideoPlaybackBar(
                positionMs = positionMs,
                durationMs = durationMs,
                selectedSpeed = selectedSpeed,
                playing = playing,
                ended = ended,
                muted = muted,
                looping = looping,
                frameMode = frameMode,
                previousEnabled = previousEnabled,
                nextEnabled = nextEnabled,
                exportEnabled = exportEnabled,
                onSeek = onSeek,
                onSeekFinished = onSeekFinished,
                onSpeed = onSpeed,
                onTogglePlay = onTogglePlay,
                onToggleMuted = onToggleMuted,
                onToggleLoop = onToggleLoop,
                onToggleFrameMode = onToggleFrameMode,
                onPreviousFrame = onPreviousFrame,
                onNextFrame = onNextFrame,
                onExportFrame = onExportFrame,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        MaterialTheme(colorScheme = backdrop.chromeScheme ?: MaterialTheme.colorScheme) {
            val palette = darkM2Palette
            if (palette != null) {
                // M2 light theme on a dark matte: the transport band's M2 controls must
                // use the dark MD2 palette too, not the light M2 locals from the theme.
                Material2Theme(palette.colors, palette.roles, playback)
            } else {
                playback()
            }
        }
    }
}

@Composable
private fun VideoPage(
    item: MediaItem,
    prefs: ViewerPrefs,
    backdrop: MediaBackdrop,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    viewModel: ViewerViewModel,
    isCurrent: Boolean,
    playback: Boolean,
    chromeVisible: Boolean,
    /**
     * Paint alpha of the docked bars: chrome fade × open scrim × dismiss.
     * The transport uses the same value, so it fades in with them during the
     * open flight and is already opaque when the picture lands.
     */
    chromeAlpha: Float,
    onToggleChrome: () -> Unit,
    /** Top of the page box inside the viewer: the docked top bar sits above it. */
    contentTopPx: Float,
    /** Height kept free at the bottom for the transport band. */
    transportInset: Dp,
    flightFrame: FlightFrame?,
    flightClock: FlightClock? = null,
    clipRadiusDp: Float,
    shadowElevationDp: Float,
    reveal: Boolean,
    onOrientedSize: (IntSize) -> Unit,
    onFitReady: () -> Unit,
    /** Current page only. [holding] is true while this page's player is actually playing. */
    onHoldingScreen: (pageId: String, holding: Boolean) -> Unit,
    /** Zoom state for the current page; the host locks paging while the clip is zoomed. */
    onZoomedChanged: (Boolean) -> Unit = {},
    onFrameNotice: (FrameNotice) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // Shape of the clip, known before the first frame: it lets the cover, the
    // placeholder and the player share one rect instead of painting the whole stage.
    var videoSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
    var pageSize by remember(item.id) { mutableStateOf(IntSize.Zero) }
    // Video zoom/pan pose, mirroring the still viewer: the picture layer scales about
    // its own centre and pans inside the stage; chrome and transport never move with it.
    val zoomScale = remember(item.id) { Animatable(1f) }
    val zoomX = remember(item.id) { Animatable(0f) }
    val zoomY = remember(item.id) { Animatable(0f) }
    val zoomJob = remember { arrayOf<Job?>(null) }
    val transportInsetPx = with(density) { transportInset.toPx() }
    LaunchedEffect(item.id, isCurrent) {
        val size = withContext(Dispatchers.IO) { readOrientedVideoSize(item.id) }
        if (!isCurrent) return@LaunchedEffect
        if (size != null) {
            videoSize = IntSize(size.first, size.second)
            onOrientedSize(IntSize(size.first, size.second))
        }
        onFitReady()
    }
    LaunchedEffect(item.id, isCurrent) {
        if (!isCurrent) {
            zoomJob[0]?.cancel()
            zoomScale.snapTo(1f)
            zoomX.snapTo(0f)
            zoomY.snapTo(0f)
            onZoomedChanged(false)
            return@LaunchedEffect
        }
        snapshotFlow { zoomScale.value > 1.05f }.collect { zoomed -> onZoomedChanged(zoomed) }
    }
    Box(modifier = modifier.onSizeChanged { pageSize = it }) {
    if (!reveal) return@Box
    // Drawn on every in-app video page, including neighbours and the open flight.
    // Gating it on playback left an empty slot that the band then popped into
    // (D076). The slot is permanent now, so the band follows the chrome's own alpha:
    // it leaves with the other bars once they have faded, which also stops a hidden
    // template from swallowing taps meant for the chrome toggle (D080).
    val showTransport = !prefs.useSystemVideoPlayer &&
        (chromeVisible || chromeAlpha > 0.01f)
    // Survives the player being torn down for a flight, so the band can fade out
    // still showing the clock the user was looking at instead of snapping to 0:00.
    var bandPosition by remember(item.id) { mutableLongStateOf(0L) }
    var bandDuration by remember(item.id) { mutableLongStateOf(0L) }
    var bandPlaying by remember(item.id) { mutableStateOf(false) }
    var bandEnded by remember(item.id) { mutableStateOf(false) }
    var bandSpeed by remember(item.id) { mutableFloatStateOf(1f) }
    var bandMuted by remember(item.id) { mutableStateOf(prefs.videoMuted) }
    var bandLooping by remember(item.id) { mutableStateOf(prefs.videoLoop) }
    // Neighbour pages have no player yet. Keep their mute and loop icons on the
    // same prefs the current page writes, so a swipe does not show a stale toggle.
    LaunchedEffect(prefs.videoMuted) { bandMuted = prefs.videoMuted }
    LaunchedEffect(prefs.videoLoop) { bandLooping = prefs.videoLoop }
    val clockFlying = flightClock?.driving == true && flightFrame == null
    val frame = flightFrame?.rect ?: if (clockFlying) flightClock?.layoutRect(contentTopPx) else null
    val framed = if (frame != null && frame.width > 1f && frame.height > 1f) {
        // Viewer space → this page's space, which starts below the docked top bar.
        // A clock flight lays the stage out at the fit rect and moves it in draw.
        val rect = if (clockFlying) frame else frame.offsetBy(0f, -contentTopPx)
        Modifier
            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
            .size(
                width = with(density) { rect.width.toDp() },
                height = with(density) { rect.height.toDp() },
            )
            .graphicsLayer {
                transformOrigin = TransformOrigin.Center
                val pose = if (clockFlying) flightClock?.drawPose(contentTopPx) else null
                if (pose != null) {
                    scaleX = pose.scaleX
                    scaleY = pose.scaleY
                    translationX = pose.translationX
                    translationY = pose.translationY
                }
                val radius = pose?.cornerDp ?: clipRadiusDp
                if (radius > 0.5f) {
                    shape = RoundedCornerShape(radius.dp)
                    clip = true
                }
                if (shadowElevationDp > 0f) {
                    shadowElevation = shadowElevationDp.dp.toPx()
                }
            }
    } else {
        // The transport band sits at this page's bottom edge, so the stage stops above it:
        // the two docked bands end up flush and the video is never covered (D051).
        Modifier
            .fillMaxSize()
            .padding(bottom = transportInset)
    }
    // The clip rect comes from the reported size, so the cover, its placeholder and
    // the player all share one shape; before the size is known the stage is used.
    val mediaAspect = if (videoSize.width > 0 && videoSize.height > 0) {
        videoSize.width.toFloat() / videoSize.height.toFloat()
    } else {
        0f
    }
    // In flight the cover fills the frame and the source window carries the shape;
    // fitting a video-aspect box inside the frame would letterbox it inside the
    // thumbnail, which is the jump this change removes (D065).
    val mediaRect = when {
        flightFrame != null || clockFlying -> Modifier.fillMaxSize()
        mediaAspect > 0f -> Modifier.aspectRatio(mediaAspect)
        else -> Modifier.fillMaxSize()
    }
    // The matte belongs to the settled stage; in flight it would be a growing rectangle
    // of the window colour drawn on top of the cell (D068).
    val stageMatte = if (flightFrame == null && !clockFlying) Modifier.background(backdrop.color) else Modifier
    val videoCropSource: (() -> CropWindow)? = if (clockFlying && flightClock != null) {
        { flightClock.drawnCrop() }
    } else {
        null
    }
    if (!playback) {
        // Behind the cover: a thumbnail flying through the bottom edge stays
        // whole instead of being cut by the band.
        if (showTransport) {
            VideoTransportChrome(
                backdrop = backdrop,
                chromeAlpha = chromeAlpha,
                positionMs = bandPosition,
                durationMs = bandDuration,
                selectedSpeed = bandSpeed,
                playing = bandPlaying,
                ended = bandEnded,
                muted = bandMuted,
                looping = bandLooping,
                frameMode = false,
                previousEnabled = false,
                nextEnabled = false,
                exportEnabled = false,
                onSeek = {},
                onSeekFinished = {},
                onSpeed = {},
                onTogglePlay = {},
                onToggleFrameMode = {},
                onPreviousFrame = {},
                onNextFrame = {},
                onExportFrame = {},
                onToggleMuted = {
                    val next = !bandMuted
                    bandMuted = next
                    onViewerPrefs(prefs.copy(videoMuted = next))
                },
                onToggleLoop = {
                    val next = !bandLooping
                    bandLooping = next
                    onViewerPrefs(prefs.copy(videoLoop = next))
                },
                flightClock = flightClock,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        Box(
            modifier = framed.then(stageMatte),
            contentAlignment = Alignment.Center,
        ) {
            CoverThumbnail(
                path = item.id,
                mediaStoreId = item.mediaStoreId,
                video = true,
                modifiedAt = item.modifiedAt,
                contentScale = ContentScale.Fit,
                crop = if (videoCropSource == null) flightFrame?.crop else null,
                cropSource = videoCropSource,
                cornerRadius = 0.dp,
                drawPlaceholder = false,
                placeholderColor = backdrop.color,
                modifier = Modifier.then(mediaRect),
            )
        }
        return@Box
    }
    if (prefs.useSystemVideoPlayer) {
        Box(
            modifier = framed
                .then(stageMatte)
                .pointerInput(item.id) {
                    detectTapGestures(onTap = { onToggleChrome() })
                },
            contentAlignment = Alignment.Center,
        ) {
            CoverThumbnail(
                path = item.id,
                mediaStoreId = item.mediaStoreId,
                video = true,
                modifiedAt = item.modifiedAt,
                contentScale = ContentScale.Fit,
                crop = if (videoCropSource == null) flightFrame?.crop else null,
                cropSource = videoCropSource,
                cornerRadius = 0.dp,
                drawPlaceholder = false,
                placeholderColor = backdrop.color,
                modifier = Modifier.then(mediaRect),
            )
            if (chromeVisible) {
                AppTextButton(onClick = { openSystemVideo(context, item, prefs) }) {
                    Text(text = stringResource(R.string.viewer_play_system))
                }
            }
        }
        return@Box
    }
    val progressMap by viewModel.videoProgress.collectAsStateWithLifecycle()
    // prepare() is deferred until this page is the current one: a page one step
    // away must not warm a decoder while the user is still looking at a photo.
    var prepared by remember(item.id) { mutableStateOf(false) }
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
            // Nothing is buffered or decoded until this page becomes current.
            playWhenReady = false
        }
    }
    DisposableEffect(item.id) {
        onDispose {
            // A page that was never prepared has no progress worth storing; saving
            // here would overwrite a resume point with 0.
            if (prepared) {
                // An ended player rests at the duration. Persisting that would reopen the video on
                // the last frame, where play() cannot resume (ENDED only restarts after a seek).
                // Store the top instead so the next open plays from the beginning.
                val position =
                    if (player.playbackState == Player.STATE_ENDED) 0L else player.currentPosition
                viewModel.saveVideoProgress(item.id, position)
            }
            player.release()
        }
    }
    LaunchedEffect(player, isCurrent, prefs.videoAutostart) {
        if (isCurrent && !prepared) {
            prepared = true
            val start = progressMap[item.id] ?: 0L
            if (start > 0) {
                // First frame after a resume seek is not ready yet; keep the cover up.
                player.seekTo(start)
            }
            player.prepare()
        }
        player.playWhenReady = prefs.videoAutostart && isCurrent
        if (!isCurrent) player.pause()
    }
    var selectedSpeed by remember(item.id) { mutableFloatStateOf(1f) }
    var holdState by remember(item.id) { mutableStateOf(beginHold2x(1f).let { endHold2x(it) }) }
    var positionMs by remember(item.id) { mutableLongStateOf(0L) }
    var durationMs by remember(item.id) { mutableLongStateOf(0L) }
    var volume by remember(item.id) { mutableFloatStateOf(1f) }
    // Volume is the level the vertical drag dials in; [muted] decides whether that
    // level reaches the player, so un-muting restores the previous loudness instead
    // of silence.
    var muted by remember(item.id) { mutableStateOf(prefs.videoMuted) }
    var looping by remember(item.id) { mutableStateOf(prefs.videoLoop) }
    // The repeat mode is applied at construction, but the toggle must also take effect
    // while the player is already open on this item.
    LaunchedEffect(prefs.videoLoop) { looping = prefs.videoLoop }
    LaunchedEffect(prefs.videoMuted) { muted = prefs.videoMuted }
    LaunchedEffect(player, looping) {
        player.repeatMode =
            if (looping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    var playing by remember(item.id) { mutableStateOf(player.isPlaying) }
    if (isCurrent) {
        DisposableEffect(playing) {
            onHoldingScreen(item.id, playing)
            onDispose { onHoldingScreen(item.id, false) }
        }
    }
    var ended by remember(item.id) {
        mutableStateOf(player.playbackState == Player.STATE_ENDED)
    }
    // First frame of this page. Unlike the old `frameReady` flag it is never
    // cleared on seek: the player keeps the frame it already rendered, so a
    // replay does not fall back to the cover while the new frame decodes.
    var hasFrame by remember(item.id) { mutableStateOf(false) }
    var frameMode by remember(item.id) { mutableStateOf(false) }
    var frameTimestamps by remember(item.id) { mutableStateOf<LongArray?>(null) }
    var frameIndexFailed by remember(item.id) { mutableStateOf(false) }
    var frameCursor by remember(item.id) { mutableIntStateOf(-1) }
    var exporting by remember(item.id) { mutableStateOf(false) }
    val frameClock = remember(item.id) { PinnedFrameClock() }
    val frameScope = rememberCoroutineScope()
    var scrubbing by remember(item.id) { mutableStateOf(false) }
    fun currentVideoStageRect(): ViewerRect {
        val pageW = pageSize.width.toFloat()
        val pageH = pageSize.height.toFloat()
        if (pageW <= 1f || pageH <= 1f) return ViewerRect.Zero
        val stageH = (pageH - transportInsetPx).coerceAtLeast(1f)
        return videoStageRect(videoSize.width, videoSize.height, pageW, stageH)
    }
    fun currentStageHeight(): Float =
        (pageSize.height - transportInsetPx).coerceAtLeast(1f)
    fun animateVideoPose(
        targetScale: Float,
        target: ViewerOffset,
        durationMs: Int = ZOOM_ANIM_MS,
    ) {
        zoomJob[0]?.cancel()
        zoomJob[0] = frameScope.launch {
            val startScale = zoomScale.value
            val startX = zoomX.value
            val startY = zoomY.value
            if (durationMs <= 0) {
                zoomScale.snapTo(targetScale)
                zoomX.snapTo(target.x)
                zoomY.snapTo(target.y)
                return@launch
            }
            val anim = TargetBasedAnimation(
                animationSpec = tween(durationMs, easing = ZoomDecelerateEasing),
                typeConverter = Float.VectorConverter,
                initialValue = 0f,
                targetValue = 1f,
            )
            val startNanos = withFrameNanos { it }
            while (true) {
                val playTime = withFrameNanos { it } - startNanos
                val p = anim.getValueFromNanos(playTime)
                zoomScale.snapTo(lerpUnit(startScale, targetScale, p))
                zoomX.snapTo(lerpUnit(startX, target.x, p))
                zoomY.snapTo(lerpUnit(startY, target.y, p))
                if (anim.isFinishedFromNanos(playTime)) break
            }
        }
    }
    fun settleVideoPose(liveScale: Float, liveX: Float, liveY: Float) {
        val pageW = pageSize.width.toFloat()
        val stageH = currentStageHeight()
        val settled = if (pageW > 1f && pageSize.height > 1f) {
            settleVideoZoom(
                scale = liveScale,
                offset = ViewerOffset(liveX, liveY),
                videoWidthPx = videoSize.width,
                videoHeightPx = videoSize.height,
                stageWidthPx = pageW,
                stageHeightPx = stageH,
            )
        } else {
            1f to ViewerOffset.Zero
        }
        animateVideoPose(settled.first, settled.second)
    }
    fun seekVideo(position: Long, scrub: Boolean = false) {
        frameClock.pinnedMs = null
        positionMs = position
        if (scrub) {
            scrubbing = true
            player.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        }
        player.seekTo(position)
    }
    fun seekExactFrame(position: Long) {
        player.setSeekParameters(SeekParameters.EXACT)
        positionMs = position
        frameClock.pinnedMs = position
        player.seekTo(position)
        player.setSeekParameters(SeekParameters.DEFAULT)
    }
    fun currentFrameIndex(): Int {
        val stamps = frameTimestamps ?: return -1
        if (frameCursor in stamps.indices) return frameCursor
        return frameIndexAtOrBefore(stamps, player.currentPosition.coerceAtLeast(0L) * 1000L)
    }
    fun stepFrame(delta: Int) {
        val stamps = frameTimestamps ?: return
        if (!frameActionsEnabled(frameMode, player.isPlaying, indexReady = true)) return
        val current = currentFrameIndex()
        if (current < 0) return
        val next = if (delta < 0) {
            if (!canStepToPreviousFrame(current)) return
            current - 1
        } else {
            if (!canStepToNextFrame(current, stamps.size)) return
            current + 1
        }
        frameCursor = next
        seekExactFrame(frameSeekPositionMs(stamps[next]))
    }
    fun exportCurrentFrame() {
        if (exporting) return
        val stamps = frameTimestamps ?: return
        if (!frameActionsEnabled(frameMode, player.isPlaying, indexReady = true)) return
        val index = currentFrameIndex()
        if (index !in stamps.indices) return
        val positionUs = stamps[index]
        val width = videoSize.width
        val height = videoSize.height
        exporting = true
        frameScope.launch {
            val notice = withContext(Dispatchers.IO) {
                exportVideoFrame(
                    context = context,
                    item = item,
                    positionUs = positionUs,
                    displayWidth = width,
                    displayHeight = height,
                    configured = prefs.frameExportConfigured,
                    location = prefs.frameExportLocation,
                    chosenFolder = prefs.frameExportFolder,
                )
            }
            exporting = false
            onFrameNotice(notice)
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying) frameClock.pinnedMs = null
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // Drives the replay affordance; ENDED keeps isPlaying false, so it cannot be
                // inferred from onIsPlayingChanged.
                ended = playbackState == Player.STATE_ENDED
            }

            override fun onRenderedFirstFrame() {
                hasFrame = true
            }

            override fun onVideoSizeChanged(size: VideoSize) {
                val width = (size.width * size.pixelWidthHeightRatio).roundToInt()
                val height = size.height
                if (width > 0 && height > 0 && isCurrent) {
                    videoSize = IntSize(width, height)
                    onOrientedSize(IntSize(width, height))
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(player, muted, volume) {
        player.volume = if (muted) 0f else volume
    }

    LaunchedEffect(player, isCurrent, frameMode) {
        while (isCurrent) {
            val polled = player.currentPosition.coerceAtLeast(0L)
            val pinned = frameClock.pinnedMs
            val playerMs = if (frameMode && !player.isPlaying && pinned != null) pinned else polled
            positionMs = scrubbedPosition(positionMs, playerMs, scrubbing)
            durationMs = player.duration.coerceAtLeast(0L)
            delay(250)
        }
    }

    LaunchedEffect(frameMode, item.id) {
        if (!frameMode) {
            frameClock.pinnedMs = null
            return@LaunchedEffect
        }
        if (frameTimestamps != null || frameIndexFailed) return@LaunchedEffect
        val stamps = withContext(Dispatchers.IO) { readVideoFrameTimestamps(context, item) }
        if (stamps.isEmpty()) {
            frameIndexFailed = true
            onFrameNotice(FrameNotice.IndexFailed)
        } else {
            frameTimestamps = stamps
        }
    }

    LaunchedEffect(playing, frameMode, frameTimestamps, ended) {
        if (!frameMode || playing) return@LaunchedEffect
        val stamps = frameTimestamps ?: return@LaunchedEffect
        val index = if (ended) {
            stamps.lastIndex
        } else {
            frameIndexAtOrBefore(stamps, player.currentPosition.coerceAtLeast(0L) * 1000L)
        }
        if (index !in stamps.indices) return@LaunchedEffect
        frameCursor = index
        val target = frameSeekPositionMs(stamps[index])
        // Seeking away from ENDED would replace the replay button with play. Keep the
        // last frame pinned instead, and only seek while the player is still paused
        // in the middle of the clip.
        if (ended || target == player.currentPosition.coerceAtLeast(0L)) {
            frameClock.pinnedMs = target
        } else {
            seekExactFrame(target)
        }
    }

    LaunchedEffect(selectedSpeed, holdState) {
        player.setPlaybackSpeed(holdPlaybackSpeed(holdState.copy(baseSpeed = selectedSpeed)))
    }

    SideEffect {
        bandPosition = positionMs
        bandDuration = durationMs
        bandPlaying = playing
        bandEnded = ended
        bandSpeed = selectedSpeed
        bandMuted = muted
        bandLooping = looping
    }
    // The cover is painted in the matte the user picked for playback and is laid out
    // on the clip's own aspect, so the placeholder cannot spill over the letterbox:
    // dropping it at the end of the fade is invisible now, instead of the hard
    // black-to-surface cut the full-page hold used to leave.
    val playerAlpha by animateFloatAsState(
        targetValue = if (hasFrame) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "video-first-frame",
    )
    // The transport band occupies [transportInset], which is padding on the stage.
    // Putting the band inside that padding left an empty strip the same height
    // between the controls and the action bar.
    Box(modifier = Modifier.fillMaxSize()) {
    Box(modifier = framed.then(stageMatte)) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .then(mediaRect)
                .graphicsLayer {
                    // Pinch/pan transform lives on the picture only, so the docked bars
                    // and transport band stay put while the video zooms underneath them.
                    scaleX = zoomScale.value
                    scaleY = zoomScale.value
                    translationX = zoomX.value
                    translationY = zoomY.value
                },
        ) {
            if (!hasFrame || playerAlpha < 0.999f) {
                CoverThumbnail(
                    path = item.id,
                    mediaStoreId = item.mediaStoreId,
                    video = true,
                    modifiedAt = item.modifiedAt,
                    contentScale = ContentScale.Fit,
                    cornerRadius = 0.dp,
                    drawPlaceholder = true,
                    placeholderColor = backdrop.color,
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
                    view.alpha = playerAlpha
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
        // One pointer pipeline for the picture: pinch/pan while zoomed, tap for chrome,
        // hold for 2x, vertical drag for volume, horizontal drag handed to the pager.
        // Merging them avoids three detectors fighting over the same drag (a pinch used
        // to also start a volume drag, and a pan could trigger the 2x hold).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(item.id, transportInset, prefs.allowZoom) {
                    val slop = viewConfiguration.touchSlop
                    val zoomUpdates = Channel<suspend () -> Unit>(Channel.UNLIMITED)
                    coroutineScope {
                        launch {
                            for (op in zoomUpdates) op()
                        }
                        try {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                zoomJob[0]?.cancel()
                                var liveScale = zoomScale.value
                                var liveX = zoomX.value
                                var liveY = zoomY.value
                                fun pushZoom() {
                                    val nextScale = liveScale
                                    val nextX = liveX
                                    val nextY = liveY
                                    zoomUpdates.trySend {
                                        zoomScale.snapTo(nextScale)
                                        zoomX.snapTo(nextX)
                                        zoomY.snapTo(nextY)
                                    }
                                }
                                fun applyPinch(next: Float, centroid: Offset, box: ViewerRect) {
                                    if (next == liveScale || centroid == Offset.Unspecified || box.width <= 0f) {
                                        liveScale = next
                                        return
                                    }
                                    val focal = videoPageFocal(
                                        pageX = centroid.x,
                                        pageY = centroid.y,
                                        box = box,
                                        zoom = liveScale,
                                        panX = liveX,
                                        panY = liveY,
                                    )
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
                                    zoomScale.stop()
                                    zoomX.stop()
                                    zoomY.stop()
                                }
                                val origin = down.position
                                val started = down.uptimeMillis
                                var moved = false
                                var holding = false
                                var blockedTap = false
                                var zooming = false
                                var handedToPager = false
                                var verticalVolume = false
                                var startSpan = 0f
                                var lastSpan = 0f
                                try {
                                    while (true) {
                                        val elapsed = SystemClock.uptimeMillis() - started
                                        val budget = if (holding) {
                                            60_000L
                                        } else {
                                            (HOLD_2X_MS - elapsed).coerceAtLeast(1L)
                                        }
                                        val event = withTimeoutOrNull(budget) { awaitPointerEvent() }
                                        if (event == null) {
                                            if (
                                                !holding && !blockedTap && !zooming &&
                                                !handedToPager && !verticalVolume &&
                                                hold2xStarts(SystemClock.uptimeMillis() - started, moved)
                                            ) {
                                                holding = true
                                                blockedTap = true
                                                holdState = beginHold2x(selectedSpeed)
                                                player.setPlaybackSpeed(holdPlaybackSpeed(holdState))
                                                continue
                                            }
                                            break
                                        }
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) {
                                            if (holding) {
                                                holding = false
                                                holdState = endHold2x(holdState)
                                                player.setPlaybackSpeed(holdPlaybackSpeed(holdState))
                                            }
                                            val release = classifyZoomRelease(
                                                pinch = zooming || blockedTap,
                                                moved = moved,
                                                handedToPager = handedToPager,
                                                verticalDrag = verticalVolume,
                                                liveScale = liveScale,
                                                doubleTap = false,
                                                allowDoubleTap = false,
                                            )
                                            when (release) {
                                                ZoomRelease.ToggleChrome -> onToggleChrome()
                                                ZoomRelease.Settle -> settleVideoPose(liveScale, liveX, liveY)
                                                else -> Unit
                                            }
                                            break
                                        }
                                        if (pressed.size >= 2 && prefs.allowZoom) {
                                            if (holding) {
                                                holding = false
                                                holdState = endHold2x(holdState)
                                                player.setPlaybackSpeed(holdPlaybackSpeed(holdState))
                                            }
                                            val box = currentVideoStageRect()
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
                                            val zoomChange = if (lastSpan > 0.01f) span / lastSpan else 1f
                                            lastSpan = span
                                            if (box.width > 0f && pageSize.width > 0) {
                                                val next = stepScale(liveScale, zoomChange)
                                                val centroid = event.calculateCentroid()
                                                applyPinch(next, centroid, box)
                                                val pan = event.calculatePan()
                                                if (pan != Offset.Zero && liveScale > ZOOM_SETTLE_SCALE) {
                                                    val raw = ViewerOffset(liveX + pan.x, liveY + pan.y)
                                                    val band = rubberBandPanOffset(
                                                        offset = raw,
                                                        scale = liveScale,
                                                        imageWidthPx = videoSize.width,
                                                        imageHeightPx = videoSize.height,
                                                        viewWidthPx = pageSize.width.toFloat(),
                                                        viewHeightPx = currentStageHeight(),
                                                    )
                                                    liveX = band.x
                                                    liveY = band.y
                                                }
                                                if (zoomChange != 1f || zooming) {
                                                    zooming = true
                                                    blockedTap = true
                                                    moved = true
                                                    pushZoom()
                                                }
                                            }
                                            event.changes.forEach { change ->
                                                if (change.positionChanged()) change.consume()
                                            }
                                            continue
                                        }
                                        if (pressed.size == 1) {
                                            val change = pressed.first()
                                            val dx = change.position.x - origin.x
                                            val dy = change.position.y - origin.y
                                            if ((change.position - origin).getDistance() > slop) moved = true
                                            if (holding) {
                                                change.consume()
                                                continue
                                            }
                                            if (zooming) {
                                                // One finger left after a pinch: swallow it until lift.
                                                if (change.positionChanged()) change.consume()
                                                continue
                                            }
                                            val liveZoomed = liveScale > ZOOM_SETTLE_SCALE
                                            if (liveZoomed) {
                                                val pan = event.calculatePan()
                                                if (pan != Offset.Zero && pageSize.width > 0) {
                                                    val raw = ViewerOffset(liveX + pan.x, liveY + pan.y)
                                                    val band = rubberBandPanOffset(
                                                        offset = raw,
                                                        scale = liveScale,
                                                        imageWidthPx = videoSize.width,
                                                        imageHeightPx = videoSize.height,
                                                        viewWidthPx = pageSize.width.toFloat(),
                                                        viewHeightPx = currentStageHeight(),
                                                    )
                                                    liveX = band.x
                                                    liveY = band.y
                                                    pushZoom()
                                                }
                                                if (change.positionChanged()) change.consume()
                                            } else if (!handedToPager && !verticalVolume) {
                                                if (abs(dx) > slop || abs(dy) > slop) {
                                                    if (abs(dy) > abs(dx)) {
                                                        verticalVolume = true
                                                    } else {
                                                        handedToPager = true
                                                    }
                                                }
                                            }
                                            if (verticalVolume) {
                                                if (!muted) {
                                                    val pan = event.calculatePan()
                                                    volume = volumeAfterVerticalDrag(volume, pan.y)
                                                    player.volume = volume
                                                }
                                                if (change.positionChanged()) change.consume()
                                            }
                                        }
                                    }
                                } finally {
                                    if (holding) {
                                        holdState = endHold2x(holdState)
                                        player.setPlaybackSpeed(holdPlaybackSpeed(holdState))
                                    }
                                }
                            }
                        } finally {
                            zoomUpdates.close()
                        }
                    }
                },
        )
        if (showTransport && flightFrame == null) {
            VideoTransportChrome(
                backdrop = backdrop,
                chromeAlpha = chromeAlpha,
                positionMs = positionMs,
                durationMs = durationMs,
                selectedSpeed = selectedSpeed,
                playing = playing,
                ended = ended,
                muted = muted,
                looping = looping,
                frameMode = frameMode,
                previousEnabled = frameActionsEnabled(frameMode, playing, frameTimestamps != null) &&
                    canStepToPreviousFrame(frameCursor) &&
                    !exporting,
                nextEnabled = frameActionsEnabled(frameMode, playing, frameTimestamps != null) &&
                    canStepToNextFrame(frameCursor, frameTimestamps?.size ?: 0) &&
                    !exporting,
                exportEnabled = frameActionsEnabled(frameMode, playing, frameTimestamps != null) &&
                    frameCursor >= 0 &&
                    !exporting,
                onSeek = { seekVideo(it, scrub = true) },
                onSeekFinished = {
                    scrubbing = false
                    val stamps = frameTimestamps
                    if (frameMode && !playing && stamps != null) {
                        val index = nearestFrameIndex(stamps, positionMs * 1000L)
                        if (index in stamps.indices) {
                            frameCursor = index
                            seekExactFrame(frameSeekPositionMs(stamps[index]))
                        }
                    } else {
                        player.setSeekParameters(SeekParameters.EXACT)
                        player.seekTo(positionMs)
                        player.setSeekParameters(SeekParameters.DEFAULT)
                    }
                },
                onSpeed = { speed ->
                    selectedSpeed = speed
                    if (!holdState.holding) {
                        holdState = endHold2x(beginHold2x(speed))
                    }
                },
                onTogglePlay = {
                    when (
                        nextPlayAction(
                            ended = player.playbackState == Player.STATE_ENDED,
                            isPlaying = player.isPlaying,
                        )
                    ) {
                        VideoPlayAction.Restart -> {
                            seekVideo(0L)
                            player.play()
                        }
                        VideoPlayAction.Pause -> player.pause()
                        VideoPlayAction.Play -> player.play()
                    }
                },
                onToggleMuted = {
                    val next = !muted
                    muted = next
                    onViewerPrefs(prefs.copy(videoMuted = next))
                },
                onToggleLoop = {
                    val next = !looping
                    looping = next
                    onViewerPrefs(prefs.copy(videoLoop = next))
                },
                onToggleFrameMode = { frameMode = !frameMode },
                onPreviousFrame = { stepFrame(-1) },
                onNextFrame = { stepFrame(1) },
                onExportFrame = { exportCurrentFrame() },
                flightClock = flightClock,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
    }
}


/**
 * Longest the open flight waits for the page to report its oriented size
 * before giving up and showing the viewer without the cell animation.
 */
private const val OPEN_FLIGHT_WAIT_MS = 400L

/**
 * Extra wait, after the page knows its size, for the hero cover to arrive. It runs in
 * parallel with the size wait and a memory hit is instant; the cap only keeps a cold
 * first-frame decode from making the tap feel late.
 */
private const val OPEN_COVER_WAIT_MS = 150L

/**
 * Ceiling on the close hand-off: about four frames at 60 Hz.
 *
 * The grid answers in one measure pass (its scroll forces a remeasure, so the bounds it
 * returns are the ones the next frame draws), so the real wait is a frame or two. The
 * ceiling only decides how long a close may be held up by a grid that cannot answer; past
 * it the flight starts on whatever rect is known and the grid does not chase the close
 * afterwards (D067).
 */
private const val LANDING_WAIT_MS = 64L

/**
 * Docked chrome (D051): the content band of each bar, exclusive of the system insets.
 * The media viewport is the window minus these two bands, so the bars never overlap it.
 * The bottom band follows the font tier (D059); the top one is a single line.
 */
private val ViewerTopBarHeight = 64.dp

private val ZoomDecelerateEasing = Easing { fraction -> decelerate(fraction) }

/** 程序化翻页曲线（文档 §11.1）。 */

@Composable
private fun ViewerAction(
    painter: Painter,
    label: String,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = contentColor,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val labelTint = if (enabled) contentColor else contentColor.copy(alpha = 0.38f)
    val glyphTint = if (enabled) iconTint else iconTint.copy(alpha = 0.38f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            // A real ripple, tinted from the bar's own content colour: the flat 8% press
            // wash this replaced read as "nothing happened" on a dark matte.
            .clickable(
                enabled = enabled,
                role = Role.Button,
                indication = ripple(color = labelTint),
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
    ) {
        Icon(
            painter = painter,
            // The label below is the accessible name; a description here would
            // make TalkBack read the action twice.
            contentDescription = null,
            tint = glyphTint,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            color = labelTint,
            style = MaterialTheme.typography.labelSmall,
            // At the largest tier a single line clips "详情" to "详…"; two lines still fit
            // inside the taller cell.
            maxLines = if (rememberFontTier() == FontTier.Large) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** 48dp circular target for the viewer toolbar. The ripple shows the round hit area. */
@Composable
private fun ViewerIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    ViewerIconButton(
        painter = rememberVectorPainter(imageVector),
        contentDescription = contentDescription,
        enabled = enabled,
        tint = tint,
        onClick = onClick,
    )
}

@Composable
private fun ViewerIconButton(
    painter: Painter,
    contentDescription: String,
    enabled: Boolean,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            // Same reason as [ViewerAction]: the press wash was invisible over a photo, and
            // these buttons sit on the chrome *and* on the image.
            .clickable(
                enabled = enabled,
                role = Role.Button,
                indication = ripple(color = tint),
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(24.dp),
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


/** Keeps drags that start on a docked bar from reaching the pager underneath. */
private fun Modifier.blockViewerDrags(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { change ->
                if (change.positionChanged()) change.consume()
            }
        }
    }
}
