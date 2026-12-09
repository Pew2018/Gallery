package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import org.fossify.gallery.next.ui.LibraryMode

/**
 * Folder-name search as its own window.
 * Back finishes and reveals the tab that opened it. Opening a folder finishes
 * this window after starting that folder, so the folder sits on the tab activity.
 */
class SearchActivity : StandaloneLibraryActivity() {
    internal override fun libraryMode(): LibraryMode = LibraryMode.Search

    companion object {
        fun intent(context: Context): Intent = Intent(context, SearchActivity::class.java)
    }
}
