package org.fossify.gallery.next.ui

import androidx.compose.runtime.saveable.Saver
import org.fossify.gallery.next.browse.SelectionScope
import org.fossify.gallery.next.browse.SelectionState

/**
 * Keeps the selection across rotation and process death.
 *
 * Only the scope, the anchor and the ids are saved — that is the whole model. The page that
 * restores it re-derives counts from the snapshot, so a JSON blob per item would be waste.
 */
val SelectionStateSaver: Saver<SelectionState, List<String>> = Saver(
    save = { state ->
        listOf(state.scope.name, state.anchor.orEmpty()) + state.ids
    },
    restore = { saved ->
        val scope = saved.getOrNull(0)
            ?.let { name -> runCatching { SelectionScope.valueOf(name) }.getOrNull() }
            ?: SelectionScope.Media
        val anchor = saved.getOrNull(1)?.takeIf { it.isNotEmpty() }
        SelectionState(
            scope = scope,
            ids = saved.drop(2).toSet(),
            anchor = anchor,
        )
    },
)

/**
 * Which selection a destination owns. The album list selects folders; every media page
 * (folder, all content, favourites, photos, search) selects files. Going between the two
 * clears the selection instead of mixing paths that mean different things.
 */
fun selectionScopeFor(destination: GalleryDestination): SelectionScope = when (destination) {
    GalleryDestination.Albums -> SelectionScope.Folder
    GalleryDestination.AllContent,
    GalleryDestination.Favorites,
    is GalleryDestination.Folder,
    is GalleryDestination.PhotoConfigView,
    GalleryDestination.Search,
    -> SelectionScope.Media
    GalleryDestination.Photos,
    is GalleryDestination.PhotoConfigEdit,
    -> SelectionScope.Media
}
