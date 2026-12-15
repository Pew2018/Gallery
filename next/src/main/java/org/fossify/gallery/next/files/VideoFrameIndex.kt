package org.fossify.gallery.next.files

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.MediaStore
import java.io.File
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.viewer.normalizeFrameTimestamps

/**
 * Presentation timestamps of every video sample, in microseconds.
 * This walks the container index and does not decode. Variable frame rate is
 * preserved because each sample keeps its own time. An empty array means the
 * track could not be read.
 */
fun readVideoFrameTimestamps(context: Context, item: MediaItem): LongArray {
    val extractor = MediaExtractor()
    return try {
        openExtractor(context, item, extractor)
        val track = videoTrack(extractor) ?: return longArrayOf()
        extractor.selectTrack(track)
        extractor.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        val times = ArrayList<Long>(4096)
        do {
            val time = extractor.sampleTime
            if (time >= 0L) times.add(time)
        } while (extractor.advance())
        normalizeFrameTimestamps(times.toLongArray())
    } catch (_: Exception) {
        longArrayOf()
    } finally {
        extractor.release()
    }
}

internal fun videoSourceUri(item: MediaItem): Uri? {
    val id = item.mediaStoreId ?: return null
    return Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id.toString())
}

private fun openExtractor(context: Context, item: MediaItem, extractor: MediaExtractor) {
    val file = File(item.id)
    if (file.isFile) {
        extractor.setDataSource(file.absolutePath)
        return
    }
    val uri = videoSourceUri(item) ?: Uri.fromFile(File(item.id))
    extractor.setDataSource(context, uri, null)
}

private fun videoTrack(extractor: MediaExtractor): Int? {
    for (index in 0 until extractor.trackCount) {
        val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
        if (mime.startsWith("video/")) return index
    }
    return null
}
