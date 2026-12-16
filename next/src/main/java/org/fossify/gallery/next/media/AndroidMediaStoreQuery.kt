package org.fossify.gallery.next.media

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore

/** Reads external Images and Videos tables. Used by the real scanner starting in 2.4. */
class AndroidMediaStoreQuery(
    private val resolver: ContentResolver,
) : MediaStoreQuery, MediaStoreChangeQuery {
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

    override fun queryImagesByIds(ids: List<Long>): List<MediaStoreRow> {
        return queryByIds(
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
            ids = ids,
        )
    }

    override fun queryVideosByIds(ids: List<Long>): List<MediaStoreRow> {
        return queryByIds(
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
            ids = ids,
        )
    }

    override fun queryImagesAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow> {
        return queryAddedSince(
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
            addedColumn = MediaStore.Images.Media.DATE_ADDED,
            addedSinceSec = addedSinceSec,
            limit = limit,
        )
    }

    override fun queryVideosAddedSince(addedSinceSec: Long, limit: Int): List<MediaStoreRow> {
        return queryAddedSince(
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
            addedColumn = MediaStore.Video.Media.DATE_ADDED,
            addedSinceSec = addedSinceSec,
            limit = limit,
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
            readRows(
                cursor, rows, idColumn, dataColumn, nameColumn, mimeColumn,
                sizeColumn, modifiedColumn, takenColumn, durationColumn,
            )
        }
        return rows
    }

    private fun queryByIds(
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
        ids: List<Long>,
    ): List<MediaStoreRow> {
        if (ids.isEmpty()) return emptyList()
        val selection = "$idColumn IN (${ids.joinToString(",") { "?" }})"
        val args = ids.map { it.toString() }.toTypedArray()
        return queryLimited(
            uri = uri,
            projection = projection,
            idColumn = idColumn,
            dataColumn = dataColumn,
            nameColumn = nameColumn,
            mimeColumn = mimeColumn,
            sizeColumn = sizeColumn,
            modifiedColumn = modifiedColumn,
            takenColumn = takenColumn,
            durationColumn = durationColumn,
            selection = selection,
            selectionArgs = args,
            sortOrder = null,
            limit = ids.size,
        )
    }

    private fun queryAddedSince(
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
        addedColumn: String,
        addedSinceSec: Long,
        limit: Int,
    ): List<MediaStoreRow> {
        if (limit <= 0) return emptyList()
        return queryLimited(
            uri = uri,
            projection = projection,
            idColumn = idColumn,
            dataColumn = dataColumn,
            nameColumn = nameColumn,
            mimeColumn = mimeColumn,
            sizeColumn = sizeColumn,
            modifiedColumn = modifiedColumn,
            takenColumn = takenColumn,
            durationColumn = durationColumn,
            selection = "$addedColumn >= ?",
            selectionArgs = arrayOf(addedSinceSec.toString()),
            sortOrder = "$addedColumn DESC",
            limit = limit,
        )
    }

    private fun queryLimited(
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
        selection: String,
        selectionArgs: Array<String>,
        sortOrder: String?,
        limit: Int,
    ): List<MediaStoreRow> {
        val queryArgs = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs)
            if (sortOrder != null) putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, sortOrder)
            putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }
        val rows = ArrayList<MediaStoreRow>()
        resolver.query(uri, projection, queryArgs, null)?.use { cursor ->
            readRows(
                cursor, rows, idColumn, dataColumn, nameColumn, mimeColumn,
                sizeColumn, modifiedColumn, takenColumn, durationColumn,
            )
        }
        return rows
    }

    private fun readRows(
        cursor: Cursor,
        rows: ArrayList<MediaStoreRow>,
        idColumn: String,
        dataColumn: String,
        nameColumn: String,
        mimeColumn: String,
        sizeColumn: String,
        modifiedColumn: String,
        takenColumn: String,
        durationColumn: String?,
    ) {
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
