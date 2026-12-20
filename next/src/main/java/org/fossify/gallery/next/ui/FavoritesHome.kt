package org.fossify.gallery.next.ui

import android.content.res.Configuration
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animate
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.PresentedAlbum
import org.fossify.gallery.next.browse.ResolvedFavorites
import org.fossify.gallery.next.browse.SelectionState
import org.fossify.gallery.next.browse.columnsForPinch
import org.fossify.gallery.next.browse.presentFavoriteFolders
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.userdata.ContentViewPrefs
import org.fossify.gallery.next.userdata.FavoriteFolderPrefs
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

@Composable
fun FavoritesHome(
    pageActive: Boolean = true,
    albums: List<PresentedAlbum> = emptyList(),
    folderPrefs: FavoriteFolderPrefs = FavoriteFolderPrefs(),
    onSetFolderLayout: (AlbumLayout) -> Unit = {},
    onSetFolderColumnsPortrait: (Int) -> Unit = {},
    onSetFolderColumnsLandscape: (Int) -> Unit = {},
    resolved: ResolvedFavorites,
    browse: ContentBrowseResult,
    prefs: ContentViewPrefs,
    selection: SelectionState,
    onApplyPaint: (added: Set<String>, removed: Set<String>) -> Unit = { _, _ -> },
    scanning: Boolean,
    onRefresh: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenFolder: (Folder) -> Unit,
    onShare: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onDeletePermanent: (List<String>) -> Unit = {},
    onHide: (List<String>) -> Unit,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (List<String>) -> Unit = {},
    onRemoveUnavailableFiles: (List<String>) -> Unit = {},
    onRemoveUnavailableFolders: (List<String>) -> Unit = {},
    onIgnoreUnavailable: (List<String>) -> Unit = {},
    contentLayoutReady: Boolean = true,
    arranging: Boolean = false,
    /** True while favorite folders are re-resolved over the current list. */
    foldersArranging: Boolean = false,
    sourcesReady: Boolean = true,
    nameQuery: String = "",
    onNameQueryChange: (String) -> Unit = {},
    cellBounds: CellBoundsStore? = null,
    hiddenItemId: String? = null,
    closingItemId: String? = null,
    contentActions: ContentGridActions,
    /** Non-null when favorites is the leftmost slot. The gear sits with the grid actions. */
    onOpenSettings: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var savedPage by rememberSaveable { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(initialPage = savedPage.coerceIn(0, 1)) { 2 }
    var fileSearchActive by remember { mutableStateOf(false) }
    var pendingFileRemoval by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { savedPage = it }
    }
    val viewToggle: @Composable () -> Unit = {
        FavoritesViewToggle(
            showingFolders = pagerState.currentPage != 0,
            pagerState = pagerState,
            onShowFiles = { scope.launch { pagerState.animateScrollToPage(0) } },
            onShowFolders = { scope.launch { pagerState.animateScrollToPage(1) } },
        )
    }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 0,
        userScrollEnabled = pageActive && !selection.selecting && !fileSearchActive,
    ) { page ->
        if (page == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .holdFavoritesPagerPage(),
                ) {
                    ContentGridScreen(
                        folderKey = "__favorites__",
                        title = stringResource(R.string.nav_favorites),
                        titleContent = viewToggle,
                        browse = browse,
                        prefs = prefs,
                        selection = selection,
                        scanning = scanning,
                        onRefresh = onRefresh,
                        onToggleSelect = onToggleSelect,
                        onEnterSelect = onEnterSelect,
                        onClearSelection = onClearSelection,
                        onApplyPaint = onApplyPaint,
                        onSetSort = contentActions.onSetSort,
                        onReshuffleRandom = contentActions.onReshuffleRandom,
                        onSetGroup = contentActions.onSetGroup,
                        onToggleShowCount = contentActions.onToggleShowCount,
                        onToggleShowFileName = contentActions.onToggleShowFileName,
                        onSetLayout = contentActions.onSetLayout,
                        onToggleFilter = contentActions.onToggleFilter,
                        onSetColumnsPortrait = contentActions.onSetColumnsPortrait,
                        onSetColumnsLandscape = contentActions.onSetColumnsLandscape,
                        onOpenItem = onOpenItem,
                        onShare = onShare,
                        onDelete = onDelete,
                        onDeletePermanent = onDeletePermanent,
                        onHide = onHide,
                        onOpenWith = contentActions.onOpenWith,
                        onSetAs = contentActions.onSetAs,
                        onCopyClipboard = contentActions.onCopyClipboard,
                        onPrint = contentActions.onPrint,
                        onShortcut = contentActions.onShortcut,
                        onRestore = contentActions.onRestore,
                        onEmptyRecycle = contentActions.onEmptyRecycle,
                        onCopyTo = contentActions.onCopyTo,
                        onMoveTo = contentActions.onMoveTo,
                        onRename = contentActions.onRename,
                        onRotate = contentActions.onRotate,
                        onResize = contentActions.onResize,
                        onFixTakenAt = contentActions.onFixTakenAt,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = onToggleFavorite,
                        belowBar = {
                            UnavailableFilesNotice(
                                paths = resolved.unavailableFiles,
                                onIgnore = { path -> onIgnoreUnavailable(listOf(path)) },
                                onUnfavorite = { path -> pendingFileRemoval = listOf(path) },
                                onUnfavoriteAll = {
                                    pendingFileRemoval = resolved.unavailableFiles.toList()
                                },
                            )
                        },
                        suppressEmpty = resolved.unavailableFiles.isNotEmpty() && nameQuery.isBlank(),
                        localSearch = true,
                        nameQuery = nameQuery,
                        onNameQueryChange = onNameQueryChange,
                        localSearchHint = stringResource(R.string.favorites_search_hint),
                        pageActive = pageActive,
                        layoutReady = contentLayoutReady,
                        arranging = arranging,
                        cellBounds = cellBounds,
                        hiddenItemId = hiddenItemId,
                        closingItemId = closingItemId,
                        onOpenSettings = onOpenSettings,
                        chromeModifier = Modifier.pinToPager(pagerState, page = 0),
                        onFileSearchActive = { fileSearchActive = it },
                    )
                }
        } else {
            FavoriteFoldersPage(
                albums = presentFavoriteFolders(resolved.folders, albums),
                unavailable = resolved.unavailableFolders,
                prefs = folderPrefs,
                onSetLayout = onSetFolderLayout,
                onSetColumnsPortrait = onSetFolderColumnsPortrait,
                onSetColumnsLandscape = onSetFolderColumnsLandscape,
                scanning = foldersArranging,
                sourcesReady = sourcesReady,
                onRefresh = onRefresh,
                onOpenFolder = onOpenFolder,
                onRemoveUnavailableFolders = onRemoveUnavailableFolders,
                onIgnoreUnavailable = onIgnoreUnavailable,
                onOpenSettings = onOpenSettings,
                viewToggle = viewToggle,
                chromeModifier = Modifier.pinToPager(pagerState, page = 1),
            )
        }
    }
    val pendingFiles = pendingFileRemoval
    if (pendingFiles != null) {
        UnavailableRemovalDialog(
            message = unavailableFileRemovalMessage(pendingFiles),
            onDismiss = { pendingFileRemoval = null },
            onConfirm = {
                pendingFileRemoval = null
                onRemoveUnavailableFiles(pendingFiles)
            },
        )
    }
}

/** Square icon buttons, the same 40dp as the other toolbar buttons. */
private val FavoritesViewToggleExtent = 40.dp

/**
 * Connected button group for favorite photos and favorite albums.
 * One side stays selected. The outer corners are fully round.
 */
@Composable
private fun FavoritesViewToggle(
    showingFolders: Boolean,
    pagerState: PagerState,
    onShowFiles: () -> Unit,
    onShowFolders: () -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // MD2 icon tabs: 48dp targets, one 2dp indicator that follows the pager's current
        // page + offset fraction (TiebaLite ClassicPageTabs), so swiping drags the bar.
        val colors = M2MaterialTheme.colors
        val roles = LocalM2Roles.current
        val activeColor = roles.accentText
        val inactiveColor = colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
        val pageFraction = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
            .coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .height(56.dp)
                .width(M2Tokens.TouchTarget * 2),
        ) {
            Row(
                modifier = Modifier
                    .height(56.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FavoritesM2Tab(
                    selected = !showingFolders,
                    icon = if (showingFolders) Icons.Outlined.Photo else Icons.Filled.Photo,
                    description = stringResource(R.string.favorites_files),
                    activeColor = activeColor,
                    inactiveColor = inactiveColor,
                    onClick = onShowFiles,
                )
                FavoritesM2Tab(
                    selected = showingFolders,
                    icon = if (showingFolders) Icons.Filled.PhotoAlbum else Icons.Outlined.PhotoAlbum,
                    description = stringResource(R.string.favorites_folders),
                    activeColor = activeColor,
                    inactiveColor = inactiveColor,
                    onClick = onShowFolders,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset {
                        IntOffset(
                            (pageFraction * M2Tokens.TouchTarget.toPx()).roundToInt(),
                            0,
                        )
                    }
                    .width(M2Tokens.TouchTarget)
                    .height(2.dp)
                    .background(activeColor),
            )
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent tabs: text labels (icons only when the title slot is wide enough), brand ink
        // on the active tab and a 24x2dp brand underline, matching the Fluent preview tabs.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .selectableGroup(),
            contentAlignment = Alignment.CenterStart,
        ) {
            val showIcons = favoritesTabShowsIcons(maxWidth, LocalDensity.current.fontScale)
            Row(
                modifier = Modifier.height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FavoritesFluentTab(
                    selected = !showingFolders,
                    icon = if (showingFolders) Icons.Outlined.Photo else Icons.Filled.Photo,
                    label = stringResource(R.string.favorites_files),
                    showIcon = showIcons,
                    onClick = onShowFiles,
                )
                FavoritesFluentTab(
                    selected = showingFolders,
                    icon = if (showingFolders) Icons.Filled.PhotoAlbum else Icons.Outlined.PhotoAlbum,
                    label = stringResource(R.string.favorites_folders),
                    showIcon = showIcons,
                    onClick = onShowFolders,
                )
            }
        }
        return
    }
    Row(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(appConnectedButtonSpacing()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FavoritesViewToggleButton(
            checked = !showingFolders,
            onSelect = onShowFiles,
            position = ConnectedButtonPosition.Leading,
            icon = if (showingFolders) Icons.Outlined.Photo else Icons.Filled.Photo,
            description = stringResource(R.string.favorites_files),
        )
        FavoritesViewToggleButton(
            checked = showingFolders,
            onSelect = onShowFolders,
            position = ConnectedButtonPosition.Trailing,
            icon = if (showingFolders) Icons.Filled.PhotoAlbum else Icons.Outlined.PhotoAlbum,
            description = stringResource(R.string.favorites_folders),
        )
    }
}

/** Fluent favourites tabs keep labels first; icons only join when the slot is wide and type is normal. */
internal fun favoritesTabShowsIcons(maxWidth: Dp, fontScale: Float): Boolean =
    maxWidth >= 260.dp && fontScale < FluentTokens.LargeFontScale

@Composable
private fun FavoritesFluentTab(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    showIcon: Boolean,
    onClick: () -> Unit,
) {
    val roles = LocalFluentRoles.current
    val contentColor = if (selected) roles.accentText else roles.onTopBarSecondary
    Column(
        modifier = Modifier
            .height(48.dp)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showIcon) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .width(24.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) roles.accentFill else Color.Transparent),
        )
    }
}

@Composable
private fun FavoritesM2Tab(
    selected: Boolean,
    icon: ImageVector,
    description: String,
    activeColor: Color,
    inactiveColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(M2Tokens.TouchTarget)
            .fillMaxHeight()
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (selected) activeColor else inactiveColor,
            modifier = Modifier
                .align(Alignment.Center)
                .size(24.dp),
        )
    }
}

@Composable
private fun FavoritesViewToggleButton(
    checked: Boolean,
    onSelect: () -> Unit,
    position: ConnectedButtonPosition,
    icon: ImageVector,
    description: String,
) {
    AppToggleButton(
        checked = checked,
        onCheckedChange = { if (it) onSelect() },
        modifier = Modifier
            .size(FavoritesViewToggleExtent)
            .semantics { role = Role.RadioButton },
        position = position,
        elevation = null,
        contentPadding = PaddingValues(0.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoritesFolderBar(
    onOpenSettings: (() -> Unit)?,
    viewToggle: @Composable () -> Unit,
    layout: AlbumLayout,
    onSetLayout: (AlbumLayout) -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayOptionsOpen by remember { mutableStateOf(false) }
    AppTopBar(
        modifier = modifier,
        windowInsets = WindowInsets(0, 0, 0, 0),
        title = { viewToggle() },
        actions = {
            if (onOpenSettings != null) {
                ToolIconButton(
                    icon = Icons.Filled.Settings,
                    description = stringResource(R.string.settings_open),
                    onClick = onOpenSettings,
                )
            }
            ToolIconButton(
                icon = Icons.Filled.MoreVert,
                description = stringResource(R.string.selection_more),
                onClick = { displayOptionsOpen = true },
            )
        },
    )
    if (displayOptionsOpen) {
        ContentDisplayDialog(
            layout = layout,
            onSetLayout = onSetLayout,
            onDismissRequest = { displayOptionsOpen = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun FavoriteFoldersPage(
    albums: List<PresentedAlbum>,
    unavailable: List<String>,
    prefs: FavoriteFolderPrefs,
    onSetLayout: (AlbumLayout) -> Unit,
    onSetColumnsPortrait: (Int) -> Unit,
    onSetColumnsLandscape: (Int) -> Unit,
    scanning: Boolean,
    sourcesReady: Boolean,
    onRefresh: () -> Unit,
    onOpenFolder: (Folder) -> Unit,
    onRemoveUnavailableFolders: (List<String>) -> Unit,
    onIgnoreUnavailable: (List<String>) -> Unit,
    onOpenSettings: (() -> Unit)?,
    viewToggle: @Composable () -> Unit,
    chromeModifier: Modifier,
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) prefs.columnsLandscape else prefs.columnsPortrait
    val scope = rememberCoroutineScope()
    val pinchSettle = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    var pinchScale by remember { mutableFloatStateOf(1f) }
    val navInset = floatingNavBottomInset()
    val pull = rememberPullRefresh(onRefresh)
    val gridState = rememberEphemeralLazyGridState(placeKey = "favorites#folders#grid")
    val listState = rememberEphemeralLazyListState(placeKey = "favorites#folders#list")
    var pendingRemoval by remember { mutableStateOf<List<String>?>(null) }
    val askRemove: (String) -> Unit = { pendingRemoval = listOf(it) }
    val askRemoveAll = { pendingRemoval = unavailable.toList() }
    Column(modifier = Modifier.fillMaxSize()) {
        FavoritesFolderBar(
            onOpenSettings = onOpenSettings,
            viewToggle = viewToggle,
            layout = prefs.layout,
            onSetLayout = onSetLayout,
            modifier = chromeModifier,
        )
        LibraryScanBar(
            active = sourcesReady && scanning,
            yield = pull.showing,
        )
        AppPullToRefreshBox(
            isRefreshing = pull.showing,
            onRefresh = pull.onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LibraryLoadGate(ready = sourcesReady) {
                if (albums.isEmpty() && unavailable.isEmpty()) {
                    Text(
                        text = stringResource(R.string.favorites_empty_folders),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    Crossfade(
                        targetState = prefs.layout,
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                        label = "favorite-folder-layout",
                    ) { layout ->
                        if (layout == AlbumLayout.List) {
                            FavoriteFolderList(
                                albums = albums,
                                unavailable = unavailable,
                                navInset = navInset,
                                listState = listState,
                                onOpenFolder = onOpenFolder,
                                onRemoveUnavailable = askRemove,
                                onIgnoreUnavailable = { path -> onIgnoreUnavailable(listOf(path)) },
                                onRemoveAllUnavailable = askRemoveAll,
                            )
                        } else {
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
                                                            scope.launch {
                                                                try {
                                                                    animate(
                                                                        initialValue = from,
                                                                        targetValue = 1f,
                                                                        animationSpec = pinchSettle,
                                                                    ) { value, _ ->
                                                                        pinchScale = value
                                                                    }
                                                                    pinchScale = 1f
                                                                } catch (cancelled: CancellationException) {
                                                                    throw cancelled
                                                                } catch (_: Throwable) {
                                                                    pinchScale = 1f
                                                                }
                                                            }
                                                        }
                                                    }
                                                    break
                                                }
                                            }
                                        }
                                    },
                            ) {
                                FavoriteFolderGrid(
                                    albums = albums,
                                    unavailable = unavailable,
                                    columns = columns,
                                    navInset = navInset,
                                    gridState = gridState,
                                    pinchScale = pinchScale,
                                    onOpenFolder = onOpenFolder,
                                    onRemoveUnavailable = askRemove,
                                    onIgnoreUnavailable = { path -> onIgnoreUnavailable(listOf(path)) },
                                    onRemoveAllUnavailable = askRemoveAll,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    val pending = pendingRemoval
    if (pending != null) {
        UnavailableFolderRemovalDialog(
            paths = pending,
            onDismiss = { pendingRemoval = null },
            onConfirm = {
                pendingRemoval = null
                onRemoveUnavailableFolders(pending)
            },
        )
    }
}

@Composable
private fun FavoriteFolderList(
    albums: List<PresentedAlbum>,
    unavailable: List<String>,
    navInset: androidx.compose.ui.unit.Dp,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onOpenFolder: (Folder) -> Unit,
    onRemoveUnavailable: (String) -> Unit,
    onIgnoreUnavailable: (String) -> Unit,
    onRemoveAllUnavailable: () -> Unit,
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
                selected = false,
                selecting = false,
                onClick = { onOpenFolder(album.asFolder()) },
                onLongClick = {},
            )
        }
        favoriteFolderMissing(
            unavailable = unavailable,
            onRemove = onRemoveUnavailable,
            onIgnore = onIgnoreUnavailable,
            onRemoveAll = onRemoveAllUnavailable,
        )
    }
}

@Composable
private fun FavoriteFolderGrid(
    albums: List<PresentedAlbum>,
    unavailable: List<String>,
    columns: Int,
    navInset: androidx.compose.ui.unit.Dp,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    pinchScale: Float,
    onOpenFolder: (Folder) -> Unit,
    onRemoveUnavailable: (String) -> Unit,
    onIgnoreUnavailable: (String) -> Unit,
    onRemoveAllUnavailable: () -> Unit,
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
                selected = false,
                selecting = false,
                painted = false,
                onClick = { onOpenFolder(album.asFolder()) },
                onLongClick = {},
            )
        }
        if (unavailable.isNotEmpty()) {
            item(key = "missing-header", span = { GridItemSpan(maxLineSpan) }) {
                UnavailableFoldersHeader(
                    count = unavailable.size,
                    onRemoveAll = onRemoveAllUnavailable,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            items(
                items = unavailable,
                key = { "missing:$it" },
                span = { GridItemSpan(maxLineSpan) },
            ) { path ->
                UnavailableFolderRow(
                    path = path,
                    onIgnore = { onIgnoreUnavailable(path) },
                    onRemove = { onRemoveUnavailable(path) },
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

private fun LazyListScope.favoriteFolderMissing(
    unavailable: List<String>,
    onRemove: (String) -> Unit,
    onIgnore: (String) -> Unit,
    onRemoveAll: () -> Unit,
) {
    if (unavailable.isEmpty()) return
    item(key = "missing-header") {
        UnavailableFoldersHeader(
            count = unavailable.size,
            onRemoveAll = onRemoveAll,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    items(unavailable, key = { "missing:$it" }) { path ->
        UnavailableFolderRow(
            path = path,
            onIgnore = { onIgnore(path) },
            onRemove = { onRemove(path) },
        )
    }
}

@Composable
private fun UnavailableFoldersHeader(
    count: Int,
    onRemoveAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.source_unavailable),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (count >= 2) {
            AppTextButton(onClick = onRemoveAll) {
                Text(text = stringResource(R.string.favorites_remove_unavailable_all))
            }
        }
    }
}

@Composable
private fun UnavailableFilesNotice(
    paths: List<String>,
    onIgnore: (String) -> Unit,
    onUnfavorite: (String) -> Unit,
    onUnfavoriteAll: () -> Unit,
) {
    if (paths.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        UnavailableFoldersHeader(
            count = paths.size,
            onRemoveAll = onUnfavoriteAll,
        )
        paths.forEach { path ->
            UnavailableSourceRow(
                title = unavailableFolderName(path),
                path = path,
                onIgnore = { onIgnore(path) },
                onUnfavorite = { onUnfavorite(path) },
            )
        }
    }
}

@Composable
private fun UnavailableFolderRow(
    path: String,
    onIgnore: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UnavailableSourceRow(
        title = unavailableFolderName(path),
        path = path,
        onIgnore = onIgnore,
        onUnfavorite = onRemove,
        modifier = modifier,
    )
}

@Composable
private fun UnavailableSourceRow(
    title: String,
    path: String,
    onIgnore: () -> Unit,
    onUnfavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = path,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
            )
        }
        ToolIconButton(
            icon = Icons.Outlined.VisibilityOff,
            description = stringResource(R.string.action_ignore_unavailable),
            onClick = onIgnore,
        )
        ToolIconButton(
            icon = Icons.Filled.Favorite,
            description = stringResource(R.string.action_unfavorite),
            onClick = onUnfavorite,
            tint = MaterialTheme.colorScheme.tertiary,
        )
    }
}

@Composable
private fun unavailableFileRemovalMessage(paths: List<String>): String {
    return if (paths.size == 1) {
        stringResource(
            R.string.favorites_remove_unavailable_file_one,
            unavailableFolderName(paths[0]),
        )
    } else {
        stringResource(R.string.favorites_remove_unavailable_file_many, paths.size)
    }
}

@Composable
private fun UnavailableFolderRemovalDialog(
    paths: List<String>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val message = if (paths.size == 1) {
        stringResource(
            R.string.favorites_remove_unavailable_one,
            unavailableFolderName(paths[0]),
        )
    } else {
        stringResource(R.string.favorites_remove_unavailable_many, paths.size)
    }
    UnavailableRemovalDialog(message = message, onDismiss = onDismiss, onConfirm = onConfirm)
}

@Composable
private fun UnavailableRemovalDialog(
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.action_unfavorite)) },
        text = { Text(text = message) },
        confirmButton = {
            AppDialogButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            AppDialogButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.album_cancel))
            }
        },
    )
}

private fun unavailableFolderName(path: String): String {
    val name = path.substringAfterLast('/')
    return name.ifEmpty { path }
}

private fun PresentedAlbum.asFolder(): Folder = Folder(
    path = path,
    name = name,
    count = count,
    coverPath = coverPath,
    modifiedAt = modifiedAt,
)

/**
 * Keeps the current page's bar in place while the pager moves the page underneath it.
 * The other page's bar is not drawn, so the two bars do not cross.
 */
private fun Modifier.pinToPager(pagerState: PagerState, page: Int): Modifier = graphicsLayer {
    val pageSize = pagerState.layoutInfo.pageSize.toFloat()
    if (pageSize <= 0f) return@graphicsLayer
    val active = page == pagerState.currentPage
    alpha = if (active) 1f else 0f
    if (!active) return@graphicsLayer
    translationX = (page - pagerState.currentPage - pagerState.currentPageOffsetFraction) * pageSize
}

/**
 * The file search field is inside this page of the pager. Focus asks ancestors to
 * bring it on screen, and that scroll lands on the albums page before the search
 * bar is the one showing. Swallow the request here so the pager stays put.
 */
private fun Modifier.holdFavoritesPagerPage(): Modifier = this then HoldFavoritesPagerPageElement

private object HoldFavoritesPagerPageElement : ModifierNodeElement<HoldFavoritesPagerPageNode>() {
    override fun create(): HoldFavoritesPagerPageNode = HoldFavoritesPagerPageNode()
    override fun update(node: HoldFavoritesPagerPageNode) = Unit
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 0
}

private class HoldFavoritesPagerPageNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> Rect?,
    ) = Unit
}

data class ContentGridActions(
    val onSetSort: (org.fossify.gallery.next.browse.ContentSortMode, Boolean) -> Unit = { _, _ -> },
    val onReshuffleRandom: () -> Unit = {},
    val onSetGroup: (org.fossify.gallery.next.browse.ContentGroupGranularity) -> Unit = {},
    val onToggleShowCount: () -> Unit = {},
    val onToggleShowFileName: () -> Unit = {},
    val onSetLayout: (org.fossify.gallery.next.browse.AlbumLayout) -> Unit = {},
    val onToggleFilter: (org.fossify.gallery.next.index.MediaKind) -> Unit = {},
    val onSetColumnsPortrait: (Int) -> Unit = {},
    val onSetColumnsLandscape: (Int) -> Unit = {},
    val onOpenWith: (String) -> Unit = {},
    val onSetAs: (String) -> Unit = {},
    val onCopyClipboard: (String) -> Unit = {},
    val onPrint: (String) -> Unit = {},
    val onShortcut: (String) -> Unit = {},
    val onRestore: (List<String>) -> Unit = {},
    val onEmptyRecycle: () -> Unit = {},
    /** Opens the picker; the destination comes back through the host, not from this screen. */
    val onCopyTo: (List<String>) -> Unit = {},
    val onMoveTo: (List<String>) -> Unit = {},
    val onRename: (String, String) -> Unit = { _, _ -> },
    val onRotate: (List<String>) -> Unit = {},
    val onResize: (List<String>, Int, Int) -> Unit = { _, _, _ -> },
    val onFixTakenAt: (List<String>, Long, Boolean) -> Unit = { _, _, _ -> },
)
