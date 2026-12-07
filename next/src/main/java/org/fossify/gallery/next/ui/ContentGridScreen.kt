package org.fossify.gallery.next.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import kotlinx.coroutines.launch
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ContentGroupMode
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.GroupSpan
import org.fossify.gallery.next.browse.columnsForPinch
import org.fossify.gallery.next.browse.dateKeyForFirstVisible
import org.fossify.gallery.next.browse.groupIndexForScrub
import org.fossify.gallery.next.browse.isDateGroupMode
import org.fossify.gallery.next.browse.lazyIndexForFlatMedia
import org.fossify.gallery.next.browse.lazyIndexForGroup
import org.fossify.gallery.next.browse.scrubPrefetchLimit
import org.fossify.gallery.next.browse.lazySlots
import org.fossify.gallery.next.browse.revealCenterDelta
import org.fossify.gallery.next.browse.revealItemOnScreen
import org.fossify.gallery.next.viewer.THUMB_CORNER_DP
import org.fossify.gallery.next.viewer.ViewerRect
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.DEFAULT_CONTENT_SHORTCUTS
import org.fossify.gallery.next.browse.DEFAULT_RECYCLE_SHORTCUTS
import org.fossify.gallery.next.browse.MAX_CONTENT_SHORTCUTS
import org.fossify.gallery.next.browse.effectiveContentShortcuts
import org.fossify.gallery.next.browse.sanitizeContentShortcutsForSave
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.ContentViewPrefs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ContentGridScreen(
    folderKey: String,
    title: String,
    browse: ContentBrowseResult,
    prefs: ContentViewPrefs,
    selectedIds: Set<String>,
    scanning: Boolean,
    isRecycleBin: Boolean = false,
    onNavigateUp: (() -> Unit)? = null,
    onRefresh: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSetSort: (ContentSortMode) -> Unit,
    onReshuffleRandom: () -> Unit,
    onSetGroup: (ContentGroupMode) -> Unit,
    onToggleReverseGroups: () -> Unit = {},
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
    onRestore: (List<String>) -> Unit = {},
    onEmptyRecycle: () -> Unit = {},
    onCopyTo: (List<String>, String) -> Unit = { _, _ -> },
    onMoveTo: (List<String>, String) -> Unit = { _, _ -> },
    onRename: (String, String) -> Unit = { _, _ -> },
    onRotate: (List<String>) -> Unit = {},
    onResize: (List<String>, Int) -> Unit = { _, _ -> },
    onFixTakenAt: (List<String>) -> Unit = {},
    onHide: (List<String>) -> Unit = {},
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (List<String>) -> Unit = {},
    emptyMessage: String? = null,
    showTitleRow: Boolean = true,
    layoutReady: Boolean = true,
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
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var destAction by remember { mutableStateOf<String?>(null) } // copy | move
    var destPath by remember { mutableStateOf("") }
    var resizeOpen by remember { mutableStateOf(false) }
    var resizeText by remember { mutableStateOf("1920") }
    var shortcutsOpen by remember { mutableStateOf(false) }
    var shortcutDraft by remember { mutableStateOf(prefs.shortcuts) }
    var shortcutError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val sharedOpen = LocalMediaSharedOpen.current
    var pinchScale by remember { mutableFloatStateOf(1f) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubKey by remember { mutableStateOf<String?>(null) }
    val showDate = isDateGroupMode(prefs.groupMode)
    val showHeaders = prefs.groupMode != ContentGroupMode.None
    val spans = remember(browse.groups) {
        browse.groups.map { GroupSpan(it.key, it.items.size) }
    }
    LaunchedEffect(
        sharedOpen.ensureVisibleId,
        sharedOpen.viewerHolds,
        browse.flatItems,
        prefs.layout,
        showHeaders,
        spans,
    ) {
        val id = sharedOpen.ensureVisibleId
        if (id == null) {
            if (sharedOpen.ensuredVisibleId != null) sharedOpen.ensuredVisibleId = null
            return@LaunchedEffect
        }
        // Wait until the viewer has left. Scrolling under a close flight moves the
        // landing cell and leaves a mismatched hero rect on top of the grid.
        if (sharedOpen.viewerHolds) return@LaunchedEffect
        val flatIndex = browse.flatItems.indexOfFirst { it.id == id }
        if (flatIndex < 0) return@LaunchedEffect
        val lazyIndex = lazyIndexForFlatMedia(spans, showHeaders, flatIndex) ?: return@LaunchedEffect
        if (prefs.layout == AlbumLayout.List) {
            listState.revealListIndex(lazyIndex)
        } else {
            gridState.revealGridIndex(lazyIndex)
        }
        withFrameNanos { }
        if (sharedOpen.ensureVisibleId == id) sharedOpen.ensuredVisibleId = id
    }
    val selecting = selectedIds.isNotEmpty()
    val selectedList = selectedIds.toList()
    val toolbarShortcuts = effectiveContentShortcuts(prefs.shortcuts, isRecycleBin)
    fun invokeSelectedAction(action: ContentShortcutAction) {
        runShortcutAction(
            action = action,
            selectedList = selectedList,
            favoriteIds = favoriteIds,
            onShare = onShare,
            onDelete = { confirmDelete = true },
            onRestore = {
                onRestore(selectedList)
                onClearSelection()
            },
            onOpenWith = onOpenWith,
            onSetAs = onSetAs,
            onCopyClipboard = onCopyClipboard,
            onCopy = {
                destAction = "copy"
                destPath = ""
            },
            onMove = {
                destAction = "move"
                destPath = ""
            },
            onRename = {
                val first = selectedList.singleOrNull()
                if (first != null) {
                    renameTarget = first
                    renameText = first.substringAfterLast('/')
                }
            },
            onPrint = onPrint,
            onShortcut = { path -> onShortcut(path) },
            onRotate = {
                onRotate(selectedList)
                onClearSelection()
            },
            onResize = { resizeOpen = true },
            onFixTakenAt = {
                onFixTakenAt(selectedList)
                onClearSelection()
            },
            onToggleFavorite = { onToggleFavorite(selectedList) },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
            AnimatedVisibility(
                visible = selecting,
                enter = fadeIn(shellTween()) + expandVertically(shellTween()),
                exit = fadeOut(shellTween()) + shrinkVertically(shellTween()),
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                    ToolIconButton(
                        icon = Icons.Filled.Close,
                        description = stringResource(R.string.content_clear_selection, selectedIds.size),
                        onClick = onClearSelection,
                    )
                    Text(
                        text = stringResource(R.string.content_selected_count, selectedIds.size),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    toolbarShortcuts.forEach { action ->
                        ToolIconButton(
                            icon = shortcutActionIcon(action, selectedList, favoriteIds),
                            description = shortcutActionLabel(action, selectedList, favoriteIds),
                            onClick = { invokeSelectedAction(action) },
                        )
                    }
                    if (!isRecycleBin) {
                        Box {
                            ToolIconButton(
                                icon = Icons.Filled.MoreVert,
                                description = stringResource(R.string.action_more),
                                onClick = { moreOpen = true },
                                tooltip = stringResource(R.string.action_more),
                            )
                            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                                ContentShortcutAction.entries
                                    .filter { it != ContentShortcutAction.Restore }
                                    .forEach { action ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(text = shortcutActionLabel(action, selectedList, favoriteIds))
                                            },
                                            leadingIcon = {
                                                MenuGlyph(shortcutActionIcon(action, selectedList, favoriteIds))
                                            },
                                            onClick = {
                                                moreOpen = false
                                                invokeSelectedAction(action)
                                            },
                                        )
                                    }
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_hide)) },
                                    leadingIcon = { MenuGlyph(Icons.Filled.VisibilityOff) },
                                    onClick = {
                                        moreOpen = false
                                        onHide(selectedList)
                                        onClearSelection()
                                    },
                                )
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = !selecting && showTitleRow,
                enter = fadeIn(shellTween()) + expandVertically(shellTween()),
                exit = fadeOut(shellTween()) + shrinkVertically(shellTween()),
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onNavigateUp != null) {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        description = stringResource(R.string.search_back),
                        onClick = onNavigateUp,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (onNavigateUp != null) 4.dp else 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.FilterList,
                        description = stringResource(R.string.content_filter),
                        onClick = { filterOpen = true },
                    )
                    DropdownMenu(expanded = filterOpen, onDismissRequest = { filterOpen = false }) {
                        MediaKind.entries.forEach { kind ->
                            DropdownMenuItem(
                                text = { Text(text = kindLabel(kind)) },
                                leadingIcon = { MenuGlyph(kindIcon(kind)) },
                                trailingIcon = {
                                    Checkbox(
                                        checked = prefs.filterKinds.isEmpty() || kind in prefs.filterKinds,
                                        onCheckedChange = null,
                                    )
                                },
                                onClick = { onToggleFilter(kind) },
                            )
                        }
                    }
                }
                Box {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        description = stringResource(R.string.album_sort),
                        onClick = { sortOpen = true },
                    )
                    DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                        ContentSortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(text = contentSortLabel(mode)) },
                                leadingIcon = { MenuGlyph(contentSortIcon(mode)) },
                                onClick = {
                                    sortOpen = false
                                    if (mode == ContentSortMode.Random && prefs.sort == ContentSortMode.Random) {
                                        onReshuffleRandom()
                                    } else {
                                        onSetSort(mode)
                                    }
                                },
                            )
                        }
                    }
                }
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.CalendarMonth,
                        description = stringResource(R.string.content_group),
                        onClick = { groupOpen = true },
                    )
                    DropdownMenu(expanded = groupOpen, onDismissRequest = { groupOpen = false }) {
                        ContentGroupMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(text = groupLabel(mode)) },
                                leadingIcon = { MenuGlyph(groupIcon(mode)) },
                                onClick = {
                                    groupOpen = false
                                    onSetGroup(mode)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.content_group_reverse)) },
                            leadingIcon = { MenuGlyph(Icons.Filled.SwapVert) },
                            trailingIcon = {
                                Checkbox(
                                    checked = prefs.reverseGroups,
                                    onCheckedChange = null,
                                )
                            },
                            onClick = { onToggleReverseGroups() },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.content_group_show_count)) },
                            leadingIcon = { MenuGlyph(Icons.Filled.Numbers) },
                            trailingIcon = {
                                Checkbox(
                                    checked = prefs.showCount,
                                    onCheckedChange = null,
                                )
                            },
                            onClick = { onToggleShowCount() },
                        )
                    }
                }
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.GridView,
                        description = stringResource(R.string.album_view),
                        onClick = { viewOpen = true },
                    )
                    DropdownMenu(expanded = viewOpen, onDismissRequest = { viewOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.album_layout_grid)) },
                            leadingIcon = { MenuGlyph(Icons.Filled.GridView) },
                            onClick = {
                                viewOpen = false
                                onSetLayout(AlbumLayout.Grid)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.album_layout_list)) },
                            leadingIcon = { MenuGlyph(Icons.AutoMirrored.Filled.ViewList) },
                            onClick = {
                                viewOpen = false
                                onSetLayout(AlbumLayout.List)
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (prefs.showFileName) {
                                            R.string.content_hide_filename
                                        } else {
                                            R.string.content_show_filename
                                        },
                                    ),
                                )
                            },
                            leadingIcon = { MenuGlyph(Icons.Filled.Title) },
                            onClick = {
                                viewOpen = false
                                onToggleShowFileName()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.content_shortcuts_config)) },
                            leadingIcon = { MenuGlyph(Icons.Filled.Tune) },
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
                        )
                    }
                }
                if (isRecycleBin) {
                    TextButton(
                        onClick = {
                            onRestore(browse.flatItems.map { it.id })
                        },
                        enabled = browse.flatItems.isNotEmpty(),
                    ) {
                        Text(text = stringResource(R.string.action_restore_all))
                    }
                    TextButton(onClick = { confirmEmpty = true }) {
                        Text(text = stringResource(R.string.action_empty_recycle))
                    }
                }
            }
            }
            if (scanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            PullToRefreshBox(
                isRefreshing = scanning,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (!layoutReady) {
                    Box(modifier = Modifier.fillMaxSize())
                } else if (browse.flatItems.isEmpty()) {
                    Text(
                        text = emptyMessage ?: stringResource(R.string.content_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(24.dp),
                    )
                } else if (prefs.layout == AlbumLayout.List) {
                    LazyColumn(
                        state = listState,
                        // 同一个 §13 photos_theme_padding = 16dp
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        browse.groups.forEach { group ->
                            if (prefs.groupMode != ContentGroupMode.None && group.key.isNotEmpty()) {
                                item(key = "h-${group.key}") {
                                    GroupHeader(
                                        key = group.key,
                                        count = group.items.size,
                                        showCount = prefs.showCount,
                                        selecting = selecting,
                                        groupSelected = group.items.isNotEmpty() &&
                                            group.items.all { it.id in selectedIds },
                                        onToggleGroup = {
                                            toggleGroupSelection(
                                                ids = group.items.map { it.id },
                                                selectedIds = selectedIds,
                                                selecting = selecting,
                                                onToggleSelect = onToggleSelect,
                                                onEnterSelect = onEnterSelect,
                                            )
                                        },
                                    )
                                }
                            }
                            items(group.items, key = { it.id }) { item ->
                                MediaListRow(
                                    item = item,
                                    selected = item.id in selectedIds,
                                    showFileName = prefs.showFileName,
                                    selecting = selecting,
                                    onClick = {
                                        if (selecting) onToggleSelect(item.id) else onOpenItem(item)
                                    },
                                    onLongClick = { onEnterSelect(item.id) },
                                )
                            }
                        }
                    }
                } else {
                    val slots = lazySlots(spans, showHeaders)
                    val chipKey = if (showDate) {
                        if (scrubbing) scrubKey else dateKeyForFirstVisible(
                            slots,
                            gridState.firstVisibleItemIndex,
                        )
                    } else {
                        null
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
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
                                                pinchScale = 1f
                                                if (next != columns) {
                                                    if (isLandscape) {
                                                        onSetColumnsLandscape(next)
                                                    } else {
                                                        onSetColumnsPortrait(next)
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
                            modifier = Modifier
                                .fillMaxSize()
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
                            // 文档 §13：photos_theme_padding = 16dp。间距文档无独立 token，保持 6dp。
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            browse.groups.forEach { group ->
                                if (showHeaders && group.key.isNotEmpty()) {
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
                                                group.items.all { it.id in selectedIds },
                                            onToggleGroup = {
                                                toggleGroupSelection(
                                                    ids = group.items.map { it.id },
                                                    selectedIds = selectedIds,
                                                    selecting = selecting,
                                                    onToggleSelect = onToggleSelect,
                                                    onEnterSelect = onEnterSelect,
                                                )
                                            },
                                        )
                                    }
                                }
                                items(group.items, key = { it.id }) { item ->
                                    MediaGridCell(
                                        item = item,
                                        selected = item.id in selectedIds,
                                        showFileName = prefs.showFileName,
                                        selecting = selecting,
                                        onClick = {
                                            if (selecting) onToggleSelect(item.id) else onOpenItem(item)
                                        },
                                        onLongClick = { onEnterSelect(item.id) },
                                    )
                                }
                            }
                        }
                        if (showDate && spans.size > 1) {
                            DateScrubber(
                                label = if (scrubbing) scrubKey else null,
                                onScrub = { fraction ->
                                    val index = groupIndexForScrub(fraction, spans.size)
                                    scrubbing = true
                                    scrubKey = spans.getOrNull(index)?.key
                                    scope.launch {
                                        val warm = browse.groups.getOrNull(index)
                                            ?.items
                                            ?.take(scrubPrefetchLimit(columns))
                                            .orEmpty()
                                        warm.forEach { item ->
                                            prefetchCoverThumbnail(
                                                resolver = context.contentResolver,
                                                path = item.id,
                                                mediaStoreId = item.mediaStoreId,
                                                video = item.kind == MediaKind.Video,
                                            )
                                        }
                                        gridState.scrollToItem(
                                            lazyIndexForGroup(spans, index, showHeaders),
                                        )
                                    }
                                },
                                onScrubEnd = {
                                    scrubbing = false
                                    scrubKey = null
                                },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                        val heldChip = remember { mutableStateOf(chipKey) }
                        if (chipKey != null) heldChip.value = chipKey
                        val chipLabel = heldChip.value
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp),
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = chipKey != null && chipLabel != null,
                                enter = fadeIn(shellTween()),
                                exit = fadeOut(shellTween()),
                            ) {
                                val label = chipLabel
                                if (label != null) DateChip(keyText = label)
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
                Text(
                    text = stringResource(
                        if (isRecycleBin) {
                            R.string.action_delete_permanent_message
                        } else {
                            R.string.action_delete_confirm_message
                        },
                        selectedIds.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(selectedList)
                        onClearSelection()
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
    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(text = stringResource(R.string.action_empty_recycle)) },
            text = { Text(text = stringResource(R.string.action_empty_recycle_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEmpty = false
                        onEmptyRecycle()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    if (shortcutsOpen) {
        AlertDialog(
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
                                Checkbox(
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
                TextButton(
                    onClick = {
                        val sanitized = sanitizeContentShortcutsForSave(shortcutDraft)
                        if (sanitized == null) {
                            shortcutError = true
                            return@TextButton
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
                    TextButton(
                        onClick = {
                            onResetShortcuts()
                            shortcutsOpen = false
                        },
                    ) {
                        Text(text = stringResource(R.string.content_shortcuts_reset))
                    }
                    TextButton(onClick = { shortcutsOpen = false }) {
                        Text(text = stringResource(R.string.album_cancel))
                    }
                }
            },
        )
    }
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(text = stringResource(R.string.action_rename)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text(text = stringResource(R.string.action_rename_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        renameTarget = null
                        onRename(target, renameText)
                        onClearSelection()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    destAction?.let { action ->
        AlertDialog(
            onDismissRequest = { destAction = null },
            title = {
                Text(
                    text = stringResource(
                        if (action == "copy") R.string.action_copy else R.string.action_move,
                    ),
                )
            },
            text = {
                OutlinedTextField(
                    value = destPath,
                    onValueChange = { destPath = it },
                    label = { Text(text = stringResource(R.string.action_dest_folder_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val path = destPath.trim()
                        destAction = null
                        if (path.isNotEmpty()) {
                            if (action == "copy") onCopyTo(selectedList, path) else onMoveTo(selectedList, path)
                            onClearSelection()
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { destAction = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    if (resizeOpen) {
        AlertDialog(
            onDismissRequest = { resizeOpen = false },
            title = { Text(text = stringResource(R.string.action_resize)) },
            text = {
                OutlinedTextField(
                    value = resizeText,
                    onValueChange = { resizeText = it },
                    label = { Text(text = stringResource(R.string.action_resize_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        resizeOpen = false
                        val size = resizeText.toIntOrNull() ?: return@TextButton
                        onResize(selectedList, size)
                        onClearSelection()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { resizeOpen = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
}

@Composable
private fun DateChip(keyText: String, modifier: Modifier = Modifier) {
    val label = when (keyText) {
        "" -> return
        "unknown" -> stringResource(R.string.content_group_unknown)
        else -> formatGroupLabel(keyText)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 4.dp,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun DateScrubber(
    label: String?,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(36.dp)
            .padding(vertical = 24.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        onScrub((offset.y / size.height).coerceIn(0f, 1f))
                    },
                    onDragEnd = onScrubEnd,
                    onDragCancel = onScrubEnd,
                    onVerticalDrag = { change, _ ->
                        onScrub((change.position.y / size.height).coerceIn(0f, 1f))
                    },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .width(4.dp)
                .fillMaxHeight()
                .background(
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                    RoundedCornerShape(2.dp),
                ),
        )
        if (label != null) {
            DateChip(
                keyText = label,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(end = 16.dp),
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
) {
    val label = when (key) {
        "" -> ""
        "unknown" -> stringResource(R.string.content_group_unknown)
        else -> formatGroupLabel(key)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (showCount && label.isNotEmpty()) "$label ($count)" else label,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        if (selecting) {
            val selectGroupLabel = stringResource(R.string.content_select_group)
            Checkbox(
                checked = groupSelected,
                onCheckedChange = { onToggleGroup() },
                modifier = Modifier.semantics { contentDescription = selectGroupLabel },
            )
        }
    }
}

@Composable
private fun MenuGlyph(icon: ImageVector) {
    Icon(imageVector = icon, contentDescription = null)
}

private fun toggleGroupSelection(
    ids: List<String>,
    selectedIds: Set<String>,
    selecting: Boolean,
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
) {
    if (ids.isEmpty()) return
    if (ids.all { it in selectedIds }) {
        ids.forEach(onToggleSelect)
        return
    }
    if (!selecting) {
        onEnterSelect(ids.first())
        ids.drop(1).forEach(onToggleSelect)
    } else {
        ids.forEach { id ->
            if (id !in selectedIds) onToggleSelect(id)
        }
    }
}

private suspend fun LazyGridState.revealGridIndex(index: Int) {
    // Already composed in the viewport: leave it. Forcing center after a close
    // flight is the "extra reposition" users see when the thumb was on screen.
    val visible = layoutInfo.visibleItemsInfo.find { it.index == index }
    if (visible != null) {
        val viewportStart = layoutInfo.viewportStartOffset
        val viewport = (layoutInfo.viewportEndOffset - viewportStart).coerceAtLeast(1)
        if (revealItemOnScreen(visible.offset.y - viewportStart, visible.size.height, viewport)) {
            return
        }
    }
    if (visible == null) {
        scrollToItem(index)
    }
    val item = layoutInfo.visibleItemsInfo.find { it.index == index } ?: return
    val viewportStart = layoutInfo.viewportStartOffset
    val viewport = (layoutInfo.viewportEndOffset - viewportStart).coerceAtLeast(1)
    val first = layoutInfo.visibleItemsInfo.firstOrNull()
    val last = layoutInfo.visibleItemsInfo.lastOrNull()
    val maxBack = if (first != null && first.index == 0) {
        (viewportStart - first.offset.y).coerceAtLeast(0)
    } else {
        1_000_000
    }
    val maxForward = if (last != null && last.index == layoutInfo.totalItemsCount - 1) {
        (last.offset.y + last.size.height - layoutInfo.viewportEndOffset).coerceAtLeast(0)
    } else {
        1_000_000
    }
    val delta = revealCenterDelta(
        itemStartPx = item.offset.y - viewportStart,
        itemSizePx = item.size.height,
        viewportSizePx = viewport,
        maxScrollBackwardPx = maxBack,
        maxScrollForwardPx = maxForward,
    )
    if (delta != 0) scroll { scrollBy(delta.toFloat()) }
}

private suspend fun LazyListState.revealListIndex(index: Int) {
    val visible = layoutInfo.visibleItemsInfo.find { it.index == index }
    if (visible != null) {
        val viewportStart = layoutInfo.viewportStartOffset
        val viewport = (layoutInfo.viewportEndOffset - viewportStart).coerceAtLeast(1)
        if (revealItemOnScreen(visible.offset - viewportStart, visible.size, viewport)) {
            return
        }
    }
    if (visible == null) {
        scrollToItem(index)
    }
    val item = layoutInfo.visibleItemsInfo.find { it.index == index } ?: return
    val viewportStart = layoutInfo.viewportStartOffset
    val viewport = (layoutInfo.viewportEndOffset - viewportStart).coerceAtLeast(1)
    val first = layoutInfo.visibleItemsInfo.firstOrNull()
    val last = layoutInfo.visibleItemsInfo.lastOrNull()
    val maxBack = if (first != null && first.index == 0) {
        (viewportStart - first.offset).coerceAtLeast(0)
    } else {
        1_000_000
    }
    val maxForward = if (last != null && last.index == layoutInfo.totalItemsCount - 1) {
        (last.offset + last.size - layoutInfo.viewportEndOffset).coerceAtLeast(0)
    } else {
        1_000_000
    }
    val delta = revealCenterDelta(
        itemStartPx = item.offset - viewportStart,
        itemSizePx = item.size,
        viewportSizePx = viewport,
        maxScrollBackwardPx = maxBack,
        maxScrollForwardPx = maxForward,
    )
    if (delta != 0) scroll { scrollBy(delta.toFloat()) }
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
) {
    val sharedOpen = LocalMediaSharedOpen.current
    DisposableEffect(item.id) {
        onDispose { sharedOpen.clearCell(item.id) }
    }
    // Hide only the cell the viewer is currently holding. Dimming or hiding every
    // cell makes the whole grid flash gray, then the thumbs pop back in late.
    // Keep the cell on the way out (closing) so the shrink flight never shows a hole.
    val sharedVisible = sharedOpen.id != item.id || !sharedOpen.viewerHolds || sharedOpen.closing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    sharedOpen.reportCell(
                        item.id,
                        ViewerRect(bounds.left, bounds.top, bounds.right, bounds.bottom),
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .mediaSharedBounds(item.id, visible = sharedVisible)
                    .clip(RoundedCornerShape(THUMB_CORNER_DP.dp))
                    .then(
                        if (selected) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(THUMB_CORNER_DP.dp))
                        } else {
                            Modifier
                        },
                    ),
            ) {
                CoverThumbnail(
                    path = item.id,
                    mediaStoreId = item.mediaStoreId,
                    video = item.kind == MediaKind.Video,
                    modifier = Modifier.fillMaxSize(),
                )
                MediaBadges(item = item, modifier = Modifier.align(Alignment.BottomStart))
                if (selecting) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = null,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
        }
        if (showFileName) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
) {
    val sharedOpen = LocalMediaSharedOpen.current
    DisposableEffect(item.id) {
        onDispose { sharedOpen.clearCell(item.id) }
    }
    // Keep the cell on the way out (closing) so the shrink flight never shows a hole.
    val sharedVisible = sharedOpen.id != item.id || !sharedOpen.viewerHolds || sharedOpen.closing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    sharedOpen.reportCell(
                        item.id,
                        ViewerRect(bounds.left, bounds.top, bounds.right, bounds.bottom),
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .mediaSharedBounds(item.id, visible = sharedVisible)
                    .clip(RoundedCornerShape(THUMB_CORNER_DP.dp)),
            ) {
                CoverThumbnail(
                    path = item.id,
                    mediaStoreId = item.mediaStoreId,
                    video = item.kind == MediaKind.Video,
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selecting) {
            Checkbox(checked = selected, onCheckedChange = null)
        }
    }
}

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
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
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

private fun groupIcon(mode: ContentGroupMode): ImageVector = when (mode) {
    ContentGroupMode.None -> Icons.Filled.ClearAll
    ContentGroupMode.ModifiedDay -> Icons.Filled.CalendarToday
    ContentGroupMode.ModifiedMonth -> Icons.Filled.CalendarMonth
    ContentGroupMode.TakenDay -> Icons.Filled.Event
    ContentGroupMode.TakenMonth -> Icons.Filled.DateRange
    ContentGroupMode.Type -> Icons.Filled.Category
    ContentGroupMode.Extension -> Icons.Filled.InsertDriveFile
    ContentGroupMode.Folder -> Icons.Filled.Folder
    ContentGroupMode.DirectSubfolder -> Icons.Filled.AccountTree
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
private fun groupLabel(mode: ContentGroupMode): String = stringResource(
    when (mode) {
        ContentGroupMode.None -> R.string.content_group_none
        ContentGroupMode.ModifiedDay -> R.string.content_group_modified_day
        ContentGroupMode.ModifiedMonth -> R.string.content_group_modified_month
        ContentGroupMode.TakenDay -> R.string.content_group_taken_day
        ContentGroupMode.TakenMonth -> R.string.content_group_taken_month
        ContentGroupMode.Type -> R.string.content_group_type
        ContentGroupMode.Extension -> R.string.content_group_extension
        ContentGroupMode.Folder -> R.string.content_group_folder
        ContentGroupMode.DirectSubfolder -> R.string.content_group_direct_subfolder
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
