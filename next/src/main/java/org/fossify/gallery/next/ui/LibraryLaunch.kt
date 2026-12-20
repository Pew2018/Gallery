package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ResolvedFavorites

internal val EmptyBrowse = ContentBrowseResult(flatItems = emptyList(), groups = emptyList())

internal val EmptyResolvedFavorites = ResolvedFavorites(
    files = emptyList(),
    unavailableFiles = emptyList(),
    folders = emptyList(),
    unavailableFolders = emptyList(),
)

/**
 * Album / favorite / photo-config derives walk the whole library.
 * A folder and the config editor do not draw those pages, so doing the work
 * in their first frame freezes the activity underneath (in-app launches have
 * no starting window; the previous window stays up until this one draws).
 * Search lists folders. The standalone host waits one frame before this
 * composition, so that open transition has already started.
 */
internal fun libraryDerivesAlbums(mode: LibraryMode, surface: SystemSurface): Boolean =
    mode is LibraryMode.Tabs ||
        mode is LibraryMode.Search ||
        surface == SystemSurface.WidgetConfigure

internal fun libraryDerivesFavorites(mode: LibraryMode): Boolean =
    mode is LibraryMode.Tabs || mode is LibraryMode.Search

internal fun libraryDerivesPhotoConfigs(mode: LibraryMode): Boolean =
    mode is LibraryMode.Tabs || mode is LibraryMode.PhotoConfigs

/**
 * Content grids sort, group, and filter off the main thread on every host.
 * The previous rows stay on screen until the new order is ready.
 * Search lists albums already in memory and does not scan media.
 * [mode] stays in the signature so launch tests can pin each activity kind.
 */
internal fun libraryDefersBrowse(
    @Suppress("UNUSED_PARAMETER") mode: LibraryMode,
    destination: GalleryDestination,
): Boolean = destination.supportsLocalNameSearch()
