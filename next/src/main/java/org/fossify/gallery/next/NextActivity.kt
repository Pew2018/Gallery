package org.fossify.gallery.next

import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import java.io.File
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.access.openAllFilesSettings
import org.fossify.gallery.next.access.openApplicationSettings
import org.fossify.gallery.next.access.permissionsToRequest
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.browseContent
import org.fossify.gallery.next.browse.itemsForDestination
import org.fossify.gallery.next.browse.presentAlbums
import org.fossify.gallery.next.browse.searchMedia
import org.fossify.gallery.next.browse.resolveFavorites
import org.fossify.gallery.next.browse.resolvePhotoConfig
import org.fossify.gallery.next.files.AndroidImageFileEditor
import org.fossify.gallery.next.files.FileMediaChangeExecutor
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.files.copyPathToClipboard
import org.fossify.gallery.next.files.createShortcutHint
import org.fossify.gallery.next.files.openWithMedia
import org.fossify.gallery.next.files.printImage
import org.fossify.gallery.next.files.recycleRoot
import org.fossify.gallery.next.files.setAsMedia
import org.fossify.gallery.next.files.shareMedia
import org.fossify.gallery.next.files.storageRoots
import org.fossify.gallery.next.index.DefaultMediaRepository
import org.fossify.gallery.next.index.FileSnapshotCache
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.index.scanIndex
import org.fossify.gallery.next.media.AndroidMediaStoreQuery
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.FileLockStore
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.security.accessBlocked
import org.fossify.gallery.next.security.changeBlocked
import org.fossify.gallery.next.security.displayHiddenPaths
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.security.shouldRevealHidden
import org.fossify.gallery.next.ui.AccessHome
import org.fossify.gallery.next.ui.GalleryDestination
import org.fossify.gallery.next.ui.LockPromptScreen
import org.fossify.gallery.next.ui.NextTheme
import org.fossify.gallery.next.ui.SecurityRoute
import org.fossify.gallery.next.ui.ViewerScreen
import org.fossify.gallery.next.ui.protectingLock
import org.fossify.gallery.next.userdata.AlbumHomePreferences
import org.fossify.gallery.next.userdata.AlbumHomePrefs
import org.fossify.gallery.next.userdata.ContentViewPreferences
import org.fossify.gallery.next.userdata.ContentViewPrefs
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.fossify.gallery.next.userdata.FilePhotoConfigStore
import org.fossify.gallery.next.userdata.ViewerPreferences
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.userdata.defaultDescending
import org.fossify.gallery.next.viewer.ViewerViewModel

private val ComponentActivity.albumHomeDataStore by preferencesDataStore(
    name = AlbumHomePreferences.DATASTORE_NAME,
)

private val ComponentActivity.contentViewDataStore by preferencesDataStore(
    name = ContentViewPreferences.DATASTORE_NAME,
)

private val ComponentActivity.viewerDataStore by preferencesDataStore(
    name = ViewerPreferences.DATASTORE_NAME,
)

class NextActivity : FragmentActivity() {
    private var access by mutableStateOf(
        AccessSnapshot(level = AccessLevel.None, canReadMediaLocation = false),
    )
    private var showDenial by mutableStateOf(false)
    private var allFilesSettingsUnavailable by mutableStateOf(false)
    private var appSettingsUnavailable by mutableStateOf(false)
    private var destination by mutableStateOf<GalleryDestination>(GalleryDestination.Albums)
    private var selectedIds by mutableStateOf<Set<String>>(emptySet())
    private var searchQuery by mutableStateOf("")

    private val mainHandler = Handler(Looper.getMainLooper())
    private val debouncedRefresh = Runnable {
        if (access.level.canReadOrdinaryMedia) {
            repository.refresh()
        }
    }

    private val mediaObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            mainHandler.removeCallbacks(debouncedRefresh)
            mainHandler.postDelayed(debouncedRefresh, MEDIASTORE_DEBOUNCE_MS)
        }
    }

    private lateinit var repository: DefaultMediaRepository
    private lateinit var folderUserStore: FileFolderUserStore
    private lateinit var favoriteStore: FileFavoriteStore
    private lateinit var photoConfigStore: FilePhotoConfigStore
    private lateinit var albumHomePreferences: AlbumHomePreferences
    private lateinit var contentViewPreferences: ContentViewPreferences
    private lateinit var viewerPreferences: ViewerPreferences
    private lateinit var primaryStoragePath: String
    private lateinit var recycleRootPath: String
    private val viewerViewModel: ViewerViewModel by viewModels()
    private val securityViewModel: SecurityViewModel by viewModels()
    private lateinit var lockStore: FileLockStore
    private lateinit var biometricAuthenticator: BiometricAuthenticator
    private var securityOpen by mutableStateOf(false)
    private var actionGate by mutableStateOf<LockKind?>(null)
    private var pendingChange by mutableStateOf<MediaChange?>(null)

    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = readAccessSnapshot()
        showDenial = access.level == AccessLevel.None
        warmStartAndRefresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        access = readAccessSnapshot()
        primaryStoragePath = normalizeAbsolutePath(
            Environment.getExternalStorageDirectory().absolutePath,
        )
        recycleRootPath = recycleRoot(primaryStoragePath)
        val query = AndroidMediaStoreQuery(contentResolver)
        val cacheDir = File(filesDir, "index").also { it.mkdirs() }
        val userDir = File(filesDir, "userdata").also { it.mkdirs() }
        folderUserStore = FileFolderUserStore(userDir)
        favoriteStore = FileFavoriteStore(userDir)
        photoConfigStore = FilePhotoConfigStore(userDir)
        lockStore = FileLockStore(userDir)
        biometricAuthenticator = BiometricAuthenticator(this)
        albumHomePreferences = AlbumHomePreferences(albumHomeDataStore)
        contentViewPreferences = ContentViewPreferences(contentViewDataStore)
        viewerPreferences = ViewerPreferences(viewerDataStore)
        val changeExecutor = FileMediaChangeExecutor(
            primaryStorage = primaryStoragePath,
            recycleRootPath = recycleRootPath,
            imageEditor = AndroidImageFileEditor(),
        )
        repository = DefaultMediaRepository(
            accessReader = { readAccessSnapshot() },
            scanner = { snapshot, generation ->
                scanIndex(
                    access = snapshot,
                    generation = generation,
                    mediaStoreQuery = query,
                    roots = storageRoots(this@NextActivity),
                    excludedPrefixes = folderUserStore.state.value.excludedPrefixes,
                )
            },
            scope = lifecycleScope,
            cache = FileSnapshotCache(cacheDir),
            initialAccessLevel = access.level,
            changeExecutor = changeExecutor,
            folderUserStore = folderUserStore,
        )
        registerMediaObserver()
        setContent {
            val index by repository.snapshot.collectAsState()
            val scanning by repository.isScanning.collectAsState()
            val userState by folderUserStore.state.collectAsState()
            val lockState by lockStore.locks.collectAsState()
            val unlockGen by securityViewModel.generation.collectAsState()
            var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
            val hiddenDeadline = if (unlockGen >= 0) {
                securityViewModel.unlockUntil(LockKind.Hidden)
            } else {
                null
            }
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
            val unlockedKinds = LockKind.entries.mapNotNull { kind ->
                if (unlockGen >= 0 && securityViewModel.isUnlocked(kind, nowMs)) kind else null
            }.toSet()
            fun grant(kind: LockKind) {
                val now = System.currentTimeMillis()
                securityViewModel.grant(kind, now)
                nowMs = now
            }
            val appBlocked = accessBlocked(
                lockState.lockOf(LockKind.App),
                securityViewModel.isUnlocked(LockKind.App, nowMs),
            )
            val pageGate = destination.protectingLock()?.takeIf { kind ->
                accessBlocked(
                    lockState.lockOf(kind),
                    securityViewModel.isUnlocked(kind, nowMs),
                )
            }
            val favoriteState by favoriteStore.state.collectAsState()
            val photoConfigs by photoConfigStore.configs.collectAsState()
            val albumPrefs by albumHomePreferences.prefs.collectAsState(initial = AlbumHomePrefs())
            val contentKey = destination.contentKey ?: ALL_CONTENT_KEY
            val contentPrefs by contentViewPreferences.prefsFor(contentKey)
                .collectAsState(initial = ContentViewPrefs())
            val albums = remember(index, userState, albumPrefs, recycleRootPath, hiddenForDisplay) {
                presentAlbums(
                    snapshot = index,
                    records = userState.folders,
                    sort = albumPrefs.sort,
                    descending = albumPrefs.sortDescending,
                    randomSeed = albumPrefs.randomSeed,
                    hiddenPaths = hiddenForDisplay,
                    recycleRoot = recycleRootPath,
                    recycleLabel = getString(R.string.recycle_bin),
                )
            }
            val folderItems = remember(index) {
                index.items.groupBy { it.folderPath }
            }
            val resolvedFavorites = remember(
                index,
                favoriteState,
                hiddenForDisplay,
                recycleRootPath,
            ) {
                resolveFavorites(
                    snapshot = index,
                    favorites = favoriteState,
                    hiddenPaths = hiddenForDisplay,
                    recycleRoot = recycleRootPath,
                )
            }
            val resolvedPhotoById = remember(
                index,
                photoConfigs,
                favoriteState.files,
                hiddenForDisplay,
                recycleRootPath,
            ) {
                photoConfigs.associate { config ->
                    config.id to resolvePhotoConfig(
                        config = config,
                        snapshot = index,
                        favoriteFilePaths = favoriteState.files,
                        hiddenPaths = hiddenForDisplay,
                        recycleRoot = recycleRootPath,
                    )
                }
            }
            val scopedOverride = when (val dest = destination) {
                GalleryDestination.Favorites -> resolvedFavorites.files
                is GalleryDestination.PhotoConfigView ->
                    resolvedPhotoById[dest.id]?.items ?: emptyList()
                GalleryDestination.Search -> searchMedia(
                    itemsForDestination(
                        allItems = index.items,
                        folderKey = ALL_CONTENT_KEY,
                        recycleRoot = recycleRootPath,
                        hiddenPaths = hiddenForDisplay,
                    ),
                    searchQuery,
                )
                else -> null
            }
            val contentBrowse = remember(
                index,
                contentKey,
                contentPrefs,
                userState,
                recycleRootPath,
                scopedOverride,
                hiddenForDisplay,
            ) {
                browseContent(
                    allItems = index.items,
                    folderKey = contentKey,
                    kinds = contentPrefs.filterKinds,
                    sort = contentPrefs.sort,
                    descending = contentPrefs.sortDescending,
                    randomSeed = contentPrefs.randomSeed,
                    groupMode = contentPrefs.groupMode,
                    reverseGroups = contentPrefs.reverseGroups,
                    showCount = contentPrefs.showCount,
                    zoneId = ZoneId.systemDefault(),
                    recycleRoot = recycleRootPath,
                    hiddenPaths = hiddenForDisplay,
                    scopedOverride = scopedOverride,
                )
            }
            val viewerSession by viewerViewModel.session.collectAsStateWithLifecycle()
            val viewerPrefs by viewerPreferences.prefs.collectAsState(initial = ViewerPrefs())
            val itemsById = remember(index) { index.items.associateBy { it.id } }
            NextTheme {
                if (appBlocked) {
                    LockPromptScreen(
                        kind = LockKind.App,
                        config = lockState.lockOf(LockKind.App),
                        allowCancel = false,
                        onCancel = { finish() },
                        onUnlocked = { grant(LockKind.App) },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = ::cancelBiometric,
                    )
                    return@NextTheme
                }
                val session = viewerSession
                if (session != null) {
                    ViewerScreen(
                        viewModel = viewerViewModel,
                        session = session,
                        itemsById = itemsById,
                        prefs = viewerPrefs,
                        folderCount = index.folders.size,
                        onClose = { viewerViewModel.close() },
                    )
                    return@NextTheme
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
                        onCancelBiometric = ::cancelBiometric,
                    )
                    return@NextTheme
                }
                if (securityOpen) {
                    SecurityRoute(
                        locks = lockState,
                        excludedPrefixes = userState.excludedPrefixes,
                        unlockedKinds = unlockedKinds,
                        onBack = { securityOpen = false },
                        onSave = { kind, config ->
                            val saved = lockStore.set(kind, config)
                            if (!saved) {
                                Toast.makeText(
                                    this@NextActivity,
                                    getString(R.string.security_save_failed),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            saved
                        },
                        onGrant = { kind -> grant(kind) },
                        onUnexclude = { prefix ->
                            requestChange(MediaChange.Unexclude(listOf(prefix)))
                        },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = ::cancelBiometric,
                    )
                    return@NextTheme
                }
                if (pageGate != null) {
                    LockPromptScreen(
                        kind = pageGate,
                        config = lockState.lockOf(pageGate),
                        allowCancel = true,
                        onCancel = {
                            selectedIds = emptySet()
                            destination = GalleryDestination.Albums
                        },
                        onUnlocked = { grant(pageGate) },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = ::cancelBiometric,
                    )
                    return@NextTheme
                }
                AccessHome(
                    access = access,
                    destination = destination,
                    albums = albums,
                    folderItems = folderItems,
                    albumPrefs = albumPrefs,
                    contentPrefs = contentPrefs,
                    contentBrowse = contentBrowse,
                    selectedIds = selectedIds,
                    scanning = scanning,
                    sdkInt = Build.VERSION.SDK_INT,
                    showDenial = showDenial,
                    allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                    appSettingsUnavailable = appSettingsUnavailable,
                    recycleRoot = recycleRootPath,
                    onRequestMedia = {
                        mediaPermissionLauncher.launch(permissionsToRequest(Build.VERSION.SDK_INT))
                    },
                    onOpenAllFilesSettings = {
                        allFilesSettingsUnavailable = !openAllFilesSettings()
                    },
                    onOpenAppSettings = {
                        appSettingsUnavailable = !openApplicationSettings()
                    },
                    onRefresh = { repository.refresh() },
                    onTogglePin = { album ->
                        folderUserStore.setPinned(album.path, !album.pinned)
                    },
                    onSetCover = { album, cover ->
                        folderUserStore.setCoverOverride(album.path, cover)
                    },
                    onMoveCustom = { album, delta ->
                        ensureCustomOrders(albums.map { it.path })
                        folderUserStore.moveCustom(album.path, delta)
                    },
                    onSetAlbumLayout = { layout ->
                        lifecycleScope.launch { albumHomePreferences.setLayout(layout) }
                    },
                    onSetAlbumSort = { mode ->
                        lifecycleScope.launch {
                            if (mode == AlbumSortMode.Custom) {
                                ensureCustomOrders(albums.map { it.path })
                            }
                            albumHomePreferences.setSort(mode, defaultDescending(mode))
                        }
                    },
                    onReshuffleAlbumRandom = {
                        lifecycleScope.launch { albumHomePreferences.reshuffleRandom() }
                    },
                    onSetColumnsPortrait = { n ->
                        lifecycleScope.launch { albumHomePreferences.setColumnsPortrait(n) }
                    },
                    onSetColumnsLandscape = { n ->
                        lifecycleScope.launch { albumHomePreferences.setColumnsLandscape(n) }
                    },
                    onOpenFolder = { album ->
                        selectedIds = emptySet()
                        destination = GalleryDestination.Folder(album.path, album.name)
                    },
                    onNavigateAlbums = {
                        selectedIds = emptySet()
                        destination = GalleryDestination.Albums
                    },
                    onNavigateAll = {
                        selectedIds = emptySet()
                        destination = GalleryDestination.AllContent
                    },
                    onNavigateFavorites = {
                        selectedIds = emptySet()
                        destination = GalleryDestination.Favorites
                    },
                    onNavigatePhotos = {
                        selectedIds = emptySet()
                        destination = GalleryDestination.Photos
                    },
                    onToggleSelect = { id ->
                        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                    },
                    onEnterSelect = { id ->
                        selectedIds = selectedIds + id
                    },
                    onClearSelection = { selectedIds = emptySet() },
                    onSetContentSort = { mode ->
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch {
                            val desc = when (mode) {
                                ContentSortMode.Size,
                                ContentSortMode.DateModified,
                                ContentSortMode.DateTaken,
                                -> true
                                else -> false
                            }
                            contentViewPreferences.setSort(key, mode, desc)
                        }
                    },
                    onReshuffleContentRandom = {
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.reshuffleRandom(key) }
                    },
                    onSetContentGroup = { mode ->
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setGroupMode(key, mode) }
                    },
                    onToggleShowFileName = {
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch {
                            contentViewPreferences.setShowFileName(key, !contentPrefs.showFileName)
                        }
                    },
                    onSetContentLayout = { layout ->
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setLayout(key, layout) }
                    },
                    onToggleFilter = { kind ->
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch {
                            val current = contentPrefs.filterKinds
                            val next = when {
                                current.isEmpty() -> MediaKind.entries.toSet() - kind
                                kind in current -> current - kind
                                else -> current + kind
                            }
                            val stored =
                                if (next.size == MediaKind.entries.size) emptySet() else next
                            contentViewPreferences.setFilterKinds(key, stored)
                        }
                    },
                    onSetContentColumnsPortrait = { n ->
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setColumnsPortrait(key, n) }
                    },
                    onSetContentColumnsLandscape = { n ->
                        val key = destination.contentKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setColumnsLandscape(key, n) }
                    },
                    onOpenItem = { item ->
                        val key = destination.contentKey ?: return@AccessHome
                        viewerViewModel.open(
                            folderKey = key,
                            ids = contentBrowse.flatItems.map { it.id },
                            currentId = item.id,
                        )
                    },
                    onHideAlbum = { album -> applyUserChange(MediaChange.Hide(listOf(album.path))) },
                    onExcludeAlbum = { album ->
                        requestChange(MediaChange.Exclude(listOf(album.path)))
                    },
                    onDeleteAlbum = { album ->
                        requestChange(MediaChange.DeleteFoldersToRecycle(listOf(album.path)))
                    },
                    onShare = { paths -> shareMedia(this@NextActivity, paths) },
                    onOpenWith = { path -> openWithMedia(this@NextActivity, path) },
                    onSetAs = { path -> setAsMedia(this@NextActivity, path) },
                    onCopyClipboard = { path -> copyPathToClipboard(this@NextActivity, path) },
                    onPrint = { path -> printImage(this@NextActivity, path) },
                    onShortcut = { createShortcutHint(this@NextActivity) },
                    onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                    onRestore = { paths -> applyChange(MediaChange.RestoreFromRecycle(paths)) },
                    onEmptyRecycle = { applyChange(MediaChange.EmptyRecycle) },
                    onCopyTo = { paths, dest -> applyChange(MediaChange.Copy(paths, dest)) },
                    onMoveTo = { paths, dest -> applyChange(MediaChange.Move(paths, dest)) },
                    onRename = { path, name -> applyChange(MediaChange.Rename(path, name)) },
                    onRotate = { paths -> applyChange(MediaChange.Rotate(paths, 90)) },
                    onResize = { paths, size ->
                        applyChange(MediaChange.Resize(paths, size, size))
                    },
                    onFixTakenAt = { paths ->
                        applyChange(MediaChange.FixTakenAt(paths, System.currentTimeMillis()))
                    },
                    onHideItems = { paths -> applyUserChange(MediaChange.Hide(paths)) },
                    onToggleFavoriteFolder = { album ->
                        favoriteStore.setFolder(
                            album.path,
                            favorite = !favoriteStore.isFolderFavorite(album.path),
                        )
                    },
                    onToggleFavoriteFiles = { paths ->
                        val allFavorite = paths.isNotEmpty() &&
                            paths.all { favoriteStore.isFileFavorite(it) }
                        paths.forEach { path ->
                            favoriteStore.setFile(path, favorite = !allFavorite)
                        }
                        if (allFavorite) {
                            selectedIds = selectedIds - paths.toSet()
                        }
                    },
                    isFolderFavorite = { path -> favoriteStore.isFolderFavorite(path) },
                    favoriteFileIds = favoriteState.files,
                    resolvedFavorites = resolvedFavorites,
                    photoConfigs = photoConfigs,
                    resolvedPhotoById = resolvedPhotoById,
                    folders = index.folders,
                    onOpenFavoriteFolder = { folder ->
                        selectedIds = emptySet()
                        destination = GalleryDestination.Folder(folder.path, folder.name)
                    },
                    onOpenPhotoConfig = { config ->
                        selectedIds = emptySet()
                        destination = GalleryDestination.PhotoConfigView(config.id, config.name)
                    },
                    onEditPhotoConfig = { config ->
                        destination = GalleryDestination.PhotoConfigEdit(config?.id)
                    },
                    onDeletePhotoConfig = { id ->
                        photoConfigStore.delete(id)
                        val current = destination
                        if (current is GalleryDestination.PhotoConfigView && current.id == id) {
                            destination = GalleryDestination.Photos
                        }
                    },
                    onSavePhotoConfig = { draft ->
                        val saved = photoConfigStore.save(draft) ?: return@AccessHome
                        selectedIds = emptySet()
                        destination = GalleryDestination.PhotoConfigView(saved.id, saved.name)
                    },
                    onCancelPhotoEdit = {
                        val edit = destination as? GalleryDestination.PhotoConfigEdit
                        val existing = edit?.id?.let { photoConfigStore.get(it) }
                        destination = if (existing != null) {
                            GalleryDestination.PhotoConfigView(existing.id, existing.name)
                        } else {
                            GalleryDestination.Photos
                        }
                    },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { next ->
                        if (next != searchQuery) {
                            searchQuery = next
                            selectedIds = emptySet()
                        }
                    },
                    onOpenSearch = {
                        selectedIds = emptySet()
                        destination = GalleryDestination.Search
                    },
                    onCloseSearch = {
                        selectedIds = emptySet()
                        destination = GalleryDestination.Albums
                    },
                    onOpenSecurity = { securityOpen = true },
                )
            }
        }
        warmStartAndRefresh()
    }

    override fun onResume() {
        super.onResume()
        val previous = access
        access = readAccessSnapshot()
        if (access.level != AccessLevel.None) {
            showDenial = false
        }
        if (previous.level != access.level || previous.canReadMediaLocation != access.canReadMediaLocation) {
            warmStartAndRefresh()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(debouncedRefresh)
        contentResolver.unregisterContentObserver(mediaObserver)
        repository.cancel()
        super.onDestroy()
    }

    private fun requestChange(change: MediaChange) {
        val now = System.currentTimeMillis()
        val blocked = changeBlocked(change, lockStore.locks.value) { kind ->
            securityViewModel.isUnlocked(kind, now)
        }
        if (blocked != null) {
            pendingChange = change
            actionGate = blocked
            return
        }
        dispatch(change)
    }

    private fun dispatch(change: MediaChange) {
        when (change) {
            is MediaChange.Hide,
            is MediaChange.Unhide,
            is MediaChange.Exclude,
            is MediaChange.Unexclude,
            -> applyUserChange(change)
            else -> applyChange(change)
        }
    }

    private fun requestBiometric(
        onSuccess: () -> Unit,
        onNegative: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!biometricAuthenticator.canAuthenticate()) {
            onError(getString(R.string.security_biometric_unavailable))
            return
        }
        biometricAuthenticator.authenticate(
            title = getString(R.string.security_biometric_prompt_title),
            subtitle = getString(R.string.security_biometric_prompt_subtitle),
            negativeButton = getString(R.string.security_biometric_negative),
            onSuccess = onSuccess,
            onNegative = onNegative,
            onError = onError,
        )
    }

    private fun cancelBiometric() {
        if (::biometricAuthenticator.isInitialized) {
            biometricAuthenticator.cancel()
        }
    }

    private fun applyChange(change: MediaChange) {
        lifecycleScope.launch {
            val result = repository.applyChange(change)
            if (result.pathRemap.isNotEmpty()) {
                favoriteStore.remapPaths(result.pathRemap)
                photoConfigStore.remapPaths(result.pathRemap)
            }
            if (!result.ok) {
                Toast.makeText(
                    this@NextActivity,
                    result.message ?: getString(R.string.action_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            } else if (result.message != null) {
                Toast.makeText(this@NextActivity, result.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun applyUserChange(change: MediaChange) {
        lifecycleScope.launch {
            repository.applyChange(change)
            if (change is MediaChange.Exclude || change is MediaChange.Unexclude) {
                repository.refresh()
            }
        }
    }

    private fun ensureCustomOrders(visiblePaths: List<String>) {
        val existing = folderUserStore.records.value
        val ordered = visiblePaths.sortedWith(
            compareBy<String> { existing[it]?.customOrder ?: Int.MAX_VALUE }
                .thenBy { it },
        )
        folderUserStore.setCustomOrders(ordered)
    }

    private fun warmStartAndRefresh() {
        lifecycleScope.launch {
            repository.hydrate(access)
            repository.refresh()
        }
    }

    private fun registerMediaObserver() {
        val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val videos = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        contentResolver.registerContentObserver(images, true, mediaObserver)
        contentResolver.registerContentObserver(videos, true, mediaObserver)
    }

    companion object {
        private const val MEDIASTORE_DEBOUNCE_MS = 1000L
    }
}
