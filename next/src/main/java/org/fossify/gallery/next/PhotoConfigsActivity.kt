package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import org.fossify.gallery.next.ui.LibraryMode

/**
 * The photo-config list. Choosing a config, or a save forwarded from the editor,
 * returns that config and finishes. Back finishes with no result and reveals the grid.
 */
class PhotoConfigsActivity : StandaloneLibraryActivity() {
    internal override fun libraryMode(): LibraryMode = LibraryMode.PhotoConfigs

    companion object {
        fun intent(context: Context): Intent = Intent(context, PhotoConfigsActivity::class.java)
    }
}
