package org.fossify.gallery.next.files

import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.media.extensionOf

/** How an in-place rotate treats a still. Resize refuses the same set as [StillEditKind.Refuse]. */
enum class StillEditKind {
    /** JPEG: rotate by rewriting the EXIF orientation tag. */
    JpegExif,

    /** PNG and WebP: pixels are re-encoded. */
    Reencode,

    /** Leave the file untouched. */
    Refuse,
}

private val REFUSED_STILL_EXTENSIONS = setOf(
    "heic", "heif", "gif", "avif", "jxl", "svg",
    "dng", "nef", "cr2", "arw", "orf", "rw2", "raf", "pef", "srw",
)

fun stillEditKind(extension: String): StillEditKind {
    val ext = extension.lowercase().removePrefix(".")
    return when (ext) {
        "jpg", "jpeg" -> StillEditKind.JpegExif
        "png", "webp" -> StillEditKind.Reencode
        else -> StillEditKind.Refuse
    }
}

/** True for stills that rotate and resize must not open for write. Videos are decided separately. */
fun inPlaceEditRefused(pathOrExtension: String, kind: MediaKind): Boolean {
    if (kind == MediaKind.Video) return false
    if (kind == MediaKind.Gif || kind == MediaKind.Raw || kind == MediaKind.Svg) return true
    val ext = extensionOf(pathOrExtension).ifEmpty {
        pathOrExtension.lowercase().removePrefix(".")
    }
    if (ext in REFUSED_STILL_EXTENSIONS) return true
    return stillEditKind(ext) == StillEditKind.Refuse
}

/**
 * One more clockwise quarter-turn of the displayed image, composed onto the current EXIF
 * orientation (1–8). Unknown values are treated as normal.
 */
private val ROTATE_90 = intArrayOf(
    0,
    6, // 1 normal -> 90 CW
    7, // 2 flip horizontal
    8, // 3 180
    5, // 4 flip vertical
    2, // 5 transpose
    3, // 6 90 CW
    4, // 7 transverse
    1, // 8 270 CW
)

fun composeExifOrientation(current: Int, degreesClockwise: Int): Int {
    val steps = (((degreesClockwise % 360) + 360) % 360) / 90
    var value = if (current in 1..8) current else 1
    repeat(steps) {
        value = ROTATE_90[value]
    }
    return value
}

/** A failed or empty compress must not replace the original. */
fun shouldReplaceAfterCompress(compressed: Boolean, tempLength: Long): Boolean =
    compressed && tempLength > 0L
