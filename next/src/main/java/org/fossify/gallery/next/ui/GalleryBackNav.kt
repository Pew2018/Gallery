package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.userdata.PhotoConfig

/**
 * Bottom-bar roots. Switching among them clears nested history.
 * The photos slot's root is the config being browsed ([GalleryDestination.PhotoConfigView]),
 * or the config list when nothing is saved.
 * The list opened from a grid, the editor, and search are separate activities.
 */
fun GalleryDestination.isPrimaryTab(): Boolean = when (this) {
    GalleryDestination.Albums,
    GalleryDestination.AllContent,
    GalleryDestination.Favorites,
    is GalleryDestination.PhotoConfigView,
    -> true
    else -> false
}

/**
 * Bottom-bar slot for a root page.
 * The config list shares the photos slot so the icon stays selected while choosing a config,
 * but it is not itself a root.
 */
fun GalleryDestination.primarySlot(): HomeNavSlot? = when (this) {
    GalleryDestination.Albums -> HomeNavSlot.Albums
    GalleryDestination.AllContent -> HomeNavSlot.All
    GalleryDestination.Favorites -> HomeNavSlot.Favorites
    GalleryDestination.Photos,
    is GalleryDestination.PhotoConfigView,
    -> HomeNavSlot.Photos
    else -> null
}

/**
 * Pages that sit side by side on the bottom bar.
 * The config list counts only when it is the empty photos root (nothing is underneath it).
 */
fun GalleryDestination.isBarSibling(history: List<GalleryDestination>): Boolean = when (this) {
    GalleryDestination.Photos -> history.isEmpty()
    else -> isPrimaryTab()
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

/**
 * Page shown on a cold start. The first saved slot, left to right.
 * Photos opens the same grid a tap on that slot would (last config, else the list).
 */
fun startupDestination(
    navSlots: List<HomeNavSlot>,
    photoConfigs: List<PhotoConfig> = emptyList(),
    lastOpenedPhotoConfigId: String? = null,
): GalleryDestination {
    val home = leftmostTab(navSlots)
    if (home != GalleryDestination.Photos) return home
    val last = photoConfigs.find { it.id == lastOpenedPhotoConfigId } ?: photoConfigs.firstOrNull()
    return photosTabNavigation(home, last).first
}

fun GalleryDestination.isLeftmostTab(navSlots: List<HomeNavSlot> = DEFAULT_NAV_SLOTS): Boolean {
    val slot = primarySlot() ?: return false
    return slot == leftmostTab(navSlots).primarySlot()
}

/**
 * Where the Photos bottom-bar slot should go.
 *
 * The slot opens the grid of [lastOpened] with nothing underneath it, so system
 * back moves to the leftmost tab the same way as Favorites or All. Choosing
 * another config opens the list activity from that grid.
 * No remembered config → the list, which is then the empty photos root.
 */
@Suppress("UNUSED_PARAMETER")
fun photosTabNavigation(
    current: GalleryDestination,
    lastOpened: PhotoConfig?,
): Pair<GalleryDestination, List<GalleryDestination>> {
    if (lastOpened != null) {
        return GalleryDestination.PhotoConfigView(lastOpened.id, lastOpened.name) to emptyList()
    }
    return GalleryDestination.Photos to emptyList()
}

/**
 * Where system back and the toolbar up arrow should go.
 * Returns null on the leftmost bottom-bar item: the activity should finish
 * and the platform plays the predictive back-to-home animation.
 * Search and the config editor also return null. They are their own activities,
 * so this stack must not consume their back gesture.
 *
 * Nested pages pop [history] first (the viewer is outside this stack).
 * When that history is empty, [hostTab] is the bottom-bar item that opened a
 * folder. A folder must not assume Albums.
 *
 * Already on a bottom-bar sibling: a non-leftmost item moves to [home];
 * the leftmost item returns null. [home] is the page that slot actually shows.
 * For the photos slot that is the browsed config ([startupDestination]), not the
 * config list. The list is the home only when nothing is saved.
 */
fun resolveNavigateUp(
    current: GalleryDestination,
    history: List<GalleryDestination>,
    navSlots: List<HomeNavSlot> = DEFAULT_NAV_SLOTS,
    hostTab: GalleryDestination? = null,
    home: GalleryDestination = leftmostTab(navSlots),
): Pair<GalleryDestination, List<GalleryDestination>>? {
    if (current == GalleryDestination.Search || current is GalleryDestination.PhotoConfigEdit) {
        return null
    }
    if (history.isNotEmpty()) {
        return history.last() to history.dropLast(1)
    }
    if (current.isBarSibling(history)) {
        if (current.isLeftmostTab(navSlots)) return null
        if (home == current) return null
        return home to emptyList()
    }
    val parent = when (current) {
        is GalleryDestination.Folder ->
            hostTab?.takeIf { it.isBarSibling(emptyList()) } ?: home
        else -> null
    } ?: return null
    return parent to emptyList()
}

/**
 * History after navigating from [from] to [to].
 * Primary tabs and the empty photos list reset the stack.
 * Search and the config editor are activities, so they are not pushed.
 * Other nested destinations push [from].
 */
fun historyAfterNavigate(
    from: GalleryDestination,
    to: GalleryDestination,
    history: List<GalleryDestination>,
): List<GalleryDestination> = when {
    to.isPrimaryTab() || to == GalleryDestination.Photos -> emptyList()
    to == GalleryDestination.Search || to is GalleryDestination.PhotoConfigEdit -> history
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
    home: GalleryDestination = leftmostTab(navSlots),
): Boolean = resolveNavigateUp(current, history, navSlots, hostTab, home) != null
