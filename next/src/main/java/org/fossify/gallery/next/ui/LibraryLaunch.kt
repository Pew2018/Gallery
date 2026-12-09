package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ResolvedFavorites
import org.fossify.gallery.next.browse.itemsForDestination
import org.fossify.gallery.next.browse.searchMedia
import org.fossify.gallery.next.index.MediaItem

internal val EmptyBrowse = ContentBrowseResult(flatItems = emptyList(), groups = emptyList())

internal val EmptyResolvedFavorites = ResolvedFavorites(
    files = emptyList(),
    unavailableFiles = emptyList(),
    folders = emptyList(),
    unavailableFolders = emptyList(),
)

/**
 * Album / favorite / photo-config derives walk the whole library.
 * Folder, search, and the config editor do not draw those pages, so doing the
 * work in their first frame freezes the activity underneath (in-app launches
 * have no starting window; the previous window stays up until this one draws).
 */
internal fun libraryDerivesAlbums(mode: LibraryMode, surface: SystemSurface): Boolean =
    mode is LibraryMode.Tabs || surface == SystemSurface.WidgetConfigure

internal fun libraryDerivesFavorites(mode: LibraryMode): Boolean = mode is LibraryMode.Tabs

internal fun libraryDerivesPhotoConfigs(mode: LibraryMode): Boolean =
    mode is LibraryMode.Tabs || mode is LibraryMode.PhotoConfigs

/**
 * A folder grid, and a search that actually has a query, sort on a background
 * dispatcher. The toolbar can draw first. A blank search matches nothing, so it
 * stays on the main thread and does not scan the library.
 */
internal fun libraryDefersBrowse(
    mode: LibraryMode,
    destination: GalleryDestination,
    query: String,
): Boolean {
    if (mode is LibraryMode.Tabs) return false
    return when (destination) {
        is GalleryDestination.Folder -> true
        GalleryDestination.Search -> query.isNotBlank()
        else -> false
    }
}

/** Blank queries match nothing and must not walk [items]. */
internal fun preparedSearchItems(
    items: List<MediaItem>,
    query: String,
    recycleRoot: String?,
    hiddenPaths: Set<String>,
): List<MediaItem> {
    if (query.isBlank()) return emptyList()
    return searchMedia(
        itemsForDestination(
            allItems = items,
            folderKey = ALL_CONTENT_KEY,
            recycleRoot = recycleRoot,
            hiddenPaths = hiddenPaths,
        ),
        query,
    )
}
