package org.fossify.gallery.next

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.openAllFilesSettings
import org.fossify.gallery.next.access.openApplicationSettings
import org.fossify.gallery.next.access.permissionsToRequest
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.ui.AccessHome
import org.fossify.gallery.next.ui.NextTheme

class NextActivity : ComponentActivity() {
    private var snapshot by mutableStateOf(
        AccessSnapshot(level = AccessLevel.None, canReadMediaLocation = false),
    )
    private var showDenial by mutableStateOf(false)
    private var allFilesSettingsUnavailable by mutableStateOf(false)
    private var appSettingsUnavailable by mutableStateOf(false)

    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        snapshot = readAccessSnapshot()
        showDenial = snapshot.level == AccessLevel.None
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        snapshot = readAccessSnapshot()
        setContent {
            NextTheme {
                AccessHome(
                    snapshot = snapshot,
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
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        snapshot = readAccessSnapshot()
        if (snapshot.level != AccessLevel.None) {
            showDenial = false
        }
    }
}
