package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.FAVORITES_CONTENT_KEY
import org.fossify.gallery.next.browse.SEARCH_CONTENT_KEY
import org.fossify.gallery.next.browse.photoConfigContentKey
import org.fossify.gallery.next.security.LockKind

sealed class GalleryDestination {
    data object Albums : GalleryDestination()
    data class Folder(val path: String, val name: String) : GalleryDestination()
    data object AllContent : GalleryDestination()
    data object Favorites : GalleryDestination()
    data object Photos : GalleryDestination()
    data class PhotoConfigView(val id: String, val name: String) : GalleryDestination()
    data class PhotoConfigEdit(val id: String?) : GalleryDestination()
    data object Search : GalleryDestination()

    val contentKey: String?
        get() = when (this) {
            Albums, Photos, is PhotoConfigEdit -> null
            is Folder -> path
            AllContent -> ALL_CONTENT_KEY
            Favorites -> FAVORITES_CONTENT_KEY
            Search -> SEARCH_CONTENT_KEY
            is PhotoConfigView -> photoConfigContentKey(id)
        }
}

/** Lock that gates this destination. Albums, folders, all, and search stay open. */
fun GalleryDestination.protectingLock(): LockKind? = when (this) {
    GalleryDestination.Favorites -> LockKind.Favorites
    GalleryDestination.Photos,
    is GalleryDestination.PhotoConfigView,
    is GalleryDestination.PhotoConfigEdit,
    -> LockKind.PhotoConfigs
    GalleryDestination.Albums,
    is GalleryDestination.Folder,
    GalleryDestination.AllContent,
    GalleryDestination.Search,
    -> null
}

/**
 * File-name filter that stays on this page.
 * The search activity looks up folders instead, so it is not included.
 */
fun GalleryDestination.supportsLocalNameSearch(): Boolean = when (this) {
    GalleryDestination.Favorites,
    GalleryDestination.AllContent,
    is GalleryDestination.Folder,
    is GalleryDestination.PhotoConfigView,
    -> true
    else -> false
}
