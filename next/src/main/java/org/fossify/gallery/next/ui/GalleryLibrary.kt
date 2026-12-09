package org.fossify.gallery.next.ui

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.fossify.gallery.next.FolderActivity
import org.fossify.gallery.next.GalleryRuntime
import org.fossify.gallery.next.R
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.access.openAllFilesSettings
import org.fossify.gallery.next.access.openApplicationSettings
import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.browseContent
import org.fossify.gallery.next.browse.itemsForDestination
import org.fossify.gallery.next.browse.presentAlbums
import org.fossify.gallery.next.browse.resolveFavorites
import org.fossify.gallery.next.browse.resolvePhotoConfig
import org.fossify.gallery.next.browse.searchMedia
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.files.copyPathToClipboard
import org.fossify.gallery.next.files.openWithMedia
import org.fossify.gallery.next.files.printImage
import org.fossify.gallery.next.files.requestPinMediaShortcut
import org.fossify.gallery.next.files.setAsMedia
import org.fossify.gallery.next.files.shareMedia
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.isPublished
import org.fossify.gallery.next.launchHierarchical
import org.fossify.gallery.next.launchSettings
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.LockMethod
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.security.accessBlocked
import org.fossify.gallery.next.security.changeBlocked
import org.fossify.gallery.next.security.displayHiddenPaths
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.security.shouldRevealHidden
import org.fossify.gallery.next.system.FolderWidgetProvider
import org.fossify.gallery.next.system.externalViewerTarget
import org.fossify.gallery.next.system.mediaItemForExternalPath
import org.fossify.gallery.next.system.snapshotForSelection
import org.fossify.gallery.next.userdata.AlbumHomePrefs
import org.fossify.gallery.next.userdata.ContentViewPrefs
import org.fossify.gallery.next.userdata.ContentViewPreferences
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.userdata.resolvedDateFormat
import org.fossify.gallery.next.viewer.ViewerViewModel

internal enum class SystemSurface {
    Home,
    ViewFile,
    ViewUnresolved,
    Pick,
    WallpaperPick,
    WidgetConfigure,
}

internal sealed interface LibraryMode {
    data class Tabs(val initial: GalleryDestination) : LibraryMode
    data class Folder(val path: String, val name: String) : LibraryMode
}

@Composable
internal fun GalleryLibrary(
    activity: FragmentActivity,
    runtime: GalleryRuntime,
    viewerViewModel: ViewerViewModel,
    securityViewModel: SecurityViewModel,
    biometric: BiometricAuthenticator,
    mode: LibraryMode,
    access: AccessSnapshot,
    showDenial: Boolean,
    onShowDenial: (Boolean) -> Unit,
    allFilesSettingsUnavailable: Boolean,
    onAllFilesUnavailable: (Boolean) -> Unit,
    appSettingsUnavailable: Boolean,
    onAppSettingsUnavailable: (Boolean) -> Unit,
    requestMedia: () -> Unit,
    surface: SystemSurface,
    externalPath: String?,
    externalMime: String?,
    viewRequest: Int,
    pickMime: String?,
    widgetShowName: Boolean,
    onWidgetShowName: (Boolean) -> Unit,
    onBindWidget: (String) -> Unit,
    onPickPath: (String) -> Unit,
    onApplyWallpaper: (String) -> Boolean,
    onEdit: (MediaItem) -> Unit,
) {
    val folderMode = mode as? LibraryMode.Folder
    var destination by remember {
        mutableStateOf(
            when (mode) {
                is LibraryMode.Tabs -> mode.initial
                is LibraryMode.Folder -> GalleryDestination.Folder(mode.path, mode.name)
            },
        )
    }
    var destinationHistory by remember { mutableStateOf(emptyList<GalleryDestination>()) }
    var hostTab by remember {
        mutableStateOf(destination.takeIf { it.isPrimaryTab() } ?: GalleryDestination.Albums)
    }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var searchQuery by remember { mutableStateOf("") }
    var actionGate by remember { mutableStateOf<LockKind?>(null) }
    var pendingChange by remember { mutableStateOf<MediaChange?>(null) }

    fun syncHostTab() {
        hostTab = destinationHistory.lastOrNull { it.isPrimaryTab() }
            ?: destination.takeIf { it.isPrimaryTab() }
            ?: hostTab
    }
    fun resetToDestination(next: GalleryDestination, history: List<GalleryDestination> = emptyList()) {
        destinationHistory = history
        destination = next
        selectedIds = emptySet()
        syncHostTab()
    }
    fun navigateTo(next: GalleryDestination, clearSelection: Boolean = true) {
        destinationHistory = historyAfterNavigate(destination, next, destinationHistory)
        destination = next
        if (clearSelection) selectedIds = emptySet()
        syncHostTab()
    }
    fun navigateUpFromDestination(): Boolean {
        val resolved = resolveNavigateUp(destination, destinationHistory, hostTab = hostTab) ?: return false
        destination = resolved.first
        destinationHistory = resolved.second
        selectedIds = emptySet()
        syncHostTab()
        return true
    }
    fun openFolder(path: String, name: String) {
        activity.launchHierarchical(FolderActivity.intent(activity, path, name))
    }

    val appSettings by runtime.appSettingsStore.state.collectAsState()
    val index by runtime.repository.snapshot.collectAsState()
    val selecting = surface == SystemSurface.Pick || surface == SystemSurface.WallpaperPick
    val library = if (selecting) {
        snapshotForSelection(index, if (surface == SystemSurface.WallpaperPick) "image/*" else pickMime)
    } else {
        index
    }
    val scanning by runtime.repository.isScanning.collectAsState()
    val userState by runtime.folderUserStore.state.collectAsState()
    val lockState by runtime.lockStore.locks.collectAsState()
    val unlockGen by securityViewModel.generation.collectAsState()
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    val hiddenDeadline = if (unlockGen >= 0) securityViewModel.unlockUntil(LockKind.Hidden) else null
    LaunchedEffect(hiddenDeadline) {
        val until = hiddenDeadline ?: return@LaunchedEffect
        if (until == Long.MAX_VALUE) return@LaunchedEffect
        val wait = until - System.currentTimeMillis()
        if (wait > 0) delay(wait)
        nowMs = System.currentTimeMillis()
    }
    val revealHidden = shouldRevealHidden(
        lockState.lockOf(LockKind.Hidden),
        unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.Hidden, nowMs),
    )
    val hiddenForDisplay = displayHiddenPaths(userState.hiddenPaths, revealHidden)
    fun grant(kind: LockKind) {
        val now = System.currentTimeMillis()
        securityViewModel.grant(kind, now)
        nowMs = now
    }
    fun requestBiometric(onSuccess: () -> Unit, onNegative: () -> Unit, onError: (String) -> Unit) {
        if (!biometric.canAuthenticate()) {
            onError(activity.getString(R.string.security_biometric_unavailable))
            return
        }
        biometric.authenticate(
            title = activity.getString(R.string.security_biometric_prompt_title),
            subtitle = activity.getString(R.string.security_biometric_prompt_subtitle),
            negativeButton = activity.getString(R.string.security_biometric_negative),
            onSuccess = onSuccess,
            onNegative = onNegative,
            onError = onError,
        )
    }
    fun dispatch(change: MediaChange) {
        activity.lifecycleScope.launch {
            when (change) {
                is MediaChange.Hide,
                is MediaChange.Unhide,
                is MediaChange.Exclude,
                is MediaChange.Unexclude,
                -> {
                    runtime.repository.applyChange(change)
                    if (change is MediaChange.Exclude || change is MediaChange.Unexclude) {
                        runtime.repository.refresh()
                    }
                }
                else -> {
                    val result = runtime.repository.applyChange(change)
                    if (result.pathRemap.isNotEmpty()) {
                        runtime.favoriteStore.remapPaths(result.pathRemap)
                        runtime.photoConfigStore.remapPaths(result.pathRemap)
                    }
                    if (!result.ok) {
                        Toast.makeText(
                            activity,
                            result.message ?: activity.getString(R.string.action_failed),
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else if (result.message != null) {
                        Toast.makeText(activity, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
    fun requestChange(change: MediaChange) {
        val now = System.currentTimeMillis()
        val blocked = changeBlocked(change, runtime.lockStore.locks.value) { kind ->
            securityViewModel.isUnlocked(kind, now)
        }
        if (blocked != null) {
            pendingChange = change
            actionGate = blocked
            return
        }
        dispatch(change)
    }
    val appBlocked = accessBlocked(
        lockState.lockOf(LockKind.App),
        securityViewModel.isUnlocked(LockKind.App, nowMs),
    )
    val pageGate = destination.protectingLock()?.takeIf { kind ->
        accessBlocked(lockState.lockOf(kind), securityViewModel.isUnlocked(kind, nowMs))
    }
    val favoriteState by runtime.favoriteStore.state.collectAsState()
    val photoConfigs by runtime.photoConfigStore.configs.collectAsState()
    val lastOpenedPhotoConfigId by runtime.photoConfigStore.lastOpenedId.collectAsState()
    val albumPrefs by runtime.albumHomePreferences.prefs.collectAsState(initial = AlbumHomePrefs())
    val contentPrefsCache = remember { HashMap<String, ContentViewPrefs>() }
    val indexReady = library.isPublished()
    val albums = remember(library, userState, albumPrefs, runtime.recycleRootPath, hiddenForDisplay) {
        presentAlbums(
            snapshot = library,
            records = userState.folders,
            sort = albumPrefs.sort,
            descending = albumPrefs.sortDescending,
            randomSeed = albumPrefs.randomSeed,
            hiddenPaths = hiddenForDisplay,
            recycleRoot = runtime.recycleRootPath,
            recycleLabel = activity.getString(R.string.recycle_bin),
        )
    }
    val resolvedFavorites = remember(library, favoriteState, hiddenForDisplay, runtime.recycleRootPath) {
        resolveFavorites(
            snapshot = library,
            favorites = favoriteState,
            hiddenPaths = hiddenForDisplay,
            recycleRoot = runtime.recycleRootPath,
        )
    }
    val photoConfigsUnlocked = lockState.lockOf(LockKind.PhotoConfigs).method == LockMethod.Off ||
        (unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.PhotoConfigs, nowMs))
    val resolvedPhotoById = remember(
        library,
        photoConfigs,
        favoriteState.files,
        hiddenForDisplay,
        runtime.recycleRootPath,
        photoConfigsUnlocked,
    ) {
        photoConfigs.associate { config ->
            config.id to resolvePhotoConfig(
                config = config,
                snapshot = library,
                favoriteFilePaths = favoriteState.files,
                hiddenPaths = hiddenForDisplay,
                recycleRoot = runtime.recycleRootPath,
                photoConfigsUnlocked = photoConfigsUnlocked,
            )
        }
    }
    val viewerSession by viewerViewModel.session.collectAsStateWithLifecycle()
    val viewerPrefs by runtime.viewerPreferences.prefs.collectAsState(initial = ViewerPrefs())
    val externalMedia = externalPath?.let { path ->
        if (surface == SystemSurface.ViewFile) mediaItemForExternalPath(path, externalMime, index.items) else null
    }
    val itemsById = remember(index, externalMedia) {
        val map = index.items.associateBy { it.id }.toMutableMap()
        if (externalMedia != null) map[externalMedia.id] = externalMedia
        map
    }
    CompositionLocalProvider(LocalDateFormatStyle provides appSettings.resolvedDateFormat()) {
        NextTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                LaunchedEffect(viewRequest) {
                    val path = externalPath
                    if (viewRequest > 0 && surface == SystemSurface.ViewFile && path != null) {
                        val target = externalViewerTarget(path)
                        viewerViewModel.open(target.folderKey, target.ids, target.ids.first())
                    }
                }
                LaunchedEffect(index.generation, index.complete) {
                    if (index.complete) FolderWidgetProvider.refreshAll(activity)
                }
                if (appBlocked) {
                    LockPromptScreen(
                        kind = LockKind.App,
                        config = lockState.lockOf(LockKind.App),
                        allowCancel = false,
                        onCancel = { activity.finish() },
                        onUnlocked = { grant(LockKind.App) },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = { biometric.cancel() },
                    )
                    return@Box
                }
                if (surface == SystemSurface.ViewUnresolved) {
                    ExternalViewFailedScreen(onClose = { activity.finish() })
                    return@Box
                }
                if (surface == SystemSurface.WidgetConfigure) {
                    WidgetConfigureScreen(
                        albums = albums.filter { it.path != runtime.recycleRootPath },
                        showName = widgetShowName,
                        onShowNameChange = onWidgetShowName,
                        onPickFolder = { album -> onBindWidget(album.path) },
                        onRequestAccess = if (
                            access.level == AccessLevel.None || access.level == AccessLevel.Partial
                        ) {
                            requestMedia
                        } else {
                            null
                        },
                    )
                    return@Box
                }
                val session = viewerSession
                if (surface == SystemSurface.ViewFile) {
                    if (session != null) {
                        ViewerScreen(
                            viewModel = viewerViewModel,
                            session = session,
                            itemsById = itemsById,
                            prefs = viewerPrefs,
                            onEdit = onEdit,
                            onClose = {
                                viewerViewModel.close()
                                activity.finish()
                            },
                            onShare = { paths -> shareMedia(activity, paths) },
                            onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                            onToggleFavorite = { paths -> toggleFavoriteFiles(runtime, paths) },
                            favoriteIds = favoriteState.files,
                        )
                    }
                    return@Box
                }
                val pendingGate = actionGate
                if (pendingGate != null) {
                    LockPromptScreen(
                        kind = pendingGate,
                        config = lockState.lockOf(pendingGate),
                        allowCancel = true,
                        onCancel = {
                            actionGate = null
                            pendingChange = null
                        },
                        onUnlocked = {
                            grant(pendingGate)
                            val pending = pendingChange
                            actionGate = null
                            pendingChange = null
                            if (pending != null) dispatch(pending)
                        },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = { biometric.cancel() },
                    )
                    return@Box
                }
                if (pageGate != null) {
                    LockPromptScreen(
                        kind = pageGate,
                        config = lockState.lockOf(pageGate),
                        allowCancel = true,
                        onCancel = {
                            if (folderMode != null) activity.finish() else resetToDestination(GalleryDestination.Albums)
                        },
                        onUnlocked = { grant(pageGate) },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = { biometric.cancel() },
                    )
                    return@Box
                }
                @Composable
                fun Page(
                    layerDestination: GalleryDestination,
                    layerInteractive: Boolean,
                    cardDismiss: HierarchicalDismissController?,
                ) {
                    val layerKey = layerDestination.contentKey
                    val layerPrefsState = rememberContentViewPrefs(
                        preferences = runtime.contentViewPreferences,
                        folderKey = layerKey,
                        cache = contentPrefsCache,
                    )
                    val layerPrefs = layerPrefsState ?: ContentViewPrefs()
                    val layerScoped = when (layerDestination) {
                        GalleryDestination.Favorites -> resolvedFavorites.files
                        is GalleryDestination.PhotoConfigView ->
                            resolvedPhotoById[layerDestination.id]?.items ?: emptyList()
                        GalleryDestination.Search -> searchMedia(
                            itemsForDestination(
                                allItems = library.items,
                                folderKey = ALL_CONTENT_KEY,
                                recycleRoot = runtime.recycleRootPath,
                                hiddenPaths = hiddenForDisplay,
                            ),
                            searchQuery,
                        )
                        else -> null
                    }
                    val layerBrowse = remember(
                        library,
                        layerKey,
                        layerPrefs,
                        userState,
                        runtime.recycleRootPath,
                        layerScoped,
                        hiddenForDisplay,
                    ) {
                        if (layerKey == null) {
                            ContentBrowseResult(flatItems = emptyList(), groups = emptyList())
                        } else {
                            browseContent(
                                allItems = library.items,
                                folderKey = layerKey,
                                kinds = layerPrefs.filterKinds,
                                sort = layerPrefs.sort,
                                descending = layerPrefs.sortDescending,
                                randomSeed = layerPrefs.randomSeed,
                                groupMode = layerPrefs.groupMode,
                                reverseGroups = layerPrefs.reverseGroups,
                                showCount = layerPrefs.showCount,
                                zoneId = ZoneId.systemDefault(),
                                recycleRoot = runtime.recycleRootPath,
                                hiddenPaths = hiddenForDisplay,
                                scopedOverride = layerScoped,
                            )
                        }
                    }
                    AccessHome(
                        access = access,
                        destination = layerDestination,
                        showBottomBar = false,
                        albums = albums,
                        albumPrefs = albumPrefs,
                        contentPrefs = layerPrefs,
                        contentBrowse = layerBrowse,
                        contentLayoutReady = layerPrefsState != null,
                        indexReady = indexReady,
                        selectedIds = selectedIds,
                        scanning = scanning,
                        sdkInt = Build.VERSION.SDK_INT,
                        showDenial = showDenial,
                        allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                        appSettingsUnavailable = appSettingsUnavailable,
                        recycleRoot = runtime.recycleRootPath,
                        onRequestMedia = requestMedia,
                        onOpenAllFilesSettings = {
                            onAllFilesUnavailable(!activity.openAllFilesSettings())
                        },
                        onOpenAppSettings = {
                            onAppSettingsUnavailable(!activity.openApplicationSettings())
                        },
                        onRefresh = { runtime.repository.refresh() },
                        onTogglePin = { album ->
                            runtime.folderUserStore.setPinned(album.path, !album.pinned)
                        },
                        onMoveCustom = { album, delta ->
                            ensureCustomOrders(runtime, albums.map { it.path })
                            runtime.folderUserStore.moveCustom(album.path, delta)
                        },
                        onSetAlbumLayout = { layout ->
                            activity.lifecycleScope.launch { runtime.albumHomePreferences.setLayout(layout) }
                        },
                        onSetAlbumSort = { sortMode, descending ->
                            activity.lifecycleScope.launch {
                                if (sortMode == AlbumSortMode.Custom) {
                                    ensureCustomOrders(runtime, albums.map { it.path })
                                }
                                runtime.albumHomePreferences.setSort(sortMode, descending)
                            }
                        },
                        onReshuffleAlbumRandom = {
                            activity.lifecycleScope.launch { runtime.albumHomePreferences.reshuffleRandom() }
                        },
                        onSetColumnsPortrait = { n ->
                            activity.lifecycleScope.launch { runtime.albumHomePreferences.setColumnsPortrait(n) }
                        },
                        onSetColumnsLandscape = { n ->
                            activity.lifecycleScope.launch { runtime.albumHomePreferences.setColumnsLandscape(n) }
                        },
                        onOpenFolder = { album -> openFolder(album.path, album.name) },
                        onNavigateAlbums = { navigateTo(GalleryDestination.Albums) },
                        onNavigateAll = { navigateTo(GalleryDestination.AllContent) },
                        onNavigateFavorites = { navigateTo(GalleryDestination.Favorites) },
                        onNavigatePhotos = {
                            val lastOpened = photoConfigs.find { it.id == lastOpenedPhotoConfigId }
                                ?: photoConfigs.firstOrNull()
                            val (target, history) = photosTabNavigation(destination, lastOpened)
                            if (target is GalleryDestination.PhotoConfigView) {
                                runtime.photoConfigStore.setLastOpenedId(target.id)
                            }
                            resetToDestination(target, history)
                        },
                        onNavigateUp = {
                            if (!layerInteractive) return@AccessHome
                            if (folderMode != null) {
                                activity.finish()
                            } else if (cardDismiss?.dismiss() != true) {
                                navigateUpFromDestination()
                            }
                        },
                        onToggleSelect = { id ->
                            selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                        },
                        onEnterSelect = { id ->
                            if (selecting) return@AccessHome
                            selectedIds = selectedIds + id
                        },
                        onClearSelection = { selectedIds = emptySet() },
                        onSetContentSort = { sortMode, descending ->
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                runtime.contentViewPreferences.setSort(key, sortMode, descending)
                            }
                        },
                        onReshuffleContentRandom = {
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch { runtime.contentViewPreferences.reshuffleRandom(key) }
                        },
                        onSetContentGroup = { group ->
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch { runtime.contentViewPreferences.setGroupMode(key, group) }
                        },
                        onToggleReverseGroups = {
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                runtime.contentViewPreferences.setReverseGroups(key, !layerPrefs.reverseGroups)
                            }
                        },
                        onToggleShowCount = {
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                runtime.contentViewPreferences.setShowCount(key, !layerPrefs.showCount)
                            }
                        },
                        onToggleShowFileName = {
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                runtime.contentViewPreferences.setShowFileName(key, !layerPrefs.showFileName)
                            }
                        },
                        onSetContentLayout = { layout ->
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch { runtime.contentViewPreferences.setLayout(key, layout) }
                        },
                        onToggleFilter = { kind ->
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                val current = layerPrefs.filterKinds
                                val next = when {
                                    current.isEmpty() -> MediaKind.entries.toSet() - kind
                                    kind in current -> current - kind
                                    else -> current + kind
                                }
                                val stored = if (next.size == MediaKind.entries.size) emptySet() else next
                                runtime.contentViewPreferences.setFilterKinds(key, stored)
                            }
                        },
                        onSetContentColumnsPortrait = { n ->
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                runtime.contentViewPreferences.setColumnsPortrait(key, n)
                            }
                        },
                        onSetContentColumnsLandscape = { n ->
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                runtime.contentViewPreferences.setColumnsLandscape(key, n)
                            }
                        },
                        onSetContentShortcuts = { actions ->
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch {
                                runtime.contentViewPreferences.setShortcuts(key, actions)
                            }
                        },
                        onResetContentShortcuts = {
                            val key = layerKey ?: return@AccessHome
                            activity.lifecycleScope.launch { runtime.contentViewPreferences.resetShortcuts(key) }
                        },
                        onOpenItem = { item ->
                            when (surface) {
                                SystemSurface.Pick -> onPickPath(item.id)
                                SystemSurface.WallpaperPick -> {
                                    if (item.kind != MediaKind.Video && onApplyWallpaper(item.id)) {
                                        activity.finish()
                                    }
                                }
                                else -> {
                                    val key = layerKey ?: return@AccessHome
                                    viewerViewModel.open(
                                        folderKey = key,
                                        ids = layerBrowse.flatItems.map { it.id },
                                        currentId = item.id,
                                    )
                                }
                            }
                        },
                        onHideAlbum = { album -> dispatch(MediaChange.Hide(listOf(album.path))) },
                        onExcludeAlbum = { album -> requestChange(MediaChange.Exclude(listOf(album.path))) },
                        onDeleteAlbum = { album ->
                            requestChange(MediaChange.DeleteFoldersToRecycle(listOf(album.path)))
                        },
                        onDeleteEmptyFolder = { album ->
                            requestChange(MediaChange.DeleteEmptyFolders(listOf(album.path)))
                        },
                        onCopyAlbum = { album, dest -> requestChange(MediaChange.CopyFolder(album.path, dest)) },
                        onMoveAlbum = { album, dest -> requestChange(MediaChange.MoveFolder(album.path, dest)) },
                        folderProperties = { album ->
                            org.fossify.gallery.next.browse.folderPropertiesView(
                                album = album,
                                hiddenPaths = userState.hiddenPaths,
                                excludedPrefixes = userState.excludedPrefixes.toSet(),
                            )
                        },
                        onShare = { paths -> shareMedia(activity, paths) },
                        onOpenWith = { path -> openWithMedia(activity, path) },
                        onSetAs = { path -> setAsMedia(activity, path) },
                        onCopyClipboard = { path -> copyPathToClipboard(activity, path) },
                        onPrint = { path -> printImage(activity, path) },
                        onShortcut = { path -> requestPinMediaShortcut(activity, path) },
                        onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                        onRestore = { paths -> dispatch(MediaChange.RestoreFromRecycle(paths)) },
                        onEmptyRecycle = { dispatch(MediaChange.EmptyRecycle) },
                        onCopyTo = { paths, dest -> dispatch(MediaChange.Copy(paths, dest)) },
                        onMoveTo = { paths, dest -> dispatch(MediaChange.Move(paths, dest)) },
                        onRename = { path, name -> dispatch(MediaChange.Rename(path, name)) },
                        onRotate = { paths -> dispatch(MediaChange.Rotate(paths, 90)) },
                        onResize = { paths, size -> dispatch(MediaChange.Resize(paths, size, size)) },
                        onFixTakenAt = { paths ->
                            dispatch(MediaChange.FixTakenAt(paths, System.currentTimeMillis()))
                        },
                        onHideItems = { paths -> dispatch(MediaChange.Hide(paths)) },
                        onToggleFavoriteFolder = { album ->
                            runtime.favoriteStore.setFolder(
                                album.path,
                                favorite = !runtime.favoriteStore.isFolderFavorite(album.path),
                            )
                        },
                        onToggleFavoriteFiles = { paths ->
                            val allFavorite = paths.isNotEmpty() && paths.all { runtime.favoriteStore.isFileFavorite(it) }
                            paths.forEach { path ->
                                runtime.favoriteStore.setFile(path, favorite = !allFavorite)
                            }
                            if (allFavorite) selectedIds = selectedIds - paths.toSet()
                        },
                        isFolderFavorite = { path -> runtime.favoriteStore.isFolderFavorite(path) },
                        favoriteFileIds = favoriteState.files,
                        resolvedFavorites = resolvedFavorites,
                        photoConfigs = photoConfigs,
                        resolvedPhotoById = resolvedPhotoById,
                        folders = index.folders,
                        onOpenFavoriteFolder = { folder -> openFolder(folder.path, folder.name) },
                        onOpenPhotoConfig = { config ->
                            runtime.photoConfigStore.setLastOpenedId(config.id)
                            resetToDestination(GalleryDestination.PhotoConfigView(config.id, config.name))
                        },
                        onEditPhotoConfig = { config ->
                            navigateTo(GalleryDestination.PhotoConfigEdit(config?.id), clearSelection = false)
                        },
                        onDeletePhotoConfig = { id ->
                            runtime.photoConfigStore.delete(id)
                            destinationHistory = destinationHistory.filterNot { stacked ->
                                stacked is GalleryDestination.PhotoConfigView && stacked.id == id
                            }
                            val current = destination
                            if (current is GalleryDestination.PhotoConfigView && current.id == id) {
                                val next = runtime.photoConfigStore.configs.value.firstOrNull()
                                if (next != null) {
                                    runtime.photoConfigStore.setLastOpenedId(next.id)
                                    resetToDestination(GalleryDestination.PhotoConfigView(next.id, next.name))
                                } else {
                                    resetToDestination(GalleryDestination.Photos)
                                }
                            }
                        },
                        onSavePhotoConfig = { draft ->
                            val saved = runtime.photoConfigStore.save(draft) ?: return@AccessHome
                            runtime.photoConfigStore.setLastOpenedId(saved.id)
                            resetToDestination(GalleryDestination.PhotoConfigView(saved.id, saved.name))
                        },
                        onCancelPhotoEdit = {
                            if (!navigateUpFromDestination()) resetToDestination(GalleryDestination.Photos)
                        },
                        onShowPhotoConfigs = {
                            if (destination is GalleryDestination.PhotoConfigView) {
                                navigateTo(GalleryDestination.Photos)
                            }
                        },
                        photoListShowUp = layerDestination == GalleryDestination.Photos &&
                            destinationHistory.isNotEmpty(),
                        searchQuery = searchQuery,
                        onSearchQueryChange = { next ->
                            if (next != searchQuery) {
                                searchQuery = next
                                selectedIds = emptySet()
                            }
                        },
                        onOpenSearch = { navigateTo(GalleryDestination.Search) },
                        onCloseSearch = {
                            if (!navigateUpFromDestination()) resetToDestination(leftmostTab(albumPrefs.navSlots))
                        },
                        onOpenSecurity = { activity.launchSettings(SettingsPage.Security) },
                        onOpenSettings = { activity.launchSettings(SettingsPage.Home) },
                        selectionHint = when (surface) {
                            SystemSurface.Pick -> activity.getString(R.string.system_pick_hint)
                            SystemSurface.WallpaperPick -> activity.getString(R.string.system_wallpaper_hint)
                            else -> null
                        },
                    )
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    if (folderMode != null) {
                        Page(
                            layerDestination = GalleryDestination.Folder(folderMode.path, folderMode.name),
                            layerInteractive = true,
                            cardDismiss = null,
                        )
                    } else {
                        PredictiveBackDestinationLayers(
                            destination = destination,
                            history = destinationHistory,
                            navOrder = albumPrefs.navSlots,
                            hostTab = hostTab,
                            enabled = selectedIds.isEmpty() &&
                                session == null &&
                                canNavigateUp(destination, destinationHistory, albumPrefs.navSlots, hostTab),
                            onNavigateUp = { navigateUpFromDestination() },
                            bottomBar = { chromeDestination ->
                                if (access.level == AccessLevel.Media || access.level == AccessLevel.AllFiles) {
                                    GalleryBottomBar(
                                        slots = albumPrefs.navSlots,
                                        selected = chromeDestination.homeNavSlot()
                                            ?.takeIf { it in albumPrefs.navSlots },
                                        searchSelected = chromeDestination is GalleryDestination.Search,
                                        onSelect = { slot ->
                                            when (slot) {
                                                HomeNavSlot.Albums -> navigateTo(GalleryDestination.Albums)
                                                HomeNavSlot.All -> navigateTo(GalleryDestination.AllContent)
                                                HomeNavSlot.Favorites -> navigateTo(GalleryDestination.Favorites)
                                                HomeNavSlot.Photos -> {
                                                    val lastOpened = photoConfigs.find { it.id == lastOpenedPhotoConfigId }
                                                        ?: photoConfigs.firstOrNull()
                                                    val (target, history) = photosTabNavigation(destination, lastOpened)
                                                    if (target is GalleryDestination.PhotoConfigView) {
                                                        runtime.photoConfigStore.setLastOpenedId(target.id)
                                                    }
                                                    resetToDestination(target, history)
                                                }
                                            }
                                        },
                                        onSearch = { navigateTo(GalleryDestination.Search) },
                                    )
                                }
                            },
                        ) { layerDestination, layerInteractive ->
                            val cardDismiss = LocalHierarchicalDismissController.current
                            Page(layerDestination, layerInteractive, cardDismiss)
                        }
                    }
                    PredictiveBackCommit(enabled = selectedIds.isNotEmpty() && session == null) {
                        selectedIds = emptySet()
                    }
                    if (session != null) {
                        ViewerScreen(
                            viewModel = viewerViewModel,
                            session = session,
                            itemsById = itemsById,
                            prefs = viewerPrefs,
                            onEdit = onEdit,
                            onClose = { viewerViewModel.close() },
                            onShare = { paths -> shareMedia(activity, paths) },
                            onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                            onToggleFavorite = { paths -> toggleFavoriteFiles(runtime, paths) },
                            favoriteIds = favoriteState.files,
                        )
                    }
                }
            }
        }
    }
}

private fun toggleFavoriteFiles(runtime: GalleryRuntime, paths: List<String>) {
    val allFavorite = paths.isNotEmpty() && paths.all { runtime.favoriteStore.isFileFavorite(it) }
    paths.forEach { path -> runtime.favoriteStore.setFile(path, favorite = !allFavorite) }
}

private fun ensureCustomOrders(runtime: GalleryRuntime, visiblePaths: List<String>) {
    val existing = runtime.folderUserStore.records.value
    val ordered = visiblePaths.sortedWith(
        compareBy<String> { existing[it]?.customOrder ?: Int.MAX_VALUE }.thenBy { it },
    )
    runtime.folderUserStore.setCustomOrders(ordered)
}

@Composable
private fun rememberContentViewPrefs(
    preferences: ContentViewPreferences,
    folderKey: String?,
    cache: MutableMap<String, ContentViewPrefs>,
): ContentViewPrefs? {
    if (folderKey == null) return ContentViewPrefs()
    var current by remember(folderKey) { mutableStateOf(cache[folderKey]) }
    LaunchedEffect(folderKey, preferences) {
        preferences.prefsFor(folderKey).collect { value ->
            current = value
            cache[folderKey] = value
        }
    }
    return current
}
