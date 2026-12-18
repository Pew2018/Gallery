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
            temp.delete()
            return false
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
    val mime = context.contentResolver.getType(uri).orEmpty()
    val extension = when (mime) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "jpg"
    }
    val dir = File(context.cacheDir, "editor-save").apply { mkdirs() }
    val temp = File(dir, "save-${System.nanoTime()}.$extension")
    if (!writeFresh(temp, bitmap, capturedAtOpen, extension)) {
        temp.delete()
        return false
    }
    if (!temp.isFile || temp.length() <= 0L) {
        temp.delete()
        return false
    }
    return try {
        val opened = context.contentResolver.openOutputStream(uri, "wt") ?: return false
        opened.use { out ->
            temp.inputStream().use { input -> input.copyTo(out) }
        }
        true
    } catch (_: Exception) {
        false
    } finally {
        temp.delete()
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
    if (!source.isFile || source.length() <= 0L) return false
    if (!target.exists()) {
        return try {
            source.copyTo(target, overwrite = false)
            target.isFile && target.length() > 0L
        } catch (_: Exception) {
            if (target.exists()) target.delete()
            false
        }
    }
    val parent = target.parentFile ?: return false
    val token = System.nanoTime()
    val staging = File(parent, ".${target.name}.$token.staging")
    val backup = File(parent, ".${target.name}.$token.bak")
    return try {
        source.copyTo(staging, overwrite = false)
        if (!staging.isFile || staging.length() <= 0L) {
            staging.delete()
            return false
        }
        if (!target.renameTo(backup)) {
            staging.delete()
            return false
        }
        if (!staging.renameTo(target)) {
            if (!target.exists()) backup.renameTo(target)
            staging.delete()
            return false
        }
        backup.delete()
        target.isFile && target.length() > 0L
    } catch (_: Exception) {
        if (staging.exists()) staging.delete()
        if (backup.exists() && !target.exists()) backup.renameTo(target)
        false
    }
}

@Suppress("DEPRECATION")
private fun webpFormat(): Bitmap.CompressFormat = Bitmap.CompressFormat.WEBP
