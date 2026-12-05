package org.fossify.gallery.next

import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import org.fossify.gallery.next.browse.presentAlbums
import org.fossify.gallery.next.files.storageRoots
import org.fossify.gallery.next.index.DefaultMediaRepository
import org.fossify.gallery.next.index.FileSnapshotCache
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.scanIndex
import org.fossify.gallery.next.media.AndroidMediaStoreQuery
import org.fossify.gallery.next.ui.AccessHome
import org.fossify.gallery.next.ui.GalleryDestination
import org.fossify.gallery.next.ui.NextTheme
import org.fossify.gallery.next.ui.ViewerScreen
import org.fossify.gallery.next.userdata.AlbumHomePreferences
import org.fossify.gallery.next.userdata.AlbumHomePrefs
import org.fossify.gallery.next.userdata.ContentViewPreferences
import org.fossify.gallery.next.userdata.ContentViewPrefs
import org.fossify.gallery.next.userdata.FileFolderUserStore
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

class NextActivity : ComponentActivity() {
    private var access by mutableStateOf(
        AccessSnapshot(level = AccessLevel.None, canReadMediaLocation = false),
    )
    private var showDenial by mutableStateOf(false)
    private var allFilesSettingsUnavailable by mutableStateOf(false)
    private var appSettingsUnavailable by mutableStateOf(false)
    private var destination by mutableStateOf<GalleryDestination>(GalleryDestination.Albums)
    private var selectedIds by mutableStateOf<Set<String>>(emptySet())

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
    private lateinit var albumHomePreferences: AlbumHomePreferences
    private lateinit var contentViewPreferences: ContentViewPreferences
    private lateinit var viewerPreferences: ViewerPreferences
    private val viewerViewModel: ViewerViewModel by viewModels()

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
        val query = AndroidMediaStoreQuery(contentResolver)
        val cacheDir = File(filesDir, "index").also { it.mkdirs() }
        val userDir = File(filesDir, "userdata").also { it.mkdirs() }
        folderUserStore = FileFolderUserStore(userDir)
        albumHomePreferences = AlbumHomePreferences(albumHomeDataStore)
        contentViewPreferences = ContentViewPreferences(contentViewDataStore)
        viewerPreferences = ViewerPreferences(viewerDataStore)
        repository = DefaultMediaRepository(
            accessReader = { readAccessSnapshot() },
            scanner = { snapshot, generation ->
                scanIndex(
                    access = snapshot,
                    generation = generation,
                    mediaStoreQuery = query,
                    roots = storageRoots(this@NextActivity),
                )
            },
            scope = lifecycleScope,
            cache = FileSnapshotCache(cacheDir),
            initialAccessLevel = access.level,
        )
        registerMediaObserver()
        setContent {
            val index by repository.snapshot.collectAsState()
            val scanning by repository.isScanning.collectAsState()
            val records by folderUserStore.records.collectAsState()
            val albumPrefs by albumHomePreferences.prefs.collectAsState(initial = AlbumHomePrefs())
            val contentKey = destination.contentKey ?: ALL_CONTENT_KEY
            val contentPrefs by contentViewPreferences.prefsFor(contentKey)
                .collectAsState(initial = ContentViewPrefs())
            val albums = remember(index, records, albumPrefs) {
                presentAlbums(
                    snapshot = index,
                    records = records,
                    sort = albumPrefs.sort,
                    descending = albumPrefs.sortDescending,
                    randomSeed = albumPrefs.randomSeed,
                )
            }
            val folderItems = remember(index) {
                index.items.groupBy { it.folderPath }
            }
            val contentBrowse = remember(index, contentKey, contentPrefs) {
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
                )
            }
            val viewerSession by viewerViewModel.session.collectAsStateWithLifecycle()
            val viewerPrefs by viewerPreferences.prefs.collectAsState(initial = ViewerPrefs())
            val itemsById = remember(index) { index.items.associateBy { it.id } }
            NextTheme {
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
