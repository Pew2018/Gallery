package org.fossify.gallery.next.files

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.aggregateFolders
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.media.MediaStoreQuery
import org.fossify.gallery.next.media.buildMediaStoreSnapshot

/**
 * Merges MediaStore and filesystem items by normalized absolute path.
 *
 * When both sides have the same id: keep MediaStore id/mime/takenAt; set underNomedia from FS.
 * [excludedPrefixes] are applied after merge. [extraIncludedFolders] is reserved (empty for now).
 */
fun mergeMediaSources(
    mediaStoreItems: List<MediaItem>,
    filesystemItems: List<MediaItem>,
    excludedPrefixes: List<String> = emptyList(),
    @Suppress("UNUSED_PARAMETER") extraIncludedFolders: List<String> = emptyList(),
): List<MediaItem> {
    val byId = LinkedHashMap<String, MediaItem>()
    for (item in mediaStoreItems) {
        byId[item.id] = item
    }
    for (fs in filesystemItems) {
        val existing = byId[fs.id]
        if (existing == null) {
            byId[fs.id] = fs
            continue
        }
        byId[fs.id] = existing.copy(
            mediaStoreId = existing.mediaStoreId ?: fs.mediaStoreId,
            mime = existing.mime.ifBlank { fs.mime },
            takenAt = existing.takenAt ?: fs.takenAt,
            underNomedia = existing.underNomedia || fs.underNomedia,
            // Prefer MS kind unless FS marked Portrait and MS was plain Image.
            kind = existing.kind,
            displayName = existing.displayName.ifBlank { fs.displayName },
            sizeBytes = if (existing.sizeBytes > 0L) existing.sizeBytes else fs.sizeBytes,
            modifiedAt = maxOf(existing.modifiedAt, fs.modifiedAt),
            durationMs = existing.durationMs ?: fs.durationMs,
        )
    }
    val excluded = excludedPrefixes.map { normalizeAbsolutePath(it) }
    if (excluded.isEmpty()) return byId.values.toList()
    return byId.values.filter { item ->
        excluded.none { prefix ->
            item.id == prefix || item.id.startsWith("$prefix/")
        }
    }
}

fun buildIndexSnapshot(
    access: AccessSnapshot,
    mediaStoreQuery: MediaStoreQuery,
    filesystemItems: List<MediaItem>,
    generation: Long,
    scannedAt: Long,
    excludedPrefixes: List<String> = emptyList(),
    extraIncludedFolders: List<String> = emptyList(),
): IndexSnapshot {
    val msSnapshot = buildMediaStoreSnapshot(access, mediaStoreQuery, generation, scannedAt)
    if (access.level != AccessLevel.AllFiles && access.level != AccessLevel.Media) {
        return msSnapshot
    }
    val fs = if (access.level == AccessLevel.AllFiles) filesystemItems else emptyList()
    val items = mergeMediaSources(
        mediaStoreItems = msSnapshot.items,
        filesystemItems = fs,
        excludedPrefixes = excludedPrefixes,
        extraIncludedFolders = extraIncludedFolders,
    )
    return IndexSnapshot(
        generation = generation,
        folders = aggregateFolders(items),
        items = items,
        accessLevel = access.level,
        complete = true,
        scannedAt = scannedAt,
    )
}
