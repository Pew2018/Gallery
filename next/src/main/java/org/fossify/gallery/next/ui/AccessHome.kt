package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.ShellInfo
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ContentGroupGranularity
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.PresentedAlbum
import org.fossify.gallery.next.browse.ResolvedFavorites
import org.fossify.gallery.next.browse.ResolvedPhotoConfig
import org.fossify.gallery.next.browse.SearchCorpus
import org.fossify.gallery.next.browse.SearchUiState
import org.fossify.gallery.next.browse.SelectionState
import org.fossify.gallery.next.browse.groupSelectionTarget
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.AlbumHomePrefs
import org.fossify.gallery.next.userdata.ContentViewPrefs
import org.fossify.gallery.next.userdata.FavoriteFolderPrefs
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoConfigDraft
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

@Composable
fun AccessHome(
    access: AccessSnapshot,
    destination: GalleryDestination,
    /** False on a page kept underneath the one the user is looking at. */
    pageActive: Boolean = true,
    albums: List<PresentedAlbum>,
    albumPrefs: AlbumHomePrefs,
    favoriteFolderPrefs: FavoriteFolderPrefs = FavoriteFolderPrefs(),
    onSetFavoriteFolderLayout: (AlbumLayout) -> Unit = {},
    onSetFavoriteFolderColumnsPortrait: (Int) -> Unit = {},
    onSetFavoriteFolderColumnsLandscape: (Int) -> Unit = {},
    contentPrefs: ContentViewPrefs,
    contentBrowse: ContentBrowseResult,
    selection: SelectionState,
    scanning: Boolean,
    sdkInt: Int,
    showDenial: Boolean,
    allFilesSettingsUnavailable: Boolean,
    appSettingsUnavailable: Boolean,
    recycleRoot: String? = null,
    onRequestMedia: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefresh: () -> Unit,
    onTogglePin: (PresentedAlbum) -> Unit,
    onMoveCustom: (PresentedAlbum, Int) -> Unit,
    onSetAlbumLayout: (AlbumLayout) -> Unit,
    onSetAlbumSort: (AlbumSortMode, Boolean) -> Unit,
    onReshuffleAlbumRandom: () -> Unit,
    onSetColumnsPortrait: (Int) -> Unit,
    onSetColumnsLandscape: (Int) -> Unit,
    onOpenFolder: (PresentedAlbum) -> Unit,
    onNavigateAlbums: () -> Unit,
    onNavigateAll: () -> Unit,
    onNavigateUp: () -> Unit = {},
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onFolderSelectionAction: (ContentShortcutAction, List<String>) -> Unit = { _, _ -> },
    /** Opens the folder picker on "new folder", which is the only place that creates one. */
    onApplyPaint: (added: Set<String>, removed: Set<String>) -> Unit = { _, _ -> },
    onSetContentSort: (ContentSortMode, Boolean) -> Unit,
    onReshuffleContentRandom: () -> Unit,
    onSetContentGroup: (ContentGroupGranularity) -> Unit,
    onToggleShowCount: () -> Unit = {},
    onToggleShowFileName: () -> Unit,
    onSetContentLayout: (AlbumLayout) -> Unit,
    onToggleFilter: (MediaKind) -> Unit,
    onSetContentColumnsPortrait: (Int) -> Unit,
    onSetContentColumnsLandscape: (Int) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    hiddenPaths: Set<String> = emptySet(),
    onHideAlbum: (PresentedAlbum) -> Unit = {},
    onUnhideAlbum: (PresentedAlbum) -> Unit = {},
    onExcludeAlbum: (PresentedAlbum) -> Unit = {},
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
    onHideItems: (List<String>) -> Unit = {},
    onNavigateFavorites: () -> Unit = {},
    onNavigatePhotos: () -> Unit = {},
    onToggleFavoriteFolder: (PresentedAlbum) -> Unit = {},
    onToggleFavoriteFiles: (List<String>) -> Unit = {},
    onRemoveUnavailableFiles: (List<String>) -> Unit = {},
    onRemoveUnavailableFolders: (List<String>) -> Unit = {},
    onIgnoreUnavailable: (List<String>) -> Unit = {},
    isFolderFavorite: (String) -> Boolean = { false },
    favoriteFileIds: Set<String> = emptySet(),
    resolvedFavorites: ResolvedFavorites = ResolvedFavorites(
        files = emptyList(),
        unavailableFiles = emptyList(),
        folders = emptyList(),
        unavailableFolders = emptyList(),
    ),
    photoConfigs: List<PhotoConfig> = emptyList(),
    resolvedPhotoById: Map<String, ResolvedPhotoConfig> = emptyMap(),
    folders: List<Folder> = emptyList(),
    onOpenFavoriteFolder: (Folder) -> Unit = {},
    onOpenPhotoConfig: (PhotoConfig) -> Unit = {},
    onEditPhotoConfig: (PhotoConfig?) -> Unit = {},
    onDeletePhotoConfig: (String) -> Unit = {},
    onSavePhotoConfig: (PhotoConfigDraft) -> Unit = {},
    onCancelPhotoEdit: () -> Unit = {},
    onShowPhotoConfigs: () -> Unit = {},
    /** True when the config list is its own activity, so the toolbar shows an up arrow. */
    photoListShowUp: Boolean = false,
    searchState: SearchUiState = SearchUiState(),
    onSearchStateChange: (SearchUiState) -> Unit = {},
    searchCorpus: SearchCorpus = SearchCorpus(),
    searchRecent: List<String> = emptyList(),
    onSearchRecord: (String) -> Unit = {},
    onSearchClearRecent: () -> Unit = {},
    onSearchOpenItem: (MediaItem, List<MediaItem>) -> Unit = { _, _ -> },
    localNameQuery: String = "",
    onLocalNameQueryChange: (String) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onCloseSearch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    selectionHint: String? = null,
    /** When false, host owns the bottom bar (e.g. outside predictive-dismiss transform). */
    showBottomBar: Boolean = true,
    /** False until this destination's saved column count has loaded. */
    contentLayoutReady: Boolean = true,
    /** True while a new content order is applied over the current grid. */
    contentArranging: Boolean = false,
    /** True while a new album order is applied over the current list. */
    albumsArranging: Boolean = false,
    /** True while favorite folders are re-resolved over the current list. */
    favoritesArranging: Boolean = false,
    /** True while photo-config sources are re-resolved over the current list. */
    photoArranging: Boolean = false,
    /** False until favorite files and folders have been resolved once. */
    favoritesReady: Boolean = true,
    /** False until photo-config sources have been resolved once. */
    photoConfigsReady: Boolean = true,
    /** False until the media index has published (hydrate or first scan). */
    indexReady: Boolean = true,
    cellBounds: CellBoundsStore? = null,
    hiddenItemId: String? = null,
    /** Photo whose cell shows its own placeholder for the whole close flight. */
    closingItemId: String? = null,
) {
    when (access.level) {
        AccessLevel.None, AccessLevel.Partial -> AccessExplanation(
            level = access.level,
            sdkInt = sdkInt,
            showDenial = showDenial,
            allFilesSettingsUnavailable = allFilesSettingsUnavailable,
            appSettingsUnavailable = appSettingsUnavailable,
            onRequestMedia = onRequestMedia,
            onOpenAllFilesSettings = onOpenAllFilesSettings,
            onOpenAppSettings = onOpenAppSettings,
        )
        AccessLevel.Media, AccessLevel.AllFiles -> {
            val homeContent: @Composable (Modifier) -> Unit = { contentModifier ->
                // The gear belongs to whichever slot is visually first. The config list
                // activity is not that page; the browsed grid is.
                val showSettings = destination.isLeftmostTab(albumPrefs.navSlots) &&
                    !(photoListShowUp && destination == GalleryDestination.Photos)
                val openSettings = if (showSettings) onOpenSettings else null
                Column(modifier = contentModifier) {
                    if (selectionHint != null) {
                        Text(
                            text = selectionHint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    when (destination) {
                        GalleryDestination.Albums -> FolderListHome(
                            albums = albums,
                            prefs = albumPrefs,
                            scanning = scanning,
                            indexReady = indexReady,
                            offerAllFiles = access.level == AccessLevel.Media && sdkInt >= 30,
                            allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                            onRefresh = onRefresh,
                            onOpenAllFilesSettings = onOpenAllFilesSettings,
                            onTogglePin = onTogglePin,
                            onMoveCustom = onMoveCustom,
                            onSetLayout = onSetAlbumLayout,
                            onSetSort = onSetAlbumSort,
                            onReshuffleRandom = onReshuffleAlbumRandom,
                            onSetColumnsPortrait = onSetColumnsPortrait,
                            onSetColumnsLandscape = onSetColumnsLandscape,
                            onOpenFolder = onOpenFolder,
                            hiddenPaths = hiddenPaths,
                            recycleRoot = recycleRoot,
                            onHideAlbum = onHideAlbum,
                            onUnhideAlbum = onUnhideAlbum,
                            onExcludeAlbum = onExcludeAlbum,
                            onHideAlbums = onHideAlbums,
                            onUnhideAlbums = onUnhideAlbums,
                            onExcludeAlbums = onExcludeAlbums,
                            onDeleteAlbum = onDeleteAlbum,
                            onDeleteEmptyFolder = onDeleteEmptyFolder,
                            onCopyAlbum = onCopyAlbum,
                            onMoveAlbum = onMoveAlbum,
                            folderProperties = folderProperties,
                            isFolderFavorite = isFolderFavorite,
                            onToggleFavoriteFolder = onToggleFavoriteFolder,
                            onOpenSettings = onOpenSettings,
                            showSettings = showSettings,
                            arranging = albumsArranging,
                            selection = selection,
                            onToggleSelect = onToggleSelect,
                            onEnterSelect = onEnterSelect,
                            onClearSelection = onClearSelection,
                            onSelectionAction = onFolderSelectionAction,
                            onApplyPaint = onApplyPaint,
                        )
                        GalleryDestination.Favorites -> FavoritesHome(
                            pageActive = pageActive,
                            albums = albums,
                            folderPrefs = favoriteFolderPrefs,
                            onSetFolderLayout = onSetFavoriteFolderLayout,
                            onSetFolderColumnsPortrait = onSetFavoriteFolderColumnsPortrait,
                            onSetFolderColumnsLandscape = onSetFavoriteFolderColumnsLandscape,
                            resolved = resolvedFavorites,
                            browse = contentBrowse,
                            prefs = contentPrefs,
                            selection = selection,
                            scanning = scanning,
                            onRefresh = onRefresh,
                            onToggleSelect = onToggleSelect,
                            onEnterSelect = onEnterSelect,
                            onClearSelection = onClearSelection,
                            onOpenItem = onOpenItem,
                            onOpenFolder = onOpenFavoriteFolder,
                            onShare = onShare,
                            onDelete = onDelete,
                            onDeletePermanent = onDeletePermanent,
                            onHide = onHideItems,
                            favoriteIds = favoriteFileIds,
                            onToggleFavorite = onToggleFavoriteFiles,
                            onRemoveUnavailableFiles = onRemoveUnavailableFiles,
                            onRemoveUnavailableFolders = onRemoveUnavailableFolders,
                            onIgnoreUnavailable = onIgnoreUnavailable,
                            contentLayoutReady = contentLayoutReady,
                            arranging = contentArranging,
                            foldersArranging = favoritesArranging,
                            sourcesReady = favoritesReady,
                            nameQuery = localNameQuery,
                            onNameQueryChange = onLocalNameQueryChange,
                            cellBounds = cellBounds,
                            hiddenItemId = hiddenItemId,
                            closingItemId = closingItemId,
                            onOpenSettings = openSettings,
                            contentActions = ContentGridActions(
                                onSetSort = onSetContentSort,
                                onReshuffleRandom = onReshuffleContentRandom,
                                onSetGroup = onSetContentGroup,
                                onToggleShowCount = onToggleShowCount,
                                onToggleShowFileName = onToggleShowFileName,
                                onSetLayout = onSetContentLayout,
                                onToggleFilter = onToggleFilter,
                                onSetColumnsPortrait = onSetContentColumnsPortrait,
                                onSetColumnsLandscape = onSetContentColumnsLandscape,
                                onOpenWith = onOpenWith,
                                onSetAs = onSetAs,
                                onCopyClipboard = onCopyClipboard,
                                onPrint = onPrint,
                                onShortcut = onShortcut,
                                onRestore = onRestore,
                                onEmptyRecycle = onEmptyRecycle,
                                onCopyTo = onCopyTo,
                                onMoveTo = onMoveTo,
                                onRename = onRename,
                                onRotate = onRotate,
                                onResize = onResize,
                                onFixTakenAt = onFixTakenAt,
                            ),
                        )
                        GalleryDestination.Photos -> PhotoConfigsHome(
                            configs = photoConfigs,
                            resolvedById = resolvedPhotoById,
                            folders = folders,
                            arranging = photoArranging,
                            sourcesReady = photoConfigsReady,
                            onOpen = onOpenPhotoConfig,
                            onEdit = onEditPhotoConfig,
                            onDelete = onDeletePhotoConfig,
                            onNavigateUp = if (photoListShowUp) onNavigateUp else null,
                            onOpenSettings = openSettings,
                        )
                        is GalleryDestination.PhotoConfigEdit -> {
                            val existing = destination.id?.let { id ->
                                photoConfigs.find { it.id == id }
                            }
                            PhotoConfigEditor(
                                existing = existing,
                                folders = folders,
                                recycleRoot = recycleRoot,
                                onSave = onSavePhotoConfig,
                                onCancel = onCancelPhotoEdit,
                            )
                        }
                        GalleryDestination.Search -> SearchScreen(
                            state = searchState,
                            onStateChange = onSearchStateChange,
                            corpus = searchCorpus,
                            recentQueries = searchRecent,
                            onRecordSearch = onSearchRecord,
                            onClearRecent = onSearchClearRecent,
                            onClose = onCloseSearch,
                            indexReady = indexReady,
                            scanning = scanning,
                            arranging = albumsArranging,
                            onOpenFolder = onOpenFolder,
                            onOpenItem = onSearchOpenItem,
                            cellBounds = cellBounds,
                            hiddenItemId = hiddenItemId,
                            closingItemId = closingItemId,
                        )
                        is GalleryDestination.Folder,
                        GalleryDestination.AllContent,
                        is GalleryDestination.PhotoConfigView -> {
                            val title = when (destination) {
                                is GalleryDestination.Folder -> destination.name
                                is GalleryDestination.PhotoConfigView -> destination.name
                                else -> stringResource(R.string.nav_all)
                            }
                            val key = destination.contentKey!!
                            val isRecycle = recycleRoot != null && key == recycleRoot
                            // Primary tabs have no up arrow. System back moves to the leftmost tab,
                            // and only that tab leaves the app.
                            val showUp = destination is GalleryDestination.Folder
                            ContentGridScreen(
                                folderKey = key,
                                title = title,
                                browse = contentBrowse,
                                prefs = contentPrefs,
                                selection = selection,
                                scanning = scanning,
                                isRecycleBin = isRecycle,
                                onNavigateUp = onNavigateUp.takeIf { showUp },
                                onRefresh = onRefresh,
                                onToggleSelect = onToggleSelect,
                                onEnterSelect = onEnterSelect,
                                onClearSelection = onClearSelection,
                                onApplyPaint = onApplyPaint,
                                onApplyGroup = { ids ->
                                    // Header tap: whole group in, or whole group out when it
                                    // was already complete. One set at a time, no per-item
                                    // toggling against a stale flag.
                                    val target = groupSelectionTarget(ids, selection.ids)
                                    onApplyPaint(target - selection.ids, selection.ids - target)
                                },
                                onSetSort = onSetContentSort,
                                onReshuffleRandom = onReshuffleContentRandom,
                                onSetGroup = onSetContentGroup,
                                onToggleShowCount = onToggleShowCount,
                                onToggleShowFileName = onToggleShowFileName,
                                onSetLayout = onSetContentLayout,
                                onToggleFilter = onToggleFilter,
                                onSetColumnsPortrait = onSetContentColumnsPortrait,
                                onSetColumnsLandscape = onSetContentColumnsLandscape,
                                onOpenItem = onOpenItem,
                                onShare = onShare,
                                onOpenWith = onOpenWith,
                                onSetAs = onSetAs,
                                onCopyClipboard = onCopyClipboard,
                                onPrint = onPrint,
                                onShortcut = onShortcut,
                                onDelete = onDelete,
                                onDeletePermanent = onDeletePermanent,
                                onRestore = onRestore,
                                onEmptyRecycle = onEmptyRecycle,
                                onCopyTo = onCopyTo,
                                onMoveTo = onMoveTo,
                                onRename = onRename,
                                onRotate = onRotate,
                                onResize = onResize,
                                onFixTakenAt = onFixTakenAt,
                                onHide = onHideItems,
                                favoriteIds = favoriteFileIds,
                                onToggleFavorite = onToggleFavoriteFiles,
                                localSearch = true,
                                nameQuery = localNameQuery,
                                onNameQueryChange = onLocalNameQueryChange,
                                localSearchHint = when (destination) {
                                    is GalleryDestination.Folder -> stringResource(R.string.folder_search_hint)
                                    else -> stringResource(R.string.search_hint)
                                },
                                pageActive = pageActive,
                                layoutReady = contentLayoutReady,
                                arranging = contentArranging,
                                onShowPhotoConfigs = if (destination is GalleryDestination.PhotoConfigView) {
                                    onShowPhotoConfigs
                                } else {
                                    null
                                },
                                cellBounds = cellBounds,
                                hiddenItemId = hiddenItemId,
                                closingItemId = closingItemId,
                                onOpenSettings = openSettings,
                            )
                        }
                    }
                }
            }
            if (showBottomBar) {
                val material2 = LocalThemeStyle.current == ThemeStyle.Material2
                val m2Roles = LocalM2Roles.current
                Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        GalleryBottomBar(
                            slots = albumPrefs.navSlots,
                            selected = destination.homeNavSlot()?.takeIf { it in albumPrefs.navSlots },
                            searchSelected = destination is GalleryDestination.Search,
                            onSelect = { slot ->
                                when (slot) {
                                    HomeNavSlot.Albums -> onNavigateAlbums()
                                    HomeNavSlot.All -> onNavigateAll()
                                    HomeNavSlot.Favorites -> onNavigateFavorites()
                                    HomeNavSlot.Photos -> onNavigatePhotos()
                                }
                            },
                            onSearch = onOpenSearch,
                        )
                    },
                ) { innerPadding ->
                    homeContent(
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
                if (material2) {
                    // M2 top bars are seed-colored; paint the scaffold's status-bar strip with
                    // the darker 8% status-bar role directly above the page top bar.
                    Spacer(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .background(m2Roles.statusBar),
                    )
                }
                }
            } else {
                homeContent(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun AccessExplanation(
    level: AccessLevel,
    sdkInt: Int,
    showDenial: Boolean,
    allFilesSettingsUnavailable: Boolean,
    appSettingsUnavailable: Boolean,
    onRequestMedia: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = ShellInfo.NAME,
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.access_need_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.access_media_explainer),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.access_all_files_explainer),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (level == AccessLevel.Partial) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.access_partial),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (sdkInt <= 28) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.access_legacy_storage),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (sdkInt == 29) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.access_api29_limit),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            AppButton(
                onClick = onRequestMedia,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(
                        if (level == AccessLevel.Partial) {
                            R.string.access_request_full
                        } else {
                            R.string.access_request_media
                        },
                    ),
                )
            }
            if (sdkInt >= 30) {
                Spacer(modifier = Modifier.height(8.dp))
                AppTextButton(
                    onClick = onOpenAllFilesSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.access_open_all_files))
                }
                if (allFilesSettingsUnavailable) {
                    Text(
                        text = stringResource(R.string.access_all_files_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (showDenial) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.access_denied),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.height(8.dp))
                AppTextButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.access_open_app_settings))
                }
                if (appSettingsUnavailable) {
                    Text(
                        text = stringResource(R.string.access_app_settings_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
