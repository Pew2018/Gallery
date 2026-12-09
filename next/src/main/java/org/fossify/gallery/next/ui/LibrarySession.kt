package org.fossify.gallery.next.ui

import org.fossify.gallery.next.userdata.ContentViewPrefs

/**
 * Process-lifetime UI the stopped home activity loses when the system destroys
 * it. A new process starts empty, so a cold launch still opens at the top.
 * Same-process recreation (returning from a folder after the home window was
 * reclaimed) paints the same tab, scroll, and grid prefs on the first frame.
 */
internal object LibrarySession {
    var tabsDestination: GalleryDestination? = null
    var tabsHistory: List<GalleryDestination> = emptyList()
    var tabsHost: GalleryDestination? = null

    private val contentPrefs = HashMap<String, ContentViewPrefs>()
    private val listPlaces = HashMap<String, Pair<Int, Int>>()
    private val gridPlaces = HashMap<String, Pair<Int, Int>>()
    private val nameQueries = HashMap<String, String>()

    fun contentPrefs(key: String): ContentViewPrefs? = contentPrefs[key]

    fun saveContentPrefs(key: String, value: ContentViewPrefs) {
        contentPrefs[key] = value
    }

    fun listPlace(key: String): Pair<Int, Int>? = listPlaces[key]

    fun saveListPlace(key: String, index: Int, offset: Int) {
        listPlaces[key] = index to offset
    }

    fun gridPlace(key: String): Pair<Int, Int>? = gridPlaces[key]

    fun saveGridPlace(key: String, index: Int, offset: Int) {
        gridPlaces[key] = index to offset
    }

    /** File-name filters keyed by content page. Empty after process death. */
    fun nameQueries(): Map<String, String> = HashMap(nameQueries)

    fun nameQuery(key: String): String = nameQueries[key].orEmpty()

    fun setNameQuery(key: String, value: String) {
        if (value.isEmpty()) nameQueries.remove(key) else nameQueries[key] = value
    }
}
