package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.ALL_CONTENT_KEY
import org.fossify.gallery.next.browse.FAVORITES_CONTENT_KEY
import org.fossify.gallery.next.browse.SEARCH_CONTENT_KEY
import org.fossify.gallery.next.browse.photoConfigContentKey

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
