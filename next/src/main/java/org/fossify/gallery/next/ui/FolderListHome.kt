package org.fossify.gallery.next.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.ShellInfo
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.SelectionActionContext
import org.fossify.gallery.next.browse.SelectionScope
import org.fossify.gallery.next.browse.SelectionState
import org.fossify.gallery.next.browse.SelectionSummary
import org.fossify.gallery.next.browse.folderSelectionActions
import org.fossify.gallery.next.browse.isDirectlyHiddenFolder
import org.fossify.gallery.next.browse.splitHiddenSelectedFolders
import org.fossify.gallery.next.browse.paintRun
import org.fossify.gallery.next.browse.runBetween
import org.fossify.gallery.next.browse.noSelection
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.PresentedAlbum
import org.fossify.gallery.next.browse.SortDirectionDecision
import org.fossify.gallery.next.browse.albumSortAllowsDirection
import org.fossify.gallery.next.browse.albumSortDirectionDecision
import org.fossify.gallery.next.userdata.AlbumHomePrefs
import org.fossify.gallery.next.viewer.THUMB_CORNER_DP
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

private enum class AlbumBarMode { Title, Selection }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FolderListHome(
    albums: List<PresentedAlbum>,
    prefs: AlbumHomePrefs,
    scanning: Boolean,
    /** False until hydrate/scan publishes a real index (avoids recycle-bin-only flash). */
    indexReady: Boolean = true,
    offerAllFiles: Boolean,
    allFilesSettingsUnavailable: Boolean,
    onRefresh: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onTogglePin: (PresentedAlbum) -> Unit,
    onMoveCustom: (PresentedAlbum, Int) -> Unit,
    onSetLayout: (AlbumLayout) -> Unit,
    onSetSort: (AlbumSortMode, Boolean) -> Unit,
    onReshuffleRandom: () -> Unit,
    onSetColumnsPortrait: (Int) -> Unit,
    onSetColumnsLandscape: (Int) -> Unit,
    onOpenFolder: (PresentedAlbum) -> Unit,
    /**
     * Stored hidden paths, not the reveal-filtered set: while hidden items are temporarily
     * shown the album list still offers unhide only for paths stored on their own.
     */
    hiddenPaths: Set<String> = emptySet(),
    recycleRoot: String? = null,
    onHideAlbum: (PresentedAlbum) -> Unit = {},
    onUnhideAlbum: (PresentedAlbum) -> Unit = {},
    onExcludeAlbum: (PresentedAlbum) -> Unit = {},
    /** Hide or exclude every selected album in one step. The recycle bin is never included. */
    onHideAlbums: (List<String>) -> Unit = {},
    onUnhideAlbums: (List<String>) -> Unit = {},
    onExcludeAlbums: (List<String>) -> Unit = {},
    onDeleteAlbum: (PresentedAlbum) -> Unit = {},
    onDeleteEmptyFolder: (PresentedAlbum) -> Unit = {},
    onCopyAlbum: (PresentedAlbum, String) -> Unit = { _, _ -> },
    onMoveAlbum: (PresentedAlbum, String) -> Unit = { _, _ -> },
    folderProperties: (PresentedAlbum) -> org.fossify.gallery.next.browse.FolderPropertiesView = {
        org.fossify.gallery.next.browse.folderPropertiesView(it, emptySet(), emptySet())
    },
    isFolderFavorite: (String) -> Boolean = { false },
    onToggleFavoriteFolder: (PresentedAlbum) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    /** Gear sits just before the overflow, and only when albums is the leftmost slot. */
    showSettings: Boolean = false,
    /** True while a new album order is applied over the current list. */
    arranging: Boolean = false,
    /** Album selection. Long-press now starts it; the per-album menu moved to the sheet. */
    selection: SelectionState = noSelection(SelectionScope.Folder),
    onToggleSelect: (String) -> Unit = {},
    onEnterSelect: (String) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onSelectionAction: (ContentShortcutAction, List<String>) -> Unit = { _, _ -> },
    onApplyPaint: (added: Set<String>, removed: Set<String>) -> Unit = { _, _ -> },
    /** Opens the picker so the user can create a folder without typing a path. */
    onCreateFolder: () -> Unit = {},
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) prefs.columnsLandscape else prefs.columnsPortrait
    // The overflow of the album selection. Per-album operations are rows of it, so there is
    // no second-level menu to open from a long press (D056, D061).
    var albumMoreOpen by remember { mutableStateOf(false) }
    val menuScope = rememberCoroutineScope()
    // Drag-to-select over album covers, same gesture as the media grid (D057).
    val dragSession = remember { SelectionDragSession() }
    var dragPainted by remember { mutableStateOf<Set<String>?>(null) }
    val albumOrder = remember(albums) { albums.map { it.path } }
    // Shared by the grid and the list layout: only the hit test differs, the paint does not.
    fun beginAlbumDrag(path: String?) {
        val anchor = path ?: dragSession.anchorId
        if (anchor == null) {
            dragSession.reset()
            dragPainted = null
        } else {
            dragSession.anchorId = anchor
            dragPainted = setOf(anchor)
        }
    }
    fun moveAlbumDrag(target: String?) {
        val anchor = dragSession.anchorId ?: return
        if (target == null) return
        val previous = dragSession.applied ?: dragSession.startIds
        val next = paintRun(
            gestureStartIds = dragSession.startIds,
            ordered = albumOrder,
            anchorId = anchor,
            targetId = target,
            select = dragSession.adds,
        )
        dragPainted = runBetween(albumOrder, anchor, target).toSet()
        if (next != previous) {
            dragSession.applied = next
            onApplyPaint(next - previous, previous - next)
        }
    }
    fun endAlbumDrag() {
        dragSession.reset()
        dragPainted = null
    }
    var albumDeleteSelected by remember { mutableStateOf<List<String>?>(null) }
    var pendingDeleteAlbum by remember { mutableStateOf<PresentedAlbum?>(null) }
    var folderDeleteBeat by remember { mutableIntStateOf(0) }
    var folderDeletePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var folderDeleteAlbum by remember { mutableStateOf<PresentedAlbum?>(null) }
    LaunchedEffect(folderDeleteBeat) {
        if (folderDeleteBeat == 0) return@LaunchedEffect
        val album = folderDeleteAlbum
        val paths = folderDeletePaths
        awaitDialogWindowGone()
        if (album != null) {
            onDeleteAlbum(album)
        } else if (paths.isNotEmpty()) {
            onSelectionAction(ContentShortcutAction.Delete, paths)
            onClearSelection()
        }
    }
    var folderDestAction by remember { mutableStateOf<String?>(null) } // copy | move
    var folderDestAlbum by remember { mutableStateOf<PresentedAlbum?>(null) }
    var folderDestPath by remember { mutableStateOf("") }
    var propertiesAlbum by remember { mutableStateOf<PresentedAlbum?>(null) }
    var albumOverflowOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var viewMenuOpen by remember { mutableStateOf(false) }
    val navInset = floatingNavBottomInset()
    // Ephemeral: cold start / process death must open at top; warm resume keeps scroll.
    val listState = rememberEphemeralLazyListState(placeKey = "albums#list")
    val gridState = rememberEphemeralLazyGridState(placeKey = "albums#grid")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
            val albumBar = if (selection.selecting) AlbumBarMode.Selection else AlbumBarMode.Title
            val barMotion = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = albumBar,
                contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    val enterFade = barMotion.defaultEffectsSpec<Float>()
                    val exitFade = barMotion.fastEffectsSpec<Float>()
                    val scale = barMotion.defaultSpatialSpec<Float>()
                    (fadeIn(enterFade) + scaleIn(initialScale = 0.92f, animationSpec = scale)) togetherWith
                        (fadeOut(exitFade) + scaleOut(targetScale = 0.96f, animationSpec = scale))
                },
                label = "album-bar",
            ) { bar ->
            if (bar == AlbumBarMode.Selection) {
            val selectedFolders = albums.filter { it.path in selection.ids }
            val folderActions = remember(selectedFolders.size) {
                folderSelectionActions(
                    SelectionActionContext(
                        images = 0,
                        videos = 0,
                        folders = selectedFolders.size,
                        isRecycleBin = false,
                        albumPage = true,
                    ),
                )
            }
            SelectionTopBar(
                scope = SelectionScope.Folder,
                count = selection.size,
                summary = SelectionSummary(folders = selectedFolders.size, totalBytes = selectedFolders.sumOf { it.sizeBytes }),
                allFavorite = selectedFolders.isNotEmpty() && selectedFolders.all { isFolderFavorite(it.path) },
                onExit = onClearSelection,
                onToggleFavorite = {
                    onSelectionAction(ContentShortcutAction.Favorite, selection.ids.toList())
                },
                menuExpanded = albumMoreOpen,
                onMenuOpen = { albumMoreOpen = true },
                onMenuDismiss = { albumMoreOpen = false },
                onDelete = { albumDeleteSelected = selection.ids.toList() },
                deleteEnabled = true,
            ) {
                // One popup for the whole selection. The per-album operations used to sit
                // behind an entry that opened a second dialog; they are rows of the first
                // cluster now, so nothing here is two levels deep (D061).
                val labels = selectionActionLabels(allFavorite = false)
                val titles = selectionGroupTitles()
                val closeMenu: (followUp: () -> Unit) -> Unit = { followUp ->
                    albumMoreOpen = false
                    menuScope.launch {
                        awaitOverflowMenuGone()
                        followUp()
                    }
                }
                val albumRows = singleAlbumRows(
                    album = selectedFolders.singleOrNull(),
                    customOrder = prefs.sort == AlbumSortMode.Custom,
                    recycleRoot = recycleRoot,
                    hiddenPaths = hiddenPaths,
                    actions = AlbumRowActions(
                        onTogglePin = onTogglePin,
                        onMoveCustom = onMoveCustom,
                        onHideAlbum = onHideAlbum,
                        onUnhideAlbum = onUnhideAlbum,
                        onExcludeAlbum = onExcludeAlbum,
                        onProperties = { propertiesAlbum = it },
                        onDeleteEmpty = onDeleteEmptyFolder,
                    ),
                    onDone = closeMenu,
                ) + multiAlbumRows(
                    albums = selectedFolders,
                    recycleRoot = recycleRoot,
                    hiddenPaths = hiddenPaths,
                    onHide = onHideAlbums,
                    onUnhide = onUnhideAlbums,
                    onExclude = onExcludeAlbums,
                    onDone = closeMenu,
                )
                SelectionOverflowMenu(
                    sections = buildList {
                        add(SelectionMenuSection(rows = albumRows))
                        addAll(
                            selectionMenuSections(
                                actions = folderActions,
                                labels = labels,
                                titles = titles,
                                onAction = { action ->
                                    // Same as the media grid: keep the selection bar until the
                                    // overflow popup has left, then run the action (favourite
                                    // clears the selection and would crash the window otherwise).
                                    albumMoreOpen = false
                                    val paths = selection.ids.toList()
                                    menuScope.launch {
                                        awaitOverflowMenuGone()
                                        onSelectionAction(action, paths)
                                    }
                                },
                            ),
                        )
                    },
                )
            }
            }
            if (bar == AlbumBarMode.Title) AppTopBar(
                windowInsets = AlbumBarInsets,
                title = {
                    Text(
                        text = ShellInfo.NAME,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                Box {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        description = stringResource(R.string.album_sort),
                        onClick = { sortMenuOpen = true },
                        tooltip = stringResource(R.string.album_sort),
                    )
                    if (LocalThemeStyle.current == ThemeStyle.Material2) {
                        if (sortMenuOpen) {
                            val modes = AlbumSortMode.entries
                            val showDirection = albumSortAllowsDirection(prefs.sort)
                            M2SingleChoiceSheet(
                                title = stringResource(R.string.album_sort),
                                onDismissRequest = { sortMenuOpen = false },
                                sections = buildList {
                                    add(
                                        modes.map { mode ->
                                            M2SheetChoice(
                                                label = sortLabel(mode),
                                                selected = prefs.sort == mode,
                                                onSelect = {
                                                    when (val decision = albumSortDirectionDecision(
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
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false },
                    ) {
                        val modes = AlbumSortMode.entries
                        val showDirection = albumSortAllowsDirection(prefs.sort)
                        ExpressiveMenuGroup(index = 0, count = if (showDirection) 2 else 1) {
                            modes.forEachIndexed { index, mode ->
                                val selected = prefs.sort == mode
                                ExpressiveSelectableItem(
                                    selected = selected,
                                    onClick = {
                                        when (val decision = albumSortDirectionDecision(
                                            prefs.sort,
                                            prefs.sortDescending,
                                            mode,
                                        )) {
                                            SortDirectionDecision.Reshuffle -> {
                                                sortMenuOpen = false
                                                onReshuffleRandom()
                                            }
                                            is SortDirectionDecision.Apply -> {
                                                if (!albumSortAllowsDirection(mode)) sortMenuOpen = false
                                                onSetSort(mode, decision.descending)
                                            }
                                        }
                                    },
                                    text = sortModeLabel(
                                        base = sortLabel(mode),
                                        selected = selected,
                                        allowsDirection = albumSortAllowsDirection(mode),
                                        descending = prefs.sortDescending,
                                    ),
                                    icon = albumSortIcon(mode),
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
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.GridView,
                        description = stringResource(R.string.album_view),
                        onClick = { viewMenuOpen = true },
                        tooltip = stringResource(R.string.album_view),
                    )
                    ExpressiveDropdownMenu(
                        expanded = viewMenuOpen,
                        onDismissRequest = { viewMenuOpen = false },
                    ) {
                        ExpressiveMenuGroup(index = 0, count = 1) {
                            ExpressiveSelectableItem(
                                selected = prefs.layout == AlbumLayout.Grid,
                                onClick = {
                                    viewMenuOpen = false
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
                                    viewMenuOpen = false
                                    onSetLayout(AlbumLayout.List)
                                },
                                text = stringResource(R.string.album_layout_list),
                                icon = Icons.AutoMirrored.Filled.ViewList,
                                index = 1,
                                count = 2,
                            )
                        }
                    }
                }
                if (showSettings) {
                    ToolIconButton(
                        icon = Icons.Filled.Settings,
                        description = stringResource(R.string.settings_open),
                        onClick = onOpenSettings,
                    )
                }
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.MoreVert,
                        description = stringResource(R.string.selection_more),
                        onClick = { albumOverflowOpen = true },
                    )
                    ExpressiveDropdownMenu(
                        expanded = albumOverflowOpen,
                        onDismissRequest = { albumOverflowOpen = false },
                    ) {
                        ExpressiveMenuGroup(index = 0, count = 1) {
                            ExpressiveActionItem(
                                onClick = {
                                    albumOverflowOpen = false
                                    onCreateFolder()
                                },
                                text = stringResource(R.string.picker_new_folder),
                                icon = Icons.Filled.CreateNewFolder,
                                index = 0,
                                count = 1,
                            )
                        }
                    }
                }
                },
            )
            }
            val pull = rememberPullRefresh(onRefresh)
            LibraryScanBar(
                active = indexReady && (scanning || arranging),
                yield = pull.showing,
            )
            PullToRefreshBox(
                isRefreshing = pull.showing,
                onRefresh = pull.onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                LibraryLoadGate(
                    ready = indexReady,
                    // A first scan that never publishes used to look like a frozen app:
                    // the gate only ever showed the spinner. The retry is the same
                    // refresh the pull gesture runs.
                    slowAfterMs = IndexLoadSlowAfterMs,
                    onRetry = onRefresh,
                ) {
                    when {
                        albums.isEmpty() && !scanning -> {
                        EmptyFolders(
                            offerAllFiles = offerAllFiles,
                            allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                            onOpenAllFilesSettings = onOpenAllFilesSettings,
                        )
                    }
                    else -> {
                        Crossfade(
                            targetState = prefs.layout,
                            // Layout swap is a crossfade, so it takes the effects spring. D041.
                            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                            label = "album-layout",
                        ) { layout ->
                            if (layout == AlbumLayout.List) {
                                // The same drag as the grid, over rows: a list is where a
                                // run of albums is easiest to read, so it cannot be the one
                                // layout where painting does not exist.
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .selectionDrag(
                                            enabled = true,
                                            listState = listState,
                                            onDown = { position ->
                                                dragSession.prepare(
                                                    albumUnderPointerInList(listState, position, albums),
                                                    selection.ids,
                                                )
                                            },
                                            onBegin = { position ->
                                                beginAlbumDrag(
                                                    albumUnderPointerInList(listState, position, albums),
                                                )
                                            },
                                            onMove = { position ->
                                                moveAlbumDrag(
                                                    albumUnderPointerInList(listState, position, albums),
                                                )
                                            },
                                            onEnd = { endAlbumDrag() },
                                        ),
                                ) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            top = 8.dp,
                                            end = 16.dp,
                                            bottom = 8.dp + navInset,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        items(albums, key = { it.path }) { album ->
                                            AlbumListRow(
                                                album = album,
                                                selected = album.path in selection.ids,
                                                selecting = selection.selecting,
                                                painted = dragPainted?.contains(album.path) == true,
                                                onClick = {
                                                    if (selection.selecting) onToggleSelect(album.path) else onOpenFolder(album)
                                                },
                                                onLongClick = { onEnterSelect(album.path) },
                                            )
                                        }
                                    }
                                }
                            } else {
                              Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    // Runs while browsing too: the long press that starts the
                                    // selection must be able to continue into a drag.
                                    .selectionDrag(
                                        enabled = true,
                                        gridState = gridState,
                                        onDown = { position ->
                                            dragSession.prepare(
                                                albumUnderPointer(gridState, position, albums),
                                                selection.ids,
                                            )
                                        },
                                        onBegin = { position ->
                                            beginAlbumDrag(
                                                albumUnderPointer(gridState, position, albums),
                                            )
                                        },
                                        onMove = { position ->
                                            moveAlbumDrag(
                                                albumUnderPointer(gridState, position, albums),
                                            )
                                        },
                                        onEnd = { endAlbumDrag() },
                                    ),
                              ) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(columns),
                                    state = gridState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 12.dp,
                                        top = 8.dp,
                                        end = 12.dp,
                                        bottom = 8.dp + navInset,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(albums, key = { it.path }) { album ->
                                        AlbumGridCell(
                                            album = album,
                                            selected = album.path in selection.ids,
                                            selecting = selection.selecting,
                                            painted = dragPainted?.contains(album.path) == true,
                                            onClick = {
                                                if (selection.selecting) onToggleSelect(album.path) else onOpenFolder(album)
                                            },
                                            onLongClick = { onEnterSelect(album.path) },
                                        )
                                    }
                                }
                              }
                            }
                        }
                    }
                }
                }
            }
    }

    albumDeleteSelected?.let { paths ->
        val count = paths.size
        val unlock = deleteUnlockSession()
        AppAlertDialog(
            onDismissRequest = { albumDeleteSelected = null },
            title = { Text(text = stringResource(R.string.action_delete_confirm_title)) },
            text = {
                Column {
                    Text(
                        text = pluralStringResource(
                            R.plurals.action_delete_permanent_warning,
                            count,
                            count,
                        ),
                    )
                    if (unlock != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        UnlockCredential(unlock)
                    }
                }
            },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        val run = {
                            albumDeleteSelected = null
                            // Same window teardown as a file delete: start the move only
                            // after this dialog is gone, or the process dies first.
                            folderDeleteAlbum = null
                            folderDeletePaths = paths
                            folderDeleteBeat += 1
                        }
                        if (unlock == null) run() else unlock.primary(run)
                    },
                    enabled = unlock?.buttonEnabled != false,
                ) {
                    Text(
                        text = if (unlock == null) {
                            stringResource(R.string.action_delete)
                        } else {
                            unlock.buttonLabel
                        },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                AppDialogButton(onClick = { albumDeleteSelected = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }

    pendingDeleteAlbum?.let { album ->
        val unlock = deleteUnlockSession()
        AppAlertDialog(
            onDismissRequest = { pendingDeleteAlbum = null },
            title = { Text(text = stringResource(R.string.album_delete_confirm_title)) },
            text = {
                Column {
                    Text(text = stringResource(R.string.album_delete_confirm_message, album.name))
                    if (unlock != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        UnlockCredential(unlock)
                    }
                }
            },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        val run = {
                            val target = album
                            pendingDeleteAlbum = null
                            folderDeletePaths = emptyList()
                            folderDeleteAlbum = target
                            folderDeleteBeat += 1
                        }
                        if (unlock == null) run() else unlock.primary(run)
                    },
                    enabled = unlock?.buttonEnabled != false,
                ) {
                    Text(
                        text = if (unlock == null) {
                            stringResource(R.string.action_confirm)
                        } else {
                            unlock.buttonLabel
                        },
                        color = if (unlock == null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            },
            dismissButton = {
                AppDialogButton(onClick = { pendingDeleteAlbum = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }

    val destAlbum = folderDestAlbum
    val destAction = folderDestAction
    if (destAlbum != null && destAction != null) {
        AppAlertDialog(
            onDismissRequest = {
                folderDestAlbum = null
                folderDestAction = null
            },
            title = {
                Text(
                    text = stringResource(
                        if (destAction == "copy") R.string.action_copy else R.string.action_move,
                    ),
                )
            },
            text = {
                AppOutlinedTextField(
                    value = folderDestPath,
                    onValueChange = { folderDestPath = it },
                    label = { Text(text = stringResource(R.string.album_folder_dest_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        val target = folderDestPath.trim()
                        if (target.isEmpty()) return@AppDialogButton
                        if (destAction == "copy") onCopyAlbum(destAlbum, target) else onMoveAlbum(destAlbum, target)
                        folderDestAlbum = null
                        folderDestAction = null
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                AppDialogButton(
                    onClick = {
                        folderDestAlbum = null
                        folderDestAction = null
                    },
                ) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }

    propertiesAlbum?.let { album ->
        val props = folderProperties(album)
        AppAlertDialog(
            onDismissRequest = { propertiesAlbum = null },
            title = { Text(text = stringResource(R.string.album_properties)) },
            text = {
                Column {
                    Text(text = stringResource(R.string.album_prop_name, props.name))
                    Text(text = stringResource(R.string.album_prop_path, props.path))
                    Text(text = pluralStringResource(R.plurals.album_prop_count, props.count, props.count))
                    Text(text = stringResource(R.string.album_prop_size, props.sizeBytes))
                    Text(text = stringResource(R.string.album_prop_modified, props.modifiedAt))
                    Text(
                        text = stringResource(
                            if (props.hidden) R.string.album_prop_hidden_yes else R.string.album_prop_hidden_no,
                        ),
                    )
                    Text(
                        text = stringResource(
                            if (props.excluded) R.string.album_prop_excluded_yes else R.string.album_prop_excluded_no,
                        ),
                    )
                }
            },
            confirmButton = {
                AppDialogButton(onClick = { propertiesAlbum = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AlbumListRow(
    album: PresentedAlbum,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    painted: Boolean = false,
) {
    val chosen = selected
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = chosen }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionThumb(
            selected = selected,
            painted = painted,
            selecting = selecting,
            mark = albumSelectionMark(),
            modifier = Modifier
                .width(56.dp)
                .height(56.dp),
        ) { corner ->
            AlbumCover(
                album = album,
                cornerRadius = corner,
                hairline = !selected && !painted,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name + if (album.pinned) " ★" else "",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.folders_count, album.count, album.count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AlbumGridCell(
    album: PresentedAlbum,
    selected: Boolean,
    selecting: Boolean,
    painted: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val chosen = selected
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = chosen }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        SelectionThumb(
            selected = selected,
            painted = painted,
            selecting = selecting,
            mark = albumSelectionMark(),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) { corner ->
            AlbumCover(
                album = album,
                cornerRadius = corner,
                hairline = !selected && !painted,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = album.name + if (album.pinned) " ★" else "",
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pluralStringResource(R.plurals.folders_count, album.count, album.count),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AlbumCover(
    album: PresentedAlbum,
    cornerRadius: Dp,
    hairline: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadius)
    if (album.count == 0) {
        // A selection stroke already frames this cover. A second hairline would sit inside it.
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, shape)
                .then(
                    if (hairline) {
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    } else {
                        Modifier
                    },
                ),
        )
    } else {
        CoverThumbnail(
            path = album.coverPath,
            mediaStoreId = album.coverMediaStoreId,
            video = album.coverIsVideo,
            modifiedAt = album.modifiedAt,
            modifier = modifier,
            cornerRadius = cornerRadius,
        )
    }
}

@Composable
private fun EmptyFolders(
    offerAllFiles: Boolean,
    allFilesSettingsUnavailable: Boolean,
    onOpenAllFilesSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        Column {
            Text(
                text = stringResource(R.string.folders_empty),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (offerAllFiles) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.folders_empty_need_all_files),
                    style = MaterialTheme.typography.bodyMedium,
                )
                AppTextButton(onClick = onOpenAllFilesSettings) {
                    Text(text = stringResource(R.string.access_open_all_files))
                }
                if (allFilesSettingsUnavailable) {
                    Text(
                        text = stringResource(R.string.access_all_files_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun albumSortIcon(mode: AlbumSortMode): ImageVector = when (mode) {
    AlbumSortMode.Name, AlbumSortMode.NameNumeric -> Icons.Filled.SortByAlpha
    AlbumSortMode.Path, AlbumSortMode.PathNumeric -> Icons.Filled.Folder
    AlbumSortMode.Size -> Icons.Filled.Storage
    AlbumSortMode.DateModified -> Icons.Filled.AccessTime
    AlbumSortMode.DateTaken -> Icons.Filled.PhotoCamera
    AlbumSortMode.Count -> Icons.Filled.Numbers
    AlbumSortMode.Random -> Icons.Filled.Shuffle
    AlbumSortMode.Custom -> Icons.Filled.SwapVert
}

@Composable
private fun sortLabel(mode: AlbumSortMode): String = stringResource(
    when (mode) {
        AlbumSortMode.Name -> R.string.album_sort_name
        AlbumSortMode.NameNumeric -> R.string.album_sort_name_numeric
        AlbumSortMode.Path -> R.string.album_sort_path
        AlbumSortMode.PathNumeric -> R.string.album_sort_path_numeric
        AlbumSortMode.Size -> R.string.album_sort_size
        AlbumSortMode.DateModified -> R.string.album_sort_modified
        AlbumSortMode.DateTaken -> R.string.album_sort_taken
        AlbumSortMode.Count -> R.string.album_sort_count
        AlbumSortMode.Random -> R.string.album_sort_random
        AlbumSortMode.Custom -> R.string.album_sort_custom
    },
)

private val AlbumBarInsets = WindowInsets(0, 0, 0, 0)

/** Album path under a pointer, using the grid's published layout (no extra measuring). */
private fun albumUnderPointer(
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    position: androidx.compose.ui.geometry.Offset,
    albums: List<PresentedAlbum>,
): String? {
    val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
        position.x >= item.offset.x &&
            position.x < item.offset.x + item.size.width &&
            position.y >= item.offset.y &&
            position.y < item.offset.y + item.size.height
    } ?: return null
    return albums.getOrNull(hit.index)?.path
}

/** Album path under a pointer in the list layout, same idea as [albumUnderPointer]. */
private fun albumUnderPointerInList(
    listState: androidx.compose.foundation.lazy.LazyListState,
    position: androidx.compose.ui.geometry.Offset,
    albums: List<PresentedAlbum>,
): String? {
    val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
        position.y >= item.offset && position.y < item.offset + item.size
    } ?: return null
    return albums.getOrNull(hit.index)?.path
}

/**
 * The single-album operations that stayed per-album after long press became multi-select
 * (pin, custom order, hide, exclude, properties, delete empty).
 *
 * They are rows of the selection menu's first cluster, not a second dialog: the old entry
 * opened another modal, and a menu that opens a menu is two decisions for one tap.
 */
internal class AlbumRowActions(
    val onTogglePin: (PresentedAlbum) -> Unit = {},
    val onMoveCustom: (PresentedAlbum, Int) -> Unit = { _, _ -> },
    val onHideAlbum: (PresentedAlbum) -> Unit = {},
    val onUnhideAlbum: (PresentedAlbum) -> Unit = {},
    val onExcludeAlbum: (PresentedAlbum) -> Unit = {},
    val onProperties: (PresentedAlbum) -> Unit = {},
    val onDeleteEmpty: (PresentedAlbum) -> Unit = {},
)

@Composable
internal fun singleAlbumRows(
    album: PresentedAlbum?,
    customOrder: Boolean,
    recycleRoot: String?,
    hiddenPaths: Set<String> = emptySet(),
    actions: AlbumRowActions,
    /** Closes the overflow menu, then runs [followUp] after the popup window is gone. */
    onDone: (followUp: () -> Unit) -> Unit,
): List<SelectionMenuRow> {
    if (album == null) return emptyList()
    // The recycle bin is a system folder: none of these apply to it.
    if (recycleRoot != null && album.path == recycleRoot) return emptyList()
    // While hidden items are temporarily shown, a directly hidden album offers unhide in
    // place of hide. A folder hidden only through an ancestor is left on hide: removing its
    // own path would do nothing, and removing the ancestor would expose siblings.
    val directlyHidden = isDirectlyHiddenFolder(album.path, hiddenPaths)
    return buildList {
        add(
            SelectionMenuRow(
                label = stringResource(
                    if (album.pinned) R.string.album_unpin else R.string.album_pin,
                ),
                icon = Icons.Filled.PushPin,
                onClick = { onDone { actions.onTogglePin(album) } },
            ),
        )
        if (customOrder) {
            add(
                SelectionMenuRow(
                    label = stringResource(R.string.album_move_up),
                    icon = Icons.Filled.ArrowUpward,
                    onClick = { onDone { actions.onMoveCustom(album, -1) } },
                ),
            )
            add(
                SelectionMenuRow(
                    label = stringResource(R.string.album_move_down),
                    icon = Icons.Filled.ArrowDownward,
                    onClick = { onDone { actions.onMoveCustom(album, 1) } },
                ),
            )
        }
        add(
            if (directlyHidden) {
                SelectionMenuRow(
                    label = stringResource(R.string.action_unhide),
                    icon = Icons.Filled.Visibility,
                    onClick = { onDone { actions.onUnhideAlbum(album) } },
                )
            } else {
                SelectionMenuRow(
                    label = stringResource(R.string.album_hide),
                    icon = Icons.Filled.VisibilityOff,
                    onClick = { onDone { actions.onHideAlbum(album) } },
                )
            },
        )
        add(
            SelectionMenuRow(
                label = stringResource(R.string.album_exclude),
                icon = Icons.Filled.Block,
                onClick = { onDone { actions.onExcludeAlbum(album) } },
            ),
        )
        add(
            SelectionMenuRow(
                label = stringResource(R.string.album_properties),
                icon = Icons.Filled.Info,
                onClick = { onDone { actions.onProperties(album) } },
            ),
        )
        // Only an empty album can lose this row. Offering it on a non-empty album was a
        // button that could only fail with a toast.
        if (album.count == 0) {
            add(
                SelectionMenuRow(
                    label = stringResource(R.string.album_delete_empty),
                    icon = Icons.Filled.DeleteSweep,
                    onClick = { onDone { actions.onDeleteEmpty(album) } },
                ),
            )
        }
    }
}

/**
 * Hide, unhide and exclude for a multi-folder selection.
 *
 * One folder already gets these from [singleAlbumRows]. The recycle bin is a system
 * folder and is left out; if it was the only remaining path, the rows are omitted.
 * Unhide only carries the directly hidden paths: the stored set is the only thing
 * [MediaChange.Unhide] removes, and an ancestor path stays untouched.
 */
@Composable
internal fun multiAlbumRows(
    albums: List<PresentedAlbum>,
    recycleRoot: String?,
    hiddenPaths: Set<String> = emptySet(),
    onHide: (List<String>) -> Unit,
    onUnhide: (List<String>) -> Unit,
    onExclude: (List<String>) -> Unit,
    onDone: (followUp: () -> Unit) -> Unit,
): List<SelectionMenuRow> {
    if (albums.size < 2) return emptyList()
    val paths = albums.map { it.path }.filter { recycleRoot == null || it != recycleRoot }
    if (paths.isEmpty()) return emptyList()
    val split = splitHiddenSelectedFolders(paths, hiddenPaths)
    return buildList {
        if (split.other.isNotEmpty()) {
            add(
                SelectionMenuRow(
                    label = stringResource(R.string.album_hide),
                    icon = Icons.Filled.VisibilityOff,
                    onClick = { onDone { onHide(paths) } },
                ),
            )
        }
        if (split.directlyHidden.isNotEmpty()) {
            add(
                SelectionMenuRow(
                    label = stringResource(R.string.action_unhide),
                    icon = Icons.Filled.Visibility,
                    onClick = { onDone { onUnhide(split.directlyHidden) } },
                ),
            )
        }
        add(
            SelectionMenuRow(
                label = stringResource(R.string.album_exclude),
                icon = Icons.Filled.Block,
                onClick = { onDone { onExclude(paths) } },
            ),
        )
    }
}
