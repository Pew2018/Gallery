package org.fossify.gallery.next.ui

import org.fossify.gallery.next.userdata.PhotoConfig

/** Primary bottom-nav tabs; switching among them clears nested history. */
fun GalleryDestination.isPrimaryTab(): Boolean = when (this) {
    GalleryDestination.Albums,
    GalleryDestination.AllContent,
    GalleryDestination.Favorites,
    GalleryDestination.Photos,
    -> true
    else -> false
}

/**
 * Where the Photos bottom-bar slot should go.
 *
 * - Already inside a config → config list (switch / manage).
 * - Otherwise open [lastOpened] when it still exists.
 * - No remembered config → config list.
 *
 * Opening a config always keeps [GalleryDestination.Photos] under it so up/back
 * returns to the list.
 */
fun photosTabNavigation(
    current: GalleryDestination,
    lastOpened: PhotoConfig?,
): Pair<GalleryDestination, List<GalleryDestination>> {
    if (current is GalleryDestination.PhotoConfigView ||
        current is GalleryDestination.PhotoConfigEdit ||
        current is GalleryDestination.Photos
    ) {
        return GalleryDestination.Photos to emptyList()
    }
    if (lastOpened != null) {
        return GalleryDestination.PhotoConfigView(lastOpened.id, lastOpened.name) to
            listOf(GalleryDestination.Photos)
    }
    return GalleryDestination.Photos to emptyList()
}

/**
 * Fallback parent when [history] is empty.
 * Null means the activity should finish (system predictive exit).
 * Primary bottom-nav roots are siblings — back must not hop to Albums.
 */
fun GalleryDestination.fallbackParent(): GalleryDestination? = when (this) {
    GalleryDestination.Albums,
    GalleryDestination.AllContent,
    GalleryDestination.Favorites,
    GalleryDestination.Photos,
    -> null
    GalleryDestination.Search,
    is GalleryDestination.Folder,
    -> GalleryDestination.Albums
    is GalleryDestination.PhotoConfigView -> GalleryDestination.Photos
    is GalleryDestination.PhotoConfigEdit -> GalleryDestination.Photos
}

/**
 * Where system / toolbar up should go.
 * Returns null when the activity should finish.
 */
fun resolveNavigateUp(
    current: GalleryDestination,
    history: List<GalleryDestination>,
): Pair<GalleryDestination, List<GalleryDestination>>? {
    if (history.isNotEmpty()) {
        return history.last() to history.dropLast(1)
    }
    val parent = current.fallbackParent() ?: return null
    return parent to emptyList()
}

/**
 * History after navigating from [from] to [to].
 * Primary tabs reset the stack. Search and other nested destinations push [from].
 */
fun historyAfterNavigate(
    from: GalleryDestination,
    to: GalleryDestination,
    history: List<GalleryDestination>,
): List<GalleryDestination> = when {
    to.isPrimaryTab() -> emptyList()
    else -> history + from
}

/** True when back should leave the current destination (not finish the activity). */
fun canNavigateUp(
    current: GalleryDestination,
    history: List<GalleryDestination>,
): Boolean = resolveNavigateUp(current, history) != null
