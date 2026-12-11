package org.fossify.gallery.next

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import java.io.File
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.permissionsToRequest
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.system.enableStrictModeInDebug
import org.fossify.gallery.next.ui.GalleryLibrary
import org.fossify.gallery.next.ui.LibraryMode
import org.fossify.gallery.next.ui.NextTheme
import org.fossify.gallery.next.ui.SystemSurface
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.peekAppSettings
import org.fossify.gallery.next.userdata.resolvedLanguage
import org.fossify.gallery.next.viewer.ViewerViewModel

/**
 * One library page as its own window. The viewer and a selection still consume back.
 * Once those are gone, the system predictive-back animation reveals the activity behind
 * this one. [GalleryLibrary] paints the surface across the window, then insets the page
 * below the status and navigation bars.
 */
abstract class StandaloneLibraryActivity : FragmentActivity() {
    internal abstract fun libraryMode(): LibraryMode

    private lateinit var runtime: GalleryRuntime
    private lateinit var biometric: BiometricAuthenticator
    private val viewerViewModel: ViewerViewModel by viewModels()
    private val securityViewModel: SecurityViewModel by viewModels()
    private var showDenial by mutableStateOf(false)
    private var allFilesSettingsUnavailable by mutableStateOf(false)
    private var appSettingsUnavailable by mutableStateOf(false)
    private var access by mutableStateOf(
        AccessSnapshot(level = AccessLevel.None, canReadMediaLocation = false),
    )
    private var appliedLanguage: AppLanguage? = null
    private var restorePlaces = false

    /**
     * False until the first frame. In-app launches get no starting window, so a
     * heavy first draw freezes the activity underneath. The shell frame lets the
     * open transition start; [GalleryLibrary] fills in on the next frame.
     */
    private var pageReady by mutableStateOf(false)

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
        installHierarchicalTransitions()
        galleryEdgeToEdge()
        restorePlaces = savedInstanceState != null
        runtime = GalleryRuntime.acquire(this)
        biometric = BiometricAuthenticator(this)
        access = readAccessSnapshot()
        val mode = libraryMode()
        setContent {
            NextTheme {
                if (!pageReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                    )
                    LaunchedEffect(Unit) {
                        // After this frame is drawn, so the open transition is not
                        // waiting on the library composition.
                        withFrameNanos { }
                        pageReady = true
                    }
                    return@NextTheme
                }
                GalleryLibrary(
                    activity = this,
                    runtime = runtime,
                    viewerViewModel = viewerViewModel,
                    securityViewModel = securityViewModel,
                    biometric = biometric,
                    mode = mode,
                    restorePlaces = restorePlaces,
                    access = access,
                    showDenial = showDenial,
                    onShowDenial = { showDenial = it },
                    allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                    onAllFilesUnavailable = { allFilesSettingsUnavailable = it },
                    appSettingsUnavailable = appSettingsUnavailable,
                    onAppSettingsUnavailable = { appSettingsUnavailable = it },
                    requestMedia = {
                        mediaPermissionLauncher.launch(permissionsToRequest(android.os.Build.VERSION.SDK_INT))
                    },
                    surface = SystemSurface.Home,
                    externalPath = null,
                    externalMime = null,
                    viewRequest = 0,
                    pickMime = null,
                    widgetShowName = true,
                    onWidgetShowName = {},
                    onBindWidget = {},
                    onPickPath = {},
                    onApplyWallpaper = { false },
                    onEdit = { item ->
                        editorLauncher.launch(
                            EditorActivity.intent(
                                context = this,
                                path = item.id,
                                mime = if (item.kind == org.fossify.gallery.next.index.MediaKind.Video) {
                                    "video/*"
                                } else {
                                    item.mime
                                },
                            ),
                        )
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        keepPredictiveClose()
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
}
