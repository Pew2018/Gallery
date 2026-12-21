package org.fossify.gallery.next.ui

import java.io.File
import java.security.MessageDigest
import org.fossify.gallery.next.backup.THUMB_CACHE_DIR_NAME
import org.fossify.gallery.next.userdata.VIDEO_THUMBNAIL_CACHE_LIMIT_DEFAULT_MB
import org.fossify.gallery.next.userdata.VIDEO_THUMBNAIL_CACHE_LIMIT_MAX_MB
import org.fossify.gallery.next.userdata.VIDEO_THUMBNAIL_CACHE_LIMIT_MIN_MB
import org.fossify.gallery.next.userdata.peekAppSettings

/**
 * Disk (L2) cache for video first-frame covers.
 *
 * Only one spec is stored: the 256px first frame encoded as WebP, about 10-40 KB per
 * clip. That makes the cache useful across process restarts without turning a large
 * library into a storage problem. The encoder lives in CoverThumbnail.kt; everything
 * here is plain file IO so the policy (keys, atomic writes, size cap, eviction) can be
 * unit-tested on the JVM.
 */
internal const val VIDEO_THUMB_CACHE_VERSION = 1

/** Subdirectory under `filesDir/thumbs`; [org.fossify.gallery.next.backup.clearThumbnailCache] removes it. */
internal const val VIDEO_THUMB_CACHE_DIR = "video"

/** Hard ceiling for one entry; anything larger is dropped instead of cached. */
internal const val VIDEO_THUMB_MAX_ENTRY_BYTES = 256 * 1024

private const val BYTES_PER_MB = 1024L * 1024L

internal fun clampVideoThumbnailCacheLimitMb(mb: Int): Int =
    mb.coerceIn(VIDEO_THUMBNAIL_CACHE_LIMIT_MIN_MB, VIDEO_THUMBNAIL_CACHE_LIMIT_MAX_MB)

internal fun videoThumbnailCacheLimitBytes(mb: Int): Long =
    clampVideoThumbnailCacheLimitMb(mb).toLong() * BYTES_PER_MB

/** Current budget from `filesDir/userdata/app_settings.json`; falls back to the default. */
internal fun videoThumbnailCacheLimitBytesFor(filesDir: File): Long =
    videoThumbnailCacheLimitBytes(
        peekAppSettings(File(filesDir, "userdata")).videoThumbnailCacheLimitMb,
    )

/**
 * Trims the on-disk covers to [limitMb] right away. Called when the limit is edited or a
 * backup restores a lower value, instead of leaving the directory over budget until the
 * next cover write happens to run eviction.
 */
internal fun trimVideoThumbnailCache(filesDir: File, limitMb: Int): Int =
    evictVideoThumbnails(
        videoThumbnailCacheDir(filesDir),
        videoThumbnailCacheLimitBytes(limitMb),
    )

internal fun videoThumbnailCacheDir(filesDir: File): File =
    File(File(filesDir, THUMB_CACHE_DIR_NAME), VIDEO_THUMB_CACHE_DIR)

/**
 * Stable identity of a video cover. The file's mtime and length invalidate an entry when
 * the clip is replaced or re-encoded; [version] retires every entry when the first-frame
 * or encoding rule changes.
 */
internal fun videoThumbCacheKey(
    path: String,
    lastModified: Long,
    sizeBytes: Long,
    version: Int = VIDEO_THUMB_CACHE_VERSION,
): String = "$version|$path|$lastModified|$sizeBytes"

internal fun videoThumbFileName(key: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }
    return "$hex.thumb"
}

internal fun videoThumbFile(dir: File, key: String): File = File(dir, videoThumbFileName(key))

/**
 * Returns the stored bytes for [key], or null on a miss. Touching the file on a hit makes
 * [evictVideoThumbnails] approximate LRU instead of FIFO. Corrupt or oversized entries
 * are removed and treated as a miss so the caller decodes the first frame again.
 */
internal fun readVideoThumbnailBytes(
    dir: File,
    key: String,
    nowMs: Long = System.currentTimeMillis(),
): ByteArray? {
    val file = videoThumbFile(dir, key)
    if (!file.isFile) return null
    val length = file.length()
    if (length <= 0L || length > VIDEO_THUMB_MAX_ENTRY_BYTES) {
        runCatching { file.delete() }
        return null
    }
    return try {
        val bytes = file.readBytes()
        file.setLastModified(nowMs)
        bytes
    } catch (_: Exception) {
        null
    }
}

internal fun deleteVideoThumbnail(dir: File, key: String) {
    runCatching { videoThumbFile(dir, key).delete() }
}

/**
 * Writes [bytes] atomically (temp file + rename) and trims the directory to [limitBytes].
 * Returns false when the entry is empty/too large or the write failed; a failed cache
 * write never affects the cover that was just decoded.
 */
internal fun writeVideoThumbnail(
    dir: File,
    key: String,
    bytes: ByteArray,
    limitBytes: Long,
    nowMs: Long = System.currentTimeMillis(),
): Boolean {
    if (bytes.isEmpty() || bytes.size > VIDEO_THUMB_MAX_ENTRY_BYTES) return false
    return try {
        if (!dir.isDirectory && !dir.mkdirs()) return false
        val target = videoThumbFile(dir, key)
        val tmp = File(dir, target.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.delete()
            if (!tmp.renameTo(target)) {
                tmp.delete()
                return false
            }
        }
        target.setLastModified(nowMs)
        evictVideoThumbnails(dir, limitBytes, keep = target)
        true
    } catch (_: Exception) {
        false
    }
}

/**
 * Deletes the oldest entries (by last-modified, then name) until the directory holds at
 * most [limitBytes]. [keep] is protected so the entry just written is never the victim
 * of its own write when the limit is smaller than a single entry. Returns the count of
 * removed files.
 */
internal fun evictVideoThumbnails(
    dir: File,
    limitBytes: Long,
    keep: File? = null,
): Int {
    if (!dir.isDirectory) return 0
    val limit = limitBytes.coerceAtLeast(0L)
    val files = dir.listFiles()?.filter { it.isFile } ?: return 0
    var total = files.sumOf { it.length() }
    if (total <= limit) return 0
    var removed = 0
    val candidates = files
        .filter { it.absolutePath != keep?.absolutePath }
        .sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
    for (file in candidates) {
        if (total <= limit) break
        val length = file.length()
        if (file.delete()) {
            total -= length
            removed++
        }
    }
    return removed
}

/** Total bytes currently held by video covers; used by diagnostics/tests. */
internal fun videoThumbnailCacheBytes(dir: File): Long {
    if (!dir.isDirectory) return 0L
    return dir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
}
