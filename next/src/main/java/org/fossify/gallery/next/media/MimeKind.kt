package org.fossify.gallery.next.media

import org.fossify.gallery.next.index.MediaKind

private val RAW_MIME_HINTS = setOf(
    "image/x-adobe-dng",
    "image/x-canon-cr2",
    "image/x-nikon-nef",
    "image/x-sony-arw",
    "image/x-olympus-orf",
    "image/x-panasonic-rw2",
    "image/x-fuji-raf",
    "image/x-pentax-pef",
    "image/x-samsung-srw",
    "image/x-raw",
    "image/raw",
)

private val RAW_EXTENSIONS = setOf(
    "dng", "nef", "cr2", "arw", "orf", "rw2", "raf", "pef", "srw",
)

/** Maps a MIME type (and optional file extension) to [MediaKind]. Portrait is decided elsewhere. */
fun kindFromMime(mime: String, extension: String = ""): MediaKind {
    val normalizedMime = mime.trim().lowercase()
    val ext = extension.trim().lowercase().removePrefix(".")
    return when {
        normalizedMime == "image/gif" || ext == "gif" -> MediaKind.Gif
        normalizedMime == "image/svg+xml" || ext == "svg" -> MediaKind.Svg
        normalizedMime in RAW_MIME_HINTS || ext in RAW_EXTENSIONS -> MediaKind.Raw
        normalizedMime.startsWith("video/") || ext in VIDEO_EXTENSIONS -> MediaKind.Video
        else -> MediaKind.Image
    }
}

private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov", "3gp")

fun extensionOf(path: String): String {
    val name = path.substringAfterLast('/')
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot == name.lastIndex) return ""
    return name.substring(dot + 1)
}
