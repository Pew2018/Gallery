package org.fossify.gallery.next.files

import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.media.extensionOf
import org.fossify.gallery.next.media.kindFromMime

/** Extensions allowed when walking the filesystem under AllFiles. From docs/contracts.md. */
val FILESYSTEM_MEDIA_EXTENSIONS: Set<String> = setOf(
    "jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "avif", "jxl", "svg", "bmp",
    "dng", "nef", "cr2", "arw", "orf", "rw2", "raf", "pef", "srw",
    "mp4", "mkv", "webm", "mov", "3gp",
)

fun isWhitelistedMediaFile(path: String): Boolean {
    val ext = extensionOf(path).lowercase()
    return ext in FILESYSTEM_MEDIA_EXTENSIONS
}

fun mimeForExtension(extension: String): String {
    return when (extension.lowercase().removePrefix(".")) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "heic" -> "image/heic"
        "heif" -> "image/heif"
        "avif" -> "image/avif"
        "jxl" -> "image/jxl"
        "svg" -> "image/svg+xml"
        "bmp" -> "image/bmp"
        "dng" -> "image/x-adobe-dng"
        "nef" -> "image/x-nikon-nef"
        "cr2" -> "image/x-canon-cr2"
        "arw" -> "image/x-sony-arw"
        "orf" -> "image/x-olympus-orf"
        "rw2" -> "image/x-panasonic-rw2"
        "raf" -> "image/x-fuji-raf"
        "pef" -> "image/x-pentax-pef"
        "srw" -> "image/x-samsung-srw"
        "mp4" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "3gp" -> "video/3gpp"
        else -> "application/octet-stream"
    }
}

fun kindForFilesystemPath(path: String): MediaKind {
    val ext = extensionOf(path)
    return kindFromMime(mimeForExtension(ext), ext)
}
