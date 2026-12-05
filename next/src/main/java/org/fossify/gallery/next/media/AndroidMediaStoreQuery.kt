package org.fossify.gallery.next.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.MediaStore

/** Reads external Images and Videos tables. Used by the real scanner starting in 2.4. */
class AndroidMediaStoreQuery(
    private val resolver: ContentResolver,
) : MediaStoreQuery {
    override fun queryImages(): List<MediaStoreRow> {
        return query(
            uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection = IMAGE_PROJECTION,
            idColumn = MediaStore.Images.Media._ID,
            dataColumn = MediaStore.Images.Media.DATA,
            nameColumn = MediaStore.Images.Media.DISPLAY_NAME,
            mimeColumn = MediaStore.Images.Media.MIME_TYPE,
            sizeColumn = MediaStore.Images.Media.SIZE,
            modifiedColumn = MediaStore.Images.Media.DATE_MODIFIED,
            takenColumn = MediaStore.Images.Media.DATE_TAKEN,
            durationColumn = null,
        )
    }

    override fun queryVideos(): List<MediaStoreRow> {
        return query(
            uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection = VIDEO_PROJECTION,
            idColumn = MediaStore.Video.Media._ID,
            dataColumn = MediaStore.Video.Media.DATA,
            nameColumn = MediaStore.Video.Media.DISPLAY_NAME,
            mimeColumn = MediaStore.Video.Media.MIME_TYPE,
            sizeColumn = MediaStore.Video.Media.SIZE,
            modifiedColumn = MediaStore.Video.Media.DATE_MODIFIED,
            takenColumn = MediaStore.Video.Media.DATE_TAKEN,
            durationColumn = MediaStore.Video.Media.DURATION,
        )
    }

    private fun query(
        uri: Uri,
        projection: Array<String>,
        idColumn: String,
        dataColumn: String,
        nameColumn: String,
        mimeColumn: String,
        sizeColumn: String,
        modifiedColumn: String,
        takenColumn: String,
        durationColumn: String?,
    ): List<MediaStoreRow> {
        val rows = ArrayList<MediaStoreRow>()
        resolver.query(uri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(idColumn)
            val dataIdx = cursor.getColumnIndexOrThrow(dataColumn)
            val nameIdx = cursor.getColumnIndexOrThrow(nameColumn)
            val mimeIdx = cursor.getColumnIndexOrThrow(mimeColumn)
            val sizeIdx = cursor.getColumnIndexOrThrow(sizeColumn)
            val modifiedIdx = cursor.getColumnIndexOrThrow(modifiedColumn)
            val takenIdx = cursor.getColumnIndexOrThrow(takenColumn)
            val durationIdx = durationColumn?.let { cursor.getColumnIndexOrThrow(it) }
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val path = cursor.getString(dataIdx) ?: continue
                val displayName = cursor.getString(nameIdx) ?: path.substringAfterLast('/')
                val mime = cursor.getString(mimeIdx).orEmpty()
                val size = cursor.getLong(sizeIdx)
                // MediaStore DATE_MODIFIED is seconds; normalize to epoch millis.
                val modifiedSec = cursor.getLong(modifiedIdx)
                val modifiedAt = if (modifiedSec < 1_000_000_000_000L) modifiedSec * 1000L else modifiedSec
                val takenRaw = cursor.getLong(takenIdx)
                val takenAt = takenRaw.takeIf { it > 0L }
                val durationMs = durationIdx?.let { idx ->
                    cursor.getLong(idx).takeIf { it > 0L }
                }
                rows.add(
                    MediaStoreRow(
                        absolutePath = path,
                        displayName = displayName,
                        mime = mime,
                        sizeBytes = size,
                        modifiedAt = modifiedAt,
                        takenAt = takenAt,
                        durationMs = durationMs,
                        mediaStoreId = id,
                    ),
                )
            }
        }
        return rows
    }

    companion object {
        private val IMAGE_PROJECTION = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATA,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.MIME_TYPE,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_TAKEN,
        )
        private val VIDEO_PROJECTION = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DATE_TAKEN,
            MediaStore.Video.Media.DURATION,
        )
    }
}
