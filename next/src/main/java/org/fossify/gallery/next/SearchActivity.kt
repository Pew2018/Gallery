package org.fossify.gallery.next

import android.content.Context
import android.content.Intent
import org.fossify.gallery.next.ui.LibraryMode

/**
 * Global album and file search as its own window.
 * Back finishes this window and reveals the tab that opened it, or the folder window
 * that was opened on top of it.
 * Opening a folder pushes that window on top of this one and leaves this one alive, so
 * closing the folder returns to the results the user was looking at (and the query and
 * scroll position survive with them). Finishing here would drop both.
 */
class SearchActivity : StandaloneLibraryActivity() {
    internal override fun libraryMode(): LibraryMode = LibraryMode.Search

    companion object {
        fun intent(context: Context): Intent = Intent(context, SearchActivity::class.java)
    }
}
