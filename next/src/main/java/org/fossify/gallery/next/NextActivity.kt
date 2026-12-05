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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import java.io.File
import kotlinx.coroutines.launch
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.access.openAllFilesSettings
import org.fossify.gallery.next.access.openApplicationSettings
import org.fossify.gallery.next.access.permissionsToRequest
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.files.storageRoots
import org.fossify.gallery.next.index.DefaultMediaRepository
import org.fossify.gallery.next.index.FileSnapshotCache
import org.fossify.gallery.next.index.scanIndex
import org.fossify.gallery.next.media.AndroidMediaStoreQuery
import org.fossify.gallery.next.ui.AccessHome
import org.fossify.gallery.next.ui.NextTheme

class NextActivity : ComponentActivity() {
    private var access by mutableStateOf(
        AccessSnapshot(level = AccessLevel.None, canReadMediaLocation = false),
    )
    private var showDenial by mutableStateOf(false)
    private var allFilesSettingsUnavailable by mutableStateOf(false)
    private var appSettingsUnavailable by mutableStateOf(false)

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
            NextTheme {
                AccessHome(
                    access = access,
                    index = index,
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
