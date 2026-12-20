package org.fossify.gallery.next.ui

import android.app.Activity
import android.content.Intent
import android.media.MediaScannerConnection
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.FolderActivity
import org.fossify.gallery.next.GalleryRuntime
import org.fossify.gallery.next.PhotoConfigActivityResult
import org.fossify.gallery.next.PhotoConfigEditorActivity
import org.fossify.gallery.next.PhotoConfigsActivity
import org.fossify.gallery.next.R
import org.fossify.gallery.next.SearchActivity
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.access.openAllFilesSettings
import org.fossify.gallery.next.access.openApplicationSettings
import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.AlbumSortMode
import java.io.File
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.files.ConflictPolicy
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.browseContent
import org.fossify.gallery.next.browse.SelectionScope
import org.fossify.gallery.next.browse.noSelection
import org.fossify.gallery.next.browse.toggle
import org.fossify.gallery.next.browse.SearchCorpus
import org.fossify.gallery.next.browse.SearchUiState
import org.fossify.gallery.next.browse.SEARCH_CONTENT_KEY
import org.fossify.gallery.next.browse.itemsForDestination
import org.fossify.gallery.next.browse.presentAlbums
import org.fossify.gallery.next.browse.resolveFavorites
import org.fossify.gallery.next.browse.resolvePhotoConfig
import org.fossify.gallery.next.files.MediaChange
import org.fossify.gallery.next.files.copyPathToClipboard
import org.fossify.gallery.next.files.isUnderAnyPrefix
import org.fossify.gallery.next.files.openWithMedia
import org.fossify.gallery.next.files.printImage
import org.fossify.gallery.next.files.requestPinMediaShortcut
import org.fossify.gallery.next.files.setAsMedia
import org.fossify.gallery.next.files.shareMedia
import org.fossify.gallery.next.files.updateMediaStoreTakenAt
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.isPublished
import org.fossify.gallery.next.NextActivity
import org.fossify.gallery.next.launchHierarchical
import org.fossify.gallery.next.performSystemBack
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
import org.fossify.gallery.next.userdata.resolvedMediaBackground
import org.fossify.gallery.next.userdata.resolvedDateFormat
import org.fossify.gallery.next.viewer.THUMB_CORNER_DP
import org.fossify.gallery.next.viewer.ViewerRect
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

    /** Config list opened from a photo grid. The empty list stays a tab root instead. */
    data object PhotoConfigs : LibraryMode

    /** Create when [id] is null, otherwise edit that config. */
    data class PhotoConfigEditor(val id: String?) : LibraryMode
    data object Search : LibraryMode
}

@Composable
internal fun GalleryLibrary(
    activity: FragmentActivity,
    runtime: GalleryRuntime,
    viewerViewModel: ViewerViewModel,
    securityViewModel: SecurityViewModel,
    biometric: BiometricAuthenticator,
    mode: LibraryMode,
    /**
     * Same-process recreation of the tab activity. Restores the tab, history,
     * and list positions held in [LibrarySession]. A fresh launch passes false.
     */
    restorePlaces: Boolean = false,
    revealPhotoConfigId: String? = null,
    revealPhotoConfigNonce: Int = 0,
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
) {
    var destination by remember(restorePlaces) {
        mutableStateOf(
            when (mode) {
                is LibraryMode.Tabs ->
                    if (restorePlaces) LibrarySession.tabsDestination ?: mode.initial else mode.initial
                is LibraryMode.Folder -> GalleryDestination.Folder(mode.path, mode.name)
                LibraryMode.PhotoConfigs -> GalleryDestination.Photos
                is LibraryMode.PhotoConfigEditor -> GalleryDestination.PhotoConfigEdit(mode.id)
                LibraryMode.Search -> GalleryDestination.Search
            },
        )
    }
    var destinationHistory by remember(restorePlaces) {
        mutableStateOf(
            if (restorePlaces && mode is LibraryMode.Tabs) LibrarySession.tabsHistory else emptyList(),
        )
    }
    var hostTab by remember(restorePlaces) {
        mutableStateOf(
            if (restorePlaces && mode is LibraryMode.Tabs) {
                LibrarySession.tabsHost?.takeIf { it.isPrimaryTab() }
                    ?: destination.takeIf { it.isPrimaryTab() }
                    ?: GalleryDestination.Albums
            } else {
                destination.takeIf { it.isPrimaryTab() } ?: GalleryDestination.Albums
            },
        )
    }
    // One selection at a time, and it belongs to the page the user is on. D056: a folder
    // selection and a media selection are the same model, so the host only swaps the scope
    // when the page changes (and drops the ids with it).
    var selection by rememberSaveable(stateSaver = SelectionStateSaver) {
        mutableStateOf(noSelection(SelectionScope.Media))
    }
    val selectedIds: Set<String> = selection.ids
    fun setSelectedIds(ids: Set<String>) {
        selection = selection.copy(ids = ids, anchor = selection.anchor?.takeIf { it in ids })
    }
    /**
     * Merge one painted step into the live selection.
     *
     * Reads [selection] inside the call, not from a captured `selectedIds`: the pair of sets
     * comes from a drag that runs for longer than one composition, and diffing against a
     * captured copy silently dropped everything the previous steps had added.
     */
    fun applySelectionPaint(added: Set<String>, removed: Set<String>) {
        if (added.isEmpty() && removed.isEmpty()) return
        val next = (selection.ids + added) - removed
        selection = selection.copy(ids = next, anchor = selection.anchor?.takeIf { it in next })
    }
    // Saveable: the search window survives opening a folder and rotation, so the query,
    // scope, filters and sort the user is coming back to are preserved.
    var searchState by rememberSaveable(stateSaver = SearchUiStateSaver) {
        mutableStateOf(SearchUiState())
    }
    var localNameQueries by remember { mutableStateOf(LibrarySession.nameQueries()) }
    var actionGate by remember { mutableStateOf<LockKind?>(null) }
    var pendingChange by remember { mutableStateOf<MediaChange?>(null) }
    /** A back arrived while the viewer was closing: pop one level once it is gone. */
    var popAfterViewerBack by remember { mutableStateOf(false) }

    fun syncHostTab() {
        hostTab = destinationHistory.lastOrNull { it.isPrimaryTab() }
            ?: destination.takeIf { it.isPrimaryTab() }
            ?: hostTab
    }
    fun resetToDestination(next: GalleryDestination, history: List<GalleryDestination> = emptyList()) {
        destinationHistory = history
        destination = next
        selection = noSelection(selectionScopeFor(next))
        syncHostTab()
    }
    fun navigateTo(next: GalleryDestination, clearSelection: Boolean = true) {
        destinationHistory = historyAfterNavigate(destination, next, destinationHistory)
        destination = next
        if (clearSelection && selection.scope != selectionScopeFor(next)) {
            selection = noSelection(selectionScopeFor(next))
        }
        syncHostTab()
    }
    fun navigateUpFromDestination(navSlots: List<HomeNavSlot>, home: GalleryDestination): Boolean {
        // The edge gesture reveals [home] (the browsed photo config when that slot
        // is leftmost). Committing lands on the same page the preview showed.
        val resolved = resolveNavigateUp(destination, destinationHistory, navSlots, hostTab, home) ?: return false
        destination = resolved.first
        destinationHistory = resolved.second
        selection = noSelection(selectionScopeFor(resolved.first))
        syncHostTab()
        return true
    }
    fun openFolder(path: String, name: String) {
        // A folder opened from the tab stack stays in this activity so the open,
        // the finger, and the toolbar arrow all drive one travel clock (D039).
        // Cold starts (widget, notification) still open FolderActivity: they have
        // no parent page to lift the card away from.
        if (mode is LibraryMode.Tabs) {
            navigateTo(GalleryDestination.Folder(path, name))
            return
        }
        // Search and the config list open the folder as a window on top of themselves and
        // stay alive, so closing the folder returns to that page with its query and scroll
        // position intact. Finishing here used to drop the caller and land back on the tab.
        activity.launchHierarchical(FolderActivity.intent(activity, path, name))
    }
    LaunchedEffect(revealPhotoConfigNonce) {
        if (revealPhotoConfigNonce == 0 || mode !is LibraryMode.Tabs) return@LaunchedEffect
        val id = revealPhotoConfigId ?: return@LaunchedEffect
        val config = runtime.photoConfigStore.get(id) ?: return@LaunchedEffect
        runtime.photoConfigStore.setLastOpenedId(config.id)
        resetToDestination(GalleryDestination.PhotoConfigView(config.id, config.name))
    }
    val photoConfigLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val id = PhotoConfigActivityResult.id(result.data) ?: return@rememberLauncherForActivityResult
        val config = runtime.photoConfigStore.get(id) ?: return@rememberLauncherForActivityResult
        when (mode) {
            // Fallback when the editor could not clear back to the root itself.
            // Saving from this list normally reveals the grid in one transition.
            is LibraryMode.PhotoConfigs -> {
                activity.setResult(Activity.RESULT_OK, PhotoConfigActivityResult.intent(config.id, config.name))
                activity.finish()
            }
            is LibraryMode.Tabs -> {
                runtime.photoConfigStore.setLastOpenedId(config.id)
                resetToDestination(GalleryDestination.PhotoConfigView(config.id, config.name))
            }
            else -> Unit
        }
    }
    fun launchPhotoConfig(intent: Intent) {
        photoConfigLauncher.launch(intent)
    }

    fun openSearch() {
        activity.launchHierarchical(SearchActivity.intent(activity))
    }

    val appSettings by runtime.appSettingsStore.state.collectAsState()
    val index by runtime.repository.snapshot.collectAsState()
    val selecting = surface == SystemSurface.Pick || surface == SystemSurface.WallpaperPick
    // Identity, not structural equality: IndexSnapshot equals walks every media item.
    val indexToken = tokenOf(index)
    val library = remember(indexToken, selecting, surface, pickMime) {
        if (selecting) {
            snapshotForSelection(index, if (surface == SystemSurface.WallpaperPick) "image/*" else pickMime)
        } else {
            index
        }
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
        nowMs = System.currentTimeMillis()
        val wait = until - nowMs
        if (wait > 0) delay(wait)
        nowMs = System.currentTimeMillis()
    }
    LaunchedEffect(Unit) {
        if (runtime.lockStore.isUnreadable() || runtime.folderUserStore.isUnreadable()) {
            Toast.makeText(
                activity,
                activity.getString(R.string.error_userdata_unreadable),
                Toast.LENGTH_LONG,
            ).show()
        }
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
    fun requestBiometric(
        onSuccess: () -> Unit,
        onNegative: () -> Unit,
        onDismiss: () -> Unit,
        onError: (String) -> Unit,
    ) {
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
            onDismiss = onDismiss,
            onError = onError,
        )
    }
    fun dispatch(change: MediaChange) {
        // A change the user confirmed outlives this screen: a back press or a rotation
        // right after the confirm used to cancel the coroutine mid-write, leaving the disk,
        // the snapshot and the UI disagreeing with no message at all.
        runtime.scope.launch {
            val tag = "GalleryChange"
            val startedAt = System.currentTimeMillis()
            try {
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
                        if (change is MediaChange.Hide || change is MediaChange.Unhide) {
                            // Hidden folders show as missing on the home screen; the index
                            // generation does not change for a user-table hide, so refresh
                            // the widgets here or a restored folder stays missing until a scan.
                            FolderWidgetProvider.refreshAll(activity)
                        }
                    }
                    else -> {
                        // Captured before the patch: a directory delete removes its children
                        // through removedPrefixes only, and their rows are gone afterwards.
                        val before = runtime.repository.snapshot.value
                        Log.i(tag, "start ${change.javaClass.simpleName}")
                        val result = runtime.repository.applyChange(change)
                        if (result.pathRemap.isNotEmpty()) {
                            runtime.favoriteStore.remapPaths(result.pathRemap)
                            runtime.photoConfigStore.remapPaths(result.pathRemap)
                        }
                        if (!result.ok) {
                            Log.w(
                                tag,
                                "failed ${change.javaClass.simpleName} after " +
                                    "${System.currentTimeMillis() - startedAt}ms: ${result.messageRes}",
                            )
                            Toast.makeText(
                                activity,
                                result.messageRes?.let { activity.getString(it, result.messageCount) }
                                    ?: activity.getString(R.string.action_failed),
                                Toast.LENGTH_SHORT,
                            ).show()
                            return@launch
                        }
                        Log.i(
                            tag,
                            "done ${change.javaClass.simpleName} in " +
                                "${System.currentTimeMillis() - startedAt}ms, " +
                                "removed=${result.removedIds.size} prefixes=${result.removedPrefixes.size}",
                        )
                        if (result.removedIds.isNotEmpty() || result.removedPrefixes.isNotEmpty()) {
                            // Removed rows must not stay selected, and their favourite entries
                            // go in one write instead of one full rewrite per file. A directory
                            // delete reports the directory only, so the children have to come
                            // from the snapshot as it was before the change.
                            withContext(Dispatchers.IO) {
                                val gone = if (result.removedPrefixes.isEmpty()) {
                                    result.removedIds
                                } else {
                                    before.items.asSequence()
                                        .filter { isUnderAnyPrefix(it.id, result.removedPrefixes) }
                                        .mapTo(LinkedHashSet(result.removedIds)) { it.id }
                                }
                                runtime.favoriteStore.removeFiles(gone)
                            }
                            val ids = selection.ids.filterNot { id ->
                                id in result.removedIds ||
                                    isUnderAnyPrefix(id, result.removedPrefixes)
                            }.toSet()
                            if (ids.size != selection.ids.size) {
                                selection = selection.copy(
                                    ids = ids,
                                    anchor = selection.anchor?.takeIf { it in ids },
                                )
                            }
                        }
                        if (result.messageRes != null) {
                            Toast.makeText(
                                activity,
                                activity.getString(result.messageRes, result.messageCount),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                        if (change is MediaChange.Rotate || change is MediaChange.Resize) {
                            val touched = when (change) {
                                is MediaChange.Rotate -> change.paths
                                is MediaChange.Resize -> change.paths
                                else -> emptyList()
                            }
                            touched.forEach { evictViewerBitmaps(it) }
                            clearCoverThumbnailCache()
                        }
                        if (change is MediaChange.FixTakenAt) {
                            // The new date only lives in the file's EXIF until MediaStore
                            // re-reads it, and the index takes its dates from MediaStore. Write
                            // the row directly (immediate, and it carries the modified time),
                            // then ask for a scan so the rest of the metadata follows (D084).
                            val wanted = change.paths.toHashSet()
                            val rows = before.items.asSequence()
                                .filter { it.id in wanted }
                                .mapNotNull { it.mediaStoreId }
                                .toList()
                            withContext(Dispatchers.IO) {
                                rows.forEach { storeId ->
                                    updateMediaStoreTakenAt(
                                        resolver = activity.contentResolver,
                                        mediaStoreId = storeId,
                                        takenAtEpochMs = change.takenAtEpochMs,
                                        setModifiedTime = change.setModifiedTime,
                                    )
                                }
                            }
                            MediaScannerConnection.scanFile(
                                activity,
                                change.paths.toTypedArray(),
                                null,
                                null,
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                // This coroutine has no supervisor: anything that escapes used to kill the
                // process mid-delete, leaving the disk, the snapshot and the UI disagreeing.
                // A delete may already have touched the disk, so report and rescan.
                Log.e(tag, "crashed ${change.javaClass.simpleName}", error)
                Toast.makeText(
                    activity,
                    activity.getString(R.string.error_file_op_failed),
                    Toast.LENGTH_SHORT,
                ).show()
                runtime.repository.refresh()
            }
        }
    }
    // ---- Folder picker (D057) ---
    // Copy/Move ask for a destination with a real browser instead of a text field. The
    // request is parked while the picker is open; the answer comes back through the launcher.
    var pendingPicker by remember { mutableStateOf<TransferPending?>(null) }
    var pendingConflict by remember { mutableStateOf<TransferPending?>(null) }
    // Album transfers need a different change (folder vs files), so they ride along separately.
    var pendingAlbumTransfer by remember { mutableStateOf<AlbumTransfer?>(null) }

    /**
     * Runs a copy/move, asking for a conflict policy first when the destination already holds
     * any of the incoming names. "Ask every time" means every operation, not every file: the
     * sheet offers one decision plus "apply to all".
     */
    fun startTransfer(paths: List<String>, destination: String, move: Boolean) {
        val colliding = collisionPaths(paths, File(destination))
        if (colliding.isEmpty()) {
            dispatch(if (move) MediaChange.Move(paths, destination) else MediaChange.Copy(paths, destination))
            return
        }
        pendingConflict = TransferPending(
            paths = paths,
            move = move,
            destination = destination,
            conflicts = colliding.size,
            colliding = colliding,
        )
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val pending = pendingPicker
        pendingPicker = null
        val picked = pickerResultFrom(result.resultCode, result.data) ?: return@rememberLauncherForActivityResult
        if (pending == null) {
            // "New folder" from the album page: nothing to copy, just make sure the album
            // list picks the folder up once the media scanner has seen it.
            runtime.repository.refresh()
            return@rememberLauncherForActivityResult
        }
        val target = picked.folders.firstOrNull() ?: return@rememberLauncherForActivityResult
        val album = pendingAlbumTransfer
        pendingAlbumTransfer = null
        if (album != null) {
            dispatch(
                if (album.move) {
                    MediaChange.MoveFolder(album.path, target)
                } else {
                    MediaChange.CopyFolder(album.path, target)
                },
            )
            return@rememberLauncherForActivityResult
        }
        startTransfer(pending.paths, target, pending.move)
    }

    /** Opens the picker at [startPath]; the answer runs the copy/move with conflicts handled. */
    fun openPicker(paths: List<String>, move: Boolean, startPath: String) {
        if (paths.isEmpty()) return
        pendingPicker = TransferPending(paths, move)
        pickerLauncher.launch(
            PickerRequest(
                mode = PickerMode.Destination,
                startPath = startPath,
                sources = paths,
                move = move,
                recycleRoot = runtime.recycleRootPath,
                title = activity.getString(if (move) R.string.picker_title_move else R.string.picker_title_copy),
            ).toIntent(activity),
        )
    }

    fun requestCopyTo(paths: List<String>) {
        if (paths.isEmpty()) return
        pendingPicker = TransferPending(paths, move = false)
        pickerLauncher.launch(
            PickerRequest(
                mode = PickerMode.Destination,
                startPath = paths.first().substringBeforeLast('/'),
                sources = paths,
                move = false,
                recycleRoot = runtime.recycleRootPath,
                title = activity.getString(R.string.picker_title_copy),
            ).toIntent(activity),
        )
    }
    fun requestMoveTo(paths: List<String>) {
        if (paths.isEmpty()) return
        pendingPicker = TransferPending(paths, move = true)
        pickerLauncher.launch(
            PickerRequest(
                mode = PickerMode.Destination,
                startPath = paths.first().substringBeforeLast('/'),
                sources = paths,
                move = true,
                recycleRoot = runtime.recycleRootPath,
                title = activity.getString(R.string.picker_title_move),
            ).toIntent(activity),
        )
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
    val favoriteState by runtime.favoriteStore.state.collectAsState()
    val searchHistory by runtime.searchHistoryStore.state.collectAsState()
    val photoConfigs by runtime.photoConfigStore.configs.collectAsState()
    val lastOpenedPhotoConfigId by runtime.photoConfigStore.lastOpenedId.collectAsState()
    SideEffect {
        if (mode is LibraryMode.Tabs) {
            LibrarySession.tabsDestination = destination
            LibrarySession.tabsHistory = destinationHistory
            LibrarySession.tabsHost = hostTab
        }
    }
    SideEffect {
        if (mode !is LibraryMode.Tabs) return@SideEffect
        val openGrid = destination as? GalleryDestination.PhotoConfigView ?: return@SideEffect
        if (photoConfigs.any { it.id == openGrid.id }) return@SideEffect
        val next = photoConfigs.firstOrNull()
        if (next != null) {
            runtime.photoConfigStore.setLastOpenedId(next.id)
            resetToDestination(GalleryDestination.PhotoConfigView(next.id, next.name))
        } else {
            resetToDestination(GalleryDestination.Photos)
        }
    }
    val albumPrefs by runtime.albumHomePreferences.prefs.collectAsState(initial = AlbumHomePrefs())
    val favoriteFolderPrefs by runtime.favoriteFolderPreferences.prefs.collectAsState(
        initial = org.fossify.gallery.next.userdata.FavoriteFolderPrefs(),
    )
    val homeDestination = startupDestination(
        navSlots = albumPrefs.navSlots,
        photoConfigs = photoConfigs,
        lastOpenedPhotoConfigId = lastOpenedPhotoConfigId,
    )
    val contentPrefsCache = remember { HashMap<String, ContentViewPrefs>() }
    val indexReady = library.isPublished()
    val derivesAlbums = libraryDerivesAlbums(mode, surface)
    var albumResolve by remember {
        mutableStateOf<List<org.fossify.gallery.next.browse.PresentedAlbum>?>(
            if (derivesAlbums) null else emptyList(),
        )
    }
    var albumsArranging by remember { mutableStateOf(false) }
    val albumTicket = remember { RefreshTicket() }
    val libraryToken = tokenOf(library)
    val userToken = tokenOf(userState)
    val hiddenToken = tokenOf(hiddenForDisplay)
    LaunchedEffect(
        derivesAlbums,
        libraryToken,
        userToken,
        albumPrefs.sort,
        albumPrefs.sortDescending,
        albumPrefs.randomSeed,
        hiddenToken,
        runtime.recycleRootPath,
    ) {
        val ticket = albumTicket.next()
        if (!derivesAlbums) {
            albumResolve = emptyList()
            albumsArranging = false
            return@LaunchedEffect
        }
        albumsArranging = albumResolve != null
        val snapshot = library
        val records = userState.folders
        val sort = albumPrefs.sort
        val descending = albumPrefs.sortDescending
        val seed = albumPrefs.randomSeed
        val hidden = hiddenForDisplay
        val recycle = runtime.recycleRootPath
        val label = activity.getString(R.string.recycle_bin)
        val next = withContext(Dispatchers.Default) {
            presentAlbums(
                snapshot = snapshot,
                records = records,
                sort = sort,
                descending = descending,
                randomSeed = seed,
                hiddenPaths = hidden,
                recycleRoot = recycle,
                recycleLabel = label,
            )
        }
        if (!albumTicket.isCurrent(ticket)) return@LaunchedEffect
        // Placeholder snapshots are not a real library. Keep the spinner up
        // instead of flashing a recycle-bin-only list.
        if (!snapshot.isPublished()) {
            albumsArranging = false
            return@LaunchedEffect
        }
        albumResolve = next
        albumsArranging = false
    }
    val albums = albumResolve.orEmpty()
    val albumsReady = albumResolve != null
    val derivesFavorites = libraryDerivesFavorites(mode)
    var favoritesResolve by remember {
        mutableStateOf(if (derivesFavorites) null else EmptyResolvedFavorites)
    }
    var favoritesArranging by remember { mutableStateOf(false) }
    val favoritesTicket = remember { RefreshTicket() }
    val favoriteToken = tokenOf(favoriteState)
    LaunchedEffect(
        derivesFavorites,
        libraryToken,
        favoriteToken,
        hiddenToken,
        runtime.recycleRootPath,
    ) {
        val ticket = favoritesTicket.next()
        if (!derivesFavorites) {
            favoritesResolve = EmptyResolvedFavorites
            favoritesArranging = false
            return@LaunchedEffect
        }
        favoritesArranging = favoritesResolve != null
        val snapshot = library
        val favorites = favoriteState
        val hidden = hiddenForDisplay
        val recycle = runtime.recycleRootPath
        val next = withContext(Dispatchers.Default) {
            resolveFavorites(
                snapshot = snapshot,
                favorites = favorites,
                hiddenPaths = hidden,
                recycleRoot = recycle,
            )
        }
        if (!favoritesTicket.isCurrent(ticket)) return@LaunchedEffect
        if (!snapshot.isPublished()) {
            favoritesArranging = false
            return@LaunchedEffect
        }
        favoritesResolve = next
        favoritesArranging = false
    }
    val resolvedFavorites = favoritesResolve ?: EmptyResolvedFavorites
    val favoritesReady = favoritesResolve != null
    val favoritesUnlocked = lockState.lockOf(LockKind.Favorites).method == LockMethod.Off ||
        (unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.Favorites, nowMs))
    val searchItems = remember(libraryToken, hiddenToken, runtime.recycleRootPath) {
        itemsForDestination(
            allItems = library.items,
            folderKey = ALL_CONTENT_KEY,
            recycleRoot = runtime.recycleRootPath,
            hiddenPaths = hiddenForDisplay,
        )
    }
    val searchCorpus = remember(albums, searchItems, favoriteState, favoritesUnlocked) {
        SearchCorpus(
            albums = albums,
            items = searchItems,
            favoriteFileIds = if (favoritesUnlocked) favoriteState.files else emptySet(),
            favoriteFolderPaths = if (favoritesUnlocked) favoriteState.folders else emptySet(),
        )
    }
    val photoConfigsUnlocked = lockState.lockOf(LockKind.PhotoConfigs).method == LockMethod.Off ||
        (unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.PhotoConfigs, nowMs))
    val derivesPhotoConfigs = libraryDerivesPhotoConfigs(mode)
    var photoResolve by remember {
        mutableStateOf<Map<String, org.fossify.gallery.next.browse.ResolvedPhotoConfig>?>(
            if (derivesPhotoConfigs) null else emptyMap(),
        )
    }
    var photoArranging by remember { mutableStateOf(false) }
    val photoTicket = remember { RefreshTicket() }
    val photoConfigToken = tokenOf(photoConfigs)
    LaunchedEffect(
        derivesPhotoConfigs,
        libraryToken,
        photoConfigToken,
        favoriteToken,
        hiddenToken,
        runtime.recycleRootPath,
        photoConfigsUnlocked,
    ) {
        val ticket = photoTicket.next()
        if (!derivesPhotoConfigs) {
            photoResolve = emptyMap()
            photoArranging = false
            return@LaunchedEffect
        }
        photoArranging = photoResolve != null
        val snapshot = library
        val configs = photoConfigs
        val favoriteFiles = favoriteState.files
        val hidden = hiddenForDisplay
        val recycle = runtime.recycleRootPath
        val unlocked = photoConfigsUnlocked
        val next = withContext(Dispatchers.Default) {
            configs.associate { config ->
                config.id to resolvePhotoConfig(
                    config = config,
                    snapshot = snapshot,
                    favoriteFilePaths = favoriteFiles,
                    hiddenPaths = hidden,
                    recycleRoot = recycle,
                    photoConfigsUnlocked = unlocked,
                )
            }
        }
        if (!photoTicket.isCurrent(ticket)) return@LaunchedEffect
        if (!snapshot.isPublished()) {
            photoArranging = false
            return@LaunchedEffect
        }
        photoResolve = next
        photoArranging = false
    }
    val resolvedPhotoById = photoResolve.orEmpty()
    val photoResolveReady = photoResolve != null
    // Read the session state inside leaf scopes only. A pager swipe rewrites the
    // session index; observing the whole session here used to recompose every page
    // (including the search screen and its result grid) on each horizontal swipe.
    val viewerSessionState = viewerViewModel.session.collectAsStateWithLifecycle()
    val viewerPrefs by runtime.viewerPreferences.prefs.collectAsState(initial = ViewerPrefs())
    // In-player toggles (mute, loop) write through the same store as the settings
    // page, so the two surfaces never disagree.
    val viewerPrefsScope = rememberCoroutineScope()
    val cellBounds = remember { CellBoundsStore() }
    // Close hand-off between the viewer overlay and whichever grid it opened over (D066).
    val viewerLanding = remember { ViewerLandingBridge() }
    // Root-space window rect: "the middle of the screen" for the close flight (D067).
    var windowBounds by remember { mutableStateOf<ViewerRect?>(null) }
    val viewerOpen by remember { derivedStateOf { viewerSessionState.value != null } }
    val viewerContentKey by remember {
        derivedStateOf {
            viewerSessionState.value?.let { it.folderKey to tokenOf(it.ids) }
        }
    }
    val viewerHiddenItem by remember {
        derivedStateOf {
            val session = viewerSessionState.value ?: return@derivedStateOf null
            session.currentId.takeIf {
                viewerLanding.flightVisible || viewerLanding.clearingLandingCell
            }
        }
    }
    val viewerClosingItem by remember {
        derivedStateOf {
            val session = viewerSessionState.value ?: return@derivedStateOf null
            session.currentId.takeIf { viewerLanding.clearingLandingCell }
        }
    }
    LaunchedEffect(viewerOpen) {
        viewerLanding.viewerOpen = viewerOpen
        if (!viewerOpen) viewerLanding.discard()
    }
    val externalMedia = externalPath?.let { path ->
        if (surface == SystemSurface.ViewFile) mediaItemForExternalPath(path, externalMime, index.items) else null
    }
    // Built when the viewer opens. Holding a map of every item for the life of a
    // folder window is a large extra allocation on top of the stopped home activity.
    val sessionContentKey = viewerContentKey
    val itemsById = remember(indexToken, externalMedia, sessionContentKey) {
        if (sessionContentKey == null && externalMedia == null) {
            emptyMap()
        } else {
            // One table, sized up front: associateBy(...).toMutableMap() built and
            // copied a second map of the whole library on the frame the viewer opens.
            val map = HashMap<String, MediaItem>(index.items.size + 1)
            for (item in index.items) map[item.id] = item
            if (externalMedia != null) map[externalMedia.id] = externalMedia
            map
        }
    }
    CompositionLocalProvider(
        LocalDateFormatStyle provides appSettings.resolvedDateFormat(),
        LocalShowScanBar provides appSettings.showScanBar,
        LocalFloatingBottomBar provides if (appSettings.themeStyle == org.fossify.gallery.next.userdata.THEME_STYLE_FLUENT) {
            appSettings.fluentFloatingBottomBar
        } else {
            appSettings.floatingBottomBar
        },
        LocalRestoreLibraryPlaces provides restorePlaces,
        LocalViewerLanding provides viewerLanding,
        LocalWindowBounds provides windowBounds,
    ) {
        NextTheme {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coordinates ->
                        val rect = coordinates.boundsInRoot()
                        val next = ViewerRect(rect.left, rect.top, rect.right, rect.bottom)
                        if (next != windowBounds) windowBounds = next
                    },
            ) {
                val hiddenViewBlocked = surface == SystemSurface.ViewFile &&
                    externalPath != null &&
                    runtime.folderUserStore.isHidden(externalPath) &&
                    accessBlocked(
                        lockState.lockOf(LockKind.Hidden),
                        unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.Hidden, nowMs),
                    )
                LaunchedEffect(viewRequest, hiddenViewBlocked) {
                    val path = externalPath
                    if (hiddenViewBlocked) return@LaunchedEffect
                    if (viewRequest > 0 && surface == SystemSurface.ViewFile && path != null) {
                        val target = externalViewerTarget(path)
                        viewerViewModel.open(target.folderKey, target.ids, target.ids.first())
                    }
                }
                LaunchedEffect(index.generation, index.complete) {
                    if (index.complete) FolderWidgetProvider.refreshAll(activity)
                }
                if (appBlocked) {
                    AppUnlockPage(
                        config = lockState.lockOf(LockKind.App),
                        allowCancel = false,
                        onCancel = { activity.finish() },
                        onUnlocked = { grant(LockKind.App) },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = { biometric.cancel() },
                    )
                    return@Box
                }
                val deleteLocked = accessBlocked(
                    lockState.lockOf(LockKind.Delete),
                    unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.Delete, nowMs),
                )
                val deleteUnlock = if (deleteLocked) {
                    DeleteUnlockHost(
                        config = lockState.lockOf(LockKind.Delete),
                        onGrant = { grant(LockKind.Delete) },
                        onRequestBiometric = ::requestBiometric,
                        onCancelBiometric = { biometric.cancel() },
                    )
                } else {
                    null
                }
                if (surface == SystemSurface.ViewUnresolved) {
                    ExternalViewFailedScreen(onClose = { activity.finish() })
                    return@Box
                }
                if (surface == SystemSurface.WidgetConfigure) {
                    WidgetConfigureScreen(
                        albums = albums.filter { it.path != runtime.recycleRootPath },
                        foldersReady = albumsReady && indexReady,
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
                @Composable
                fun FileViewerHost() {
                    val session = viewerSessionState.value ?: return
                    CompositionLocalProvider(LocalDeleteUnlock provides deleteUnlock) {
                        ViewerScreen(
                            viewModel = viewerViewModel,
                            session = session,
                            itemsById = itemsById,
                            prefs = viewerPrefs,
                            mediaBackground = appSettings.resolvedMediaBackground(),
                            onViewerPrefs = { next ->
                                viewerPrefsScope.launch { runtime.viewerPreferences.update { next } }
                            },
                            onEditorSaved = {
                                clearCoverThumbnailCache()
                                clearViewerBitmapCache()
                                runtime.repository.refresh()
                            },
                            onClose = {
                                viewerViewModel.close()
                                activity.finish()
                            },
                            onShare = { paths -> shareMedia(activity, paths) },
                            onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                            onDeletePermanent = { paths ->
                                requestChange(MediaChange.DeletePermanently(paths))
                            },
                            recycleRoot = runtime.recycleRootPath,
                            onToggleFavorite = { paths -> toggleFavoriteFiles(runtime, paths) },
                            favoriteIds = favoriteState.files,
                        )
                    }
                }
                @Composable
                fun LibraryViewerHost() {
                    val session = viewerSessionState.value ?: return
                    ViewerScreen(
                        viewModel = viewerViewModel,
                        session = session,
                        itemsById = itemsById,
                        prefs = viewerPrefs,
                        mediaBackground = appSettings.resolvedMediaBackground(),
                        onViewerPrefs = { next ->
                            viewerPrefsScope.launch { runtime.viewerPreferences.update { next } }
                        },
                        onEditorSaved = {
                            clearCoverThumbnailCache()
                            clearViewerBitmapCache()
                            runtime.repository.refresh()
                        },
                        onClose = { viewerViewModel.close() },
                        // The viewer keeps its back callback while it closes. A press
                        // inside that flight is reported here instead of reaching the
                        // dispatcher, which used to have no enabled callback and
                        // finished the activity to the home screen.
                        onBackWhileClosing = { popAfterViewerBack = true },
                        onShare = { paths -> shareMedia(activity, paths) },
                        onDelete = { paths -> requestChange(MediaChange.DeleteToRecycle(paths)) },
                        onDeletePermanent = { paths ->
                            requestChange(MediaChange.DeletePermanently(paths))
                        },
                        recycleRoot = runtime.recycleRootPath,
                        onToggleFavorite = { paths -> toggleFavoriteFiles(runtime, paths) },
                        favoriteIds = favoriteState.files,
                        resolveCell = { id -> cellBounds.get(id) },
                        fallbackCellSide = { cellBounds.representativeCellSide() },
                    )
                }
                if (surface == SystemSurface.ViewFile) {
                    if (hiddenViewBlocked) {
                        LibraryUnlockPage(
                            kind = LockKind.Hidden,
                            config = lockState.lockOf(LockKind.Hidden),
                            allowCancel = true,
                            onCancel = { activity.finish() },
                            onUnlocked = { grant(LockKind.Hidden) },
                            onRequestBiometric = ::requestBiometric,
                            onCancelBiometric = { biometric.cancel() },
                        )
                        return@Box
                    }
                    FileViewerHost()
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
                    val scopeReady = when (layerDestination) {
                        GalleryDestination.Favorites -> favoritesReady
                        is GalleryDestination.PhotoConfigView -> photoResolveReady
                        else -> true
                    }
                    val layerScoped: List<MediaItem>? = when (layerDestination) {
                        GalleryDestination.Favorites -> favoritesResolve?.files
                        is GalleryDestination.PhotoConfigView ->
                            if (!photoResolveReady) {
                                null
                            } else {
                                resolvedPhotoById[layerDestination.id]?.items ?: emptyList()
                            }
                        else -> null
                    }
                    val skipBrowse = layerDestination == GalleryDestination.Search
                    val deferBrowse = libraryDefersBrowse(mode, layerDestination)
                    val nameQuery = if (layerDestination.supportsLocalNameSearch()) {
                        localNameQueries[layerKey].orEmpty()
                    } else {
                        ""
                    }
                    // Keep the last order for this page. Sort, group, and filter only
                    // replace it after the background pass finishes.
                    var shownBrowse by remember(layerKey) { mutableStateOf<ContentBrowseResult?>(null) }
                    var arranging by remember(layerKey) { mutableStateOf(false) }
                    val browseTicket = remember(layerKey) { RefreshTicket() }
                    val prefsLoaded = layerPrefsState != null
                    val layerLock = layerDestination.protectingLock()?.takeIf { kind ->
                        accessBlocked(
                            lockState.lockOf(kind),
                            unlockGen >= 0 && securityViewModel.isUnlocked(kind, nowMs),
                        )
                    }
                    LaunchedEffect(
                        deferBrowse,
                        skipBrowse,
                        layerKey,
                        prefsLoaded,
                        scopeReady,
                        libraryToken,
                        layerPrefs.sort,
                        layerPrefs.sortDescending,
                        layerPrefs.randomSeed,
                        layerPrefs.groupGranularity,
                        layerPrefs.filterKinds,
                        tokenOf(layerScoped),
                        hiddenToken,
                        runtime.recycleRootPath,
                        nameQuery,
                        layerLock,
                    ) {
                        val ticket = browseTicket.next()
                        if (layerLock != null) {
                            shownBrowse = null
                            arranging = false
                            return@LaunchedEffect
                        }
                        if (!deferBrowse || skipBrowse || layerKey == null) {
                            shownBrowse = EmptyBrowse
                            arranging = false
                            return@LaunchedEffect
                        }
                        if (!prefsLoaded || !scopeReady) {
                            arranging = false
                            return@LaunchedEffect
                        }
                        arranging = shownBrowse != null
                        val key = layerKey
                        val prefs = layerPrefs
                        val scoped = layerScoped
                        val snapshot = library
                        val hidden = hiddenForDisplay
                        val recycle = runtime.recycleRootPath
                        val query = nameQuery
                        val result = withContext(Dispatchers.Default) {
                            browseContent(
                                allItems = snapshot.items,
                                folderKey = key,
                                kinds = prefs.filterKinds,
                                sort = prefs.sort,
                                descending = prefs.sortDescending,
                                randomSeed = prefs.randomSeed,
                                groupGranularity = prefs.groupGranularity,
                                showCount = prefs.showCount,
                                zoneId = ZoneId.systemDefault(),
                                recycleRoot = recycle,
                                hiddenPaths = hidden,
                                scopedOverride = scoped,
                                nameQuery = query,
                            )
                        }
                        if (!browseTicket.isCurrent(ticket)) return@LaunchedEffect
                        if (!snapshot.isPublished()) {
                            arranging = false
                            return@LaunchedEffect
                        }
                        shownBrowse = result
                        arranging = false
                    }
                    val layerBrowse = shownBrowse ?: EmptyBrowse
                    val browseReady = !deferBrowse || shownBrowse != null
                    if (layerLock != null) {
                        LibraryUnlockPage(
                            kind = layerLock,
                            config = lockState.lockOf(layerLock),
                            onUnlocked = { grant(layerLock) },
                            onRequestBiometric = ::requestBiometric,
                            onCancelBiometric = { biometric.cancel() },
                        )
                    } else CompositionLocalProvider(
                        // Cells that scroll into view behind the open viewer only need
                        // their bounds for the close flight; the landing cell keeps
                        // decoding its cover so it is ready when the flight ends.
                        LocalCoverDecodePolicy provides remember(viewerOpen, viewerClosingItem) {
                            CoverDecodePolicy(
                                defer = viewerOpen,
                                allowId = viewerClosingItem,
                            )
                        },
                    ) {
                    AccessHome(
                        access = access,
                        destination = layerDestination,
                        pageActive = layerInteractive,
                        showBottomBar = false,
                        albums = albums,
                        albumPrefs = albumPrefs,
                        favoriteFolderPrefs = favoriteFolderPrefs,
                        contentPrefs = layerPrefs,
                        contentBrowse = layerBrowse,
                        contentLayoutReady = prefsLoaded && scopeReady && browseReady,
                        contentArranging = arranging,
                        albumsArranging = albumsArranging,
                        favoritesArranging = favoritesArranging,
                        photoArranging = photoArranging,
                        favoritesReady = favoritesReady,
                        photoConfigsReady = photoResolveReady,
                        indexReady = indexReady && albumsReady,
                        cellBounds = cellBounds,
                        // Hidden only while an *open* flight is drawing over it, from the
                        // first sample of a swipe-down, and from the frame a close
                        // starts (D068, D074). The swipe and the close both mark that
                        // cell with the photo's own placeholder, so the slot reads as
                        // this picture while the photo is away from rest (D075). An
                        // open flight does not: its hand-off is pixel-matched and a
                        // pastel block there would be a flash.
                        hiddenItemId = viewerHiddenItem,
                        closingItemId = viewerClosingItem,
                        selection = selection,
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
                        onSetFavoriteFolderLayout = { layout ->
                            activity.lifecycleScope.launch { runtime.favoriteFolderPreferences.setLayout(layout) }
                        },
                        onSetFavoriteFolderColumnsPortrait = { n ->
                            activity.lifecycleScope.launch {
                                runtime.favoriteFolderPreferences.setColumnsPortrait(n)
                            }
                        },
                        onSetFavoriteFolderColumnsLandscape = { n ->
                            activity.lifecycleScope.launch {
                                runtime.favoriteFolderPreferences.setColumnsLandscape(n)
                            }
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
                            if (mode !is LibraryMode.Tabs) {
                                activity.performSystemBack()
                            } else if (cardDismiss?.dismiss() != true) {
                                navigateUpFromDestination(albumPrefs.navSlots, homeDestination)
                            }
                        },
                        onToggleSelect = { id ->
                            selection = selection.toggle(id)
                        },
                        onEnterSelect = { id ->
                            if (selecting) return@AccessHome
                            selection = selection.withArrowhead(id)
                        },
                        onClearSelection = { selection = noSelection(selection.scope) },
                        onApplyPaint = { added, removed ->
                            applySelectionPaint(added, removed)
                        },
                        onFolderSelectionAction = { action, paths ->
                            when (action) {
                                ContentShortcutAction.Copy -> requestCopyTo(paths)
                                ContentShortcutAction.Move -> requestMoveTo(paths)
                                ContentShortcutAction.Favorite -> {
                                    val allFavorite = paths.isNotEmpty() &&
                                        paths.all { runtime.favoriteStore.isFolderFavorite(it) }
                                    paths.forEach { path ->
                                        runtime.favoriteStore.setFolder(path, favorite = !allFavorite)
                                    }
                                    setSelectedIds(selectedIds - paths.toSet())
                                }
                                ContentShortcutAction.Delete ->
                                    requestChange(MediaChange.DeleteFoldersToRecycle(paths))
                                else -> Unit
                            }
                        },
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
                                        heroCell = cellBounds.get(item.id),
                                        heroCornerDp = if (layerPrefs.layout == AlbumLayout.Grid) {
                                            0f
                                        } else {
                                            THUMB_CORNER_DP
                                        },
                                    )
                                }
                            }
                        },
                        hiddenPaths = userState.hiddenPaths,
                        onHideAlbum = { album -> dispatch(MediaChange.Hide(listOf(album.path))) },
                        onUnhideAlbum = { album -> requestChange(MediaChange.Unhide(listOf(album.path))) },
                        onExcludeAlbum = { album -> requestChange(MediaChange.Exclude(listOf(album.path))) },
                        onHideAlbums = { paths ->
                            if (paths.isNotEmpty()) dispatch(MediaChange.Hide(paths))
                        },
                        onUnhideAlbums = { paths ->
                            if (paths.isNotEmpty()) requestChange(MediaChange.Unhide(paths))
                        },
                        onExcludeAlbums = { paths ->
                            if (paths.isNotEmpty()) requestChange(MediaChange.Exclude(paths))
                        },
                        onDeleteAlbum = { album ->
                            requestChange(MediaChange.DeleteFoldersToRecycle(listOf(album.path)))
                        },
                        onDeleteEmptyFolder = { album ->
                            requestChange(MediaChange.DeleteEmptyFolders(listOf(album.path)))
                        },
                        // Album transfers use the same picker: a typed path could not be
                        // validated and silently created a folder on a typo.
                        onCopyAlbum = { album, dest ->
                            pendingAlbumTransfer = AlbumTransfer(album.path, move = false)
                            openPicker(listOf(album.path), move = false, startPath = dest)
                        },
                        onMoveAlbum = { album, dest ->
                            pendingAlbumTransfer = AlbumTransfer(album.path, move = true)
                            openPicker(listOf(album.path), move = true, startPath = dest)
                        },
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
                        onDeletePermanent = { paths ->
                            requestChange(MediaChange.DeletePermanently(paths))
                        },
                        onRestore = { paths -> dispatch(MediaChange.RestoreFromRecycle(paths)) },
                        onEmptyRecycle = { dispatch(MediaChange.EmptyRecycle) },
                        onCopyTo = { paths -> requestCopyTo(paths) },
                        onMoveTo = { paths -> requestMoveTo(paths) },
                        onRename = { path, name -> dispatch(MediaChange.Rename(path, name)) },
                        onRotate = { paths -> dispatch(MediaChange.Rotate(paths, 90)) },
                        onResize = { paths, width, height ->
                            dispatch(MediaChange.Resize(paths, width, height))
                        },
                        onFixTakenAt = { paths, takenAtEpochMs, setModifiedTime ->
                            dispatch(
                                MediaChange.FixTakenAt(paths, takenAtEpochMs, setModifiedTime),
                            )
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
                            if (allFavorite) setSelectedIds(selectedIds - paths.toSet())
                        },
                        onRemoveUnavailableFiles = { paths ->
                            runtime.favoriteStore.removeFiles(paths)
                        },
                        onRemoveUnavailableFolders = { paths ->
                            runtime.favoriteStore.removeFolders(paths)
                        },
                        onIgnoreUnavailable = { paths ->
                            runtime.favoriteStore.ignoreUnavailable(paths)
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
                            if (mode is LibraryMode.PhotoConfigs) {
                                activity.setResult(
                                    Activity.RESULT_OK,
                                    PhotoConfigActivityResult.intent(config.id, config.name),
                                )
                                activity.performSystemBack()
                            } else {
                                resetToDestination(GalleryDestination.PhotoConfigView(config.id, config.name))
                            }
                        },
                        onEditPhotoConfig = { config ->
                            launchPhotoConfig(PhotoConfigEditorActivity.intent(activity, config?.id))
                        },
                        onDeletePhotoConfig = { id ->
                            runtime.photoConfigStore.delete(id)
                        },
                        onSavePhotoConfig = { draft ->
                            val saved = runtime.photoConfigStore.save(draft) ?: return@AccessHome
                            runtime.photoConfigStore.setLastOpenedId(saved.id)
                            if (mode is LibraryMode.PhotoConfigEditor && !activity.isTaskRoot) {
                                // One close, onto the grid. Finishing the list from this
                                // editor's result callback cancels the close transition,
                                // so the predictive-back card never draws.
                                activity.startActivity(
                                    Intent(activity, NextActivity::class.java).apply {
                                        addFlags(
                                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                                Intent.FLAG_ACTIVITY_SINGLE_TOP,
                                        )
                                        putExtra(PhotoConfigActivityResult.EXTRA_REVEAL, saved.id)
                                    },
                                )
                            } else if (mode is LibraryMode.PhotoConfigEditor) {
                                activity.setResult(
                                    Activity.RESULT_OK,
                                    PhotoConfigActivityResult.intent(saved.id, saved.name),
                                )
                                activity.finish()
                            } else {
                                resetToDestination(GalleryDestination.PhotoConfigView(saved.id, saved.name))
                            }
                        },
                        onCancelPhotoEdit = {
                            if (mode is LibraryMode.PhotoConfigEditor) {
                                activity.performSystemBack()
                            } else if (!navigateUpFromDestination(albumPrefs.navSlots, homeDestination)) {
                                resetToDestination(GalleryDestination.Photos)
                            }
                        },
                        onShowPhotoConfigs = {
                            if (destination is GalleryDestination.PhotoConfigView) {
                                launchPhotoConfig(PhotoConfigsActivity.intent(activity))
                            }
                        },
                        photoListShowUp = mode is LibraryMode.PhotoConfigs,
                        searchState = searchState,
                        onSearchStateChange = { next ->
                            if (next != searchState) {
                                searchState = next
                                selection = noSelection(selection.scope)
                            }
                        },
                        searchCorpus = searchCorpus,
                        searchRecent = searchHistory,
                        onSearchRecord = { query ->
                            runtime.scope.launch(Dispatchers.IO) {
                                runtime.searchHistoryStore.record(query)
                            }
                        },
                        onSearchClearRecent = {
                            runtime.scope.launch(Dispatchers.IO) {
                                runtime.searchHistoryStore.clear()
                            }
                        },
                        onSearchOpenItem = { item, items ->
                            viewerViewModel.open(
                                folderKey = SEARCH_CONTENT_KEY,
                                ids = items.map { it.id },
                                currentId = item.id,
                                heroCell = cellBounds.get(item.id),
                                heroCornerDp = SEARCH_THUMB_CORNER_DP,
                            )
                        },
                        onOpenSearch = { openSearch() },
                        onCloseSearch = {
                            if (mode is LibraryMode.Search) {
                                activity.performSystemBack()
                            } else if (!navigateUpFromDestination(albumPrefs.navSlots, homeDestination)) {
                                resetToDestination(homeDestination)
                            }
                        },
                        localNameQuery = nameQuery,
                        onLocalNameQueryChange = { next ->
                            val key = layerKey ?: return@AccessHome
                            if (!layerDestination.supportsLocalNameSearch()) return@AccessHome
                            if (localNameQueries[key].orEmpty() == next) return@AccessHome
                            LibrarySession.setNameQuery(key, next)
                            localNameQueries = if (next.isEmpty()) {
                                localNameQueries - key
                            } else {
                                localNameQueries + (key to next)
                            }
                            selection = noSelection(selection.scope)
                        },
                        onOpenSettings = { activity.launchSettings(SettingsPage.Home) },
                        selectionHint = when (surface) {
                            SystemSurface.Pick -> activity.getString(R.string.system_pick_hint)
                            SystemSurface.WallpaperPick -> activity.getString(R.string.system_wallpaper_hint)
                            else -> null
                        },
                    )
                    }
                }
                CompositionLocalProvider(LocalDeleteUnlock provides deleteUnlock) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (mode !is LibraryMode.Tabs) {
                        StandaloneActivityFrame {
                            Page(
                                layerDestination = destination,
                                layerInteractive = true,
                                cardDismiss = null,
                            )
                        }
                    } else {
                        PredictiveBackDestinationLayers(
                            destination = destination,
                            history = destinationHistory,
                            navOrder = albumPrefs.navSlots,
                            hostTab = hostTab,
                            enabled = selectedIds.isEmpty() &&
                                !viewerOpen &&
                                canNavigateUp(
                                    destination,
                                    destinationHistory,
                                    albumPrefs.navSlots,
                                    hostTab,
                                    homeDestination,
                                ),
                            onNavigateUp = { navigateUpFromDestination(albumPrefs.navSlots, homeDestination) },
                            home = homeDestination,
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
                                        onSearch = { openSearch() },
                                    )
                                }
                            },
                        ) { layerDestination, layerInteractive ->
                            val cardDismiss = LocalHierarchicalDismissController.current
                            Page(layerDestination, layerInteractive, cardDismiss)
                        }
                    }
                    PredictiveBackCommit(enabled = selectedIds.isNotEmpty() && !viewerOpen) {
                        selection = noSelection(selection.scope)
                    }
                    pendingConflict?.let { transfer ->
                        ConflictSheet(
                            count = transfer.conflicts,
                            onDismiss = { pendingConflict = null },
                            onDecide = { policy, applyAll ->
                                val (batch, rest) = conflictBatch(transfer.paths, transfer.colliding, applyAll)
                                pendingConflict = if (rest.isEmpty()) {
                                    null
                                } else {
                                    transfer.copy(paths = rest, conflicts = rest.size, colliding = rest)
                                }
                                if (batch.isNotEmpty()) {
                                    dispatch(
                                        if (transfer.move) {
                                            MediaChange.Move(batch, transfer.destination, policy)
                                        } else {
                                            MediaChange.Copy(batch, transfer.destination, policy)
                                        },
                                    )
                                }
                                // The grid closes its own selection after a transfer; this path
                                // only fires for the album list and the "more" sheet. A per-file
                                // walk keeps the selection until the last collision is decided.
                                if (rest.isEmpty()) selection = noSelection(selection.scope)
                            },
                        )
                    }
                    LibraryViewerHost()
                    // Runs after the viewer leaves the composition, so the pop cannot
                    // race the close flight and the dispatcher is idle again.
                    LaunchedEffect(viewerOpen, popAfterViewerBack) {
                        if (viewerOpen || !popAfterViewerBack) return@LaunchedEffect
                        popAfterViewerBack = false
                        if (mode is LibraryMode.Tabs) {
                            if (!navigateUpFromDestination(albumPrefs.navSlots, homeDestination)) {
                                resetToDestination(homeDestination)
                            }
                        } else {
                            activity.performSystemBack()
                        }
                    }
                    actionGate?.let { pendingGate ->
                        UnlockDialog(
                            kind = pendingGate,
                            config = lockState.lockOf(pendingGate),
                            danger = pendingGate == LockKind.Delete,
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
                    }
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

/**
 * Surface across the whole window, then the status and navigation bars.
 * Transparent system bars would otherwise show the platform window background,
 * and a grid whose own bar insets are zero would draw under the status bar.
 * The photo editor used to pad for the navigation bar itself; that padding
 * lives here so it is not applied twice.
 */
@Composable
private fun StandaloneActivityFrame(content: @Composable () -> Unit) {
    // M2 pages are padded here rather than by their own top bar, so the strip behind the
    // status bar comes from this frame. Use the M2 bar surface there so it matches the
    // white (light) / #121212 (dark) top bar instead of the #FAFAFA page background.
    val frameColor = if (LocalThemeStyle.current == ThemeStyle.Material2) {
        LocalM2Roles.current.topBar
    } else {
        MaterialTheme.colorScheme.surface
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(frameColor)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        content()
    }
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
    var current by remember(folderKey) {
        mutableStateOf(cache[folderKey] ?: LibrarySession.contentPrefs(folderKey))
    }
    LaunchedEffect(folderKey, preferences) {
        preferences.prefsFor(folderKey).collect { value ->
            current = value
            cache[folderKey] = value
            LibrarySession.saveContentPrefs(folderKey, value)
        }
    }
    return current
}

/** Bumps when a newer background pass starts, so a slow older pass cannot publish. */
private class RefreshTicket {
    private var current = 0

    fun next(): Int = ++current

    fun isCurrent(ticket: Int): Boolean = ticket == current
}

/** Compose keys for large snapshots. Structural equals would walk every item. */
private fun tokenOf(value: Any?): Int = System.identityHashCode(value)
