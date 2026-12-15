package org.fossify.gallery.next.files

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.FileOutputStream
import org.fossify.gallery.next.editor.scanMediaFile
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.viewer.FrameExportDirectory
import org.fossify.gallery.next.viewer.FrameExportLocation
import org.fossify.gallery.next.viewer.FrameNotice
import org.fossify.gallery.next.viewer.allocateExportFile
import org.fossify.gallery.next.viewer.frameExportBaseName
import org.fossify.gallery.next.viewer.frameExportDirectory
import org.fossify.gallery.next.viewer.frameMatchesDisplay
import org.fossify.gallery.next.viewer.frameSeekPositionMs

const val FRAME_JPEG_QUALITY = 90

/**
 * Writes the decoded frame at [positionUs] as a JPEG. The bitmap comes from the
 * platform retriever at that presentation time, not from the player view.
 */
fun exportVideoFrame(
    context: Context,
    item: MediaItem,
    positionUs: Long,
    displayWidth: Int,
    displayHeight: Int,
    configured: Boolean,
    location: FrameExportLocation,
    chosenFolder: String,
): FrameNotice {
    val directory = frameExportDirectory(configured, location, chosenFolder, item.id)
    when (directory) {
        FrameExportDirectory.NeedsSetup -> return FrameNotice.NeedsSetup
        FrameExportDirectory.Unwritable -> return FrameNotice.Unwritable
        is FrameExportDirectory.Ready -> Unit
    }
    val bitmap = decodeFrameAt(context, item, positionUs) ?: return FrameNotice.Failed
    return try {
        if (!frameMatchesDisplay(bitmap.width, bitmap.height, displayWidth, displayHeight)) {
            FrameNotice.WrongSize
        } else {
            val base = frameExportBaseName(item.displayName, frameSeekPositionMs(positionUs))
            val file = allocateExportFile(directory.directory, base)
            if (!writeJpegFrame(file, bitmap)) {
                FrameNotice.Unwritable
            } else {
                scanMediaFile(context, file.absolutePath)
                FrameNotice.Exported(file.absolutePath)
            }
        }
    } finally {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}

internal fun decodeFrameAt(context: Context, item: MediaItem, positionUs: Long): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        val file = File(item.id)
        if (file.isFile) {
            retriever.setDataSource(file.absolutePath)
        } else {
            val uri = videoSourceUri(item) ?: return null
            retriever.setDataSource(context, uri)
        }
        retriever.getFrameAtTime(positionUs, MediaMetadataRetriever.OPTION_CLOSEST)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

internal fun writeJpegFrame(file: File, bitmap: Bitmap): Boolean {
    return try {
        val parent = file.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) return false
        FileOutputStream(file).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, FRAME_JPEG_QUALITY, out)) {
                file.delete()
                return false
            }
        }
        if (!file.isFile || file.length() <= 0L) {
            file.delete()
            false
        } else {
            true
        }
    } catch (_: Exception) {
        file.delete()
        false
    }
}
