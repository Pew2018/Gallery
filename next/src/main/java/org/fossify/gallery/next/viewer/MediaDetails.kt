package org.fossify.gallery.next.viewer

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind

data class MediaDetails(
    val displayName: String,
    val path: String,
    val sizeBytes: Long,
    val width: Int?,
    val height: Int?,
    val modifiedAt: Long,
    val takenAt: Long?,
    val camera: String?,
    val exposure: String?,
    val aperture: String?,
    val iso: String?,
    val focalLength: String?,
    val durationMs: Long?,
    val artist: String?,
    val album: String?,
    val latitude: Double?,
    val longitude: Double?,
    val readError: Boolean = false,
)

fun loadMediaDetails(context: Context, item: MediaItem): MediaDetails {
    return try {
        when (item.kind) {
            MediaKind.Video -> loadVideoDetails(context, item)
            else -> loadImageDetails(item)
        }
    } catch (_: Exception) {
        MediaDetails(
            displayName = item.displayName,
            path = item.id,
            sizeBytes = item.sizeBytes,
            width = null,
            height = null,
            modifiedAt = item.modifiedAt,
            takenAt = item.takenAt,
            camera = null,
            exposure = null,
            aperture = null,
            iso = null,
            focalLength = null,
            durationMs = item.durationMs,
            artist = null,
            album = null,
            latitude = null,
            longitude = null,
            readError = true,
        )
    }
}

private fun loadImageDetails(item: MediaItem): MediaDetails {
    val file = File(item.id)
    var width: Int? = null
    var height: Int? = null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(item.id, bounds)
    if (bounds.outWidth > 0) width = bounds.outWidth
    if (bounds.outHeight > 0) height = bounds.outHeight

    var camera: String? = null
    var exposure: String? = null
    var aperture: String? = null
    var iso: String? = null
    var focal: String? = null
    var taken = item.takenAt
    var lat: Double? = null
    var lon: Double? = null
    if (file.isFile) {
        val exif = ExifInterface(file)
        camera = listOfNotNull(
            exif.getAttribute(ExifInterface.TAG_MAKE),
            exif.getAttribute(ExifInterface.TAG_MODEL),
        ).joinToString(" ").ifBlank { null }
        exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
        aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)
        iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
        focal = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
        val datetime = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
            ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
        // Keep snapshot takenAt if present; datetime string left as-is in camera fields only.
        @Suppress("UNUSED_VARIABLE")
        val ignored = datetime
        val latLong = FloatArray(2)
        if (exif.getLatLong(latLong)) {
            lat = latLong[0].toDouble()
            lon = latLong[1].toDouble()
        }
    }
    return MediaDetails(
        displayName = item.displayName,
        path = item.id,
        sizeBytes = item.sizeBytes,
        width = width,
        height = height,
        modifiedAt = item.modifiedAt,
        takenAt = taken,
        camera = camera,
        exposure = exposure,
        aperture = aperture,
        iso = iso,
        focalLength = focal,
        durationMs = item.durationMs,
        artist = null,
        album = null,
        latitude = lat,
        longitude = lon,
    )
}

private fun loadVideoDetails(context: Context, item: MediaItem): MediaDetails {
    val retriever = MediaMetadataRetriever()
    return try {
        if (item.mediaStoreId != null) {
            retriever.setDataSource(
                context,
                Uri.withAppendedPath(
                    android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    item.mediaStoreId.toString(),
                ),
            )
        } else {
            retriever.setDataSource(item.id)
        }
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?: item.durationMs
        val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
        MediaDetails(
            displayName = item.displayName,
            path = item.id,
            sizeBytes = item.sizeBytes,
            width = width,
            height = height,
            modifiedAt = item.modifiedAt,
            takenAt = item.takenAt,
            camera = null,
            exposure = null,
            aperture = null,
            iso = null,
            focalLength = null,
            durationMs = duration,
            artist = artist,
            album = album,
            latitude = null,
            longitude = null,
        )
    } finally {
        retriever.release()
    }
}
