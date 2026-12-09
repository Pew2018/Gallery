package org.fossify.gallery.next

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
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
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import java.io.File
import java.io.FileInputStream
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.access.openAllFilesSettings
import org.fossify.gallery.next.access.openApplicationSettings
import org.fossify.gallery.next.access.permissionsToRequest
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.backup.TransferApplyResult
import org.fossify.gallery.next.backup.TransferKind
import org.fossify.gallery.next.backup.TransferPreview
import org.fossify.gallery.next.backup.TransferSnapshot
import org.fossify.gallery.next.backup.appearanceToAppSettings
import org.fossify.gallery.next.backup.applyTransferEntries
import org.fossify.gallery.next.backup.buildDiagnosticsZip
import org.fossify.gallery.next.backup.buildTransferZip
import org.fossify.gallery.next.backup.browseAlbumSort
import org.fossify.gallery.next.backup.browseNavSlots
import org.fossify.gallery.next.backup.clearThumbnailCache
import org.fossify.gallery.next.backup.decodeAppearanceTransfer
import org.fossify.gallery.next.backup.decodeBrowseTransfer
import org.fossify.gallery.next.backup.decodeContentSortTransfer
import org.fossify.gallery.next.backup.decodeDiagnosticsTransfer
import org.fossify.gallery.next.backup.decodeFavoriteFolders
import org.fossify.gallery.next.backup.decodeFavoriteMedia
import org.fossify.gallery.next.backup.decodeViewerTransfer
import org.fossify.gallery.next.backup.encodeKind
import org.fossify.gallery.next.backup.exportContentSortLocations
import org.fossify.gallery.next.backup.favoriteFoldersFromStore
import org.fossify.gallery.next.backup.importContentSortLocations
import org.fossify.gallery.next.backup.loadPriorityFromStored
import org.fossify.gallery.next.backup.parseTransferBytes
import org.fossify.gallery.next.backup.previewTransfer
import org.fossify.gallery.next.backup.scanForLoadPriority
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.userdata.FavoriteFolderAdded
import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.ContentBrowseResult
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
import org.fossify.gallery.next.files.fileProviderUri
import org.fossify.gallery.next.files.mimeForExtension
import org.fossify.gallery.next.files.EXTRA_SHORTCUT_MEDIA_PATH
import org.fossify.gallery.next.files.requestPinMediaShortcut
import org.fossify.gallery.next.files.openWithMedia
import org.fossify.gallery.next.files.printImage
import org.fossify.gallery.next.files.recycleRoot
import org.fossify.gallery.next.files.setAsMedia
import org.fossify.gallery.next.files.shareMedia
import org.fossify.gallery.next.files.storageRoots
import org.fossify.gallery.next.index.DefaultMediaRepository
import org.fossify.gallery.next.index.FileSnapshotCache
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.isPublished
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.ui.LocalDateFormatStyle
import org.fossify.gallery.next.ui.LocalHierarchicalDismissController
import org.fossify.gallery.next.ui.PredictiveBackCommit
import org.fossify.gallery.next.ui.PredictiveBackDestinationLayers
import org.fossify.gallery.next.ui.SettingsLanding
import org.fossify.gallery.next.ui.SettingsScreen
import org.fossify.gallery.next.ui.GalleryBottomBar
import org.fossify.gallery.next.ui.canNavigateUp
import org.fossify.gallery.next.ui.historyAfterNavigate
import org.fossify.gallery.next.ui.isPrimaryTab
import org.fossify.gallery.next.ui.homeNavSlot
import org.fossify.gallery.next.ui.leftmostTab
import org.fossify.gallery.next.ui.startupDestination
import org.fossify.gallery.next.ui.photosTabNavigation
import org.fossify.gallery.next.ui.resolveNavigateUp
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.media.AndroidMediaStoreQuery
import org.fossify.gallery.next.media.extensionOf
import org.fossify.gallery.next.system.EXTRA_FOLDER_PATH
import org.fossify.gallery.next.system.FOLDER_WIDGET_PREFS
import org.fossify.gallery.next.system.FolderWidgetProvider
import org.fossify.gallery.next.system.SystemIntentKind
import org.fossify.gallery.next.system.classifySystemIntent
import org.fossify.gallery.next.system.externalViewerTarget
import org.fossify.gallery.next.system.folderDisplayName
import org.fossify.gallery.next.system.mediaItemForExternalPath
import org.fossify.gallery.next.system.resolveIncomingMediaPath
import org.fossify.gallery.next.system.snapshotForSelection
import org.fossify.gallery.next.system.widgetBindingEntries
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.FileLockStore
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.LockMethod
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.security.accessBlocked
import org.fossify.gallery.next.security.changeBlocked
import org.fossify.gallery.next.security.displayHiddenPaths
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.security.shouldRevealHidden
import org.fossify.gallery.next.ui.AccessHome
import org.fossify.gallery.next.editor.isVideoEditTarget
import org.fossify.gallery.next.ui.ExternalViewFailedScreen
import org.fossify.gallery.next.ui.editor.ImageEditorScreen
import org.fossify.gallery.next.ui.editor.VideoEditRejectedScreen
import org.fossify.gallery.next.ui.GalleryDestination
import org.fossify.gallery.next.ui.LockPromptScreen
import org.fossify.gallery.next.ui.NextTheme
import org.fossify.gallery.next.ui.settings.ThemeManager
import org.fossify.gallery.next.ui.ViewerScreen
import org.fossify.gallery.next.ui.WidgetConfigureScreen
import org.fossify.gallery.next.ui.protectingLock
import org.fossify.gallery.next.userdata.FileAppSettingsStore
import org.fossify.gallery.next.userdata.AlbumHomePreferences
import org.fossify.gallery.next.userdata.peekAppSettings
import org.fossify.gallery.next.userdata.resolvedDateFormat
import org.fossify.gallery.next.userdata.resolvedLanguage
import org.fossify.gallery.next.userdata.AlbumHomePrefs
import org.fossify.gallery.next.userdata.ContentViewPreferences
import org.fossify.gallery.next.userdata.ContentViewPrefs
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.fossify.gallery.next.userdata.FilePhotoConfigStore
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.ViewerPreferences
import org.fossify.gallery.next.userdata.ViewerPrefs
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

private enum class SystemSurface {
    Home,
    ViewFile,
    ViewUnresolved,
    Pick,
    WallpaperPick,
    AppSettings,
    WidgetConfigure,
}

private data class EditorSession(
    val path: String,
    val mime: String?,
    val crop: Boolean,
    val external: Boolean,
    val outputUri: String?,
    val nonce: Int,
)

private const val STATE_EDITOR = "editor_open"
private const val STATE_EDITOR_PATH = "editor_path"
private const val STATE_EDITOR_MIME = "editor_mime"
private const val STATE_EDITOR_CROP = "editor_crop"
private const val STATE_EDITOR_EXTERNAL = "editor_external"
private const val STATE_EDITOR_OUTPUT = "editor_output"
private const val STATE_EDITOR_NONCE = "editor_nonce"

class NextActivity : FragmentActivity() {
    private var access by mutableStateOf(
        AccessSnapshot(level = AccessLevel.None, canReadMediaLocation = false),
    )
    private var showDenial by mutableStateOf(false)
    private var allFilesSettingsUnavailable by mutableStateOf(false)
    private var appSettingsUnavailable by mutableStateOf(false)
    private var destination by mutableStateOf<GalleryDestination>(GalleryDestination.Albums)
    private var destinationHistory by mutableStateOf<List<GalleryDestination>>(emptyList())
    /** Bottom-bar item that opened the current branch. Empty folder/search history uses this. */
    private var hostTab by mutableStateOf<GalleryDestination>(GalleryDestination.Albums)
    private var navSlots by mutableStateOf(DEFAULT_NAV_SLOTS)
    private var selectedIds by mutableStateOf<Set<String>>(emptySet())
    private var searchQuery by mutableStateOf("")
    private var surface by mutableStateOf(SystemSurface.Home)
    private var editorSession by mutableStateOf<EditorSession?>(null)
    private var editorNonce = 0
    private var externalPath by mutableStateOf<String?>(null)
    private var externalMime by mutableStateOf<String?>(null)
    private var pickMime by mutableStateOf<String?>(null)
    private var viewRequest by mutableStateOf(0)
    private var widgetId by mutableStateOf(AppWidgetManager.INVALID_APPWIDGET_ID)
    private var widgetShowName by mutableStateOf(true)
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
    private var settingsOpen by mutableStateOf(false)
    private var settingsLanding by mutableStateOf(SettingsLanding.Home)
    private var importPreview by mutableStateOf<TransferPreview?>(null)
    private var settingsMessage by mutableStateOf<String?>(null)
    private var pendingImport: ByteArray? = null
    private var pendingImportName: String? = null
    private var pendingExportKind: TransferKind? = null
    private var actionGate by mutableStateOf<LockKind?>(null)
    private var pendingChange by mutableStateOf<MediaChange?>(null)
    private lateinit var userDir: File
    private lateinit var appSettingsStore: FileAppSettingsStore

    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = readAccessSnapshot()
        showDenial = access.level == AccessLevel.None
        warmStartAndRefresh()
    }

    private val exportZipLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) writeTransferTo(uri, kinds = TransferKind.entries.toSet())
    }

    private val exportTextLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val kind = pendingExportKind
        pendingExportKind = null
        if (uri != null && kind != null) writeTransferTo(uri, kinds = setOf(kind))
    }

    private val exportJsonLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val kind = pendingExportKind
        pendingExportKind = null
        if (uri != null && kind != null) writeTransferTo(uri, kinds = setOf(kind))
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) readImport(uri)
    }

    private val exportDiagnosticsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) writeDiagnostics(uri)
    }

    override fun attachBaseContext(newBase: Context) {
        val settings = peekAppSettings(File(newBase.filesDir, "userdata"))
        super.attachBaseContext(newBase.wrapAppLanguage(settings))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Transparent scrims so Compose/surface (not the platform window) owns the
        // status and gesture-nav bands. Theme.GalleryNext supplies a light/dark
        // windowBackground as a first-frame fallback.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = AndroidColor.TRANSPARENT,
                darkScrim = AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = AndroidColor.TRANSPARENT,
                darkScrim = AndroidColor.TRANSPARENT,
            ),
        )
        access = readAccessSnapshot()
        primaryStoragePath = normalizeAbsolutePath(
            Environment.getExternalStorageDirectory().absolutePath,
        )
        recycleRootPath = recycleRoot(primaryStoragePath)
        val query = AndroidMediaStoreQuery(contentResolver)
        val cacheDir = File(filesDir, "index").also { it.mkdirs() }
        userDir = File(filesDir, "userdata").also { it.mkdirs() }
        appSettingsStore = FileAppSettingsStore(userDir)
        ThemeManager.bind(appSettingsStore)
        ThemeManager.refresh()
        folderUserStore = FileFolderUserStore(userDir)
        favoriteStore = FileFavoriteStore(userDir)
        photoConfigStore = FilePhotoConfigStore(userDir)
        lockStore = FileLockStore(userDir)
        biometricAuthenticator = BiometricAuthenticator(this)
        albumHomePreferences = AlbumHomePreferences(albumHomeDataStore)
        // Read before the first frame. The compose collector starts at the default
        // order, which would flash Albums whenever the saved bar starts elsewhere.
        navSlots = runBlocking { albumHomePreferences.prefs.first().navSlots }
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
                scanForLoadPriority(
                    priority = loadPriorityFromStored(appSettingsStore.state.value.loadPriority),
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
        applyIncomingIntent(intent)
        // Placeholder is Albums. Anything an intent already chose (a folder, a
        // viewer) is left alone. Home, pick, and wallpaper still say Albums here,
        // and that has to become whichever slot is actually on the left.
        if (destinationHistory.isEmpty() && destination == GalleryDestination.Albums) {
            resetToDestination(
                startupDestination(
                    navSlots,
                    photoConfigStore.configs.value,
                    photoConfigStore.lastOpenedId.value,
                ),
            )
        }
        restoreEditorSession(savedInstanceState)
        if (isFinishing) return
        clearDynamicShortcuts()
        // Start hydrate/scan before first composition so the albums gate clears sooner.
        warmStartAndRefresh()
        setContent {
            val appSettings by appSettingsStore.state.collectAsState()
            val index by repository.snapshot.collectAsState()
            val selecting = surface == SystemSurface.Pick || surface == SystemSurface.WallpaperPick
            val library = if (selecting) {
                snapshotForSelection(
                    index,
                    if (surface == SystemSurface.WallpaperPick) "image/*" else pickMime,
                )
            } else {
                index
            }
            val scanning by repository.isScanning.collectAsState()
            val userState by folderUserStore.state.collectAsState()
            val lockState by lockStore.locks.collectAsState()
            val lockCredential by lockStore.credential.collectAsState()
            val showMergedNote by lockStore.showMergedNote.collectAsState()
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
            val lastOpenedPhotoConfigId by photoConfigStore.lastOpenedId.collectAsState()
            val albumPrefs by albumHomePreferences.prefs.collectAsState(initial = AlbumHomePrefs())
            SideEffect { navSlots = albumPrefs.navSlots }
            val contentPrefsCache = remember { HashMap<String, ContentViewPrefs>() }
            val indexReady = library.isPublished()
            val albums = remember(library, userState, albumPrefs, recycleRootPath, hiddenForDisplay) {
                presentAlbums(
                    snapshot = library,
                    records = userState.folders,
                    sort = albumPrefs.sort,
                    descending = albumPrefs.sortDescending,
                    randomSeed = albumPrefs.randomSeed,
                    hiddenPaths = hiddenForDisplay,
                    recycleRoot = recycleRootPath,
                    recycleLabel = getString(R.string.recycle_bin),
                )
            }
            val resolvedFavorites = remember(
                library,
                favoriteState,
                hiddenForDisplay,
                recycleRootPath,
            ) {
                resolveFavorites(
                    snapshot = library,
                    favorites = favoriteState,
                    hiddenPaths = hiddenForDisplay,
                    recycleRoot = recycleRootPath,
                )
            }
            val photoConfigsUnlocked =
                lockState.lockOf(LockKind.PhotoConfigs).method == LockMethod.Off ||
                    (unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.PhotoConfigs, nowMs))
            val resolvedPhotoById = remember(
                library,
                photoConfigs,
                favoriteState.files,
                hiddenForDisplay,
                recycleRootPath,
                photoConfigsUnlocked,
            ) {
                photoConfigs.associate { config ->
                    config.id to resolvePhotoConfig(
                        config = config,
                        snapshot = library,
                        favoriteFilePaths = favoriteState.files,
                        hiddenPaths = hiddenForDisplay,
                        recycleRoot = recycleRootPath,
                        photoConfigsUnlocked = photoConfigsUnlocked,
                    )
                }
            }
            val viewerSession by viewerViewModel.session.collectAsStateWithLifecycle()
            val viewerPrefs by viewerPreferences.prefs.collectAsState(initial = ViewerPrefs())
            val externalMedia = externalPath?.let { path ->
                if (surface == SystemSurface.ViewFile) {
                    mediaItemForExternalPath(path, externalMime, index.items)
                } else {
                    null
                }
            }
            val itemsById = remember(index, externalMedia) {
                val map = index.items.associateBy { it.id }.toMutableMap()
                if (externalMedia != null) map[externalMedia.id] = externalMedia
                map
            }
            CompositionLocalProvider(
                LocalDateFormatStyle provides appSettings.resolvedDateFormat(),
            ) {
            NextTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                run underlay@{
                @Composable
                fun GallerySettings(
                    predictiveLayer: Boolean,
                    landing: SettingsLanding,
                    onClose: () -> Unit,
                ) {
                    SettingsScreen(
                        language = appSettings.resolvedLanguage(),
                        dateFormat = appSettings.resolvedDateFormat(),
                        viewerPrefs = viewerPrefs,
                        preview = importPreview,
                        message = settingsMessage,
                        settingsUnavailable = appSettingsUnavailable,
                        diagnosticsEnabled = appSettings.diagnosticsEnabled,
                        onExportAll = { exportZipLauncher.launch("gallery-transfer.zip") },
                        onExportKind = ::launchExportKind,
                        onImport = {
                            importBackupLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                ),
                            )
                        },
                        onConfirmRestore = ::confirmImport,
                        onCancelRestore = {
                            pendingImport = null
                            pendingImportName = null
                            importPreview = null
                        },
                        onLanguage = { language ->
                            val current = appSettingsStore.state.value.resolvedLanguage()
                            if (language != current) {
                                appSettingsStore.setLanguage(language)
                                recreate()
                            }
                        },
                        onDateFormat = { style -> appSettingsStore.setDateFormat(style) },
                        onViewerPrefs = { next ->
                            lifecycleScope.launch { viewerPreferences.update { next } }
                        },
                        onDiagnosticsEnabled = { enabled ->
                            appSettingsStore.setDiagnosticsEnabled(enabled)
                        },
                        onClearThumbs = {
                            val cleared = clearThumbnailCache(filesDir)
                            settingsMessage = if (cleared.removedFiles == 0) {
                                getString(R.string.settings_thumbs_empty)
                            } else {
                                getString(R.string.settings_thumbs_cleared, cleared.removedFiles)
                            }
                        },
                        onExportDiagnostics = {
                            exportDiagnosticsLauncher.launch("gallery-diagnostics.zip")
                        },
                        onOpenSystemSettings = {
                            appSettingsUnavailable = !openApplicationSettings()
                        },
                        navSlots = albumPrefs.navSlots,
                        onNavSlots = { slots ->
                            lifecycleScope.launch { albumHomePreferences.setNavSlots(slots) }
                        },
                        locks = lockState,
                        credential = lockCredential,
                        showMergedNote = showMergedNote,
                        excludedPrefixes = userState.excludedPrefixes,
                        unlockedKinds = unlockedKinds,
                        onSetCredential = { config ->
                            val saved = lockStore.setCredential(config)
                            if (!saved) {
                                Toast.makeText(
                                    this@NextActivity,
                                    getString(R.string.security_save_failed),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            saved
                        },
                        onClearCredential = { lockStore.clearCredential() },
                        onSetEnabled = { kind, on ->
                            if (!lockStore.setEnabled(kind, on)) {
                                Toast.makeText(
                                    this@NextActivity,
                                    getString(R.string.security_save_failed),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        onAcknowledgeMerged = { lockStore.acknowledgeMergedNote() },
                        onGrantLock = { kind -> grant(kind) },
                        onUnexclude = { prefix ->
                            requestChange(MediaChange.Unexclude(listOf(prefix)))
                        },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = ::cancelBiometric,
                        landing = landing,
                        onClose = onClose,
                        predictiveLayer = predictiveLayer,
                    )
                }
                LaunchedEffect(viewRequest) {
                    val path = externalPath
                    if (viewRequest > 0 && surface == SystemSurface.ViewFile && path != null) {
                        val target = externalViewerTarget(path)
                        viewerViewModel.open(target.folderKey, target.ids, target.ids.first())
                    }
                }
                LaunchedEffect(index.generation, index.complete) {
                    if (index.complete) {
                        FolderWidgetProvider.refreshAll(this@NextActivity)
                    }
                }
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
                    return@underlay
                }
                if (surface == SystemSurface.ViewUnresolved) {
                    ExternalViewFailedScreen(onClose = { finish() })
                    return@underlay
                }
                if (surface == SystemSurface.WidgetConfigure) {
                    WidgetConfigureScreen(
                        albums = albums.filter { it.path != recycleRootPath },
                        showName = widgetShowName,
                        onShowNameChange = { widgetShowName = it },
                        onPickFolder = { album -> bindWidget(album.path) },
                        onRequestAccess = if (
                            access.level == AccessLevel.None || access.level == AccessLevel.Partial
                        ) {
                            {
                                mediaPermissionLauncher.launch(
                                    permissionsToRequest(Build.VERSION.SDK_INT),
                                )
                            }
                        } else {
                            null
                        },
                    )
                    return@underlay
                }
                val session = viewerSession
                if (surface == SystemSurface.ViewFile) {
                    if (session != null) {
                        ViewerScreen(
                            viewModel = viewerViewModel,
                            session = session,
                            itemsById = itemsById,
                            prefs = viewerPrefs,
                            onEdit = { item ->
                                editorNonce += 1
                                editorSession = EditorSession(
                                    path = item.id,
                                    mime = editorMime(item),
                                    crop = false,
                                    external = false,
                                    outputUri = null,
                                    nonce = editorNonce,
                                )
                            },
                            onClose = {
                                viewerViewModel.close()
                                finish()
                            },
                            onShare = { paths -> shareMedia(this@NextActivity, paths) },
                            onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                            onToggleFavorite = { paths ->
                                val allFavorite = paths.isNotEmpty() &&
                                    paths.all { favoriteStore.isFileFavorite(it) }
                                paths.forEach { path ->
                                    favoriteStore.setFile(path, favorite = !allFavorite)
                                }
                            },
                            favoriteIds = favoriteState.files,
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize())
                    }
                    return@underlay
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
                    return@underlay
                }
                if (surface == SystemSurface.AppSettings) {
                    GallerySettings(
                        predictiveLayer = false,
                        landing = SettingsLanding.Home,
                        onClose = {
                            pendingImport = null
                            importPreview = null
                            settingsMessage = null
                            finish()
                        },
                    )
                    return@underlay
                }
                if (pageGate != null && !settingsOpen) {
                    LockPromptScreen(
                        kind = pageGate,
                        config = lockState.lockOf(pageGate),
                        allowCancel = true,
                        onCancel = {
                            resetToDestination(GalleryDestination.Albums)
                        },
                        onUnlocked = { grant(pageGate) },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = ::cancelBiometric,
                    )
                    return@underlay
                }
                Box(modifier = Modifier.fillMaxSize()) {
                PredictiveBackDestinationLayers(
                    destination = destination,
                    history = destinationHistory,
                    navOrder = albumPrefs.navSlots,
                    hostTab = hostTab,
                    enabled = selectedIds.isEmpty() &&
                        session == null &&
                        editorSession == null &&
                        !settingsOpen &&
                        canNavigateUp(destination, destinationHistory, albumPrefs.navSlots, hostTab),
                    onNavigateUp = { navigateUpFromDestination() },
                    bottomBar = { chromeDestination ->
                        if (
                            access.level == AccessLevel.Media ||
                            access.level == AccessLevel.AllFiles
                        ) {
                            GalleryBottomBar(
                                slots = albumPrefs.navSlots,
                                selected = chromeDestination.homeNavSlot()
                                    ?.takeIf { it in albumPrefs.navSlots },
                                searchSelected = chromeDestination is GalleryDestination.Search,
                                onSelect = { slot ->
                                    when (slot) {
                                        HomeNavSlot.Albums -> navigateTo(GalleryDestination.Albums)
                                        HomeNavSlot.All -> navigateTo(GalleryDestination.AllContent)
                                        HomeNavSlot.Favorites ->
                                            navigateTo(GalleryDestination.Favorites)
                                        HomeNavSlot.Photos -> navigateToPhotosTab(
                                            configs = photoConfigs,
                                            lastOpenedId = lastOpenedPhotoConfigId,
                                        )
                                    }
                                },
                                onSearch = { navigateTo(GalleryDestination.Search) },
                            )
                        }
                    },
                ) { layerDestination, layerInteractive ->
                // Read once in composition: the up arrow lambda below is not
                // composable, so it cannot query the local itself.
                val cardDismiss = LocalHierarchicalDismissController.current
                // Each layer reads its own content key. Falling back to ALL_CONTENT
                // made a folder's exit frame show the all-media grid.
                val layerKey = layerDestination.contentKey
                val layerPrefsState = rememberContentViewPrefs(
                    preferences = contentViewPreferences,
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
                            recycleRoot = recycleRootPath,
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
                    recycleRootPath,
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
                            recycleRoot = recycleRootPath,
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
                    onMoveCustom = { album, delta ->
                        ensureCustomOrders(albums.map { it.path })
                        folderUserStore.moveCustom(album.path, delta)
                    },
                    onSetAlbumLayout = { layout ->
                        lifecycleScope.launch { albumHomePreferences.setLayout(layout) }
                    },
                    onSetAlbumSort = { mode, descending ->
                        lifecycleScope.launch {
                            if (mode == AlbumSortMode.Custom) {
                                ensureCustomOrders(albums.map { it.path })
                            }
                            albumHomePreferences.setSort(mode, descending)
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
                        navigateTo(GalleryDestination.Folder(album.path, album.name))
                    },
                    onNavigateAlbums = {
                        navigateTo(GalleryDestination.Albums)
                    },
                    onNavigateAll = {
                        navigateTo(GalleryDestination.AllContent)
                    },
                    onNavigateFavorites = {
                        navigateTo(GalleryDestination.Favorites)
                    },
                    onNavigatePhotos = {
                        navigateToPhotosTab(
                            configs = photoConfigs,
                            lastOpenedId = lastOpenedPhotoConfigId,
                        )
                    },
                    onNavigateUp = {
                        if (layerInteractive) {
                            // The up arrow plays the same exit as the gesture. Folders
                            // seek the activity-axis pair; other stacked pages settle
                            // the card. Fall back when that layer is not composed.
                            if (cardDismiss?.dismiss() != true) navigateUpFromDestination()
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
                    onSetContentSort = { mode, descending ->
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch {
                            contentViewPreferences.setSort(key, mode, descending)
                        }
                    },
                    onReshuffleContentRandom = {
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.reshuffleRandom(key) }
                    },
                    onSetContentGroup = { mode ->
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setGroupMode(key, mode) }
                    },
                    onToggleReverseGroups = {
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch {
                            contentViewPreferences.setReverseGroups(key, !layerPrefs.reverseGroups)
                        }
                    },
                    onToggleShowCount = {
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch {
                            contentViewPreferences.setShowCount(key, !layerPrefs.showCount)
                        }
                    },
                    onToggleShowFileName = {
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch {
                            contentViewPreferences.setShowFileName(key, !layerPrefs.showFileName)
                        }
                    },
                    onSetContentLayout = { layout ->
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setLayout(key, layout) }
                    },
                    onToggleFilter = { kind ->
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch {
                            val current = layerPrefs.filterKinds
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
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setColumnsPortrait(key, n) }
                    },
                    onSetContentColumnsLandscape = { n ->
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setColumnsLandscape(key, n) }
                    },
                    onSetContentShortcuts = { actions ->
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.setShortcuts(key, actions) }
                    },
                    onResetContentShortcuts = {
                        val key = layerKey ?: return@AccessHome
                        lifecycleScope.launch { contentViewPreferences.resetShortcuts(key) }
                    },
                    onOpenItem = { item ->
                        when (surface) {
                            SystemSurface.Pick -> returnPickedPath(item.id)
                            SystemSurface.WallpaperPick -> {
                                if (item.kind != MediaKind.Video && applyWallpaper(item.id)) {
                                    finish()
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
                    onHideAlbum = { album -> applyUserChange(MediaChange.Hide(listOf(album.path))) },
                    onExcludeAlbum = { album ->
                        requestChange(MediaChange.Exclude(listOf(album.path)))
                    },
                    onDeleteAlbum = { album ->
                        requestChange(MediaChange.DeleteFoldersToRecycle(listOf(album.path)))
                    },
                    onDeleteEmptyFolder = { album ->
                        requestChange(MediaChange.DeleteEmptyFolders(listOf(album.path)))
                    },
                    onCopyAlbum = { album, dest ->
                        requestChange(MediaChange.CopyFolder(album.path, dest))
                    },
                    onMoveAlbum = { album, dest ->
                        requestChange(MediaChange.MoveFolder(album.path, dest))
                    },
                    folderProperties = { album ->
                        org.fossify.gallery.next.browse.folderPropertiesView(
                            album = album,
                            hiddenPaths = userState.hiddenPaths,
                            excludedPrefixes = userState.excludedPrefixes.toSet(),
                        )
                    },
                    onShare = { paths -> shareMedia(this@NextActivity, paths) },
                    onOpenWith = { path -> openWithMedia(this@NextActivity, path) },
                    onSetAs = { path -> setAsMedia(this@NextActivity, path) },
                    onCopyClipboard = { path -> copyPathToClipboard(this@NextActivity, path) },
                    onPrint = { path -> printImage(this@NextActivity, path) },
                    onShortcut = { path -> requestPinMediaShortcut(this@NextActivity, path) },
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
                        navigateTo(GalleryDestination.Folder(folder.path, folder.name))
                    },
                    onOpenPhotoConfig = { config ->
                        photoConfigStore.setLastOpenedId(config.id)
                        resetToDestination(GalleryDestination.PhotoConfigView(config.id, config.name))
                    },
                    onEditPhotoConfig = { config ->
                        navigateTo(GalleryDestination.PhotoConfigEdit(config?.id), clearSelection = false)
                    },
                    onDeletePhotoConfig = { id ->
                        photoConfigStore.delete(id)
                        destinationHistory = destinationHistory.filterNot { stacked ->
                            stacked is GalleryDestination.PhotoConfigView && stacked.id == id
                        }
                        val current = destination
                        if (current is GalleryDestination.PhotoConfigView && current.id == id) {
                            val next = photoConfigStore.configs.value.firstOrNull()
                            if (next != null) {
                                photoConfigStore.setLastOpenedId(next.id)
                                resetToDestination(
                                    GalleryDestination.PhotoConfigView(next.id, next.name),
                                )
                            } else {
                                resetToDestination(GalleryDestination.Photos)
                            }
                        }
                    },
                    onSavePhotoConfig = { draft ->
                        val saved = photoConfigStore.save(draft) ?: return@AccessHome
                        photoConfigStore.setLastOpenedId(saved.id)
                        resetToDestination(
                            GalleryDestination.PhotoConfigView(saved.id, saved.name),
                        )
                    },
                    onCancelPhotoEdit = { cancelPhotoEdit() },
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
                    onOpenSearch = {
                        navigateTo(GalleryDestination.Search)
                    },
                    onCloseSearch = {
                        if (!navigateUpFromDestination()) {
                            resetToDestination(leftmostTab(navSlots))
                        }
                    },
                    onOpenSecurity = {
                        settingsLanding = SettingsLanding.Security
                        settingsOpen = true
                    },
                    onOpenSettings = {
                        settingsLanding = SettingsLanding.Home
                        settingsOpen = true
                    },
                    selectionHint = when (surface) {
                        SystemSurface.Pick -> getString(R.string.system_pick_hint)
                        SystemSurface.WallpaperPick -> getString(R.string.system_wallpaper_hint)
                        else -> null
                    },
                )
                }
                // Selection clear is intentionally commit-only (no layer to scrub).
                // Destination up uses PredictiveBackDestinationLayers above. Viewer wins when open.
                PredictiveBackCommit(enabled = selectedIds.isNotEmpty() && session == null) {
                    selectedIds = emptySet()
                }
                if (session != null) {
                    ViewerScreen(
                        viewModel = viewerViewModel,
                        session = session,
                        itemsById = itemsById,
                        prefs = viewerPrefs,
                        onEdit = { item ->
                            editorNonce += 1
                            editorSession = EditorSession(
                                path = item.id,
                                mime = editorMime(item),
                                crop = false,
                                external = false,
                                outputUri = null,
                                nonce = editorNonce,
                            )
                        },
                        onClose = { viewerViewModel.close() },
                        onShare = { paths -> shareMedia(this@NextActivity, paths) },
                        onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                        onToggleFavorite = { paths ->
                            val allFavorite = paths.isNotEmpty() &&
                                paths.all { favoriteStore.isFileFavorite(it) }
                            paths.forEach { path ->
                                favoriteStore.setFile(path, favorite = !allFavorite)
                            }
                        },
                        favoriteIds = favoriteState.files,
                    )
                }
                }
                AnimatedVisibility(
                    visible = settingsOpen,
                    enter = EnterTransition.None,
                    // The overlay draws the activity-axis enter and the predictive
                    // surface itself. A second vertical exit would play after that.
                    exit = ExitTransition.None,
                ) {
                    GallerySettings(
                        predictiveLayer = true,
                        landing = settingsLanding,
                        onClose = {
                            pendingImport = null
                            importPreview = null
                            settingsMessage = null
                            settingsOpen = false
                        },
                    )
                }
                } // underlay
                val editing = editorSession
                if (editing != null && !appBlocked) {
                    if (isVideoEditTarget(editing.mime, editing.path)) {
                        VideoEditRejectedScreen(onClose = { closeEditor(saved = false) })
                    } else {
                        ImageEditorScreen(
                            path = editing.path,
                            startInCrop = editing.crop,
                            outputUri = editing.outputUri?.let(Uri::parse),
                            onClose = { closeEditor(saved = false) },
                            onSaved = { uri -> closeEditor(saved = true, resultUri = uri) },
                        )
                    }
                }
                }
            }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val session = editorSession ?: return
        outState.putBoolean(STATE_EDITOR, true)
        outState.putString(STATE_EDITOR_PATH, session.path)
        outState.putString(STATE_EDITOR_MIME, session.mime)
        outState.putBoolean(STATE_EDITOR_CROP, session.crop)
        outState.putBoolean(STATE_EDITOR_EXTERNAL, session.external)
        outState.putString(STATE_EDITOR_OUTPUT, session.outputUri)
        outState.putInt(STATE_EDITOR_NONCE, session.nonce)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIncomingIntent(intent)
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

    private fun applyIncomingIntent(intent: Intent) {
        val shortcutPath = intent.getStringExtra(EXTRA_SHORTCUT_MEDIA_PATH)
        if (!shortcutPath.isNullOrBlank()) {
            editorSession = null
            val path = normalizeAbsolutePath(shortcutPath)
            externalMime = null
            viewerViewModel.close()
            externalPath = path
            surface = SystemSurface.ViewFile
            viewRequest += 1
            return
        }
        when (classifySystemIntent(intent.action)) {
            SystemIntentKind.View, SystemIntentKind.CameraReview -> {
                editorSession = null
                val path = resolvePath(intent)
                externalMime = intent.type
                viewerViewModel.close()
                if (path == null) {
                    externalPath = null
                    surface = SystemSurface.ViewUnresolved
                } else {
                    externalPath = path
                    surface = SystemSurface.ViewFile
                    viewRequest += 1
                }
            }
            SystemIntentKind.Edit, SystemIntentKind.Crop -> {
                viewerViewModel.close()
                val path = resolvePath(intent)
                externalMime = intent.type
                if (path == null) {
                    editorSession = null
                    externalPath = null
                    surface = SystemSurface.ViewUnresolved
                } else {
                    externalPath = path
                    surface = SystemSurface.Home
                    editorNonce += 1
                    editorSession = EditorSession(
                        path = path,
                        mime = intent.type,
                        crop = classifySystemIntent(intent.action) == SystemIntentKind.Crop,
                        external = true,
                        outputUri = outputExtra(intent)?.toString(),
                        nonce = editorNonce,
                    )
                }
            }
            SystemIntentKind.Pick, SystemIntentKind.GetContent -> {
                editorSession = null
                viewerViewModel.close()
                pickMime = intent.type
                surface = SystemSurface.Pick
                resetToDestination(GalleryDestination.Albums)
                setResult(RESULT_CANCELED)
            }
            SystemIntentKind.SetWallpaper -> {
                editorSession = null
                val path = resolvePath(intent)
                if (path != null && applyWallpaper(path)) {
                    setResult(RESULT_OK)
                    finish()
                    return
                }
                viewerViewModel.close()
                pickMime = "image/*"
                surface = SystemSurface.WallpaperPick
                resetToDestination(GalleryDestination.Albums)
                setResult(RESULT_CANCELED)
            }
            SystemIntentKind.AppSettings -> {
                editorSession = null
                viewerViewModel.close()
                surface = SystemSurface.AppSettings
            }
            SystemIntentKind.WidgetConfigure -> {
                editorSession = null
                widgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                surface = SystemSurface.WidgetConfigure
                setResult(
                    RESULT_CANCELED,
                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
                )
            }
            SystemIntentKind.OpenFolder -> {
                editorSession = null
                viewerViewModel.close()
                externalPath = null
                surface = SystemSurface.Home
                val raw = intent.getStringExtra(EXTRA_FOLDER_PATH)
                if (!raw.isNullOrBlank() && raw.startsWith("/")) {
                    val path = normalizeAbsolutePath(raw)
                    resetToDestination(
                        GalleryDestination.Folder(path, folderDisplayName(path)),
                        history = listOf(GalleryDestination.Albums),
                    )
                }
            }
            SystemIntentKind.None -> Unit
        }
    }

    private fun restoreEditorSession(saved: Bundle?) {
        if (saved == null || !saved.getBoolean(STATE_EDITOR)) return
        val savedPath = saved.getString(STATE_EDITOR_PATH) ?: return
        val savedNonce = saved.getInt(STATE_EDITOR_NONCE)
        val current = editorSession
        if (current != null && current.path == savedPath) {
            editorNonce = savedNonce
            editorSession = current.copy(nonce = savedNonce)
            return
        }
        if (current == null && savedPath.isNotBlank()) {
            editorNonce = savedNonce
            editorSession = EditorSession(
                path = savedPath,
                mime = saved.getString(STATE_EDITOR_MIME),
                crop = saved.getBoolean(STATE_EDITOR_CROP),
                external = saved.getBoolean(STATE_EDITOR_EXTERNAL),
                outputUri = saved.getString(STATE_EDITOR_OUTPUT),
                nonce = savedNonce,
            )
        }
    }

    private fun navigateTo(next: GalleryDestination, clearSelection: Boolean = true) {
        destinationHistory = historyAfterNavigate(destination, next, destinationHistory)
        destination = next
        if (clearSelection) selectedIds = emptySet()
        syncHostTab()
    }

    private fun resetToDestination(next: GalleryDestination, history: List<GalleryDestination> = emptyList()) {
        destinationHistory = history
        destination = next
        selectedIds = emptySet()
        syncHostTab()
    }

    /** Remember the bottom-bar item that owns this branch, even if history is later empty. */
    private fun syncHostTab() {
        hostTab = destinationHistory.lastOrNull { it.isPrimaryTab() }
            ?: destination.takeIf { it.isPrimaryTab() }
            ?: hostTab
    }

    /** Bottom-bar Photos: open the remembered grid, or the first config, or the empty list. */
    private fun navigateToPhotosTab(
        configs: List<PhotoConfig>,
        lastOpenedId: String?,
    ) {
        val lastOpened = configs.find { it.id == lastOpenedId } ?: configs.firstOrNull()
        val (target, history) = photosTabNavigation(destination, lastOpened)
        if (target is GalleryDestination.PhotoConfigView) {
            photoConfigStore.setLastOpenedId(target.id)
        }
        resetToDestination(target, history)
    }

    private fun cancelPhotoEdit() {
        if (!navigateUpFromDestination()) {
            resetToDestination(GalleryDestination.Photos)
        }
    }

    private fun navigateUpFromDestination(): Boolean {
        val resolved = resolveNavigateUp(
            destination,
            destinationHistory,
            navSlots,
            hostTab,
        ) ?: return false
        destination = resolved.first
        destinationHistory = resolved.second
        selectedIds = emptySet()
        syncHostTab()
        return true
    }

    private fun editorMime(item: MediaItem): String {
        return if (item.kind == MediaKind.Video) "video/*" else item.mime
    }

    private fun closeEditor(saved: Boolean, resultUri: Uri? = null) {
        val external = editorSession?.external == true
        editorSession = null
        if (saved) repository.refresh()
        if (!external) return
        if (saved) {
            val data = Intent()
            if (resultUri != null && resultUri.scheme.equals("content", ignoreCase = true)) {
                data.data = resultUri
                data.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                callingPackage?.let { caller ->
                    try {
                        grantUriPermission(caller, resultUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) {
                    }
                }
            } else if (resultUri != null) {
                data.data = resultUri
            }
            setResult(RESULT_OK, data)
        } else {
            setResult(RESULT_CANCELED)
        }
        finish()
    }

    private fun outputExtra(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT)
        }
    }

    private fun resolvePath(intent: Intent): String? {
        val uris = ArrayList<Uri?>()
        uris.add(intent.data)
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                uris.add(clip.getItemAt(i).uri)
            }
        }
        streamExtra(intent)?.let { uris.add(it) }
        val extra = intent.getStringExtra("path") ?: intent.getStringExtra("file_path")
        return resolveIncomingMediaPath(
            resolver = contentResolver,
            fileProviderAuthority = "$packageName.fileprovider",
            candidates = uris,
            extraPath = extra,
        )
    }

    private fun streamExtra(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    private fun returnPickedPath(path: String) {
        try {
            val uri = fileProviderUri(this, path)
            val mime = mimeForExtension(extensionOf(path))
            val result = Intent().apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newUri(contentResolver, "media", uri)
            }
            callingPackage?.let { caller ->
                grantUriPermission(caller, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            setResult(RESULT_OK, result)
            finish()
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.system_pick_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyWallpaper(path: String): Boolean {
        return try {
            val manager = WallpaperManager.getInstance(this)
            FileInputStream(path).use { stream -> manager.setStream(stream) }
            Toast.makeText(this, getString(R.string.system_wallpaper_done), Toast.LENGTH_SHORT).show()
            true
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.system_wallpaper_failed), Toast.LENGTH_SHORT).show()
            false
        }
    }


    private fun bindWidget(folderPath: String) {
        val id = widgetId
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val prefs = getSharedPreferences(FOLDER_WIDGET_PREFS, MODE_PRIVATE)
        val editor = prefs.edit()
        for ((key, value) in widgetBindingEntries(id, folderPath, widgetShowName)) {
            if (key.endsWith(".show_name")) {
                editor.putBoolean(key, value == "true")
            } else {
                editor.putString(key, value)
            }
        }
        editor.commit()
        FolderWidgetProvider.update(this, intArrayOf(id))
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }

    private fun clearDynamicShortcuts() {
        try {
            val manager = getSystemService(ShortcutManager::class.java) ?: return
            manager.removeAllDynamicShortcuts()
        } catch (_: Exception) {
            // Some launchers reject shortcut updates.
        }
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

    private fun launchExportKind(kind: TransferKind) {
        pendingExportKind = kind
        when (kind) {
            TransferKind.FavoriteMedia -> exportTextLauncher.launch(kind.entryName)
            else -> exportJsonLauncher.launch(kind.entryName)
        }
    }

    private suspend fun currentTransferSnapshot(): TransferSnapshot {
        val album = albumHomePreferences.prefs.first()
        val viewer = viewerPreferences.prefs.first()
        val favorites = favoriteStore.state.value
        return TransferSnapshot(
            favoriteMedia = favorites.files.toList(),
            favoriteFolders = favoriteFoldersFromStore(favorites.folderEntries()),
            appearance = appSettingsStore.state.value,
            navSlots = album.navSlots,
            albumSort = album.sort,
            albumSortDescending = album.sortDescending,
            contentSort = contentViewDataStore.exportContentSortLocations(),
            viewer = viewer,
            diagnosticsEnabled = appSettingsStore.state.value.diagnosticsEnabled,
        )
    }

    private fun writeTransferTo(uri: android.net.Uri, kinds: Set<TransferKind>) {
        lifecycleScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val snapshot = currentTransferSnapshot()
                    if (kinds.size == 1) {
                        encodeKind(kinds.first(), snapshot)
                    } else {
                        buildTransferZip(snapshot, kinds)
                    }
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("no stream")
                }
                settingsMessage = getString(R.string.settings_export_done)
            } catch (_: Exception) {
                settingsMessage = getString(R.string.settings_export_failed)
            }
        }
    }

    private fun readImport(uri: android.net.Uri) {
        lifecycleScope.launch {
            try {
                val name = uri.lastPathSegment
                val bytes = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("no stream")
                }
                val preview = withContext(Dispatchers.IO) { previewTransfer(bytes, name) }
                pendingImport = bytes
                pendingImportName = name
                importPreview = preview
                settingsMessage = null
            } catch (_: Exception) {
                pendingImport = null
                pendingImportName = null
                importPreview = null
                settingsMessage = getString(R.string.settings_import_unreadable)
            }
        }
    }

    private fun confirmImport() {
        val bytes = pendingImport ?: return
        val name = pendingImportName
        pendingImport = null
        pendingImportName = null
        importPreview = null
        val languageBefore = appSettingsStore.state.value.resolvedLanguage()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val parsed = parseTransferBytes(bytes, name)
                applyTransferEntries(parsed.entries) { kind, entryBytes ->
                    applyTransferKind(kind, entryBytes)
                }
            }
            reloadUserStores()
            settingsMessage = when (result) {
                is TransferApplyResult.Success -> {
                    if (result.skipped.isEmpty()) {
                        getString(R.string.settings_restore_done)
                    } else {
                        getString(R.string.settings_restore_partial)
                    }
                }
                is TransferApplyResult.Failure -> getString(R.string.settings_restore_failed)
            }
            if (
                result is TransferApplyResult.Success &&
                appSettingsStore.state.value.resolvedLanguage() != languageBefore
            ) {
                recreate()
            }
        }
    }

    private suspend fun applyTransferKind(kind: TransferKind, bytes: ByteArray) {
        when (kind) {
            TransferKind.FavoriteMedia -> {
                favoriteStore.replaceFiles(decodeFavoriteMedia(bytes))
            }
            TransferKind.FavoriteFolders -> {
                val folders = decodeFavoriteFolders(bytes).map {
                    FavoriteFolderAdded(path = it.path, addedAt = it.addedAt)
                }
                favoriteStore.replaceFolders(folders)
            }
            TransferKind.Appearance -> {
                val transfer = decodeAppearanceTransfer(bytes)
                val next = appearanceToAppSettings(transfer, appSettingsStore.state.value)
                appSettingsStore.replace(next)
            }
            TransferKind.Browse -> {
                val transfer = decodeBrowseTransfer(bytes)
                val slots = browseNavSlots(transfer)
                val (sort, descending) = browseAlbumSort(transfer)
                albumHomePreferences.setNavSlots(slots)
                albumHomePreferences.setSort(sort, descending)
            }
            TransferKind.ContentSort -> {
                val transfer = decodeContentSortTransfer(bytes)
                contentViewDataStore.importContentSortLocations(transfer.locations)
            }
            TransferKind.Viewer -> {
                val prefs = decodeViewerTransfer(bytes)
                viewerPreferences.update { prefs }
            }
            TransferKind.Diagnostics -> {
                appSettingsStore.setDiagnosticsEnabled(decodeDiagnosticsTransfer(bytes))
            }
        }
    }

    private fun writeDiagnostics(uri: android.net.Uri) {
        lifecycleScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    buildDiagnosticsZip(
                        versions = diagnosticVersions(),
                        logDirectory = File(filesDir, "logs"),
                    )
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("no stream")
                }
                settingsMessage = getString(R.string.settings_diagnostics_done)
            } catch (_: Exception) {
                settingsMessage = getString(R.string.settings_diagnostics_failed)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun diagnosticVersions(): Map<String, String> {
        val info = packageManager.getPackageInfo(packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
        return mapOf(
            "package" to packageName,
            "versionName" to (info.versionName ?: ""),
            "versionCode" to code.toString(),
            "sdk" to Build.VERSION.SDK_INT.toString(),
        )
    }

    private fun reloadUserStores() {
        folderUserStore.reload()
        favoriteStore.reload()
        photoConfigStore.reload()
        lockStore.reload()
        appSettingsStore.reload()
        ThemeManager.refresh()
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
