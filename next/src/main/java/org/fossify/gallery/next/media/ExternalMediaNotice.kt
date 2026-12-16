package org.fossify.gallery.next.media

/**
 * One coalesced MediaStore change. Item ids come from a concrete content URI.
 * A collection URI (or an unrecognised one) asks for a short recent-row query instead.
 */
data class ExternalMediaNotice(
    val imageIds: List<Long> = emptyList(),
    val videoIds: List<Long> = emptyList(),
    val imagesCollection: Boolean = false,
    val videosCollection: Boolean = false,
) {
    fun isEmpty(): Boolean =
        imageIds.isEmpty() && videoIds.isEmpty() && !imagesCollection && !videosCollection
}

private val IMAGE_ITEM = Regex("""/images/media/(\d+)/?$""")
private val VIDEO_ITEM = Regex("""/video/media/(\d+)/?$""")
private val IMAGE_COLLECTION = Regex("""/images/media/?$""")
private val VIDEO_COLLECTION = Regex("""/video/media/?$""")

/** Both collections. Used when the observer cannot name a single row. */
private val BOTH_COLLECTIONS = ExternalMediaNotice(
    imagesCollection = true,
    videosCollection = true,
)

/**
 * Parses a MediaStore notification URI string. [uri] may be null when the platform
 * omits it. Query strings are ignored. `external` and `external_primary` both match.
 */
fun parseMediaStoreNotice(uri: String?): ExternalMediaNotice {
    if (uri.isNullOrBlank()) return BOTH_COLLECTIONS
    val path = uri.substringBefore('?').trimEnd('/')
    IMAGE_ITEM.find(path)?.let { match ->
        val id = match.groupValues[1].toLongOrNull() ?: return BOTH_COLLECTIONS
        return ExternalMediaNotice(imageIds = listOf(id))
    }
    VIDEO_ITEM.find(path)?.let { match ->
        val id = match.groupValues[1].toLongOrNull() ?: return BOTH_COLLECTIONS
        return ExternalMediaNotice(videoIds = listOf(id))
    }
    if (IMAGE_COLLECTION.containsMatchIn(path)) {
        return ExternalMediaNotice(imagesCollection = true)
    }
    if (VIDEO_COLLECTION.containsMatchIn(path)) {
        return ExternalMediaNotice(videosCollection = true)
    }
    return BOTH_COLLECTIONS
}

/** Unions ids in first-seen order and ORs the collection flags. */
fun mergeNotices(notices: List<ExternalMediaNotice>): ExternalMediaNotice {
    if (notices.isEmpty()) return ExternalMediaNotice()
    if (notices.size == 1) return notices[0]
    val images = LinkedHashSet<Long>()
    val videos = LinkedHashSet<Long>()
    var imagesCollection = false
    var videosCollection = false
    for (notice in notices) {
        images.addAll(notice.imageIds)
        videos.addAll(notice.videoIds)
        imagesCollection = imagesCollection || notice.imagesCollection
        videosCollection = videosCollection || notice.videosCollection
    }
    return ExternalMediaNotice(
        imageIds = images.toList(),
        videoIds = videos.toList(),
        imagesCollection = imagesCollection,
        videosCollection = videosCollection,
    )
}
