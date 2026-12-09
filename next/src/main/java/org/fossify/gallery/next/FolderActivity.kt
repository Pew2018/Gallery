package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import java.io.File
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.system.folderDisplayName
import org.fossify.gallery.next.ui.LibraryMode
import org.fossify.gallery.next.ui.GalleryLibrary
import org.fossify.gallery.next.ui.SystemSurface
import org.fossify.gallery.next.userdata.peekAppSettings
import org.fossify.gallery.next.userdata.resolvedLanguage
import org.fossify.gallery.next.viewer.ViewerViewModel

/**
 * One folder as its own window. The viewer and a selection still consume back.
 * Once those are gone, the system predictive-back animation reveals the tab activity.
 */
class FolderActivity : FragmentActivity() {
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

    private val mediaPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = readAccessSnapshot()
        showDenial = access.level == AccessLevel.None
        runtime.refresh()
    }

    private val editorLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) runtime.repository.refresh()
    }

    override fun attachBaseContext(newBase: Context) {
        val settings = peekAppSettings(File(newBase.filesDir, "userdata"))
        super.attachBaseContext(newBase.wrapAppLanguage(settings))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        galleryEdgeToEdge()
        runtime = GalleryRuntime.acquire(this)
        biometric = BiometricAuthenticator(this)
        access = readAccessSnapshot()
        val path = intent.getStringExtra(EXTRA_PATH).orEmpty()
        val name = intent.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() }
            ?: folderDisplayName(path)
        setContent {
            GalleryLibrary(
                activity = this,
                runtime = runtime,
                viewerViewModel = viewerViewModel,
                securityViewModel = securityViewModel,
                biometric = biometric,
                mode = LibraryMode.Folder(path, name),
                access = access,
                showDenial = showDenial,
                onShowDenial = { showDenial = it },
                allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                onAllFilesUnavailable = { allFilesSettingsUnavailable = it },
                appSettingsUnavailable = appSettingsUnavailable,
                onAppSettingsUnavailable = { appSettingsUnavailable = it },
                requestMedia = {
                    mediaPermissionLauncher.launch(
                        org.fossify.gallery.next.access.permissionsToRequest(android.os.Build.VERSION.SDK_INT),
                    )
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
                        hierarchicalActivityOptions(this),
                    )
                },
            )
        }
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

    private var appliedLanguage: org.fossify.gallery.next.userdata.AppLanguage? = null

    companion object {
        private const val EXTRA_PATH = "folder_path"
        private const val EXTRA_NAME = "folder_name"

        fun intent(context: Context, path: String, name: String): Intent =
            Intent(context, FolderActivity::class.java)
                .putExtra(EXTRA_PATH, path)
                .putExtra(EXTRA_NAME, name)
    }
}
