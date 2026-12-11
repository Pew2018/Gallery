package org.fossify.gallery.next

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.flow.first
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.permissionsToRequest
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.files.EXTRA_SHORTCUT_MEDIA_PATH
import org.fossify.gallery.next.files.fileProviderUri
import org.fossify.gallery.next.files.mimeForExtension
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.media.extensionOf
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.system.FOLDER_WIDGET_PREFS
import org.fossify.gallery.next.system.FolderWidgetProvider
import org.fossify.gallery.next.system.SystemIntentKind
import org.fossify.gallery.next.system.classifySystemIntent
import org.fossify.gallery.next.system.enableStrictModeInDebug
import org.fossify.gallery.next.system.folderDisplayName
import org.fossify.gallery.next.system.resolveIncomingMediaPath
import org.fossify.gallery.next.system.widgetBindingEntries
import org.fossify.gallery.next.ui.GalleryLibrary
import org.fossify.gallery.next.ui.LibraryMode
import org.fossify.gallery.next.ui.LibrarySession
import org.fossify.gallery.next.ui.SettingsPage
import org.fossify.gallery.next.ui.SystemSurface
import org.fossify.gallery.next.ui.startupDestination
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.peekAppSettings
import org.fossify.gallery.next.userdata.resolvedLanguage
import org.fossify.gallery.next.viewer.ViewerViewModel
import android.provider.MediaStore

class NextActivity : FragmentActivity() {
    private lateinit var runtime: GalleryRuntime
    private lateinit var biometric: BiometricAuthenticator
    private val viewerViewModel: ViewerViewModel by viewModels()
    private val securityViewModel: SecurityViewModel by viewModels()

    private var access by mutableStateOf(
        AccessSnapshot(level = AccessLevel.None, canReadMediaLocation = false),
    )
    private var showDenial by mutableStateOf(false)
    private var allFilesSettingsUnavailable by mutableStateOf(false)
    private var appSettingsUnavailable by mutableStateOf(false)
    private var surface by mutableStateOf(SystemSurface.Home)
    private var externalPath by mutableStateOf<String?>(null)
    private var externalMime by mutableStateOf<String?>(null)
    private var pickMime by mutableStateOf<String?>(null)
    private var viewRequest by mutableStateOf(0)
    private var widgetId by mutableStateOf(AppWidgetManager.INVALID_APPWIDGET_ID)
    private var widgetShowName by mutableStateOf(true)
    /**
     * Null until the bottom-bar order is known. It lives in a DataStore, and reading it
     * inside `onCreate` with `runBlocking` was the cold-start stall: the window stayed
     * blank until the read returned. The first frame now draws the window background and
     * the order is resolved one frame later, so a slow disk cannot freeze startup.
     */
    private var startupDestination by mutableStateOf<org.fossify.gallery.next.ui.GalleryDestination?>(null)
    private var appliedLanguage: AppLanguage? = null
    private var restorePlaces = false
    private var revealPhotoConfigId by mutableStateOf<String?>(null)
    private var revealPhotoConfigNonce by mutableStateOf(0)

    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = readAccessSnapshot()
        showDenial = access.level == AccessLevel.None
        runtime.refresh()
    }

    private val editorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) runtime.repository.refresh()
    }

    override fun attachBaseContext(newBase: Context) {
        val settings = peekAppSettings(File(newBase.filesDir, "userdata"))
        super.attachBaseContext(newBase.wrapAppLanguage(settings))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableStrictModeInDebug(this)
        galleryEdgeToEdge()
        runtime = GalleryRuntime.acquire(this)
        biometric = BiometricAuthenticator(this)
        access = readAccessSnapshot()
        val remembered = if (savedInstanceState != null) LibrarySession.tabsDestination else null
        restorePlaces = remembered != null
        // A restored window already remembers where it was: skip the DataStore read so
        // this frame can draw during the predictive-back transition. A fresh start
        // resolves the order from the first prefs emission instead of blocking here.
        startupDestination = remembered
        applyIncomingIntent(intent)
        if (isFinishing) return
        clearDynamicShortcuts()
        setContent {
            val initial = startupDestination
            if (initial != null) {
                GalleryLibrary(
                    activity = this,
                    runtime = runtime,
                    viewerViewModel = viewerViewModel,
                    securityViewModel = securityViewModel,
                    biometric = biometric,
                    mode = LibraryMode.Tabs(initial),
                    restorePlaces = restorePlaces,
                    revealPhotoConfigId = revealPhotoConfigId,
                    revealPhotoConfigNonce = revealPhotoConfigNonce,
                    access = access,
                    showDenial = showDenial,
                    onShowDenial = { showDenial = it },
                    allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                    onAllFilesUnavailable = { allFilesSettingsUnavailable = it },
                    appSettingsUnavailable = appSettingsUnavailable,
                    onAppSettingsUnavailable = { appSettingsUnavailable = it },
                    requestMedia = {
                        mediaPermissionLauncher.launch(permissionsToRequest(Build.VERSION.SDK_INT))
                    },
                    surface = surface,
                    externalPath = externalPath,
                    externalMime = externalMime,
                    viewRequest = viewRequest,
                    pickMime = pickMime,
                    widgetShowName = widgetShowName,
                    onWidgetShowName = { widgetShowName = it },
                    onBindWidget = { path -> bindWidget(path) },
                    onPickPath = { path -> returnPickedPath(path) },
                    onApplyWallpaper = { path -> applyWallpaper(path) },
                    onEdit = { item ->
                        editorLauncher.launch(
                            EditorActivity.intent(
                                context = this,
                                path = item.id,
                                mime = if (item.kind == MediaKind.Video) "video/*" else item.mime,
                            ),
                        )
                    },
                )
            } else {
                LaunchedEffect(Unit) {
                    startupDestination = startupDestination(
                        navSlots = runtime.albumHomePreferences.prefs.first().navSlots,
                        photoConfigs = runtime.photoConfigStore.configs.value,
                        lastOpenedPhotoConfigId = runtime.photoConfigStore.lastOpenedId.value,
                    )
                }
            }
        }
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
        if (access.level != AccessLevel.None) showDenial = false
        if (previous.level != access.level || previous.canReadMediaLocation != access.canReadMediaLocation) {
            runtime.refresh()
        }
        val language = runtime.appSettingsStore.state.value.resolvedLanguage()
        if (appliedLanguage != null && appliedLanguage != language) {
            appliedLanguage = language
            recreate()
            return
        }
        appliedLanguage = language
    }

    override fun onDestroy() {
        if (::runtime.isInitialized) GalleryRuntime.release()
        super.onDestroy()
    }

    private fun applyIncomingIntent(intent: Intent) {
        val revealId = intent.getStringExtra(PhotoConfigActivityResult.EXTRA_REVEAL)
            ?.takeIf { it.isNotBlank() }
        if (revealId != null) {
            intent.removeExtra(PhotoConfigActivityResult.EXTRA_REVEAL)
            revealPhotoConfigId = revealId
            revealPhotoConfigNonce += 1
        }
        val shortcutPath = intent.getStringExtra(EXTRA_SHORTCUT_MEDIA_PATH)
        if (!shortcutPath.isNullOrBlank()) {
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
                val path = resolvePath(intent)
                if (path == null) {
                    surface = SystemSurface.ViewUnresolved
                } else {
                    launchHierarchical(
                        EditorActivity.intent(
                            context = this,
                            path = path,
                            mime = intent.type,
                            outputUri = outputExtra(intent),
                            external = true,
                        ),
                    )
                    finish()
                }
            }
            SystemIntentKind.Pick, SystemIntentKind.GetContent -> {
                viewerViewModel.close()
                pickMime = intent.type
                surface = SystemSurface.Pick
                setResult(RESULT_CANCELED)
            }
            SystemIntentKind.SetWallpaper -> {
                val path = resolvePath(intent)
                if (path != null && applyWallpaper(path)) {
                    setResult(RESULT_OK)
                    finish()
                    return
                }
                viewerViewModel.close()
                pickMime = "image/*"
                surface = SystemSurface.WallpaperPick
                setResult(RESULT_CANCELED)
            }
            SystemIntentKind.AppSettings -> {
                launchSettings(SettingsPage.Home)
                finish()
            }
            SystemIntentKind.WidgetConfigure -> {
                viewerViewModel.close()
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
                viewerViewModel.close()
                externalPath = null
                surface = SystemSurface.Home
                val raw = intent.getStringExtra(org.fossify.gallery.next.system.EXTRA_FOLDER_PATH)
                if (!raw.isNullOrBlank() && raw.startsWith("/")) {
                    val path = normalizeAbsolutePath(raw)
                    launchHierarchical(FolderActivity.intent(this, path, folderDisplayName(path)))
                }
            }
            SystemIntentKind.None -> Unit
        }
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
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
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
            if (key.endsWith(".show_name")) editor.putBoolean(key, value == "true")
            else editor.putString(key, value)
        }
        editor.commit()
        FolderWidgetProvider.update(this, intArrayOf(id))
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }

    private fun clearDynamicShortcuts() {
        try {
            getSystemService(ShortcutManager::class.java)?.removeAllDynamicShortcuts()
        } catch (_: Exception) {
        }
    }
}
