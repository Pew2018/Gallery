package org.fossify.gallery.next.browse

import org.fossify.gallery.next.files.inPlaceEditRefused
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind

/** One album as the summary needs it: a path, a title and the weight of its contents. */
data class SelectionFolder(val path: String, val sizeBytes: Long)

/**
 * Counts a mixed selection. The page hands in whatever it has: media resolved from the
 * snapshot and albums from the album list. Ids that fit neither bucket are ignored, which
 * is the desired behaviour after a delete: the summary drops with the item.
 *
 * Pure and JVM-tested — this is the number the top bar shows, so it must not depend on
 * Compose or on the index being loaded.
 */
fun summarizeSelection(
    ids: Set<String>,
    media: Map<String, MediaItem>,
    folders: Map<String, SelectionFolder>,
): SelectionSummary {
    if (ids.isEmpty()) return SelectionSummary()
    var images = 0
    var videos = 0
    var folderCount = 0
    var unsupported = 0
    var bytes = 0L
    for (id in ids) {
        val item = media[id]
        if (item != null) {
            when (item.kind) {
                MediaKind.Video -> videos++
                MediaKind.Svg -> images++
                else -> images++
            }
            if (item.kind != MediaKind.Video && inPlaceEditRefused(item.id, item.kind)) unsupported++
            bytes += item.sizeBytes.coerceAtLeast(0L)
            continue
        }
        val folder = folders[id]
        if (folder != null) {
            folderCount++
            bytes += folder.sizeBytes.coerceAtLeast(0L)
        }
    }
    return SelectionSummary(
        images = images,
        videos = videos,
        folders = folderCount,
        totalBytes = bytes,
        unsupportedStills = unsupported,
    )
}

/** True when every selected id is a favourite; drives the filled heart in the top bar. */
fun allSelectedFavorite(ids: Set<String>, favoriteIds: Set<String>): Boolean =
    ids.isNotEmpty() && ids.all { it in favoriteIds }
