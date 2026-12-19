package org.fossify.gallery.next.ui

import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.Portrait
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RawOn
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ContentGroupGranularity
import org.fossify.gallery.next.browse.contentSortAllowsGrouping
import org.fossify.gallery.next.browse.effectiveGroupGranularity
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.batchRenameNames
import org.fossify.gallery.next.browse.renameBaseName
import org.fossify.gallery.next.files.inPlaceEditRefused
import org.fossify.gallery.next.browse.paintRun
import org.fossify.gallery.next.browse.runBetween
import org.fossify.gallery.next.browse.SelectionActionContext
import org.fossify.gallery.next.browse.SelectionScope
import org.fossify.gallery.next.browse.SelectionState
import org.fossify.gallery.next.browse.SelectionSummary
import org.fossify.gallery.next.browse.selectionActionsFor
import org.fossify.gallery.next.browse.GroupSpan
import org.fossify.gallery.next.browse.columnsForPinch
import org.fossify.gallery.next.browse.dateKeyForFirstVisible
import org.fossify.gallery.next.browse.flatIndexForSlot
import org.fossify.gallery.next.browse.centeringShiftPx
import org.fossify.gallery.next.browse.verticalVisibleFraction
import org.fossify.gallery.next.browse.slotOfFlatIndex
import org.fossify.gallery.next.browse.isDateGroupMode
import org.fossify.gallery.next.browse.isInScrubGrabBand
import org.fossify.gallery.next.browse.scrubExclusion
import org.fossify.gallery.next.browse.scrubFractionForDrag
import org.fossify.gallery.next.browse.scrubPrefetchLimit
import org.fossify.gallery.next.browse.scrubTargetIndex
import org.fossify.gallery.next.browse.scrubThumbTravel
import org.fossify.gallery.next.browse.scrubWindow
import org.fossify.gallery.next.browse.timeGroupKey
import org.fossify.gallery.next.browse.lazySlots
import org.fossify.gallery.next.viewer.ViewerRect
import org.fossify.gallery.next.viewer.shouldKeepGridScroll
import org.fossify.gallery.next.viewer.THUMB_CORNER_DP
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.SortDirectionDecision
import org.fossify.gallery.next.browse.contentSortAllowsDirection
import org.fossify.gallery.next.browse.contentSortDirectionDecision
import org.fossify.gallery.next.browse.DEFAULT_CONTENT_SHORTCUTS
import org.fossify.gallery.next.browse.DEFAULT_RECYCLE_SHORTCUTS
import org.fossify.gallery.next.browse.MAX_CONTENT_SHORTCUTS
import org.fossify.gallery.next.browse.effectiveContentShortcuts
import org.fossify.gallery.next.browse.sanitizeContentShortcutsForSave
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.ContentViewPrefs
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

private enum class GridBarMode { None, Title, Search, Selection }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ContentGridScreen(
    folderKey: String,
    title: String,
    /** Replaces the title text. Selection and search still take the whole bar. */
    titleContent: (@Composable () -> Unit)? = null,
    /** Applied to the title, selection, and search bars together. */
    chromeModifier: Modifier = Modifier,
    /** True while the in-page file search bar is showing. */
    onFileSearchActive: (Boolean) -> Unit = {},
    /** Drawn under the top bar and above the grid. */
    belowBar: @Composable () -> Unit = {},
    /**
     * Skip the empty illustration. A [belowBar] notice is already explaining the page,
     * and the generic "nothing here" line would sit under it.
     */
    suppressEmpty: Boolean = false,
    browse: ContentBrowseResult,
    prefs: ContentViewPrefs,
    selection: SelectionState,
    scanning: Boolean,
    isRecycleBin: Boolean = false,
    onNavigateUp: (() -> Unit)? = null,
    onRefresh: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    /** One paint step: ids to add and ids to remove. Fired per frame while dragging. */
    onApplyPaint: (added: Set<String>, removed: Set<String>) -> Unit = { _, _ -> },
    /**
     * A whole group was tapped in the header. Reported as one set instead of dozens of
     * per-item toggles: the old loop re-read a stale `selecting` flag and rebuilt the set once
     * per item, which both dropped items and thrashed recomposition on large groups.
     */
    onApplyGroup: (ids: List<String>) -> Unit = {},
    onSetSort: (ContentSortMode, Boolean) -> Unit,
    onReshuffleRandom: () -> Unit,
    onSetGroup: (ContentGroupGranularity) -> Unit,
    onToggleShowCount: () -> Unit = {},
    onToggleShowFileName: () -> Unit,
    onSetLayout: (AlbumLayout) -> Unit,
    onToggleFilter: (MediaKind) -> Unit,
    onSetColumnsPortrait: (Int) -> Unit,
    onSetColumnsLandscape: (Int) -> Unit,
    onSetShortcuts: (List<ContentShortcutAction>) -> Unit = {},
    onResetShortcuts: () -> Unit = {},
    onOpenItem: (MediaItem) -> Unit,
    onShare: (List<String>) -> Unit = {},
    onOpenWith: (String) -> Unit = {},
    onSetAs: (String) -> Unit = {},
    onCopyClipboard: (String) -> Unit = {},
    onPrint: (String) -> Unit = {},
    onShortcut: (String) -> Unit = {},
    onDelete: (List<String>) -> Unit = {},
    onDeletePermanent: (List<String>) -> Unit = {},
    onRestore: (List<String>) -> Unit = {},
    onEmptyRecycle: () -> Unit = {},
    onCopyTo: (List<String>) -> Unit = {},
    onMoveTo: (List<String>) -> Unit = {},
    onRename: (String, String) -> Unit = { _, _ -> },
    onRotate: (List<String>) -> Unit = {},
    onResize: (List<String>, Int, Int) -> Unit = { _, _, _ -> },
    onFixTakenAt: (List<String>, Long, Boolean) -> Unit = { _, _, _ -> },
    onHide: (List<String>) -> Unit = {},
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (List<String>) -> Unit = {},
    emptyMessage: String? = null,
    localSearch: Boolean = false,
    nameQuery: String = "",
    onNameQueryChange: (String) -> Unit = {},
    localSearchHint: String = "",
    /** False when this grid is only the page underneath the current one. */
    pageActive: Boolean = true,
    showTitleRow: Boolean = true,
    layoutReady: Boolean = true,
    /** True while a new sort, group, or filter is applied over the current rows. */
    arranging: Boolean = false,
    onShowPhotoConfigs: (() -> Unit)? = null,
    /**
     * Settings for this grid, when it is the leftmost tab.
     * Sits in the action row, immediately before search, using the same icon button as the other actions.
     */
    onOpenSettings: (() -> Unit)? = null,
    cellBounds: CellBoundsStore? = null,
    /** Hide this thumbnail while the viewer flies over it. */
    hiddenItemId: String? = null,
    /**
     * The photo a close flight is carrying. Its cell keeps [imagePlaceholderColor]
     * under the hidden bitmap, so the slot reads as this picture (D075).
     * Distinct from [hiddenItemId]: an open flight hides the cell too, but that
     * hand-off is pixel-matched and must not flash a pastel block (D068).
     */
    closingItemId: String? = null,
) {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) prefs.columnsLandscape else prefs.columnsPortrait
    var sortOpen by remember { mutableStateOf(false) }
    var groupOpen by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var viewOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    // One dialog window for the whole confirm. Switching Choice → Permanent only
    // changes the copy; destroying the window and opening another is what crashed.
    var deleteSurface by remember { mutableStateOf(DeleteSurface.None) }
    var deleteStep by remember { mutableStateOf(DeleteCommit.None) }
    var deleteBeat by remember { mutableIntStateOf(0) }
    var deleteIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var emptyBeat by remember { mutableIntStateOf(0) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var resizeOpen by remember { mutableStateOf(false) }
    // The paths the date dialog is editing; null while it is closed. The selection stays
    // until the dialog is answered, so the confirm can still name what it changes.
    var fixTakenPaths by remember { mutableStateOf<List<String>?>(null) }
    var shortcutsOpen by remember { mutableStateOf(false) }
    var shortcutDraft by remember { mutableStateOf(prefs.shortcuts) }
    var shortcutError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Pinch settle runs inside a launched coroutine, which cannot read the theme. D041.
    val pinchSettle = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    // Ephemeral: cold start / process death must open at top; warm resume keeps scroll.
    val gridState = rememberEphemeralLazyGridState(placeKey = "$folderKey#grid")
    val listState = rememberEphemeralLazyListState(placeKey = "$folderKey#list")
    var pinchScale by remember { mutableFloatStateOf(1f) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubKey by remember { mutableStateOf<String?>(null) }
    var scrubJob by remember { mutableStateOf<Job?>(null) }
    var warmJob by remember { mutableStateOf<Job?>(null) }
    var lastScrubIndex by remember { mutableStateOf<Int?>(null) }
    val groupGranularity = effectiveGroupGranularity(prefs.sort, prefs.groupGranularity)
    val showGroupControl = contentSortAllowsGrouping(prefs.sort)
    val showDate = isDateGroupMode(groupGranularity)
    val showHeaders = groupGranularity != ContentGroupGranularity.None
    val spans = remember(browse.groups) {
        browse.groups.map { GroupSpan(it.key, it.items.size) }
    }
    val selecting = selection.selecting
    val selectedList = selection.ids.toList()
    // The disk change starts only after the confirm window has left and its teardown
    // frame has passed. See [awaitDialogWindowGone].
    LaunchedEffect(deleteBeat) {
        if (deleteBeat == 0) return@LaunchedEffect
        val step = deleteStep
        val ids = deleteIds
        if (step != DeleteCommit.ToRecycle && step != DeleteCommit.Permanent) return@LaunchedEffect
        awaitDialogWindowGone()
        if (ids.isEmpty()) return@LaunchedEffect
        if (step == DeleteCommit.ToRecycle) onDelete(ids) else onDeletePermanent(ids)
    }
    LaunchedEffect(emptyBeat) {
        if (emptyBeat == 0) return@LaunchedEffect
        awaitDialogWindowGone()
        onEmptyRecycle()
    }
    // Counted here, off the snapshot the grid is already sorted from: the composer must not
    // walk the whole index on every recomposition of the top bar.
    val summary = remember(selection.ids, browse.flatItems) {
        var images = 0
        var videos = 0
        var unsupported = 0
        var bytes = 0L
        if (selection.ids.isNotEmpty()) {
            for (item in browse.flatItems) {
                if (item.id !in selection.ids) continue
                if (item.kind == MediaKind.Video) videos++ else images++
                if (item.kind != MediaKind.Video && inPlaceEditRefused(item.id, item.kind)) unsupported++
                bytes += item.sizeBytes.coerceAtLeast(0L)
            }
        }
        SelectionSummary(
            images = images,
            videos = videos,
            totalBytes = bytes,
            unsupportedStills = unsupported,
        )
    }
    val allFavorite = selection.ids.isNotEmpty() && selection.ids.all { it in favoriteIds }
    // Drag-to-select (D057). The selection is captured on the press, before the cell's own
    // long press can change it: the mode of the run is decided by what the finger landed on.
    val dragSession = remember { SelectionDragSession() }
    var dragPainted by remember { mutableStateOf<Set<String>?>(null) }
    // Item order as a plain list of ids: rebuilding it from the snapshot on every painted
    // step was an allocation per pointer move on a large folder.
    val dragOrder = remember(browse) { browse.flatItems.map { it.id } }
    val dragIds = remember(dragOrder) { dragOrder.toHashSet() }
    // Slot under the finger -> media id. Reads the snapshot of the current composition, which
    // is what the drag callbacks see because they are re-read on every event.
    fun itemIdAt(position: Offset): String? =
        slotUnderPointer(gridState, position) { flatIndexForSlot(spans, showHeaders, it) }
            ?.let { browse.flatItems.getOrNull(it)?.id }
    // List rows share the grid's order, but headers occupy slots of their own. A key that is
    // not a media id (a day header) is a gap in the run, not an item.
    fun mediaIdAt(position: Offset): String? {
        val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
            position.y >= item.offset && position.y < item.offset + item.size
        } ?: return null
        val key = hit.key as? String ?: return null
        return key.takeIf { it in dragIds }
    }
    // The cell's own long press may have already selected the pressed item; the anchor
    // comes from the press, and the stroke follows the run from this moment.
    fun beginPaint(id: String?) {
        val anchor = id ?: dragSession.anchorId
        if (anchor == null) {
            dragSession.reset()
            dragPainted = null
        } else {
            dragSession.anchorId = anchor
            dragPainted = setOf(anchor)
        }
    }
    fun movePaint(targetId: String?) {
        val anchorId = dragSession.anchorId ?: return
        if (targetId == null) return
        val order = dragOrder
        val previous = dragSession.applied ?: dragSession.startIds
        val next = paintRun(
            gestureStartIds = dragSession.startIds,
            ordered = order,
            anchorId = anchorId,
            targetId = targetId,
            select = dragSession.adds,
        )
        dragPainted = runBetween(order, anchorId, targetId).toSet()
        if (next != previous) {
            // Only the difference, so the host never has to rebuild the whole selection.
            dragSession.applied = next
            onApplyPaint(next - previous, previous - next)
        }
    }
    fun endPaint() {
        dragSession.reset()
        dragPainted = null
    }
    val keyboard = LocalSoftwareKeyboardController.current
    var searchOpen by remember(folderKey) { mutableStateOf(localSearch && nameQuery.isNotEmpty()) }
    var focusSearch by remember(folderKey) { mutableStateOf(false) }
    LaunchedEffect(nameQuery) {
        if (nameQuery.isNotEmpty()) searchOpen = true
    }
    LaunchedEffect(selecting) {
        if (selecting && nameQuery.isEmpty()) searchOpen = false
    }
    LaunchedEffect(pageActive) {
        if (!pageActive) keyboard?.hide()
    }
    // Scroll settle used when a committed swipe close brings the cell back after the
    // viewer is gone. Read here: the suspended reveal cannot reach the theme. D041.
    val revealSettle = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val landing = LocalViewerLanding.current
    val landingRequest = landing?.pending
    // Root-space window rect: the grid cannot derive the screen centre from its own
    // bounds, because the title bar and the floating navigation bar shorten them (D067).
    val windowBounds = LocalWindowBounds.current
    // Set when a swipe close deferred its scroll: the grid is visible behind the shrinking
    // photo, so it waits until the viewer is gone.
    var deferredRevealId by remember(folderKey) { mutableStateOf<String?>(null) }
    // Top of the scroll container in root space: the window centre is meaningless without
    // it, because the grid starts below the title bar (D070).
    var gridOriginY by remember { mutableFloatStateOf(0f) }

    /** A lazy item's measured box, in the scroll container's viewport coordinates. */
    fun geometryOf(index: Int): ItemGeometry? =
        if (prefs.layout == AlbumLayout.List) {
            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                ?.let { ItemGeometry(it.offset.toFloat(), it.size.toFloat()) }
        } else {
            gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                ?.let { ItemGeometry(it.offset.y.toFloat(), it.size.height.toFloat()) }
        }

    /** layoutInfo offsets are measured from here, which is not always the container top. */
    fun viewportStart(): Float =
        if (prefs.layout == AlbumLayout.List) {
            listState.layoutInfo.viewportStartOffset.toFloat()
        } else {
            gridState.layoutInfo.viewportStartOffset.toFloat()
        }

    fun viewportEnd(): Float =
        if (prefs.layout == AlbumLayout.List) {
            listState.layoutInfo.viewportEndOffset.toFloat()
        } else {
            gridState.layoutInfo.viewportEndOffset.toFloat()
        }

    suspend fun scrollToIndex(index: Int) {
        if (prefs.layout == AlbumLayout.List) listState.scrollToItem(index)
        else gridState.scrollToItem(index)
    }

    suspend fun scrollByPx(delta: Float) {
        if (prefs.layout == AlbumLayout.List) listState.scrollBy(delta)
        else gridState.scrollBy(delta)
    }

    suspend fun animateByPx(delta: Float) {
        if (prefs.layout == AlbumLayout.List) listState.animateScrollBy(delta, revealSettle)
        else gridState.animateScrollBy(delta, revealSettle)
    }

    /**
     * Puts [targetId]'s thumbnail on the window centre and answers with the rect it ends
     * up at, in root space. Null when the item is no longer in this list.
     *
     * Geometry comes from `layoutInfo`, the result of the last measure pass, never from
     * [CellBoundsStore]: the store is fed by `onGloballyPositioned`, which a scroll can
     * leave for the next frame. Reading it after snapping the item to the top is what made
     * the grid stop there instead of centring (D070).
     *
     * A thumbnail already at least half on screen is left where it is: closing must
     * not slide the list just to park that cell in the middle. A thinner sliver, or a
     * cell that is not in the viewport at all, is still moved to the window centre.
     * A cell that is in the viewport but not yet half visible is moved with a single
     * scroll — no snap-to-top step, so there is no intermediate state for a later
     * read to pick up.
     */
    suspend fun revealCell(
        targetId: String,
        animateSettle: Boolean,
        /** False once the viewer stopped waiting: its flight has already taken off. */
        isWanted: () -> Boolean = { true },
    ): ViewerRect? {
        val store = cellBounds ?: return null
        val window = windowBounds ?: return null
        val flatIndex = browse.flatItems.indexOfFirst { it.id == targetId }
        if (flatIndex < 0) return null
        val slot = slotOfFlatIndex(spans, showHeaders, flatIndex) ?: return null

        // The window centre, expressed in the same space as layoutInfo offsets.
        val targetCentre = (window.centerY - gridOriginY) - viewportStart()
        fun shiftFor(geometry: ItemGeometry): Float =
            centeringShiftPx(geometry.top + geometry.height / 2f, targetCentre)

        suspend fun settle(shift: Float) {
            if (!isWanted()) return
            if (animateSettle && abs(shift) <= window.height) {
                animateByPx(shift)
            } else {
                scrollByPx(shift)
            }
        }

        // The flight needs root coordinates, which only the positioned callbacks provide:
        // give them a frame when this scroll did not dispatch them synchronously.
        suspend fun settledRect(previous: ViewerRect?): ViewerRect? {
            repeat(2) { if (store.get(targetId) == previous) withFrameNanos { } }
            return store.get(targetId) ?: previous
        }

        val visible = geometryOf(slot)
        if (visible != null) {
            val previous = store.get(targetId)
            val onScreen = verticalVisibleFraction(
                itemStart = visible.top,
                itemSize = visible.height,
                viewportStart = viewportStart(),
                viewportEnd = viewportEnd(),
            )
            // Already on screen: the flight can land on this rect. Scrolling it to the
            // window centre would move every other thumbnail the user could already see.
            if (shouldKeepGridScroll(onScreen)) return previous ?: settledRect(null)
            val shift = shiftFor(visible)
            // Already centred: no scroll, so the answer is whatever the store holds. When
            // it holds nothing yet, the cell was composed this frame; wait for its bounds.
            if (shift == 0f) return previous ?: settledRect(null)
            settle(shift)
            return settledRect(previous)
        }

        // Off screen: bring it in first, then correct from the measure result. Both scrolls
        // happen inside one coroutine pass, so nothing is drawn in between.
        if (!isWanted()) return null
        scrollToIndex(slot)
        val placed = geometryOf(slot) ?: return null
        val previous = store.get(targetId)
        val shift = shiftFor(placed)
        if (shift != 0f) settle(shift)
        return settledRect(previous)
    }

    LaunchedEffect(landingRequest?.token, folderKey) {
        val request = landingRequest ?: return@LaunchedEffect
        if (request.folderKey != folderKey) return@LaunchedEffect
        var rect: ViewerRect? = null
        try {
            rect = if (request.scrollNow) {
                revealCell(
                    request.targetId,
                    animateSettle = false,
                    isWanted = { landing.isPending(request.token) },
                )
            } else {
                deferredRevealId = request.targetId
                null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A list that changed under the request (index out of range, list swapped
            // mid-flight) must answer "no landing cell" instead of taking the app down.
            rect = null
        } finally {
            landing.complete(request.token, rect)
        }
    }
    LaunchedEffect(landing?.viewerOpen, deferredRevealId) {
        val id = deferredRevealId ?: return@LaunchedEffect
        if (landing?.viewerOpen == true) return@LaunchedEffect
        deferredRevealId = null
        try {
            revealCell(id, animateSettle = true)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Same guard as the close path: a list that moved under us is not a crash.
        }
    }
    fun closeFileSearch() {
        searchOpen = false
        focusSearch = false
        keyboard?.hide()
        if (nameQuery.isNotEmpty()) onNameQueryChange("")
        onFileSearchActive(false)
    }
    // Inside the page, so this callback is registered after the destination's
    // predictive-back handler and runs first. The page stays put.
    PredictiveBackCommit(
        enabled = pageActive && localSearch && searchOpen && !selecting,
        onCommit = { closeFileSearch() },
    )
    val showFileSearch = localSearch && searchOpen && !selecting && showTitleRow
    LaunchedEffect(showFileSearch) { onFileSearchActive(showFileSearch) }
    val toolbarShortcuts = effectiveContentShortcuts(prefs.shortcuts, isRecycleBin)
    fun invokeSelectedAction(action: ContentShortcutAction, ids: List<String>) {
        runShortcutAction(
            action = action,
            selectedList = ids,
            favoriteIds = favoriteIds,
            onShare = onShare,
            onDelete = {
                deleteSurface = if (isRecycleBin) DeleteSurface.RecycleConfirm else DeleteSurface.Choice
            },
            onRestore = {
                onRestore(ids)
                onClearSelection()
            },
            onOpenWith = onOpenWith,
            onSetAs = onSetAs,
            onCopyClipboard = onCopyClipboard,
            // The grid no longer asks for a path: the host opens the folder picker, so the
            // sheet closes here instead of waiting for a dialog that no longer exists.
            onCopy = {
                onCopyTo(ids)
                onClearSelection()
            },
            onMove = {
                onMoveTo(ids)
                onClearSelection()
            },
            onRename = {
                val first = ids.firstOrNull()
                if (first != null) {
                    renameTarget = first
                    renameText = renameBaseName(first)
                }
            },
            onPrint = onPrint,
            onShortcut = { path -> onShortcut(path) },
            onRotate = {
                onRotate(ids)
                onClearSelection()
            },
            onResize = { resizeOpen = true },
            onFixTakenAt = { fixTakenPaths = ids },
            onToggleFavorite = { onToggleFavorite(ids) },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
            val gridBar = when {
                selection.selecting -> GridBarMode.Selection
                showFileSearch -> GridBarMode.Search
                showTitleRow -> GridBarMode.Title
                else -> GridBarMode.None
            }
            val barMotion = MaterialTheme.motionScheme
            AnimatedContent(
                modifier = chromeModifier,
                targetState = gridBar,
                contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    val enterFade = barMotion.defaultEffectsSpec<Float>()
                    val exitFade = barMotion.fastEffectsSpec<Float>()
                    val scale = barMotion.defaultSpatialSpec<Float>()
                    (fadeIn(enterFade) + scaleIn(initialScale = 0.92f, animationSpec = scale)) togetherWith
                        (fadeOut(exitFade) + scaleOut(targetScale = 0.96f, animationSpec = scale))
                },
                label = "grid-bar",
            ) { bar ->
            if (bar == GridBarMode.Selection) {
            val actions = remember(selection.size, summary, isRecycleBin) {
                selectionActionsFor(
                    SelectionActionContext(
                        images = summary.images,
                        videos = summary.videos,
                        folders = summary.folders,
                        isRecycleBin = isRecycleBin,
                        hasUnsupportedStill = summary.unsupportedStills > 0,
                    ),
                )
            }
            SelectionTopBar(
                scope = selection.scope,
                count = selection.size,
                summary = summary,
                allFavorite = allFavorite,
                onExit = onClearSelection,
                onToggleFavorite = { onToggleFavorite(selection.ids.toList()) },
                menuExpanded = moreOpen,
                onMenuOpen = { moreOpen = true },
                onMenuDismiss = { moreOpen = false },
                onDelete = {
                    deleteSurface = if (isRecycleBin) DeleteSurface.RecycleConfirm else DeleteSurface.Choice
                },
                deleteEnabled = true,
                isRecycleBin = isRecycleBin,
                onRestore = {
                    onRestore(selection.ids.toList())
                    onClearSelection()
                },
            ) {
                // One group, every action. The bar already shows the count, and favourite
                // and delete stay on the bar.
                SelectionOverflowMenu(
                    sections = selectionMenuSections(
                        actions = actions,
                        labels = selectionActionLabels(
                            allFavorite = allFavorite,
                            isRecycleBin = isRecycleBin,
                        ),
                        titles = selectionGroupTitles(),
                        isRecycleBin = isRecycleBin,
                        note = if (actions.hiddenByVideo > 0) {
                            stringResource(R.string.selection_hidden_by_kind, actions.hiddenByVideo)
                        } else {
                            null
                        },
                        onAction = { action ->
                            // Close the menu first and keep the selection bar as its anchor until
                            // the popup window is gone. Clearing selection in this click frame
                            // disposed PopupLayout while the window was still attached.
                            moreOpen = false
                            val ids = selectedList
                            scope.launch {
                                awaitOverflowMenuGone()
                                invokeSelectedAction(action, ids)
                            }
                        },
                    ),
                )
            }
            }
            if (bar == GridBarMode.Search) {
            FileSearchTopBar(
                query = nameQuery,
                onQueryChange = onNameQueryChange,
                hint = localSearchHint,
                requestFocus = focusSearch && pageActive,
                onFocused = { focusSearch = false },
                onClose = { closeFileSearch() },
            )
            }
            if (bar == GridBarMode.Title) {
            AppTopBar(
                windowInsets = GridBarInsets,
                navigationIcon = onNavigateUp?.let { up ->
                    {
                        ToolIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            description = stringResource(R.string.search_back),
                            onClick = up,
                        )
                    }
                },
                title = {
                    if (titleContent != null) {
                        titleContent()
                    } else {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                if (onShowPhotoConfigs != null) {
                    ToolIconButton(
                        icon = Icons.Filled.Tune,
                        description = stringResource(R.string.photo_switch),
                        onClick = onShowPhotoConfigs,
                    )
                }
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.FilterList,
                        description = stringResource(R.string.content_filter),
                        onClick = { filterOpen = true },
                    )
                    ExpressiveDropdownMenu(
                        expanded = filterOpen,
                        onDismissRequest = { filterOpen = false },
                    ) {
                        val kinds = MediaKind.entries
                        ExpressiveMenuGroup(index = 0, count = 1) {
                            kinds.forEachIndexed { index, kind ->
                                val checked = prefs.filterKinds.isEmpty() || kind in prefs.filterKinds
                                ExpressiveCheckableItem(
                                    checked = checked,
                                    onCheckedChange = { onToggleFilter(kind) },
                                    text = kindLabel(kind),
                                    icon = kindIcon(kind),
                                    index = index,
                                    count = kinds.size,
                                )
                            }
                        }
                    }
                }
                Box {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        description = stringResource(R.string.album_sort),
                        onClick = { sortOpen = true },
                    )
                    if (LocalThemeStyle.current == ThemeStyle.Material2) {
                        if (sortOpen) {
                            val modes = ContentSortMode.entries
                            val showDirection = contentSortAllowsDirection(prefs.sort)
                            M2SingleChoiceSheet(
                                title = stringResource(R.string.album_sort),
                                onDismissRequest = { sortOpen = false },
                                sections = buildList {
                                    add(
                                        modes.map { mode ->
                                            M2SheetChoice(
                                                label = contentSortLabel(mode),
                                                selected = prefs.sort == mode,
                                                onSelect = {
                                                    when (val decision = contentSortDirectionDecision(
                                                        prefs.sort,
                                                        prefs.sortDescending,
                                                        mode,
                                                    )) {
                                                        SortDirectionDecision.Reshuffle -> onReshuffleRandom()
                                                        is SortDirectionDecision.Apply -> onSetSort(
                                                            mode,
                                                            decision.descending,
                                                        )
                                                    }
                                                },
                                            )
                                        },
                                    )
                                    if (showDirection) {
                                        add(
                                            listOf(
                                                M2SheetChoice(
                                                    label = stringResource(R.string.sort_ascending),
                                                    selected = !prefs.sortDescending,
                                                    onSelect = { onSetSort(prefs.sort, false) },
                                                ),
                                                M2SheetChoice(
                                                    label = stringResource(R.string.sort_descending),
                                                    selected = prefs.sortDescending,
                                                    onSelect = { onSetSort(prefs.sort, true) },
                                                ),
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                    } else {
                    ExpressiveDropdownMenu(
                        expanded = sortOpen,
                        onDismissRequest = { sortOpen = false },
                    ) {
                        val modes = ContentSortMode.entries
                        val showDirection = contentSortAllowsDirection(prefs.sort)
                        ExpressiveMenuGroup(index = 0, count = if (showDirection) 2 else 1) {
                            modes.forEachIndexed { index, mode ->
                                val selected = prefs.sort == mode
                                ExpressiveSelectableItem(
                                    selected = selected,
                                    onClick = {
                                        when (val decision = contentSortDirectionDecision(
                                            prefs.sort,
                                            prefs.sortDescending,
                                            mode,
                                        )) {
                                            SortDirectionDecision.Reshuffle -> {
                                                sortOpen = false
                                                onReshuffleRandom()
                                            }
                                            is SortDirectionDecision.Apply -> {
                                                if (!contentSortAllowsDirection(mode)) sortOpen = false
                                                onSetSort(mode, decision.descending)
                                            }
                                        }
                                    },
                                    text = sortModeLabel(
                                        base = contentSortLabel(mode),
                                        selected = selected,
                                        allowsDirection = contentSortAllowsDirection(mode),
                                        descending = prefs.sortDescending,
                                    ),
                                    icon = contentSortIcon(mode),
                                    index = index,
                                    count = modes.size,
                                )
                            }
                        }
                        if (showDirection) {
                            SortDirectionMenuGroup(
                                descending = prefs.sortDescending,
                                onDirection = { descending -> onSetSort(prefs.sort, descending) },
                            )
                        }
                    }
                    }
                }
                if (showGroupControl) {
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.CalendarMonth,
                        description = stringResource(R.string.content_group),
                        onClick = { groupOpen = true },
                    )
                    ExpressiveDropdownMenu(
                        expanded = groupOpen,
                        onDismissRequest = { groupOpen = false },
                    ) {
                        val modes = ContentGroupGranularity.entries
                        ExpressiveMenuGroup(index = 0, count = 2) {
                            modes.forEachIndexed { index, mode ->
                                ExpressiveSelectableItem(
                                    selected = prefs.groupGranularity == mode,
                                    onClick = {
                                        groupOpen = false
                                        onSetGroup(mode)
                                    },
                                    text = groupLabel(mode),
                                    icon = groupIcon(mode),
                                    index = index,
                                    count = modes.size,
                                )
                            }
                        }
                        ExpressiveMenuGroupGap()
                        ExpressiveMenuGroup(index = 1, count = 2) {
                            ExpressiveCheckableItem(
                                checked = prefs.showCount,
                                onCheckedChange = { onToggleShowCount() },
                                text = stringResource(R.string.content_group_show_count),
                                icon = Icons.Filled.Numbers,
                                index = 0,
                                count = 1,
                            )
                        }
                    }
                }
                }
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.GridView,
                        description = stringResource(R.string.album_view),
                        onClick = { viewOpen = true },
                    )
                    ExpressiveDropdownMenu(
                        expanded = viewOpen,
                        onDismissRequest = { viewOpen = false },
                    ) {
                        ExpressiveMenuGroup(index = 0, count = 2) {
                            ExpressiveSelectableItem(
                                selected = prefs.layout == AlbumLayout.Grid,
                                onClick = {
                                    viewOpen = false
                                    onSetLayout(AlbumLayout.Grid)
                                },
                                text = stringResource(R.string.album_layout_grid),
                                icon = Icons.Filled.GridView,
                                index = 0,
                                count = 2,
                            )
                            ExpressiveSelectableItem(
                                selected = prefs.layout == AlbumLayout.List,
                                onClick = {
                                    viewOpen = false
                                    onSetLayout(AlbumLayout.List)
                                },
                                text = stringResource(R.string.album_layout_list),
                                icon = Icons.AutoMirrored.Filled.ViewList,
                                index = 1,
                                count = 2,
                            )
                        }
                        ExpressiveMenuGroupGap()
                        ExpressiveMenuGroup(index = 1, count = 2) {
                            ExpressiveCheckableItem(
                                checked = prefs.showFileName,
                                onCheckedChange = { onToggleShowFileName() },
                                text = stringResource(R.string.content_show_filename),
                                icon = Icons.Filled.Title,
                                index = 0,
                                count = 2,
                            )
                            ExpressiveActionItem(
                                onClick = {
                                    viewOpen = false
                                    shortcutDraft = if (isRecycleBin && prefs.shortcuts == DEFAULT_CONTENT_SHORTCUTS) {
                                        DEFAULT_RECYCLE_SHORTCUTS
                                    } else {
                                        prefs.shortcuts
                                    }
                                    shortcutError = false
                                    shortcutsOpen = true
                                },
                                text = stringResource(R.string.content_shortcuts_config),
                                icon = Icons.Filled.Tune,
                                index = 1,
                                count = 2,
                            )
                        }
                    }
                }
                if (isRecycleBin) {
                    val hasItems = browse.flatItems.isNotEmpty()
                    ToolIconButton(
                        icon = Icons.Filled.Restore,
                        description = stringResource(R.string.action_restore_all),
                        tooltip = stringResource(R.string.action_restore_all),
                        onClick = { onRestore(browse.flatItems.map { it.id }) },
                        enabled = hasItems,
                    )
                    ToolIconButton(
                        icon = Icons.Filled.DeleteForever,
                        description = stringResource(R.string.action_empty_recycle),
                        tooltip = stringResource(R.string.action_empty_recycle),
                        onClick = { confirmEmpty = true },
                        enabled = hasItems,
                        tint = if (hasItems) MaterialTheme.colorScheme.error else null,
                    )
                }
                if (onOpenSettings != null) {
                    ToolIconButton(
                        icon = Icons.Filled.Settings,
                        description = stringResource(R.string.settings_open),
                        onClick = onOpenSettings,
                    )
                }
                if (localSearch) {
                    ToolIconButton(
                        icon = Icons.Outlined.Search,
                        description = stringResource(R.string.search_open),
                        onClick = {
                            // The host locks a parent pager before the field takes focus.
                            // A later callback lets that pager scroll onto the next page first.
                            onFileSearchActive(true)
                            searchOpen = true
                            focusSearch = true
                        },
                    )
                }
                },
            )
            }
            }
            val pull = rememberPullRefresh(onRefresh)
            LibraryScanBar(
                active = layoutReady && (scanning || arranging),
                yield = pull.showing,
            )
            belowBar()
            val navInset = floatingNavBottomInset()
            PullToRefreshBox(
                isRefreshing = pull.showing,
                onRefresh = pull.onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LibraryLoadGate(ready = layoutReady) {
                    if (browse.flatItems.isEmpty() && !suppressEmpty) {
                    Column(
                        modifier = Modifier.padding(
                            start = 24.dp,
                            top = 24.dp,
                            end = 24.dp,
                            bottom = 24.dp + navInset,
                        ),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    MaterialTheme.colorScheme.tertiaryContainer,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = when {
                                localSearch && nameQuery.isNotBlank() ->
                                    stringResource(R.string.search_empty_none)
                                else -> emptyMessage ?: stringResource(R.string.content_empty)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                } else {
                  Crossfade(
                      targetState = prefs.layout,
                      // Layout swap is a crossfade, so it takes the effects spring. D041.
                      animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                      label = "content-layout",
                  ) { layout ->
                    if (layout == AlbumLayout.List) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .selectionDrag(
                                enabled = true,
                                listState = listState,
                                onDown = { position ->
                                    dragSession.prepare(mediaIdAt(position), selection.ids)
                                },
                                onBegin = { position -> beginPaint(mediaIdAt(position)) },
                                onMove = { position -> movePaint(mediaIdAt(position)) },
                                onEnd = { endPaint() },
                            ),
                        // 同一个 §13 photos_theme_padding = 16dp；底部再让出浮动底栏
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 16.dp,
                            end = 16.dp,
                            bottom = 16.dp + navInset,
                        ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        browse.groups.forEach { group ->
                            if (showHeaders && group.key.isNotEmpty()) {
                                item(key = "h-${group.key}") {
                                    GroupHeader(
                                        key = group.key,
                                        count = group.items.size,
                                        showCount = prefs.showCount,
                                        selecting = selecting,
                                        groupSelected = group.items.isNotEmpty() &&
                                            group.items.all { it.id in selection.ids },
                                        onToggleGroup = {
                                            onApplyGroup(group.items.map { it.id })
                                        },
                                    )
                                }
                            }
                            items(group.items, key = { it.id }) { item ->
                                DisposableEffect(item.id) {
                                    // A recycled row must not leave its last rect behind:
                                    // a stale rect inside the viewport would fool both the
                                    // visibility test and the close landing point.
                                    onDispose { cellBounds?.remove(item.id) }
                                }
                                MediaListRow(
                                    item = item,
                                    selected = item.id in selection.ids,
                                    showFileName = prefs.showFileName,
                                    selecting = selecting,
                                    thumbAlpha = if (item.id == hiddenItemId || item.id == closingItemId) 0f else 1f,
                                    closingItemId = closingItemId,
                                    painted = dragPainted?.contains(item.id) == true,
                                    onThumbPositioned = { coords ->
                                        cellBounds?.update(item.id, coords)
                                    },
                                    onClick = {
                                        if (selecting) onToggleSelect(item.id) else onOpenItem(item)
                                    },
                                    onLongClick = { onEnterSelect(item.id) },
                                )
                            }
                        }
                    }
                    } else {
                    // Remembered: a scrub drag recomposes on every pointer event,
                    // and building one slot object per media item each time is a
                    // steady allocation on a large folder.
                    val slots = remember(spans, showHeaders) { lazySlots(spans, showHeaders) }
                    // Day label for a lazy slot. Without headers the slot index is
                    // already the flat media index, so this works in both modes.
                    fun dayKeyAt(slot: Int): String? {
                        if (showDate) {
                            dateKeyForFirstVisible(slots, slot)
                                ?.takeIf { it.isNotEmpty() }
                                ?.let { return it }
                        }
                        return browse.flatItems.getOrNull(slot)
                            ?.let { scrubItemDayKey(it, prefs.sort) }
                            ?.takeIf { it.isNotEmpty() }
                    }
                    // Jump first, warm second. The old order decoded up to four rows
                    // of thumbnails *before* scrolling, and since every drag event
                    // cancelled the previous job, the scroll never ran: dragging only
                    // moved the label.
                    fun launchScrub(lazyIndex: Int, warm: List<MediaItem>) {
                        scrubJob?.cancel()
                        scrubJob = scope.safeLaunch { gridState.scrollToItem(lazyIndex) }
                        warmJob?.cancel()
                        warmJob = scope.safeLaunch {
                            for (item in warm) {
                                prefetchCoverThumbnail(
                                    resolver = context.contentResolver,
                                    path = item.id,
                                    mediaStoreId = item.mediaStoreId,
                                    video = item.kind == MediaKind.Video,
                                    modifiedAt = item.modifiedAt,
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coordinates ->
                                val top = coordinates.positionInRoot().y
                                if (top != gridOriginY) gridOriginY = top
                            }
                            .pointerInput(columns, isLandscape) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var zoom = 1f
                                    var pinching = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.count { it.pressed }
                                        if (pressed >= 2) {
                                            pinching = true
                                            zoom *= event.calculateZoom()
                                            pinchScale = zoom.coerceIn(0.55f, 1.8f)
                                            event.changes.forEach { change ->
                                                if (change.positionChanged()) change.consume()
                                            }
                                        }
                                        if (pressed == 0) {
                                            if (pinching) {
                                                val next = columnsForPinch(columns, zoom)
                                                if (next != columns) {
                                                    if (isLandscape) {
                                                        onSetColumnsLandscape(next)
                                                    } else {
                                                        onSetColumnsPortrait(next)
                                                    }
                                                }
                                                val from = pinchScale
                                                if (abs(from - 1f) < 0.01f) {
                                                    pinchScale = 1f
                                                } else {
                                                    scope.safeLaunch {
                                                        animate(
                                                            initialValue = from,
                                                            targetValue = 1f,
                                                            animationSpec = pinchSettle,
                                                        ) { value, _ ->
                                                            pinchScale = value
                                                        }
                                                        pinchScale = 1f
                                                    }
                                                }
                                            }
                                            break
                                        }
                                    }
                                }
                            },
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            state = gridState,
                            userScrollEnabled = !scrubbing,
                            // Long press then drag paints a run, including while the grid is
                            // idle: the press that starts the selection has to keep going in
                            // one gesture. It stays on the grid, not the box around it. The
                            // scrubber is a sibling drawn on top; wrapping both made this
                            // modifier an ancestor of the thumb. Turning it off when
                            // scrubbing started detached that ancestor and Compose cancelled
                            // the thumb's pointer, so a drag died while the finger was still
                            // down. The long-press timeout on this same handler (~500ms) was
                            // the other way that press got stolen.
                            modifier = Modifier
                                .fillMaxSize()
                                .selectionDrag(
                                    enabled = !scrubbing,
                                    gridState = gridState,
                                    onDown = { position ->
                                        dragSession.prepare(itemIdAt(position), selection.ids)
                                    },
                                    onBegin = { position -> beginPaint(itemIdAt(position)) },
                                    onMove = { position -> movePaint(itemIdAt(position)) },
                                    onEnd = { endPaint() },
                                )
                                .then(
                                    if (pinchScale == 1f) {
                                        Modifier
                                    } else {
                                        Modifier.graphicsLayer {
                                            scaleX = pinchScale
                                            scaleY = pinchScale
                                        }
                                    },
                                ),
                            // 方格贴齐内容区左右边缘。上下仍留出页面边距和浮动底栏。
                            // 图片间距 2dp。日期标题自己补回原来的 16dp 侧边距和 6dp 行距。
                            contentPadding = PaddingValues(
                                start = 0.dp,
                                top = 16.dp,
                                end = 0.dp,
                                bottom = 16.dp + navInset,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(GridThumbGap),
                            verticalArrangement = Arrangement.spacedBy(GridThumbGap),
                        ) {
                            var headerEmitted = false
                            browse.groups.forEach { group ->
                                if (showHeaders && group.key.isNotEmpty()) {
                                    val padTop = if (headerEmitted) GridHeaderGapRestore else 0.dp
                                    headerEmitted = true
                                    item(
                                        key = "h-${group.key}",
                                        span = { GridItemSpan(columns) },
                                    ) {
                                        GroupHeader(
                                            key = group.key,
                                            count = group.items.size,
                                            showCount = prefs.showCount,
                                            selecting = selecting,
                                            groupSelected = group.items.isNotEmpty() &&
                                                group.items.all { it.id in selection.ids },
                                            onToggleGroup = {
                                                onApplyGroup(group.items.map { it.id })
                                            },
                                            outerPadding = PaddingValues(
                                                start = GridHeaderSideInset,
                                                top = padTop,
                                                end = GridHeaderSideInset,
                                                bottom = GridHeaderGapRestore,
                                            ),
                                        )
                                    }
                                }
                                items(group.items, key = { it.id }) { item ->
                                    DisposableEffect(item.id) {
                                        // See MediaListRow: recycled cells drop their rect.
                                        onDispose { cellBounds?.remove(item.id) }
                                    }
                                    MediaGridCell(
                                        item = item,
                                        selected = item.id in selection.ids,
                                        showFileName = prefs.showFileName,
                                        selecting = selecting,
                                        thumbAlpha = if (item.id == hiddenItemId || item.id == closingItemId) 0f else 1f,
                                        closingItemId = closingItemId,
                                        painted = dragPainted?.contains(item.id) == true,
                                        onThumbPositioned = { coords ->
                                            cellBounds?.update(item.id, coords)
                                        },
                                        onClick = {
                                            if (selecting) onToggleSelect(item.id) else onOpenItem(item)
                                        },
                                        onLongClick = { onEnterSelect(item.id) },
                                    )
                                }
                            }
                        }
                        GridScrollChrome(
                            gridState = gridState,
                            scrubbing = scrubbing,
                            scrubKey = scrubKey,
                            spans = spans,
                            showHeaders = showHeaders,
                            columns = columns,
                            flatItems = browse.flatItems,
                            dayKeyAt = ::dayKeyAt,
                            onScrubbing = { scrubbing = it },
                            onScrubKey = { scrubKey = it },
                            lastScrubIndex = lastScrubIndex,
                            onLastScrubIndex = { lastScrubIndex = it },
                            onLaunchScrub = ::launchScrub,
                        )
                        // The mark for the run being painted lives inside each cell now:
                        // a full-screen overlay had to convert layout offsets into its own
                        // space, and that conversion drifted from the cards (D069).
                    }
                    }
                  }
                }
                }
            }
    }

    if (deleteSurface != DeleteSurface.None) {
        val count = selection.size
        val permanentStep = deleteSurface == DeleteSurface.Permanent
        val recycleOnly = deleteSurface == DeleteSurface.RecycleConfirm
        val unlock = deleteUnlockSession()
        val singleConfirm = permanentStep || recycleOnly
        fun commit(step: DeleteCommit) {
            val run = {
                deleteIds = selection.ids.toList()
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
                                        count,
                                        count,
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
            // Choice has no cancel button: the scrim and back dismiss it.
            // The recoverable action holds the trailing edge.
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
                        AppDialogButton(
                            onClick = { deleteSurface = DeleteSurface.Permanent },
                        ) {
                            Text(
                                text = stringResource(R.string.action_delete_permanent),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        AppDialogButton(
                            onClick = { commit(DeleteCommit.ToRecycle) },
                        ) {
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
    if (confirmEmpty) {
        val unlock = deleteUnlockSession()
        AppAlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(text = stringResource(R.string.action_empty_recycle_title)) },
            text = if (unlock == null) {
                null
            } else {
                { UnlockCredential(unlock) }
            },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        val run = {
                            confirmEmpty = false
                            emptyBeat += 1
                        }
                        if (unlock == null) run() else unlock.primary(run)
                    },
                    enabled = unlock?.buttonEnabled != false,
                ) {
                    Text(
                        text = if (unlock == null) {
                            stringResource(R.string.action_empty_recycle_action)
                        } else {
                            unlock.buttonLabel
                        },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                AppDialogButton(onClick = { confirmEmpty = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    if (shortcutsOpen) {
        AppAlertDialog(
            onDismissRequest = { shortcutsOpen = false },
            title = { Text(text = stringResource(R.string.content_shortcuts_config)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.content_shortcuts_limit, MAX_CONTENT_SHORTCUTS),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    if (shortcutError) {
                        Text(
                            text = stringResource(R.string.content_shortcuts_too_many),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    ContentShortcutAction.entries
                        .filter { action ->
                            if (isRecycleBin) {
                                action == ContentShortcutAction.Restore || action == ContentShortcutAction.Delete
                            } else {
                                action != ContentShortcutAction.Restore
                            }
                        }
                        .forEach { action ->
                            val checked = action in shortcutDraft
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                AppCheckbox(
                                    checked = checked,
                                    onCheckedChange = { on ->
                                        shortcutDraft = if (on) {
                                            shortcutDraft + action
                                        } else {
                                            shortcutDraft - action
                                        }
                                        shortcutError = false
                                    },
                                )
                                Text(text = shortcutActionLabel(action, emptyList(), emptySet()))
                            }
                        }
                }
            },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        val sanitized = sanitizeContentShortcutsForSave(shortcutDraft)
                        if (sanitized == null) {
                            shortcutError = true
                            return@AppDialogButton
                        }
                        onSetShortcuts(sanitized)
                        shortcutsOpen = false
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                Row {
                    AppDialogButton(
                        onClick = {
                            onResetShortcuts()
                            shortcutsOpen = false
                        },
                    ) {
                        Text(text = stringResource(R.string.content_shortcuts_reset))
                    }
                    AppDialogButton(onClick = { shortcutsOpen = false }) {
                        Text(text = stringResource(R.string.album_cancel))
                    }
                }
            },
        )
    }
    renameTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(text = stringResource(R.string.action_rename)) },
            text = {
                Column {
                    AppOutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text(text = stringResource(R.string.action_rename_label)) },
                        singleLine = true,
                    )
                    if (selection.size > 1) {
                        Text(
                            text = stringResource(R.string.action_rename_batch_hint, selection.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        renameTarget = null
                        // One dialog for the whole selection: the typed name becomes the base
                        // and each file keeps its own extension, numbered when there are many.
                        val names = batchRenameNames(selectedList, renameText)
                        names.forEach { (path, name) -> if (name.isNotEmpty()) onRename(path, name) }
                        onClearSelection()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                AppDialogButton(onClick = { renameTarget = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    if (resizeOpen) {
        // One dialog for the whole selection: the box is a bound, and each file is scaled
        // into it on its own aspect ratio (a portrait and a landscape shot both end up
        // inside the same 1920 x 1440).
        ResizeDialog(
            sourcePath = selectedList.firstOrNull { path ->
                browse.flatItems.firstOrNull { it.id == path }?.kind != MediaKind.Video
            },
            onDismiss = { resizeOpen = false },
            onApply = { width, height ->
                resizeOpen = false
                onResize(selectedList, width, height)
                onClearSelection()
            },
        )
    }
    fixTakenPaths?.let { paths ->
        // Seeded from the first item: its capture date if it has one, else when the file was
        // written, so the dialog opens on a day the user only has to correct.
        val seed = remember(paths) {
            browse.flatItems.firstOrNull { it.id == paths.firstOrNull() }
        }
        FixTakenAtDialog(
            initialEpochMs = seed?.takenAt ?: seed?.modifiedAt ?: System.currentTimeMillis(),
            onDismiss = { fixTakenPaths = null },
            onApply = { takenAtEpochMs, setModifiedTime ->
                fixTakenPaths = null
                onFixTakenAt(paths, takenAtEpochMs, setModifiedTime)
                onClearSelection()
            },
        )
    }
}

/** Shared look for the top date pill and the scrubber-side date pill. */
private object DateIndicatorStyle {
    val Shape = RoundedCornerShape(percent = 50)
    val HorizontalPadding = 16.dp
    val VerticalPadding = 8.dp
    val ShadowElevation = 6.dp
}

/** File-level host so AnimatedVisibility is not resolved as ColumnScope's overload. */
@Composable
private fun BoxScope.GridScrollChrome(
    gridState: LazyGridState,
    scrubbing: Boolean,
    scrubKey: String?,
    spans: List<GroupSpan>,
    showHeaders: Boolean,
    columns: Int,
    flatItems: List<MediaItem>,
    dayKeyAt: (Int) -> String?,
    onScrubbing: (Boolean) -> Unit,
    onScrubKey: (String?) -> Unit,
    lastScrubIndex: Int?,
    onLastScrubIndex: (Int?) -> Unit,
    onLaunchScrub: (Int, List<MediaItem>) -> Unit,
) {
    val gridOverflow = gridState.canScrollForward || gridState.canScrollBackward
    val scrubThumb by remember(gridState) {
        derivedStateOf {
            val layout = gridState.layoutInfo
            scrubWindow(
                firstVisibleIndex = layout.visibleItemsInfo.firstOrNull()?.index ?: 0,
                visibleSlotCount = layout.visibleItemsInfo.size,
                totalSlotCount = layout.totalItemsCount,
            )
        }
    }
    if (gridOverflow || scrubbing) {
        ContentScrubber(
            thumbTop = scrubThumb.top,
            thumbLength = scrubThumb.length,
            active = scrubbing || gridState.isScrollInProgress,
            onScrub = { fraction ->
                onScrubbing(true)
                val layout = gridState.layoutInfo
                val target = scrubTargetIndex(
                    fraction = fraction,
                    totalSlotCount = layout.totalItemsCount,
                    visibleSlotCount = layout.visibleItemsInfo.size,
                )
                onScrubKey(dayKeyAt(target))
                if (target == lastScrubIndex) return@ContentScrubber
                onLastScrubIndex(target)
                val flat = flatIndexForSlot(spans, showHeaders, target)
                    ?: flatIndexForSlot(spans, showHeaders, target + 1)
                    ?: 0
                onLaunchScrub(
                    target,
                    flatItems.drop(flat).take(scrubPrefetchLimit(columns)),
                )
            },
            onScrubEnd = {
                onScrubbing(false)
                onScrubKey(null)
                onLastScrubIndex(null)
            },
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
    val chipKey = if (scrubbing) {
        scrubKey?.takeIf { it.isNotEmpty() }
    } else {
        dayKeyAt(gridState.firstVisibleItemIndex)
    }
    val heldChip = remember { mutableStateOf(chipKey) }
    if (chipKey != null) heldChip.value = chipKey
    val chipLabel = heldChip.value
    val dateChipActive = chipKey != null && (gridState.isScrollInProgress || scrubbing)
    var dateChipVisible by remember { mutableStateOf(false) }
    val shownKey = chipLabel
    LaunchedEffect(dateChipActive, shownKey) {
        if (shownKey == null) {
            dateChipVisible = false
            return@LaunchedEffect
        }
        if (dateChipActive) dateChipVisible = true else {
            delay(450)
            dateChipVisible = false
        }
    }
    FloatingDateChip(
        visible = dateChipVisible && shownKey != null,
        keyText = shownKey,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 12.dp),
    )
}

@Composable
private fun FloatingDateChip(
    visible: Boolean,
    keyText: String?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible && keyText != null,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut(),
    ) {
        DateChip(keyText = keyText.orEmpty())
    }
}

@Composable
private fun DateChip(keyText: String, modifier: Modifier = Modifier) {
    val label = when (keyText) {
        "" -> return
        "unknown" -> stringResource(R.string.content_group_unknown)
        else -> formatFloatingGroupLabel(keyText)
    }
    // Opaque on purpose: translucent chips disappear over light thumbnails.
    val containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 1f)
    val contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 1f)
    Surface(
        modifier = modifier,
        shape = DateIndicatorStyle.Shape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = DateIndicatorStyle.ShadowElevation,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = DateIndicatorStyle.HorizontalPadding,
                vertical = DateIndicatorStyle.VerticalPadding,
            ),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Day label for one item. Not a group header. */
private fun scrubItemDayKey(item: MediaItem, sort: ContentSortMode): String =
    timeGroupKey(
        item = item,
        granularity = ContentGroupGranularity.Day,
        sort = sort,
        zoneId = ZoneId.systemDefault(),
    )

/**
 * What an emptied slot shows while its media is in flight and this is not the
 * photo being closed.
 *
 * A real surface, not "nothing": a cell had no background at all, so blanking its thumbnail
 * exposed the page underneath — a white square that read as a rendering bug (D074).
 * A close uses [imagePlaceholderColor] instead, so the slot is that picture's own
 * stand-in rather than a well every cell would share (D075).
 */
@Composable
private fun emptySlotColor(): Color = MaterialTheme.colorScheme.surfaceContainerHighest

@Composable
private fun slotColor(itemId: String, closingItemId: String?): Color {
    return if (itemId == closingItemId) imagePlaceholderColor(itemId) else emptySlotColor()
}

/** Visible scrub track width. Deliberately hairline: it is a track, not a bar. */
private val ScrubTrackWidth = 3.dp

/** Thumb width, and the width it grows to while the user has a finger on it. */
private val ScrubThumbWidth = 3.dp
private val ScrubThumbActiveWidth = 7.dp

/** Shortest thumb, so a long album still shows a grabbable handle. */
private val ScrubMinThumbHeight = 28.dp

/**
 * Touch target around the track.
 *
 * Wider than it used to be (20dp) because the visible handle is a 3dp hairline: 20dp was
 * below any reasonable finger size. Widening it does not steal grid drags any more, because
 * a press only claims the gesture when it lands on the thumb (see [ScrubGrabBand]).
 */
private val ScrubHitWidth = 34.dp

/** How far from the thumb a press still counts as grabbing it. */
private val ScrubGrabBand = 14.dp

/** Rect this scrubber last published, so a later publish can replace just that one. */
private class ScrubExclusionSlot {
    var rect: android.graphics.Rect? = null
}

/** Inset from the viewport's trailing edge to the track's trailing edge. */
private val ScrubTrackEndPadding = 6.dp

/**
 * Tallest system-gesture exclusion the platform keeps on a vertical edge.
 * A full-height strip is over the ~200dp budget and is ignored entirely.
 */
private val ScrubExclusionMaxHeight = 180.dp

/**
 * Scroll indicator + fast-jump track for the content grid.
 *
 * Grouping changes the jump scale, not whether the track is available. The
 * thumb length and position come from [thumbTop] / [thumbLength] (fractions of
 * the track) so the control reads as a scrollbar instead of a fixed full-height
 * strip.
 *
 * The date label lives in the top chip only. It used to be drawn here too, at a
 * fixed vertical centre that neither followed the thumb nor the finger, and it
 * duplicated the chip word for word.
 */
@Composable
private fun ContentScrubber(
    thumbTop: Float,
    thumbLength: Float,
    active: Boolean,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnScrub by rememberUpdatedState(onScrub)
    val currentOnScrubEnd by rememberUpdatedState(onScrubEnd)
    // Read at gesture time, not at composition time: the thumb moves under the finger and
    // the handler above is keyed on Unit, so captured values would go stale after one drag.
    val currentThumbTop by rememberUpdatedState(thumbTop)
    val currentThumbLength by rememberUpdatedState(thumbLength)
    // Press feedback that exists before any movement: `active` only turns on once a drag has
    // actually scrolled, so pressing the handle used to change nothing at all (D074).
    var grabbed by remember { mutableStateOf(false) }
    val strength by animateFloatAsState(
        targetValue = if (active || grabbed) 1f else 0f,
        // One value drives both the colour alphas and the thumb width. Effects is the
        // right call: the visible change is the track and thumb darkening, and the
        // effects spring keeps the 170ms response the old 180ms curve had. D041.
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "scrub-strength",
    )
    val density = LocalDensity.current
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f + 0.08f * strength)
    val thumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f + 0.34f * strength)
    val thumbWidthPx = with(density) {
        val idle = ScrubThumbWidth.toPx()
        val held = ScrubThumbActiveWidth.toPx()
        idle + (held - idle) * strength
    }
    val trackWidthPx = with(density) { ScrubTrackWidth.toPx() }
    val minThumbPx = with(density) { ScrubMinThumbHeight.toPx() }
    val grabBandPx = with(density) { ScrubGrabBand.toPx() }
    val maxExclusionPx = with(density) { ScrubExclusionMaxHeight.toPx() }
    // The platform modifier only republishes when this canvas moves. The thumb
    // slides inside it, so the exclusion is pushed from here whenever the thumb
    // geometry changes while nothing is holding it — the down is only protected
    // if the rect is already there. A hold freezes the rect; see the SideEffect.
    val view = LocalView.current
    val exclusionSlot = remember { ScrubExclusionSlot() }
    var canvasBounds by remember { mutableStateOf<Rect?>(null) }
    DisposableEffect(view) {
        onDispose {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@onDispose
            val ours = exclusionSlot.rect ?: return@onDispose
            view.systemGestureExclusionRects =
                view.systemGestureExclusionRects.filter { it != ours }
            exclusionSlot.rect = null
        }
    }
    SideEffect {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@SideEffect
        // The system reads this rect at the down. Rewriting it while the thumb follows
        // the finger moves the protected slice out from under the pointer, and on some
        // builds that cancels the gesture that is already in progress.
        if (grabbed) return@SideEffect
        val bounds = canvasBounds ?: return@SideEffect
        val local = scrubExclusion(
            trackPx = bounds.height,
            thumbTopFraction = thumbTop,
            thumbLengthFraction = thumbLength,
            minThumbPx = minThumbPx,
            grabBandPx = grabBandPx,
            maxHeightPx = maxExclusionPx,
        )
        val next = if (local.heightPx <= 0f) {
            null
        } else {
            android.graphics.Rect(
                bounds.left.roundToInt(),
                (bounds.top + local.topPx).roundToInt(),
                bounds.right.roundToInt(),
                (bounds.top + local.topPx + local.heightPx).roundToInt(),
            )
        }
        val previous = exclusionSlot.rect
        if (previous == next) return@SideEffect
        val kept = view.systemGestureExclusionRects.filter { it != previous }
        view.systemGestureExclusionRects = if (next == null) kept else kept + next
        exclusionSlot.rect = next
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 0.dp, top = 24.dp, end = ScrubTrackEndPadding, bottom = 24.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Canvas(
            modifier = Modifier
                .width(ScrubHitWidth)
                .fillMaxHeight()
                .onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInRoot()
                    if (bounds != canvasBounds) canvasBounds = bounds
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val trackPx = size.height.toFloat().coerceAtLeast(1f)
                        val shortestThumbPx = ScrubMinThumbHeight.toPx().coerceAtMost(trackPx)
                        val thumbPx = (trackPx * currentThumbLength)
                            .coerceIn(shortestThumbPx, trackPx)
                        val thumbTopPx = trackPx * currentThumbTop.coerceIn(0f, 1f)
                        // A press has to be on the handle. The track does not jump, so a
                        // press anywhere else must fall through to the grid, unconsumed.
                        if (!isInScrubGrabBand(
                                pointerY = down.position.y,
                                thumbTopPx = thumbTopPx,
                                thumbPx = thumbPx,
                                bandPx = ScrubGrabBand.toPx(),
                            )
                        ) {
                            return@awaitEachGesture
                        }
                        // Claimed on the down, so the handle reacts before the finger moves
                        // and the grid under the strip cannot start scrolling instead.
                        down.consume()
                        grabbed = true
                        val grabOffset = down.position.y - thumbTopPx
                        val travelPx = scrubThumbTravel(trackPx, thumbPx)
                        val touchSlop = viewConfiguration.touchSlop
                        var dragging = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: break
                                if (!change.pressed) break
                                if (!dragging) {
                                    val dx = change.position.x - down.position.x
                                    val dy = change.position.y - down.position.y
                                    if (abs(dx) < touchSlop && abs(dy) < touchSlop) continue
                                    // Mostly horizontal: not a scrub. Hand the rest of the
                                    // gesture back instead of swallowing it to the end.
                                    if (abs(dx) > abs(dy)) return@awaitEachGesture
                                    dragging = true
                                }
                                change.consume()
                                currentOnScrub(
                                    scrubFractionForDrag(change.position.y, grabOffset, travelPx),
                                )
                            }
                        } finally {
                            grabbed = false
                            if (dragging) currentOnScrubEnd()
                        }
                    }
                },
        ) {
            // Track and thumb share the trailing edge, so the thumb grows
            // leftward over the track instead of drifting off it.
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(size.width - trackWidthPx, 0f),
                size = Size(trackWidthPx, size.height),
                cornerRadius = CornerRadius(trackWidthPx / 2f),
            )
            val thumbHeight = (size.height * thumbLength.coerceIn(0f, 1f))
                .coerceIn(minThumbPx.coerceAtMost(size.height), size.height)
            val thumbY = (size.height * thumbTop.coerceIn(0f, 1f))
                .coerceIn(0f, size.height - thumbHeight)
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(size.width - thumbWidthPx, thumbY),
                size = Size(thumbWidthPx, thumbHeight),
                cornerRadius = CornerRadius(thumbWidthPx / 2f),
            )
        }
    }
}

@Composable
private fun GroupHeader(
    key: String,
    count: Int,
    showCount: Boolean,
    selecting: Boolean,
    groupSelected: Boolean,
    onToggleGroup: () -> Unit,
    outerPadding: PaddingValues = PaddingValues(0.dp),
) {
    val label = when (key) {
        "" -> ""
        "unknown" -> stringResource(R.string.content_group_unknown)
        else -> formatGroupLabel(key)
    }
    Row(
        modifier = Modifier
            .padding(outerPadding)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(vertical = 4.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (showCount && label.isNotEmpty()) "$label ($count)" else label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selecting) {
            val selectGroupLabel = stringResource(R.string.content_select_group)
            AppCheckbox(
                checked = groupSelected,
                onCheckedChange = { onToggleGroup() },
                // Same primary / onPrimary pair as the thumbnail's circular mark.
                checkedColor = MaterialTheme.colorScheme.primary,
                checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.semantics { contentDescription = selectGroupLabel },
            )
        }
    }
}





@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridCell(
    item: MediaItem,
    selected: Boolean,
    showFileName: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    thumbAlpha: Float = 1f,
    /** Set on the photo a close flight is carrying; paints its placeholder. */
    closingItemId: String? = null,
    /** True while the drag is painting this cell. */
    painted: Boolean = false,
    onThumbPositioned: ((androidx.compose.ui.layout.LayoutCoordinates) -> Unit)? = null,
) {
    val chosen = selected
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = chosen }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                // The empty slot. It has to live *outside* the alpha layer below: that layer
                // is what the viewer blanks while a photo is in flight, and a background
                // inside it would be blanked with the thumbnail, leaving the page surface —
                // a white square on a light theme (D074). A close paints this photo's own
                // placeholder so the slot reads as that picture (D075).
                .background(slotColor(item.id, closingItemId)),
        ) {
            SelectionThumb(
                selected = selected,
                painted = painted,
                selecting = selecting,
                cornerRadius = GRID_THUMB_CORNER_DP.dp,
                mark = SelectionMark.GridCheck,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = thumbAlpha }
                    .onGloballyPositioned { coordinates ->
                        onThumbPositioned?.invoke(coordinates)
                    },
            ) { corner ->
                CoverThumbnail(
                    path = item.id,
                    mediaStoreId = item.mediaStoreId,
                    video = item.kind == MediaKind.Video,
                    modifiedAt = item.modifiedAt,
                    cornerRadius = corner,
                    modifier = Modifier.fillMaxSize(),
                )
                MediaBadges(item = item, modifier = Modifier.align(Alignment.BottomStart))
            }
        }
        if (showFileName) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaListRow(
    item: MediaItem,
    selected: Boolean,
    showFileName: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    thumbAlpha: Float = 1f,
    /** Set on the photo a close flight is carrying; paints its placeholder. */
    closingItemId: String? = null,
    /** True while the drag is painting this row. */
    painted: Boolean = false,
    onThumbPositioned: ((androidx.compose.ui.layout.LayoutCoordinates) -> Unit)? = null,
) {
    val chosen = selected
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = chosen }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                // See MediaGridCell: the empty slot lives outside the alpha layer.
                .background(slotColor(item.id, closingItemId), RoundedCornerShape(THUMB_CORNER_DP.dp)),
        ) {
            SelectionThumb(
                selected = selected,
                painted = painted,
                selecting = selecting,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = thumbAlpha }
                    .onGloballyPositioned { coordinates ->
                        onThumbPositioned?.invoke(coordinates)
                    },
            ) { corner ->
                CoverThumbnail(
                    path = item.id,
                    mediaStoreId = item.mediaStoreId,
                    video = item.kind == MediaKind.Video,
                    modifiedAt = item.modifiedAt,
                    cornerRadius = corner,
                    modifier = Modifier.fillMaxSize(),
                )
                MediaBadges(item = item, modifier = Modifier.align(Alignment.BottomStart))
            }
        }
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (showFileName) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.folderPath,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Measured box of one lazy item, in viewport coordinates (see [revealCell]). */
private data class ItemGeometry(val top: Float, val height: Float)

@Composable
private fun MediaBadges(item: MediaItem, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val type = when (item.kind) {
            MediaKind.Gif -> "GIF"
            MediaKind.Raw -> "RAW"
            MediaKind.Svg -> "SVG"
            MediaKind.Portrait -> "P"
            MediaKind.Video -> "VID"
            MediaKind.Image -> null
        }
        if (type != null) {
            BadgeChip(type)
        }
        val duration = item.durationMs
        if (item.kind == MediaKind.Video && duration != null && duration > 0) {
            BadgeChip(formatDuration(duration))
        }
    }
}

@Composable
private fun BadgeChip(text: String) {
    AppBadgeChip(text)
}

/** Gap between square thumbnails. Date headers add [GridHeaderGapRestore] back onto this. */
private val GridThumbGap = 2.dp

/** Side inset the date header keeps after the grid itself goes edge to edge. */
private val GridHeaderSideInset = 16.dp

/** Restores the previous 6dp gap between a date header and the photo rows (6 − [GridThumbGap]). */
private val GridHeaderGapRestore = 4.dp

private val GridBarInsets = WindowInsets(0, 0, 0, 0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileSearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    requestFocus: Boolean,
    onFocused: () -> Unit,
    onClose: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val textFieldState = rememberTextFieldState(initialText = query)
    LaunchedEffect(requestFocus) {
        if (!requestFocus) return@LaunchedEffect
        focusRequester.requestFocus()
        keyboard?.show()
        onFocused()
    }
    LaunchedEffect(query) {
        val current = textFieldState.text.toString()
        if (current != query) textFieldState.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
            if (typed != query) onQueryChange(typed)
        }
    }
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val m2Roles = LocalM2Roles.current
    AppTopBar(
        windowInsets = GridBarInsets,
        navigationIcon = {
            ToolIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                description = stringResource(R.string.search_back),
                onClick = onClose,
            )
        },
        title = {
            BasicTextField(
                state = textFieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    color = if (material2) m2Roles.onTopBar else MaterialTheme.colorScheme.onSurface,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = KeyboardActionHandler { _ -> keyboard?.hide() },
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(
                    if (material2) m2Roles.accentText else MaterialTheme.colorScheme.primary,
                ),
                decorator = TextFieldDecorator { inner ->
                    Box {
                        if (textFieldState.text.isEmpty()) {
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.titleLarge,
                                color = if (material2) {
                                    m2Roles.onTopBarSecondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    }
                },
            )
        },
        actions = {
            if (textFieldState.text.isNotEmpty()) {
                ToolIconButton(
                    icon = Icons.Filled.Close,
                    description = stringResource(R.string.search_clear),
                    onClick = { textFieldState.clearText() },
                )
            }
        },
    )
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}

private fun kindIcon(kind: MediaKind): ImageVector = when (kind) {
    MediaKind.Image -> Icons.Filled.Image
    MediaKind.Video -> Icons.Filled.Videocam
    MediaKind.Gif -> Icons.Filled.Gif
    MediaKind.Raw -> Icons.Filled.RawOn
    MediaKind.Svg -> Icons.Filled.Polyline
    MediaKind.Portrait -> Icons.Filled.Portrait
}

private fun contentSortIcon(mode: ContentSortMode): ImageVector = when (mode) {
    ContentSortMode.Name, ContentSortMode.NameNumeric -> Icons.Filled.SortByAlpha
    ContentSortMode.Path, ContentSortMode.PathNumeric -> Icons.Filled.Folder
    ContentSortMode.Size -> Icons.Filled.Storage
    ContentSortMode.DateModified -> Icons.Filled.AccessTime
    ContentSortMode.DateTaken -> Icons.Filled.PhotoCamera
    ContentSortMode.Random -> Icons.Filled.Shuffle
}

private fun groupIcon(mode: ContentGroupGranularity): ImageVector = when (mode) {
    ContentGroupGranularity.None -> Icons.Filled.ClearAll
    ContentGroupGranularity.Day -> Icons.Filled.CalendarToday
    ContentGroupGranularity.Month -> Icons.Filled.CalendarMonth
    ContentGroupGranularity.Year -> Icons.Filled.DateRange
}

private fun shortcutActionIcon(
    action: ContentShortcutAction,
    selectedList: List<String>,
    favoriteIds: Set<String>,
): ImageVector = when (action) {
    ContentShortcutAction.Share -> Icons.Filled.Share
    ContentShortcutAction.Delete -> Icons.Filled.Delete
    ContentShortcutAction.Restore -> Icons.Filled.Restore
    ContentShortcutAction.OpenWith -> Icons.Filled.OpenInNew
    ContentShortcutAction.SetAs -> Icons.Filled.Wallpaper
    ContentShortcutAction.CopyClipboard -> Icons.Filled.ContentCopy
    ContentShortcutAction.Copy -> Icons.Filled.FileCopy
    ContentShortcutAction.Move -> Icons.Filled.DriveFileMove
    ContentShortcutAction.Rename -> Icons.Filled.DriveFileRenameOutline
    ContentShortcutAction.Print -> Icons.Filled.Print
    ContentShortcutAction.Shortcut -> Icons.Filled.AddToHomeScreen
    ContentShortcutAction.Rotate -> Icons.AutoMirrored.Filled.RotateRight
    ContentShortcutAction.Resize -> Icons.Filled.PhotoSizeSelectLarge
    ContentShortcutAction.FixTakenAt -> Icons.Filled.AccessTime
    ContentShortcutAction.Favorite -> {
        val allFavorite = selectedList.isNotEmpty() && selectedList.all { it in favoriteIds }
        if (allFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
    }
}

@Composable
private fun kindLabel(kind: MediaKind): String = stringResource(
    when (kind) {
        MediaKind.Image -> R.string.kind_image
        MediaKind.Video -> R.string.kind_video
        MediaKind.Gif -> R.string.kind_gif
        MediaKind.Raw -> R.string.kind_raw
        MediaKind.Svg -> R.string.kind_svg
        MediaKind.Portrait -> R.string.kind_portrait
    },
)

@Composable
private fun contentSortLabel(mode: ContentSortMode): String = stringResource(
    when (mode) {
        ContentSortMode.Name -> R.string.album_sort_name
        ContentSortMode.NameNumeric -> R.string.album_sort_name_numeric
        ContentSortMode.Path -> R.string.album_sort_path
        ContentSortMode.PathNumeric -> R.string.album_sort_path_numeric
        ContentSortMode.Size -> R.string.album_sort_size
        ContentSortMode.DateModified -> R.string.album_sort_modified
        ContentSortMode.DateTaken -> R.string.album_sort_taken
        ContentSortMode.Random -> R.string.album_sort_random
    },
)

@Composable
private fun groupLabel(mode: ContentGroupGranularity): String = stringResource(
    when (mode) {
        ContentGroupGranularity.None -> R.string.content_group_none
        ContentGroupGranularity.Day -> R.string.content_group_day
        ContentGroupGranularity.Month -> R.string.content_group_month
        ContentGroupGranularity.Year -> R.string.content_group_year
    },
)

@Composable
private fun shortcutActionLabel(
    action: ContentShortcutAction,
    selectedList: List<String>,
    favoriteIds: Set<String>,
): String = when (action) {
    ContentShortcutAction.Share -> stringResource(R.string.action_share)
    ContentShortcutAction.Delete -> stringResource(R.string.action_delete)
    ContentShortcutAction.Restore -> stringResource(R.string.action_restore)
    ContentShortcutAction.OpenWith -> stringResource(R.string.action_open_with)
    ContentShortcutAction.SetAs -> stringResource(R.string.action_set_as)
    ContentShortcutAction.CopyClipboard -> stringResource(R.string.action_copy_clipboard)
    ContentShortcutAction.Copy -> stringResource(R.string.action_copy)
    ContentShortcutAction.Move -> stringResource(R.string.action_move)
    ContentShortcutAction.Rename -> stringResource(R.string.action_rename)
    ContentShortcutAction.Print -> stringResource(R.string.action_print)
    ContentShortcutAction.Shortcut -> stringResource(R.string.action_shortcut)
    ContentShortcutAction.Rotate -> stringResource(R.string.action_rotate)
    ContentShortcutAction.Resize -> stringResource(R.string.action_resize)
    ContentShortcutAction.FixTakenAt -> stringResource(R.string.action_fix_taken)
    ContentShortcutAction.Favorite -> {
        val allFavorite = selectedList.isNotEmpty() && selectedList.all { it in favoriteIds }
        stringResource(
            if (allFavorite) R.string.action_unfavorite else R.string.action_favorite,
        )
    }
}

private fun runShortcutAction(
    action: ContentShortcutAction,
    selectedList: List<String>,
    favoriteIds: Set<String>,
    onShare: (List<String>) -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit,
    onOpenWith: (String) -> Unit,
    onSetAs: (String) -> Unit,
    onCopyClipboard: (String) -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onPrint: (String) -> Unit,
    onShortcut: (String) -> Unit,
    onRotate: () -> Unit,
    onResize: () -> Unit,
    onFixTakenAt: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    when (action) {
        ContentShortcutAction.Share -> onShare(selectedList)
        ContentShortcutAction.Delete -> onDelete()
        ContentShortcutAction.Restore -> onRestore()
        ContentShortcutAction.OpenWith -> selectedList.firstOrNull()?.let(onOpenWith)
        ContentShortcutAction.SetAs -> selectedList.firstOrNull()?.let(onSetAs)
        ContentShortcutAction.CopyClipboard -> selectedList.firstOrNull()?.let(onCopyClipboard)
        ContentShortcutAction.Copy -> onCopy()
        ContentShortcutAction.Move -> onMove()
        ContentShortcutAction.Rename -> onRename()
        ContentShortcutAction.Print -> selectedList.firstOrNull()?.let(onPrint)
        ContentShortcutAction.Shortcut -> selectedList.firstOrNull()?.let(onShortcut)
        ContentShortcutAction.Rotate -> onRotate()
        ContentShortcutAction.Resize -> onResize()
        ContentShortcutAction.FixTakenAt -> onFixTakenAt()
        ContentShortcutAction.Favorite -> onToggleFavorite()
    }
}

/**
 * Which confirm copy the single delete dialog is showing.
 *
 * [Permanent] replaces [Choice] inside that same window. A second [AlertDialog] used to
 * be created in the frame the first one was destroyed, and that window swap took the
 * process down before the delete ran.
 */
internal enum class DeleteSurface { None, Choice, Permanent, RecycleConfirm }

/**
 * Disk work a confirm asked for. Consumed only after [awaitDialogWindowGone], so the
 * confirm window is gone before anything touches the files.
 */
internal enum class DeleteCommit { None, ChoiceToPermanent, ToRecycle, Permanent }

/**
 * Two frames after the dialog leaves composition.
 *
 * The window is removed in the frame after the composable goes, not in the composition
 * that dropped it. Starting the delete — or opening another dialog — on that teardown
 * frame is the crash: the process dies in the window manager, and the executor never runs.
 */
internal suspend fun awaitDialogWindowGone() {
    withFrameNanos { }
    withFrameNanos { }
}

/**
 * After dismissing a selection overflow [androidx.compose.material3.DropdownMenuPopup].
 *
 * The menu keeps its window for the exit transition. Clearing the selection bar in the
 * same click frame removes that anchor and calls `removeViewImmediate` on a window that
 * is still mid-gesture — the same process kill as a same-frame dialog swap (D073).
 */
internal suspend fun awaitOverflowMenuGone() {
    delay(OVERFLOW_MENU_EXIT_MS)
    awaitDialogWindowGone()
}

/** Material3 fastSpatial exit for the overflow menu, with a little slack. */
private const val OVERFLOW_MENU_EXIT_MS = 320L

/**
 * Launches decoration: a scrub scroll, a thumbnail warm-up, a settle animation.
 *
 * None of these are allowed to reach the recomposer's uncaught handler — that cancels the
 * composition and takes the process down, which is how a delete ended up looking like a
 * crash in an unrelated screen. Cancellation still propagates.
 */
private fun CoroutineScope.safeLaunch(block: suspend CoroutineScope.() -> Unit) = launch {
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        // A missed warm-up or a list that moved under the painter is not a failure.
    }
}
