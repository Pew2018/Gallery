package org.fossify.gallery.next.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentGroupGranularity
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.encodeContentShortcuts
import org.fossify.gallery.next.userdata.decodeFolderKey
import org.fossify.gallery.next.userdata.encodeFolderKey
import org.fossify.gallery.next.userdata.toContentViewPrefs

private val CONTENT_VIEW_SUFFIXES = listOf(
    "_sort_desc",
    "_show_count",
    "_show_name",
    "_shortcuts",
    "_cols_p",
    "_cols_l",
    "_layout",
    "_filter",
    "_group",
    "_sort",
    "_seed",
)

suspend fun DataStore<Preferences>.exportContentSortLocations(): List<ContentSortLocation> {
    val prefs = data.first()
    val prefixes = linkedSetOf<String>()
    for (key in prefs.asMap().keys) {
        val suffix = CONTENT_VIEW_SUFFIXES.firstOrNull { key.name.endsWith(it) } ?: continue
        prefixes += key.name.removeSuffix(suffix)
    }
    return prefixes.map { encoded ->
        val view = prefs.toContentViewPrefs(encoded)
        ContentSortLocation(
            key = decodeFolderKey(encoded),
            sort = view.sort.name,
            sortDescending = contentSortDescendingOrDefault(view.sort, view.sortDescending),
            group = view.groupGranularity.name,
            showCount = view.showCount,
            layout = view.layout.name,
            columnsPortrait = view.columnsPortrait,
            columnsLandscape = view.columnsLandscape,
            showFileName = view.showFileName,
            filter = view.filterKinds.sortedBy { it.ordinal }.map { it.name },
            shortcuts = view.shortcuts.map { it.name },
            randomSeed = view.randomSeed,
        )
    }.sortedBy { it.key }
}

suspend fun DataStore<Preferences>.importContentSortLocations(transfer: ContentSortTransfer) {
    if (!transfer.includesView) {
        importSortOnly(transfer.locations)
        return
    }
    edit { prefs ->
        prefs.clear()
        for (loc in transfer.locations) {
            val sort = contentSortModeOrThrow(loc.sort)
            val prefix = encodeFolderKey(loc.key)
            prefs[stringPreferencesKey("${prefix}_sort")] = sort.name
            prefs[booleanPreferencesKey("${prefix}_sort_desc")] =
                contentSortDescendingOrDefault(sort, loc.sortDescending)
            prefs[longPreferencesKey("${prefix}_seed")] = loc.randomSeed ?: 0L
            prefs[stringPreferencesKey("${prefix}_group")] =
                (loc.group ?: ContentGroupGranularity.None.name)
            prefs[booleanPreferencesKey("${prefix}_show_count")] = loc.showCount ?: true
            prefs[stringPreferencesKey("${prefix}_layout")] = loc.layout ?: AlbumLayout.Grid.name
            prefs[intPreferencesKey("${prefix}_cols_p")] = loc.columnsPortrait ?: 3
            prefs[intPreferencesKey("${prefix}_cols_l")] = loc.columnsLandscape ?: 5
            prefs[booleanPreferencesKey("${prefix}_show_name")] = loc.showFileName ?: false
            prefs[stringPreferencesKey("${prefix}_filter")] =
                (loc.filter ?: emptyList()).joinToString(",")
            val shortcuts = (loc.shortcuts ?: emptyList()).map { ContentShortcutAction.valueOf(it) }
            prefs[stringPreferencesKey("${prefix}_shortcuts")] = encodeContentShortcuts(shortcuts)
        }
    }
}

private suspend fun DataStore<Preferences>.importSortOnly(locations: List<ContentSortLocation>) {
    edit { prefs ->
        val toRemove = prefs.asMap().keys.filter { key ->
            val name = key.name
            name.endsWith("_sort") || name.endsWith("_sort_desc")
        }
        toRemove.forEach { prefs.remove(it) }
        for (loc in locations) {
            val sort = contentSortModeOrThrow(loc.sort)
            val prefix = encodeFolderKey(loc.key)
            prefs[stringPreferencesKey("${prefix}_sort")] = sort.name
            prefs[booleanPreferencesKey("${prefix}_sort_desc")] =
                contentSortDescendingOrDefault(sort, loc.sortDescending)
        }
    }
}
