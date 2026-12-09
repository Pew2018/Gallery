package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import org.fossify.gallery.next.ui.LibraryMode

/**
 * Search as its own window. The query, the viewer, and a selection stay here.
 * Back finishes and reveals the tab that opened the search.
 */
class SearchActivity : StandaloneLibraryActivity() {
    internal override fun libraryMode(): LibraryMode = LibraryMode.Search

    companion object {
        fun intent(context: Context): Intent = Intent(context, SearchActivity::class.java)
    }
}
