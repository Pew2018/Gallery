package org.fossify.gallery.next.browse

import org.fossify.gallery.next.index.MediaItem

/** Preference / navigation key for search results. Synthetic: not a filesystem path. */
const val SEARCH_CONTENT_KEY = "__search__"

/**
 * Case-insensitive substring match on [MediaItem.displayName].
 *
 * Blank queries match nothing. Order follows [items], which must be the current snapshot
 * (or the visible subset of it). This function does not store results.
 */
fun searchMedia(items: List<MediaItem>, query: String): List<MediaItem> {
    val needle = query.trim()
    if (needle.isEmpty()) return emptyList()
    return items.filter { it.displayName.contains(needle, ignoreCase = true) }
}
