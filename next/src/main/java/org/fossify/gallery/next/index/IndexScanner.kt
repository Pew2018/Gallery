package org.fossify.gallery.next.index

import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.files.buildIndexSnapshot
import org.fossify.gallery.next.files.collectFilesystemMedia
import org.fossify.gallery.next.media.MediaStoreQuery
import java.io.File

suspend fun scanIndex(
    access: AccessSnapshot,
    generation: Long,
    mediaStoreQuery: MediaStoreQuery,
    roots: List<File>,
    scannedAt: Long = System.currentTimeMillis(),
    excludedPrefixes: List<String> = emptyList(),
): IndexSnapshot {
    val filesystemItems = collectFilesystemMedia(access.level, roots)
    return buildIndexSnapshot(
        access = access,
        mediaStoreQuery = mediaStoreQuery,
        filesystemItems = filesystemItems,
        generation = generation,
        scannedAt = scannedAt,
        excludedPrefixes = excludedPrefixes,
    )
}
