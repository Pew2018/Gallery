package org.fossify.gallery.next.viewer

import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import java.util.Random

data class ViewerSession(
    val folderKey: String,
    val ids: List<String>,
    val index: Int,
) {
    init {
        require(ids.isNotEmpty()) { "viewer session needs at least one id" }
        require(index in ids.indices) { "index out of range" }
    }

    val currentId: String get() = ids[index]

    fun withIndex(newIndex: Int): ViewerSession =
        copy(index = newIndex.coerceIn(ids.indices))
}

enum class SlideshowAnimation { None, Slide, Fade, KenBurns }

data class SlideshowConfig(
    val intervalMs: Long = 3_000L,
    val includeVideo: Boolean = false,
    val includeGif: Boolean = false,
    val random: Boolean = false,
    val reverse: Boolean = false,
    val animation: SlideshowAnimation = SlideshowAnimation.Fade,
    val loop: Boolean = true,
)

/**
 * Advances the slideshow. Returns null when it should stop (non-looping end).
 * [order] is a permutation of session indices; random mode builds it once per run.
 */
fun nextSlideshowIndex(
    currentIndex: Int,
    ids: List<String>,
    itemsById: Map<String, MediaItem>,
    config: SlideshowConfig,
    order: List<Int>,
): Int? {
    if (ids.isEmpty() || order.isEmpty()) return null
    val posInOrder = order.indexOf(currentIndex).let { if (it < 0) 0 else it }
    var probe = posInOrder
    repeat(order.size) {
        probe = if (config.reverse) {
            if (probe - 1 < 0) {
                if (config.loop) order.lastIndex else return null
            } else {
                probe - 1
            }
        } else {
            if (probe + 1 > order.lastIndex) {
                if (config.loop) 0 else return null
            } else {
                probe + 1
            }
        }
        val candidate = order[probe]
        val item = itemsById[ids[candidate]]
        if (item == null) return candidate
        val allowed = when (item.kind) {
            MediaKind.Video -> config.includeVideo
            MediaKind.Gif -> config.includeGif
            else -> true
        }
        if (allowed) return candidate
    }
    return null
}

fun buildSlideshowOrder(
    size: Int,
    random: Boolean,
    seed: Long,
): List<Int> {
    val base = (0 until size).toList()
    if (!random || size <= 1) return base
    val copy = base.toMutableList()
    copy.shuffle(Random(seed))
    return copy
}

enum class DecodeKind {
    PlatformBitmap,
    Gif,
    Apng,
    AnimatedWebp,
    AnimatedAvif,
    Svg,
    JpegXl,
    RawPlatform,
    Unsupported,
}

fun decodeKindFor(path: String, mime: String): DecodeKind {
    val ext = path.substringAfterLast('.', "").lowercase()
    val m = mime.lowercase()
    return when {
        ext == "svg" || m == "image/svg+xml" -> DecodeKind.Svg
        ext == "gif" || m == "image/gif" -> DecodeKind.Gif
        ext == "jxl" || m == "image/jxl" -> DecodeKind.JpegXl
        ext in setOf("dng", "nef", "cr2", "arw", "orf", "rw2", "raf", "pef", "srw") ||
            m.contains("raw") || m.contains("dng") -> DecodeKind.RawPlatform
        ext == "png" && m == "image/apng" -> DecodeKind.Apng
        ext == "webp" || m == "image/webp" -> DecodeKind.AnimatedWebp
        ext == "avif" || m == "image/avif" -> DecodeKind.AnimatedAvif
        ext in setOf("jpg", "jpeg", "png", "bmp", "heic", "heif") ||
            m.startsWith("image/") -> DecodeKind.PlatformBitmap
        m.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "mov", "3gp") ->
            DecodeKind.PlatformBitmap // video handled separately
        else -> DecodeKind.Unsupported
    }
}
