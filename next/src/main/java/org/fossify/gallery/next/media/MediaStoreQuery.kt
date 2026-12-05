package org.fossify.gallery.next.media

/** One MediaStore row before path normalization and kind mapping. */
data class MediaStoreRow(
    val absolutePath: String,
    val displayName: String,
    val mime: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val takenAt: Long?,
    val durationMs: Long?,
    val mediaStoreId: Long,
)

/** Injectable query surface so JVM tests never touch ContentResolver. */
interface MediaStoreQuery {
    fun queryImages(): List<MediaStoreRow>
    fun queryVideos(): List<MediaStoreRow>
}

class FakeMediaStoreQuery(
    private val images: List<MediaStoreRow> = emptyList(),
    private val videos: List<MediaStoreRow> = emptyList(),
) : MediaStoreQuery {
    override fun queryImages(): List<MediaStoreRow> = images
    override fun queryVideos(): List<MediaStoreRow> = videos
}
