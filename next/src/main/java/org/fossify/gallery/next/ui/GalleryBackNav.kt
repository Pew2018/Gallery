package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.userdata.PhotoConfig

/** Primary bottom-nav tabs; switching among them clears nested history. Search is not one of them. */
fun GalleryDestination.isPrimaryTab(): Boolean = when (this) {
    GalleryDestination.Albums,
    GalleryDestination.AllContent,
    GalleryDestination.Favorites,
    GalleryDestination.Photos,
    -> true
    else -> false
}

/** Bottom-bar slot for a primary tab. Nested pages are not slots. */
fun GalleryDestination.primarySlot(): HomeNavSlot? = when (this) {
    GalleryDestination.Albums -> HomeNavSlot.Albums
    GalleryDestination.AllContent -> HomeNavSlot.All
    GalleryDestination.Favorites -> HomeNavSlot.Favorites
    GalleryDestination.Photos -> HomeNavSlot.Photos
    else -> null
}

fun destinationForSlot(slot: HomeNavSlot): GalleryDestination = when (slot) {
    HomeNavSlot.Albums -> GalleryDestination.Albums
    HomeNavSlot.All -> GalleryDestination.AllContent
    HomeNavSlot.Favorites -> GalleryDestination.Favorites
    HomeNavSlot.Photos -> GalleryDestination.Photos
}

/**
 * Visually leftmost bottom-bar item: the first saved slot, left to right.
 * Default order puts Albums there. Search stays pinned on the right and is never this item.
 */
fun leftmostTab(navSlots: List<HomeNavSlot> = DEFAULT_NAV_SLOTS): GalleryDestination {
    val slots = navSlots.ifEmpty { DEFAULT_NAV_SLOTS }
    return destinationForSlot(slots.first())
}

fun GalleryDestination.isLeftmostTab(navSlots: List<HomeNavSlot> = DEFAULT_NAV_SLOTS): Boolean {
    val slot = primarySlot() ?: return false
    return slot == leftmostTab(navSlots).primarySlot()
}

/**
 * Where the Photos bottom-bar slot should go.
 *
 * - Already viewing the remembered config (or editing) → config list to switch.
 * - Otherwise open [lastOpened] when it still exists — including when the current
 *   page is already the config list. Back leaves you on the list to pick another
 *   row; tapping Photos again must restore, not stay on the list.
 * - No remembered config → config list.
 *
 * Opening a config always keeps [GalleryDestination.Photos] under it so up/back
 * returns to the list.
 */
fun photosTabNavigation(
    current: GalleryDestination,
    lastOpened: PhotoConfig?,
): Pair<GalleryDestination, List<GalleryDestination>> {
    val viewingRemembered = current is GalleryDestination.PhotoConfigView &&
        lastOpened != null &&
        current.id == lastOpened.id
    if (viewingRemembered || current is GalleryDestination.PhotoConfigEdit) {
        return GalleryDestination.Photos to emptyList()
    }
    if (lastOpened != null) {
        return GalleryDestination.PhotoConfigView(lastOpened.id, lastOpened.name) to
            listOf(GalleryDestination.Photos)
    }
    return GalleryDestination.Photos to emptyList()
}

/**
 * Where system back and the toolbar up arrow should go.
 * Returns null only on the leftmost bottom-bar item: the activity should finish
 * and the platform plays the predictive back-to-home animation.
 *
 * Nested pages pop [history] first (viewer is outside this stack: it closes,
 * then the grid returns to the tab that opened it, search and settings return
 * to the page that opened them, photo config returns to the photo list).
 * When that history is empty, [hostTab] is the bottom-bar item that opened the
 * branch — a folder must not assume Albums.
 *
 * Already on a bottom-bar item: a non-leftmost item moves to [leftmostTab];
 * the leftmost item returns null.
 */
fun resolveNavigateUp(
    current: GalleryDestination,
    history: List<GalleryDestination>,
    navSlots: List<HomeNavSlot> = DEFAULT_NAV_SLOTS,
    hostTab: GalleryDestination? = null,
): Pair<GalleryDestination, List<GalleryDestination>>? {
    if (history.isNotEmpty()) {
        return history.last() to history.dropLast(1)
    }
    if (current.isPrimaryTab()) {
        if (current.isLeftmostTab(navSlots)) return null
        val home = leftmostTab(navSlots)
        if (home == current) return null
        return home to emptyList()
    }
    val parent = when (current) {
        is GalleryDestination.PhotoConfigView,
        is GalleryDestination.PhotoConfigEdit,
        -> GalleryDestination.Photos
        GalleryDestination.Search,
        is GalleryDestination.Folder,
        -> hostTab?.takeIf { it.isPrimaryTab() } ?: leftmostTab(navSlots)
        else -> null
    } ?: return null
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

/**
 * True when back should stay in the app.
 * False only on the leftmost bottom-bar item, so the system back gesture can
 * play the predictive return to the home screen.
 */
fun canNavigateUp(
    current: GalleryDestination,
    history: List<GalleryDestination>,
    navSlots: List<HomeNavSlot> = DEFAULT_NAV_SLOTS,
    hostTab: GalleryDestination? = null,
): Boolean = resolveNavigateUp(current, history, navSlots, hostTab) != null
