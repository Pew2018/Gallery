package org.fossify.gallery.next.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.fossify.gallery.next.editor.applyOrientation
import org.fossify.gallery.next.editor.readExifAttributeMap
import org.fossify.gallery.next.editor.writeExifAttributeMap

/** Bitmap / EXIF edits used by rotate, resize, and fix-taken-at. */
class AndroidImageFileEditor : ImageFileEditor {
    override fun rotateInPlace(file: File, degreesClockwise: Int): Boolean {
        val kind = stillEditKind(file.extension)
        if (kind == StillEditKind.Refuse) return false
        val degrees = ((degreesClockwise % 360) + 360) % 360
        if (degrees == 0 || degrees % 90 != 0) return false
        if (kind == StillEditKind.JpegExif) return rotateJpegExif(file, degrees)
        return reencodeRotated(file, degrees)
    }

    override fun resizeInPlace(file: File, maxWidth: Int, maxHeight: Int): Boolean {
        if (stillEditKind(file.extension) == StillEditKind.Refuse) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        if (bounds.outWidth <= maxWidth && bounds.outHeight <= maxHeight) return true
        var sample = 1
        while (bounds.outWidth / sample > maxWidth * 2 || bounds.outHeight / sample > maxHeight * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return false
        val orientation = try {
            ExifInterface(file.absolutePath).getAttribute(ExifInterface.TAG_ORIENTATION)
        } catch (_: Exception) {
            null
        }
        val oriented = applyOrientation(decoded, orientation)
        if (oriented !== decoded && !decoded.isRecycled) decoded.recycle()
        val scale = minOf(
            maxWidth.toFloat() / oriented.width,
            maxHeight.toFloat() / oriented.height,
            1f,
        )
        val width = (oriented.width * scale).toInt().coerceAtLeast(1)
        val height = (oriented.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (width == oriented.width && height == oriented.height) {
            oriented
        } else {
            Bitmap.createScaledBitmap(oriented, width, height, true)
        }
        if (scaled !== oriented && !oriented.isRecycled) oriented.recycle()
        val captured = readExifAttributeMap(file.absolutePath)
        return commitReencoded(file, scaled, captured)
    }

    override fun writeTakenAt(file: File, takenAtEpochMs: Long): Boolean {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val zone = TimeZone.getDefault()
            val formatter = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                timeZone = zone
            }
            val value = formatter.format(takenAtEpochMs)
            // All three capture stamps, because viewers disagree about which one they trust:
            // DateTimeOriginal is the shot, DateTimeDigitized is what a scanner falls back to,
            // and DateTime (IFD0) is the only one some older tools read at all (D084).
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, value)
            exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, value)
            exif.setAttribute(ExifInterface.TAG_DATETIME, value)
            // Without the offsets the stamp is a wall clock with no zone: a file opened in
            // another zone (or read across a DST change) shifts by the difference.
            val offset = exifOffsetLabel(zone, takenAtEpochMs)
            exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, offset)
            exif.setAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED, offset)
            exif.setAttribute(ExifInterface.TAG_OFFSET_TIME, offset)
            // A leftover fraction would contradict the second just written.
            exif.setAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, null)
            exif.setAttribute(ExifInterface.TAG_SUBSEC_TIME_DIGITIZED, null)
            exif.setAttribute(ExifInterface.TAG_SUBSEC_TIME, null)
            exif.saveAttributes()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun rotateJpegExif(file: File, degrees: Int): Boolean {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val current = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
            val next = composeExifOrientation(current, degrees)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, next.toString())
            exif.saveAttributes()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun reencodeRotated(file: File, degrees: Int): Boolean {
        val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return false
        val orientation = try {
            ExifInterface(file.absolutePath).getAttribute(ExifInterface.TAG_ORIENTATION)
        } catch (_: Exception) {
            null
        }
        val oriented = applyOrientation(decoded, orientation)
        if (oriented !== decoded && !decoded.isRecycled) decoded.recycle()
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(oriented, 0, 0, oriented.width, oriented.height, matrix, true)
        if (rotated !== oriented && !oriented.isRecycled) oriented.recycle()
        val captured = readExifAttributeMap(file.absolutePath)
        return commitReencoded(file, rotated, captured)
    }

    private fun commitReencoded(file: File, bitmap: Bitmap, captured: Map<String, String>): Boolean {
        val parent = file.parentFile ?: run {
            bitmap.recycle()
            return false
        }
        val temp = File(parent, ".${file.name}.${System.nanoTime()}.editing")
        val format = when (file.extension.lowercase()) {
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> webpFormat()
            else -> Bitmap.CompressFormat.JPEG
        }
        val compressed = try {
            FileOutputStream(temp).use { out -> bitmap.compress(format, 92, out) }
        } catch (_: Exception) {
            false
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
        val length = if (temp.isFile) temp.length() else 0L
        if (!shouldReplaceAfterCompress(compressed, length)) {
            temp.delete()
            return false
        }
        if (!writeExifAttributeMap(temp.absolutePath, captured)) {
            temp.delete()
            return false
        }
        val replaced = replaceFileWith(temp, file)
        if (!replaced && temp.exists()) temp.delete()
        return replaced && file.isFile
    }

    @Suppress("DEPRECATION")
    private fun webpFormat(): Bitmap.CompressFormat = Bitmap.CompressFormat.WEBP
}
