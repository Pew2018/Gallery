package org.fossify.gallery.next.media

/**
 * Small MediaStore lookups for rows that arrived while a full scan is running.
 * Kept off [MediaStoreQuery] so the full-library scan stays a separate path.
 */
interface MediaStoreChangeQuery {
    fun queryImagesByIds(ids: List<Long>): List<MediaStoreRow>
    fun queryVideosByIds(ids: List<Long>): List<MediaStoreRow>
    fun queryImagesAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow>
    fun queryVideosAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow>
}
