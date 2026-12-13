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

/** Bitmap / EXIF edits used by rotate, resize, and fix-taken-at. */
class AndroidImageFileEditor : ImageFileEditor {
    override fun rotateInPlace(file: File, degreesClockwise: Int): Boolean {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return false
        val matrix = Matrix().apply { postRotate(degreesClockwise.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return writeBitmap(file, rotated)
    }

    override fun resizeInPlace(file: File, maxWidth: Int, maxHeight: Int): Boolean {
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
        val scale = minOf(
            maxWidth.toFloat() / decoded.width,
            maxHeight.toFloat() / decoded.height,
            1f,
        )
        val width = (decoded.width * scale).toInt().coerceAtLeast(1)
        val height = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, width, height, true)
        if (scaled !== decoded) decoded.recycle()
        return writeBitmap(file, scaled)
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

    private fun writeBitmap(file: File, bitmap: Bitmap): Boolean {
        return try {
            val format = when (file.extension.lowercase()) {
                "png" -> Bitmap.CompressFormat.PNG
                "webp" -> Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.JPEG
            }
            FileOutputStream(file).use { out ->
                bitmap.compress(format, 92, out)
            }
            bitmap.recycle()
            true
        } catch (_: Exception) {
            bitmap.recycle()
            false
        }
    }
}
