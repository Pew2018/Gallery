package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.access.openApplicationSettings
import org.fossify.gallery.next.backup.BackupCorruptException
import org.fossify.gallery.next.backup.TransferApplyResult
import org.fossify.gallery.next.backup.TransferKind
import org.fossify.gallery.next.backup.TransferPickCategory
import org.fossify.gallery.next.backup.TransferPreview
import org.fossify.gallery.next.backup.TransferSnapshot
import org.fossify.gallery.next.backup.appearanceToAppSettings
import org.fossify.gallery.next.backup.applyTransferEntries
import org.fossify.gallery.next.backup.browseAlbumSort
import org.fossify.gallery.next.backup.browseNavSlots
import org.fossify.gallery.next.backup.buildDiagnosticsZip
import org.fossify.gallery.next.backup.buildTransferZip
import org.fossify.gallery.next.backup.clearThumbnailCache
import org.fossify.gallery.next.backup.decodeAppearanceTransfer
import org.fossify.gallery.next.backup.decodeBrowseTransfer
import org.fossify.gallery.next.backup.decodeContentSortTransfer
import org.fossify.gallery.next.backup.decodeDiagnosticsTransfer
import org.fossify.gallery.next.backup.decodeFavoriteFolders
import org.fossify.gallery.next.backup.decodeFavoriteMedia
import org.fossify.gallery.next.backup.decodeFavoriteFolderView
import org.fossify.gallery.next.backup.decodeFolderState
import org.fossify.gallery.next.backup.decodePhotoConfigs
import org.fossify.gallery.next.backup.decodeViewerTransfer
import org.fossify.gallery.next.backup.encodeKind
import org.fossify.gallery.next.backup.exportContentSortLocations
import org.fossify.gallery.next.backup.favoriteFoldersFromStore
import org.fossify.gallery.next.backup.folderStateFromStore
import org.fossify.gallery.next.backup.importContentSortLocations
import org.fossify.gallery.next.backup.parseTransferBytes
import org.fossify.gallery.next.backup.scopedTo
import org.fossify.gallery.next.backup.selecting
import org.fossify.gallery.next.backup.toFolderUserState
import org.fossify.gallery.next.backup.toPhotoConfigs
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.hiddenFolderPaths
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.security.changeBlocked
import org.fossify.gallery.next.security.accessBlocked
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.system.FolderWidgetProvider
import org.fossify.gallery.next.ui.LocalDateFormatStyle
import org.fossify.gallery.next.ui.AppUnlockPage
import org.fossify.gallery.next.ui.UnlockDialog
import org.fossify.gallery.next.ui.NextTheme
import org.fossify.gallery.next.ui.clearCoverThumbnailCache
import org.fossify.gallery.next.ui.clearViewerBitmapCache
import org.fossify.gallery.next.ui.trimVideoThumbnailCache
import org.fossify.gallery.next.ui.SettingsPage
import org.fossify.gallery.next.ui.SettingsScreen
import org.fossify.gallery.next.userdata.FavoriteFolderAdded
import org.fossify.gallery.next.userdata.peekAppSettings
import org.fossify.gallery.next.userdata.resolvedDateFormat
import org.fossify.gallery.next.userdata.resolvedLanguage
import org.fossify.gallery.next.userdata.resolvedMediaBackground
import org.fossify.gallery.next.ui.PickerMode
import org.fossify.gallery.next.ui.PickerRequest
import org.fossify.gallery.next.ui.pickerResultFrom
import org.fossify.gallery.next.viewer.FrameExportLocation

/**
 * One settings page per activity. Back is not intercepted while the page is idle,
 * so the system draws the predictive return to the previous settings page or the gallery.
 */
class SettingsActivity : FragmentActivity() {
    private lateinit var runtime: GalleryRuntime
    private lateinit var biometric: BiometricAuthenticator
    private val securityViewModel: SecurityViewModel by viewModels()
    private var importPreview by mutableStateOf<TransferPreview?>(null)
    private var settingsMessage by mutableStateOf<String?>(null)
    private var cacheMessage by mutableStateOf<String?>(null)
    private var pendingImport: ByteArray? = null
    private var pendingImportName: String? = null
    private var pendingImportScope: Set<TransferKind>? = null
    private var pendingExportKinds: Set<TransferKind>? = null
    private var settingsUnavailable by mutableStateOf(false)
    private var actionGate by mutableStateOf<LockKind?>(null)
    private var pendingChange by mutableStateOf<MediaChange?>(null)

    private val exportZipLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        val kinds = pendingExportKinds ?: TransferKind.entries.toSet()
        pendingExportKinds = null
        if (uri != null) writeTransferTo(uri, kinds = kinds)
    }

    private val exportTextLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val kinds = pendingExportKinds
        pendingExportKinds = null
        if (uri != null && kinds != null) writeTransferTo(uri, kinds = kinds)
    }

    private val exportJsonLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val kinds = pendingExportKinds
        pendingExportKinds = null
        if (uri != null && kinds != null) writeTransferTo(uri, kinds = kinds)
    }

    private val importBackupLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            readImport(uri)
        } else {
            pendingImportScope = null
        }
    }

    private val exportDiagnosticsLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) writeDiagnostics(uri)
    }

    private val frameExportFolderLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val folder = pickerResultFrom(result.resultCode, result.data)?.folders?.firstOrNull()
            ?: return@registerForActivityResult
        lifecycleScope.launch {
            runtime.viewerPreferences.update {
                it.copy(
                    frameExportConfigured = true,
                    frameExportLocation = FrameExportLocation.ChosenFolder,
                    frameExportFolder = folder,
                )
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        val settings = peekAppSettings(File(newBase.filesDir, "userdata"))
        super.attachBaseContext(newBase.wrapAppLanguage(settings))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installHierarchicalTransitions(
            animateOpen = !intent.getBooleanExtra(EXTRA_SUPPRESS_OPEN, false),
        )
        galleryEdgeToEdge()
        runtime = GalleryRuntime.acquire(this)
        biometric = BiometricAuthenticator(this)
        val page = pageFrom(intent)
        setContent {
            val appSettings by runtime.appSettingsStore.state.collectAsState()
            // DataStore flows emit asynchronously after the disk read. Do not seed them with
            // data-class defaults: AlbumHomePrefs() carries DEFAULT_NAV_SLOTS, which made the
            // browse page flash all four slots checked before the saved selection arrived.
            val viewerPrefs by runtime.viewerPreferences.prefs.collectAsState(initial = null)
            val albumPrefs by runtime.albumHomePreferences.prefs.collectAsState(initial = null)
            val lockState by runtime.lockStore.locks.collectAsState()
            val lockCredential by runtime.lockStore.credential.collectAsState()
            val showMergedNote by runtime.lockStore.showMergedNote.collectAsState()
            val userState by runtime.folderUserStore.state.collectAsState()
            val index by runtime.repository.snapshot.collectAsState()
            val unlockGen by securityViewModel.generation.collectAsState()
            var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
            // Hidden reveal expires after five minutes; relock the hidden-folder list on time.
            val hiddenDeadline = if (unlockGen >= 0) securityViewModel.unlockUntil(LockKind.Hidden) else null
            LaunchedEffect(hiddenDeadline) {
                val until = hiddenDeadline ?: return@LaunchedEffect
                if (until == Long.MAX_VALUE) return@LaunchedEffect
                nowMs = System.currentTimeMillis()
                val wait = until - nowMs
                if (wait > 0) delay(wait)
                nowMs = System.currentTimeMillis()
            }
            val unlockedKinds = LockKind.entries.mapNotNull { kind ->
                if (unlockGen >= 0 && securityViewModel.isUnlocked(kind, nowMs)) kind else null
            }.toSet()
            val hiddenFolders = hiddenFolderPaths(
                hiddenPaths = userState.hiddenPaths,
                folderPaths = index.folders.map { it.path },
            )
            // Settings can clear every lock, so it must not be a way around the app
            // lock. This activity is exported for APPLICATION_PREFERENCES as well.
            val appBlocked = accessBlocked(
                lockState.lockOf(LockKind.App),
                unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.App, nowMs),
            )
            CompositionLocalProvider(
                LocalDateFormatStyle provides appSettings.resolvedDateFormat(),
            ) {
                NextTheme {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (appBlocked) {
                            AppUnlockPage(
                                config = lockState.lockOf(LockKind.App),
                                allowCancel = true,
                                onCancel = { finish() },
                                onUnlocked = {
                                    securityViewModel.grant(LockKind.App, System.currentTimeMillis())
                                },
                                onRequestBiometric = ::requestBiometric,
                                onCancelBiometric = { biometric.cancel() },
                            )
                            return@Box
                        }
                        val loadedViewerPrefs = viewerPrefs
                        val loadedAlbumPrefs = albumPrefs
                        if (loadedViewerPrefs == null || loadedAlbumPrefs == null) {
                            // Hold the page until persisted preferences are available so the
                            // first frame already shows the real saved state (e.g. nav slots).
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                            )
                            return@Box
                        }
                        SettingsScreen(
                            language = appSettings.resolvedLanguage(),
                            dateFormat = appSettings.resolvedDateFormat(),
                            mediaBackground = appSettings.resolvedMediaBackground(),
                            showScanBar = appSettings.showScanBar,
                            floatingBottomBar = appSettings.floatingBottomBar,
                            fluentFloatingBottomBar = appSettings.fluentFloatingBottomBar,
                            viewerPrefs = loadedViewerPrefs,
                            preview = importPreview,
                            message = settingsMessage,
                            cacheMessage = cacheMessage,
                            settingsUnavailable = settingsUnavailable,
                            diagnosticsEnabled = appSettings.diagnosticsEnabled,
                            videoThumbnailCacheLimitMb = appSettings.videoThumbnailCacheLimitMb,
                            onExportAll = {
                                pendingExportKinds = TransferKind.entries.toSet()
                                exportZipLauncher.launch("gallery-transfer.zip")
                            },
                            onExportCategory = ::launchExportCategory,
                            onImport = {
                                pendingImportScope = null
                                launchImportPicker()
                            },
                            onImportCategory = ::launchImportCategory,
                            onConfirmRestore = ::confirmImport,
                            onCancelRestore = {
                                pendingImport = null
                                pendingImportName = null
                                pendingImportScope = null
                                importPreview = null
                            },
                            onLanguage = { language ->
                                val current = runtime.appSettingsStore.state.value.resolvedLanguage()
                                if (language != current) {
                                    runtime.appSettingsStore.setLanguage(language)
                                    recreate()
                                }
                            },
                            onDateFormat = { style -> runtime.appSettingsStore.setDateFormat(style) },
                            onMediaBackground = { mode ->
                                runtime.appSettingsStore.setMediaBackground(mode)
                            },
                            onShowScanBar = { shown ->
                                runtime.appSettingsStore.setShowScanBar(shown)
                            },
                            onFloatingBottomBar = { enabled ->
                                runtime.appSettingsStore.setFloatingBottomBar(enabled)
                            },
                            onFluentFloatingBottomBar = { enabled ->
                                runtime.appSettingsStore.setFluentFloatingBottomBar(enabled)
                            },
                            onViewerPrefs = { next ->
                                lifecycleScope.launch { runtime.viewerPreferences.update { next } }
                            },
                            onPickFrameExportFolder = {
                                frameExportFolderLauncher.launch(
                                    PickerRequest(
                                        mode = PickerMode.Destination,
                                        startPath = "",
                                        title = getString(R.string.settings_frame_export_pick),
                                    ).toIntent(this@SettingsActivity),
                                )
                            },
                            onDiagnosticsEnabled = { enabled ->
                                runtime.appSettingsStore.setDiagnosticsEnabled(enabled)
                            },
                            onClearThumbs = {
                                clearViewerBitmapCache()
                                clearCoverThumbnailCache()
                                val cleared = clearThumbnailCache(filesDir)
                                cacheMessage = if (cleared.removedFiles == 0) {
                                    getString(R.string.settings_thumbs_empty)
                                } else {
                                    getString(R.string.settings_thumbs_cleared, cleared.removedFiles)
                                }
                            },
                            onVideoThumbnailCacheLimitMb = { mb ->
                                runtime.appSettingsStore.setVideoThumbnailCacheLimitMb(mb)
                                // Lowering the budget trims existing entries right away
                                // instead of waiting for the next cover write.
                                lifecycleScope.launch(Dispatchers.IO) {
                                    trimVideoThumbnailCache(filesDir, mb)
                                }
                            },
                            onExportDiagnostics = {
                                exportDiagnosticsLauncher.launch("gallery-diagnostics.zip")
                            },
                            onOpenSystemSettings = {
                                settingsUnavailable = !openApplicationSettings()
                            },
                            navSlots = loadedAlbumPrefs.navSlots,
                            onNavSlots = { slots ->
                                lifecycleScope.launch { runtime.albumHomePreferences.setNavSlots(slots) }
                            },
                            locks = lockState,
                            credential = lockCredential,
                            showMergedNote = showMergedNote,
                            hiddenFolders = hiddenFolders,
                            excludedPrefixes = userState.excludedPrefixes,
                            unlockedKinds = unlockedKinds,
                            onSetCredential = { config ->
                                val saved = runtime.lockStore.setCredential(config)
                                if (!saved) {
                                    Toast.makeText(
                                        this@SettingsActivity,
                                        getString(R.string.security_save_failed),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                saved
                            },
                            onClearCredential = { runtime.lockStore.clearCredential() },
                            onSetEnabled = { kind, on ->
                                if (!runtime.lockStore.setEnabled(kind, on)) {
                                    Toast.makeText(
                                        this@SettingsActivity,
                                        getString(R.string.security_save_failed),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onAcknowledgeMerged = { runtime.lockStore.acknowledgeMergedNote() },
                            onGrantLock = { kind ->
                                securityViewModel.grant(kind, System.currentTimeMillis())
                            },
                            onUnhide = { path -> requestChange(MediaChange.Unhide(listOf(path))) },
                            onUnexclude = { prefix -> requestChange(MediaChange.Unexclude(listOf(prefix))) },
                            onRequestBiometric = ::requestBiometric,
                            onCancelBiometric = { biometric.cancel() },
                            page = page,
                            onOpenPage = { next -> launchSettings(next) },
                            onClose = { performSystemBack() },
                        )
                        val prompting = actionGate
                        if (prompting != null) {
                            UnlockDialog(
                                kind = prompting,
                                config = lockState.lockOf(prompting),
                                danger = prompting == LockKind.Delete,
                                onCancel = {
                                    actionGate = null
                                    pendingChange = null
                                },
                                onUnlocked = {
                                    securityViewModel.grant(prompting, System.currentTimeMillis())
                                    val pending = pendingChange
                                    actionGate = null
                                    pendingChange = null
                                    if (pending != null) dispatch(pending)
                                },
                                onRequestBiometric = ::requestBiometric,
                                onCancelBiometric = { biometric.cancel() },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        keepPredictiveClose()
    }

    override fun onDestroy() {
        if (::runtime.isInitialized) GalleryRuntime.release()
        super.onDestroy()
    }

    private fun requestChange(change: MediaChange) {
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

    private fun dispatch(change: MediaChange) {
        lifecycleScope.launch {
            runtime.repository.applyChange(change)
            if (change is MediaChange.Unexclude || change is MediaChange.Exclude) {
                runtime.repository.refresh()
            }
            if (change is MediaChange.Hide || change is MediaChange.Unhide) {
                FolderWidgetProvider.refreshAll(this@SettingsActivity)
            }
        }
    }

    private fun requestBiometric(
        onSuccess: () -> Unit,
        onNegative: () -> Unit,
        onDismiss: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!biometric.canAuthenticate()) {
            onError(getString(R.string.security_biometric_unavailable))
            return
        }
        biometric.authenticate(
            title = getString(R.string.security_biometric_prompt_title),
            subtitle = getString(R.string.security_biometric_prompt_subtitle),
            negativeButton = getString(R.string.security_biometric_negative),
            onSuccess = onSuccess,
            onNegative = onNegative,
            onDismiss = onDismiss,
            onError = onError,
        )
    }

    private fun launchExportCategory(category: TransferPickCategory) {
        val kinds = category.kinds()
        pendingExportKinds = kinds
        when (category) {
            TransferPickCategory.FavoriteMedia ->
                exportTextLauncher.launch(TransferKind.FavoriteMedia.entryName)
            TransferPickCategory.FavoriteFolders ->
                exportJsonLauncher.launch(TransferKind.FavoriteFolders.entryName)
            TransferPickCategory.FolderState ->
                exportJsonLauncher.launch(TransferKind.FolderState.entryName)
            TransferPickCategory.PhotoConfigs ->
                exportJsonLauncher.launch(TransferKind.PhotoConfigs.entryName)
            TransferPickCategory.Settings ->
                exportZipLauncher.launch("gallery-settings.zip")
        }
    }

    private fun launchImportCategory(category: TransferPickCategory) {
        pendingImportScope = category.kinds()
        launchImportPicker()
    }

    private fun launchImportPicker() {
        importBackupLauncher.launch(
            arrayOf(
                "application/zip",
                "application/json",
                "text/plain",
                "application/octet-stream",
            ),
        )
    }

    private suspend fun currentTransferSnapshot(): TransferSnapshot {
        val album = runtime.albumHomePreferences.prefs.first()
        val viewer = runtime.viewerPreferences.prefs.first()
        val favorites = runtime.favoriteStore.state.value
        val favoriteFolderView = runtime.favoriteFolderPreferences.prefs.first()
        return TransferSnapshot(
            favoriteMedia = favorites.files.toList(),
            favoriteFolders = favoriteFoldersFromStore(favorites.folderEntries()),
            appearance = runtime.appSettingsStore.state.value,
            navSlots = album.navSlots,
            albumSort = album.sort,
            albumSortDescending = album.sortDescending,
            albumLayout = album.layout,
            albumColumnsPortrait = album.columnsPortrait,
            albumColumnsLandscape = album.columnsLandscape,
            albumRandomSeed = album.randomSeed,
            contentSort = runtime.contentViewDataStore.exportContentSortLocations(),
            viewer = viewer,
            diagnosticsEnabled = runtime.appSettingsStore.state.value.diagnosticsEnabled,
            favoriteFolderView = favoriteFolderView,
            folderState = folderStateFromStore(runtime.folderUserStore.state.value),
            photoConfigs = runtime.photoConfigStore.configs.value,
            photoConfigLastOpenedId = runtime.photoConfigStore.lastOpenedId.value,
        )
    }

    private fun writeTransferTo(uri: Uri, kinds: Set<TransferKind>) {
        lifecycleScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    val snapshot = currentTransferSnapshot()
                    if (kinds.size == 1) encodeKind(kinds.first(), snapshot) else buildTransferZip(snapshot, kinds)
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("no stream")
                }
            } catch (_: Exception) {
                settingsMessage = getString(R.string.settings_export_failed)
            }
        }
    }

    private fun readImport(uri: Uri) {
        val scope = pendingImportScope
        pendingImportScope = null
        lifecycleScope.launch {
            try {
                val name = uri.lastPathSegment
                val bytes = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("no stream")
                }
                val parsed = withContext(Dispatchers.IO) {
                    val full = parseTransferBytes(bytes, name)
                    if (scope == null) full else full.scopedTo(scope)
                        ?: throw BackupCorruptException("no matching transfer entries")
                }
                pendingImport = bytes
                pendingImportName = name
                pendingImportScope = scope
                importPreview = parsed.preview
                settingsMessage = null
            } catch (_: Exception) {
                pendingImport = null
                pendingImportName = null
                pendingImportScope = null
                importPreview = null
                settingsMessage = getString(R.string.settings_import_unreadable)
            }
        }
    }

    private fun confirmImport(selected: Set<TransferKind>) {
        val bytes = pendingImport ?: return
        val name = pendingImportName
        val scope = pendingImportScope
        pendingImport = null
        pendingImportName = null
        pendingImportScope = null
        importPreview = null
        if (selected.isEmpty()) return
        val languageBefore = runtime.appSettingsStore.state.value.resolvedLanguage()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val parsed = parseTransferBytes(bytes, name)
                val scoped = if (scope == null) parsed else parsed.scopedTo(scope)
                    ?: return@withContext TransferApplyResult.Failure("empty")
                applyTransferEntries(scoped.selecting(selected)) { kind, entryBytes ->
                    applyTransferKind(kind, entryBytes)
                }
            }
            runtime.reloadUserStores()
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
                runtime.appSettingsStore.state.value.resolvedLanguage() != languageBefore
            ) {
                recreate()
            }
        }
    }

    private suspend fun applyTransferKind(kind: TransferKind, bytes: ByteArray) {
        when (kind) {
            TransferKind.FavoriteMedia -> runtime.favoriteStore.replaceFiles(decodeFavoriteMedia(bytes))
            TransferKind.FavoriteFolders -> {
                val folders = decodeFavoriteFolders(bytes).map {
                    FavoriteFolderAdded(path = it.path, addedAt = it.addedAt)
                }
                runtime.favoriteStore.replaceFolders(folders)
            }
            TransferKind.Appearance -> {
                val transfer = decodeAppearanceTransfer(bytes)
                val next = appearanceToAppSettings(transfer, runtime.appSettingsStore.state.value)
                runtime.appSettingsStore.replace(next)
                // The restored video-cover budget takes effect immediately: a backup with
                // a lower limit trims existing thumbnails instead of waiting for a new write.
                withContext(Dispatchers.IO) {
                    trimVideoThumbnailCache(filesDir, next.videoThumbnailCacheLimitMb)
                }
            }
            TransferKind.Browse -> {
                val transfer = decodeBrowseTransfer(bytes)
                val (sort, descending) = browseAlbumSort(transfer)
                val layout = transfer.layout?.let { runCatching { AlbumLayout.valueOf(it) }.getOrNull() }
                runtime.albumHomePreferences.importTransfer(
                    navSlots = browseNavSlots(transfer),
                    sort = sort,
                    descending = descending,
                    layout = layout,
                    columnsPortrait = transfer.columnsPortrait,
                    columnsLandscape = transfer.columnsLandscape,
                    randomSeed = transfer.randomSeed,
                )
            }
            TransferKind.ContentSort -> {
                runtime.contentViewDataStore.importContentSortLocations(decodeContentSortTransfer(bytes))
            }
            TransferKind.Viewer -> {
                val prefs = decodeViewerTransfer(bytes)
                runtime.viewerPreferences.update { prefs }
            }
            TransferKind.Diagnostics -> {
                runtime.appSettingsStore.setDiagnosticsEnabled(decodeDiagnosticsTransfer(bytes))
            }
            TransferKind.FavoriteFolderView -> {
                runtime.favoriteFolderPreferences.replace(decodeFavoriteFolderView(bytes))
            }
            TransferKind.FolderState -> {
                runtime.folderUserStore.replace(decodeFolderState(bytes).toFolderUserState())
            }
            TransferKind.PhotoConfigs -> {
                val transfer = decodePhotoConfigs(bytes)
                runtime.photoConfigStore.replace(transfer.toPhotoConfigs(), transfer.lastOpenedId)
            }
        }
    }

    private fun writeDiagnostics(uri: Uri) {
        lifecycleScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    buildDiagnosticsZip(
                        versions = diagnosticVersions(),
                        logDirectory = File(filesDir, "logs"),
                    )
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("no stream")
                }
            } catch (_: Exception) {
                settingsMessage = getString(R.string.settings_diagnostics_failed)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun diagnosticVersions(): Map<String, String> {
        val info = packageManager.getPackageInfo(packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        return mapOf(
            "package" to packageName,
            "versionName" to (info.versionName ?: ""),
            "versionCode" to code.toString(),
            "sdk" to Build.VERSION.SDK_INT.toString(),
        )
    }

    companion object {
        private const val EXTRA_PAGE = "settingsPage"
        private const val EXTRA_SUPPRESS_OPEN = "settingsSuppressOpen"

        internal fun intent(
            context: Context,
            page: SettingsPage,
            suppressOpenAnimation: Boolean = false,
        ): Intent =
            Intent(context, SettingsActivity::class.java)
                .putExtra(EXTRA_PAGE, page.name)
                .putExtra(EXTRA_SUPPRESS_OPEN, suppressOpenAnimation)

        internal fun pageFrom(intent: Intent): SettingsPage {
            val name = intent.getStringExtra(EXTRA_PAGE)
            return SettingsPage.entries.firstOrNull { it.name == name } ?: SettingsPage.Home
        }
    }
}
