package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import org.fossify.gallery.next.ui.LibraryMode

/**
 * Create or edit one photo config. A null id creates a config.
 * Cancel finishes back to the caller. A successful save returns the saved config.
 */
class PhotoConfigEditorActivity : StandaloneLibraryActivity() {
    internal override fun libraryMode(): LibraryMode =
        LibraryMode.PhotoConfigEditor(intent.getStringExtra(PhotoConfigActivityResult.EXTRA_ID))

    companion object {
        fun intent(context: Context, id: String?): Intent =
            Intent(context, PhotoConfigEditorActivity::class.java).apply {
                if (!id.isNullOrBlank()) putExtra(PhotoConfigActivityResult.EXTRA_ID, id)
            }
    }
}
