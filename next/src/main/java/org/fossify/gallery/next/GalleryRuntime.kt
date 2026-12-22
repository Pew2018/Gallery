package org.fossify.gallery.next

import android.app.Application
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.backup.loadPriorityFromStored
import org.fossify.gallery.next.backup.scanForLoadPriority
import org.fossify.gallery.next.files.AndroidImageFileEditor
import org.fossify.gallery.next.files.FileMediaChangeExecutor
import org.fossify.gallery.next.files.recycleRoot
import org.fossify.gallery.next.files.storageRoots
import org.fossify.gallery.next.index.DefaultMediaRepository
import org.fossify.gallery.next.index.FileSnapshotCache
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.media.AndroidMediaStoreQuery
import org.fossify.gallery.next.media.ExternalMediaNotice
import org.fossify.gallery.next.media.mergeNotices
import org.fossify.gallery.next.media.parseMediaStoreNotice
import org.fossify.gallery.next.security.FileLockStore
import org.fossify.gallery.next.ui.settings.ThemeManager
import org.fossify.gallery.next.userdata.AlbumHomePreferences
import org.fossify.gallery.next.userdata.ContentViewPreferences
import org.fossify.gallery.next.userdata.FavoriteFolderPreferences
import org.fossify.gallery.next.userdata.FileAppSettingsStore
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.fossify.gallery.next.userdata.FilePhotoConfigStore
import org.fossify.gallery.next.userdata.FileSearchHistoryStore
import org.fossify.gallery.next.userdata.ViewerPreferences
import org.fossify.gallery.next.userdata.adoptLegacyMediaBackground

private val Context.albumHomeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = AlbumHomePreferences.DATASTORE_NAME,
)

private val Context.contentViewDataStore: DataStore<Preferences> by preferencesDataStore(
    name = ContentViewPreferences.DATASTORE_NAME,
)

private val Context.viewerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = ViewerPreferences.DATASTORE_NAME,
)

private val Context.favoriteFolderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = FavoriteFolderPreferences.DATASTORE_NAME,
)

/**
 * One index and one set of userdata files for every activity in the process.
 * Folder and settings windows read the same snapshot the tab activity already scanned.
 */
class GalleryRuntime private constructor(val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val userDir: File = File(app.filesDir, "userdata").also { it.mkdirs() }
    val primaryStoragePath: String = normalizeAbsolutePath(
        Environment.getExternalStorageDirectory().absolutePath,
    )
    val recycleRootPath: String = recycleRoot(primaryStoragePath)
    val appSettingsStore = FileAppSettingsStore(userDir)
    val folderUserStore = FileFolderUserStore(userDir)
    val favoriteStore = FileFavoriteStore(userDir)
    val searchHistoryStore = FileSearchHistoryStore(userDir)
    val photoConfigStore = FilePhotoConfigStore(userDir)
    val lockStore = FileLockStore(userDir)
    val albumHomeDataStore: DataStore<Preferences> = app.albumHomeDataStore
    val contentViewDataStore: DataStore<Preferences> = app.contentViewDataStore
    val viewerDataStore: DataStore<Preferences> = app.viewerDataStore
    val favoriteFolderDataStore: DataStore<Preferences> = app.favoriteFolderDataStore
    val albumHomePreferences = AlbumHomePreferences(albumHomeDataStore)
    val favoriteFolderPreferences = FavoriteFolderPreferences(favoriteFolderDataStore)
    val contentViewPreferences = ContentViewPreferences(contentViewDataStore)
    val viewerPreferences = ViewerPreferences(viewerDataStore)
    val repository: DefaultMediaRepository

    /**
     * The matte used to live in the viewer DataStore (`video_background`). Adopt it
     * once, and only while the app setting is still unset: a user who later picks
     * "follow theme" keeps that choice on the next start.
     */
    private fun seedMediaBackgroundFromViewer() {
        if (appSettingsStore.state.value.mediaBackground.isNotBlank()) return
        scope.launch {
            val legacy = viewerPreferences.prefs.first().videoBackground
            val current = appSettingsStore.state.value
            val next = adoptLegacyMediaBackground(current, legacy)
            if (next != current) appSettingsStore.replace(next)
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingNotices = ArrayList<ExternalMediaNotice>()
    private val debouncedRefresh = Runnable { repository.refreshFromContentChange() }
    private val debouncedCapture = Runnable {
        if (pendingNotices.isEmpty()) return@Runnable
        val notice = mergeNotices(pendingNotices.toList())
        pendingNotices.clear()
        repository.noteExternalChange(notice)
    }

    /**
     * The on-disk snapshot is read once per process. MediaStore notifies us on every
     * change, and re-reading (and re-decoding) the cache on each of those refreshes was
     * pure IO on the cold-start path with nothing to gain: a scan follows either way.
     */
    private var hydrated = false
    private val mediaObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            pendingNotices.add(parseMediaStoreNotice(uri?.toString()))
            mainHandler.removeCallbacks(debouncedCapture)
            mainHandler.postDelayed(debouncedCapture, CAPTURE_DEBOUNCE_MS)
            mainHandler.removeCallbacks(debouncedRefresh)
            mainHandler.postDelayed(debouncedRefresh, MEDIASTORE_DEBOUNCE_MS)
        }
    }

    init {
        ThemeManager.bind(appSettingsStore)
        ThemeManager.refresh()
        seedMediaBackgroundFromViewer()
        val query = AndroidMediaStoreQuery(app.contentResolver)
        val cacheDir = File(app.filesDir, "index").also { it.mkdirs() }
        val changeExecutor = FileMediaChangeExecutor(
            primaryStorage = primaryStoragePath,
            recycleRootPath = recycleRootPath,
            imageEditor = AndroidImageFileEditor(),
        )
        repository = DefaultMediaRepository(
            accessReader = { app.readAccessSnapshot() },
            scanner = { snapshot, generation ->
                scanForLoadPriority(
                    priority = loadPriorityFromStored(appSettingsStore.state.value.loadPriority),
                    access = snapshot,
                    generation = generation,
                    mediaStoreQuery = query,
                    roots = storageRoots(app),
                    excludedPrefixes = folderUserStore.state.value.excludedPrefixes,
                )
            },
            scope = scope,
            cache = FileSnapshotCache(cacheDir),
            initialAccessLevel = app.readAccessSnapshot().level,
            changeExecutor = changeExecutor,
            folderUserStore = folderUserStore,
            changeQuery = query,
        )
        val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val videos = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        app.contentResolver.registerContentObserver(images, true, mediaObserver)
        app.contentResolver.registerContentObserver(videos, true, mediaObserver)
        refresh()
    }

    fun refresh() {
        scope.launch {
            if (!hydrated) {
                hydrated = true
                repository.hydrate(app.readAccessSnapshot())
                // Cold start: overlay media added since the cached scan before the full scan
                // starts, so new photos do not wait for a MediaStore notification or the walk.
                repository.catchUpNewMedia()
            }
            repository.refresh()
        }
    }

    fun reloadUserStores() {
        folderUserStore.reload()
        favoriteStore.reload()
        searchHistoryStore.reload()
        photoConfigStore.reload()
        lockStore.reload()
        appSettingsStore.reload()
        ThemeManager.refresh()
    }

    private fun shutdown() {
        mainHandler.removeCallbacks(debouncedRefresh)
        mainHandler.removeCallbacks(debouncedCapture)
        app.contentResolver.unregisterContentObserver(mediaObserver)
        repository.cancel()
        scope.cancel()
    }

    companion object {
        private const val MEDIASTORE_DEBOUNCE_MS = 1000L
        private const val CAPTURE_DEBOUNCE_MS = 200L
        private val gate = Any()
        private var instance: GalleryRuntime? = null
        private val refs = AtomicInteger(0)

        fun acquire(context: Context): GalleryRuntime = synchronized(gate) {
            val runtime = instance ?: GalleryRuntime(context.applicationContext as Application).also {
                instance = it
            }
            refs.incrementAndGet()
            runtime
        }

        fun release() {
            val closing = synchronized(gate) {
                if (refs.decrementAndGet() > 0) return
                refs.set(0)
                val current = instance
                instance = null
                current
            }
            closing?.shutdown()
        }
    }
}
