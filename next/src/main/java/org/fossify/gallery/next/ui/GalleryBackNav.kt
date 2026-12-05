package org.fossify.gallery.next.ui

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
 * Primary tabs and Search reset the stack; nested destinations push [from].
 */
fun historyAfterNavigate(
    from: GalleryDestination,
    to: GalleryDestination,
    history: List<GalleryDestination>,
): List<GalleryDestination> = when {
    to.isPrimaryTab() || to == GalleryDestination.Search -> emptyList()
    else -> history + from
}

/** True when back should leave the current destination (not finish the activity). */
fun canNavigateUp(
    current: GalleryDestination,
    history: List<GalleryDestination>,
): Boolean = resolveNavigateUp(current, history) != null
