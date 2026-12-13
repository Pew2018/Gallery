package org.fossify.gallery.next.files

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.provider.MediaStore

/**
 * Writes a capture instant straight into a MediaStore row (D084).
 *
 * The index takes `takenAt` from `MediaStore.DATE_TAKEN`, so a fix that only touched the
 * EXIF was undone by the next scan. A rescan is still requested afterwards, but it is
 * asynchronous and can lose a race with a refresh, while this lands before the next query.
 *
 * Returns false when the row could not be written - no all-files access, a row that is gone,
 * or one owned by another app. That is not a failure of the fix itself: the EXIF already
 * holds the new value, and the scan is the fallback.
 */
internal fun updateMediaStoreTakenAt(
    resolver: ContentResolver,
    mediaStoreId: Long,
    takenAtEpochMs: Long,
    setModifiedTime: Boolean,
): Boolean {
    if (mediaStoreId <= 0L) return false
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DATE_TAKEN, takenAtEpochMs)
        if (setModifiedTime) {
            // DATE_MODIFIED is in seconds, unlike DATE_TAKEN.
            put(MediaStore.MediaColumns.DATE_MODIFIED, takenAtEpochMs / 1_000L)
        }
    }
    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaStoreId)
    return try {
        resolver.update(uri, values, null, null) > 0
    } catch (_: Exception) {
        false
    }
}
