package org.fossify.gallery.next.backup

import java.io.File

const val THUMB_CACHE_DIR_NAME = "thumbs"

data class ThumbClearResult(val removedFiles: Int)

/** Deletes `filesDir/thumbs` when it is a directory. Missing or non-directory is a no-op. */
fun clearThumbnailCache(filesDir: File): ThumbClearResult {
    val dir = File(filesDir, THUMB_CACHE_DIR_NAME)
    if (!dir.isDirectory) return ThumbClearResult(removedFiles = 0)
    val count = dir.walkTopDown().count { it.isFile }
    if (!dir.deleteRecursively()) return ThumbClearResult(removedFiles = 0)
    return ThumbClearResult(removedFiles = count)
}
