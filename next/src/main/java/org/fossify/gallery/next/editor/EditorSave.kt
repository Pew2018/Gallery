package org.fossify.gallery.next.editor

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

fun compressFormatForExtension(extension: String): Bitmap.CompressFormat {
    return when (extension.lowercase().removePrefix(".")) {
        "png" -> Bitmap.CompressFormat.PNG
        "webp" -> webpFormat()
        else -> Bitmap.CompressFormat.JPEG
    }
}

fun writeNewFile(file: File, bitmap: Bitmap, capturedAtOpen: Map<String, String>): Boolean {
    file.parentFile?.mkdirs()
    return writeFresh(file, bitmap, capturedAtOpen, file.extension)
}

/**
 * Writes [bitmap] to a temp file in the same folder, then replaces [target].
 * The original stays in place when the temp write fails.
 */
fun replaceFileWithBitmap(target: File, bitmap: Bitmap, capturedAtOpen: Map<String, String>): Boolean {
    val parent = target.parentFile ?: return false
    if (!parent.exists() && !parent.mkdirs()) return false
    val temp = File(parent, ".${target.name}.editing")
    val backup = File(parent, ".${target.name}.editing-bak")
    return try {
        if (!writeFresh(temp, bitmap, capturedAtOpen, target.extension)) {
            temp.delete()
            return false
        }
        if (!target.exists()) {
            val moved = temp.renameTo(target) || copyOverwrite(temp, target)
            if (!moved) temp.delete()
            return moved
        }
        if (backup.exists() && !backup.delete()) {
            temp.delete()
            return false
        }
        if (!target.renameTo(backup)) {
            val copied = copyOverwrite(temp, target)
            temp.delete()
            return copied
        }
        if (!temp.renameTo(target)) {
            backup.renameTo(target)
            temp.delete()
            return false
        }
        backup.delete()
        true
    } catch (_: Exception) {
        temp.delete()
        if (backup.exists() && !target.exists()) backup.renameTo(target)
        false
    }
}

fun writeToDestination(
    context: Context,
    uri: Uri,
    bitmap: Bitmap,
    capturedAtOpen: Map<String, String>,
): Boolean {
    if (uri.scheme.equals("file", ignoreCase = true)) {
        val path = uri.path ?: return false
        return writeNewFile(File(path), bitmap, capturedAtOpen)
    }
    return writeDocument(context, uri, bitmap, capturedAtOpen)
}

fun scanMediaFile(context: Context, path: String) {
    if (path.isBlank()) return
    MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
}

private fun writeDocument(
    context: Context,
    uri: Uri,
    bitmap: Bitmap,
    capturedAtOpen: Map<String, String>,
): Boolean {
    return try {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val format = when {
            mime == "image/png" -> Bitmap.CompressFormat.PNG
            mime == "image/webp" -> webpFormat()
            else -> Bitmap.CompressFormat.JPEG
        }
        val opened = context.contentResolver.openOutputStream(uri, "wt")
            ?: context.contentResolver.openOutputStream(uri)
            ?: return false
        opened.use { out ->
            if (!bitmap.compress(format, 90, out)) return false
        }
        val descriptor = context.contentResolver.openFileDescriptor(uri, "rw") ?: return false
        descriptor.use { pfd ->
            writeExifAttributeMap(pfd.fileDescriptor, capturedAtOpen)
        }
    } catch (_: Exception) {
        false
    }
}

private fun writeFresh(
    file: File,
    bitmap: Bitmap,
    capturedAtOpen: Map<String, String>,
    extension: String,
): Boolean {
    return try {
        FileOutputStream(file).use { out ->
            if (!bitmap.compress(compressFormatForExtension(extension), 90, out)) {
                file.delete()
                return false
            }
        }
        if (!writeExifAttributeMap(file.absolutePath, capturedAtOpen)) {
            file.delete()
            return false
        }
        true
    } catch (_: Exception) {
        file.delete()
        false
    }
}

private fun copyOverwrite(source: File, target: File): Boolean {
    return try {
        source.copyTo(target, overwrite = true)
        target.isFile && target.length() > 0L
    } catch (_: Exception) {
        false
    }
}

@Suppress("DEPRECATION")
private fun webpFormat(): Bitmap.CompressFormat = Bitmap.CompressFormat.WEBP
