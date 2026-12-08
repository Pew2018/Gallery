package org.fossify.gallery.next.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.defaultContentSortDescending
import org.fossify.gallery.next.userdata.decodeFolderKey
import org.fossify.gallery.next.userdata.encodeFolderKey

suspend fun DataStore<Preferences>.exportContentSortLocations(): List<ContentSortLocation> {
    val prefs = data.first()
    val out = linkedMapOf<String, ContentSortLocation>()
    for ((key, value) in prefs.asMap()) {
        val name = key.name
        if (!name.endsWith("_sort") || value !is String) continue
        val prefix = name.removeSuffix("_sort")
        val sort = runCatching { ContentSortMode.valueOf(value) }.getOrNull() ?: continue
        val descending = prefs[booleanPreferencesKey("${prefix}_sort_desc")]
            ?: defaultContentSortDescending(sort)
        val folderKey = decodeFolderKey(prefix)
        out[folderKey] = ContentSortLocation(
            key = folderKey,
            sort = sort.name,
            sortDescending = if (sort == ContentSortMode.Random) false else descending,
        )
    }
    return out.values.sortedBy { it.key }
}

suspend fun DataStore<Preferences>.importContentSortLocations(locations: List<ContentSortLocation>) {
    edit { prefs ->
        // Remove existing sort keys so omitted locations do not linger as stale sorts.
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
