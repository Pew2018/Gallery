package org.fossify.gallery.next.viewer

data class ViewerSession(
    val folderKey: String,
    val ids: List<String>,
    val index: Int,
    /** Grid/list cell in root space when the viewer opened; null skips the open flight. */
    val heroCell: ViewerRect? = null,
    /**
     * Corner of the cell the flight returns to, in dp.
     * Square media-grid cells pass 0. List rows keep [THUMB_CORNER_DP].
     */
    val heroCornerDp: Float = THUMB_CORNER_DP,
) {
    init {
        require(ids.isNotEmpty()) { "viewer session needs at least one id" }
        require(index in ids.indices) { "index out of range" }
    }

    val currentId: String get() = ids[index]

    fun withIndex(newIndex: Int): ViewerSession =
        copy(index = newIndex.coerceIn(ids.indices))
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
