package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import org.fossify.gallery.next.system.folderDisplayName
import org.fossify.gallery.next.ui.LibraryMode

/**
 * One folder as its own window. The viewer and a selection still consume back.
 * Once those are gone, the system predictive-back animation reveals the tab activity.
 */
class FolderActivity : StandaloneLibraryActivity() {
    internal override fun libraryMode(): LibraryMode {
        val path = intent.getStringExtra(EXTRA_PATH).orEmpty()
        val name = intent.getStringExtra(EXTRA_NAME)?.takeIf { it.isNotBlank() }
            ?: folderDisplayName(path)
        return LibraryMode.Folder(path, name)
    }

    companion object {
        private const val EXTRA_PATH = "folder_path"
        private const val EXTRA_NAME = "folder_name"

        fun intent(context: Context, path: String, name: String): Intent =
            Intent(context, FolderActivity::class.java)
                .putExtra(EXTRA_PATH, path)
                .putExtra(EXTRA_NAME, name)
    }
}
