package org.fossify.gallery.next.backup

import java.io.File
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.scanIndex
import org.fossify.gallery.next.media.MediaStoreQuery
import org.fossify.gallery.next.userdata.LOAD_PRIORITY_PHASE2

/**
 * Shipped load tiers. [Phase2] is the phase 2 scan (`scanIndex`).
 * Speed (MediaStore only) and accuracy (filesystem fields win) are not values here:
 * they change the snapshot, so they stay deferred (D013).
 */
enum class LoadPriority {
    Phase2,
}

fun loadPriorityFromStored(value: String?): LoadPriority {
    val token = value ?: LOAD_PRIORITY_PHASE2
    // Deferred names are not a second code path. They resolve to the same tier.
    return if (token == LOAD_PRIORITY_PHASE2) LoadPriority.Phase2 else LoadPriority.Phase2
}

suspend fun scanForLoadPriority(
    priority: LoadPriority,
    access: AccessSnapshot,
    generation: Long,
    mediaStoreQuery: MediaStoreQuery,
    roots: List<File>,
    scannedAt: Long = System.currentTimeMillis(),
    excludedPrefixes: List<String> = emptyList(),
): IndexSnapshot {
    check(priority == LoadPriority.Phase2)
    return scanIndex(
        access = access,
        generation = generation,
        mediaStoreQuery = mediaStoreQuery,
        roots = roots,
        scannedAt = scannedAt,
        excludedPrefixes = excludedPrefixes,
    )
}
