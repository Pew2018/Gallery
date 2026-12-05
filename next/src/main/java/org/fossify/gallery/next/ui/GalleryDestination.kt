package org.fossify.gallery.next.ui

import org.fossify.gallery.next.browse.ALL_CONTENT_KEY

sealed class GalleryDestination {
    data object Albums : GalleryDestination()
    data class Folder(val path: String, val name: String) : GalleryDestination()
    data object AllContent : GalleryDestination()

    val contentKey: String?
        get() = when (this) {
            Albums -> null
            is Folder -> path
            AllContent -> ALL_CONTENT_KEY
        }
}
