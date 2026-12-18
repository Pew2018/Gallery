package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.editor.isVideoEditTarget
import org.fossify.gallery.next.security.BiometricAuthenticator
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.SecurityViewModel
import org.fossify.gallery.next.security.accessBlocked
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.system.classifySystemIntent
import org.fossify.gallery.next.system.SystemIntentKind
import org.fossify.gallery.next.system.resolveIncomingMediaPath
import org.fossify.gallery.next.ui.AppUnlockPage
import org.fossify.gallery.next.ui.LibraryUnlockPage
import org.fossify.gallery.next.ui.NextTheme
import org.fossify.gallery.next.ui.editor.ImageEditorScreen
import org.fossify.gallery.next.ui.editor.VideoEditRejectedScreen
import org.fossify.gallery.next.userdata.peekAppSettings
import java.io.File

/**
 * Image editor as its own window. Idle back is not intercepted, so the system
 * plays predictive back. A save in progress swallows the gesture inside the screen.
 */
class EditorActivity : FragmentActivity() {
    private val securityViewModel: SecurityViewModel by viewModels()
    private var runtimeHeld = false
    private lateinit var runtime: GalleryRuntime
    private lateinit var biometric: BiometricAuthenticator

    override fun attachBaseContext(newBase: Context) {
        val settings = peekAppSettings(File(newBase.filesDir, "userdata"))
        super.attachBaseContext(newBase.wrapAppLanguage(settings))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installHierarchicalTransitions()
        galleryEdgeToEdge()
        val path = resolveEditorPath(intent)
        if (path.isNullOrBlank()) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        val output = outputExtra(intent)
        val external = intent.getBooleanExtra(EXTRA_EXTERNAL, false) ||
            classifySystemIntent(intent.action) == SystemIntentKind.Edit ||
            classifySystemIntent(intent.action) == SystemIntentKind.Crop
        runtime = GalleryRuntime.acquire(this)
        runtimeHeld = true
        biometric = BiometricAuthenticator(this)
        setContent {
            val lockState by runtime.lockStore.locks.collectAsState()
            val unlockGen by securityViewModel.generation.collectAsState()
            val now = System.currentTimeMillis()
            val appBlocked = accessBlocked(
                lockState.lockOf(LockKind.App),
                unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.App, now),
            )
            val hiddenBlocked = !appBlocked &&
                runtime.folderUserStore.isHidden(path) &&
                accessBlocked(
                    lockState.lockOf(LockKind.Hidden),
                    unlockGen >= 0 && securityViewModel.isUnlocked(LockKind.Hidden, now),
                )
            NextTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        appBlocked -> AppUnlockPage(
                            config = lockState.lockOf(LockKind.App),
                            allowCancel = true,
                            onCancel = { finishCanceled() },
                            onUnlocked = {
                                securityViewModel.grant(LockKind.App, System.currentTimeMillis())
                            },
                            onRequestBiometric = ::requestBiometric,
                            onCancelBiometric = { biometric.cancel() },
                        )
                        hiddenBlocked -> LibraryUnlockPage(
                            kind = LockKind.Hidden,
                            config = lockState.lockOf(LockKind.Hidden),
                            allowCancel = true,
                            onCancel = { finishCanceled() },
                            onUnlocked = {
                                securityViewModel.grant(LockKind.Hidden, System.currentTimeMillis())
                            },
                            onRequestBiometric = ::requestBiometric,
                            onCancelBiometric = { biometric.cancel() },
                        )
                        isVideoEditTarget(intent.type, path) ->
                            VideoEditRejectedScreen(onClose = { finishCanceled() })
                        else -> ImageEditorScreen(
                            path = path,
                            outputUri = output,
                            onClose = { finishCanceled() },
                            onSaved = { uri -> finishSaved(uri, external) },
                        )
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (runtimeHeld) {
            runtimeHeld = false
            GalleryRuntime.release()
        }
        super.onDestroy()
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

    override fun onResume() {
        super.onResume()
        keepPredictiveClose()
    }

    private fun finishCanceled() {
        setResult(RESULT_CANCELED)
        finish()
    }

    private fun finishSaved(resultUri: Uri?, external: Boolean) {
        if (!external) {
            setResult(RESULT_OK)
            finish()
            return
        }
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
        finish()
    }

    private fun resolveEditorPath(intent: Intent): String? {
        val extra = intent.getStringExtra(EXTRA_PATH)
        if (!extra.isNullOrBlank()) return extra
        val uris = ArrayList<Uri?>()
        uris.add(intent.data)
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        }
        streamExtra(intent)?.let { uris.add(it) }
        val pathExtra = intent.getStringExtra("path") ?: intent.getStringExtra("file_path")
        return resolveIncomingMediaPath(
            resolver = contentResolver,
            fileProviderAuthority = "$packageName.fileprovider",
            candidates = uris,
            extraPath = pathExtra,
        )
    }

    private fun outputExtra(intent: Intent): Uri? {
        val stored = intent.getStringExtra(EXTRA_OUTPUT)
        if (!stored.isNullOrBlank()) return Uri.parse(stored)
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT)
        }
    }

    private fun streamExtra(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }

    companion object {
        const val EXTRA_PATH = "editor_path"
        const val EXTRA_OUTPUT = "editor_output"
        private const val EXTRA_EXTERNAL = "editor_external"

        fun intent(
            context: Context,
            path: String,
            mime: String?,
            outputUri: Uri? = null,
            external: Boolean = false,
        ): Intent = Intent(context, EditorActivity::class.java).apply {
            putExtra(EXTRA_PATH, path)
            putExtra(EXTRA_EXTERNAL, external)
            if (mime != null) type = mime
            if (outputUri != null) putExtra(EXTRA_OUTPUT, outputUri.toString())
        }
    }
}
