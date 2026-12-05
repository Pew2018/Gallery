package org.fossify.gallery.next.media

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.access.canReadOrdinaryMedia
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.aggregateFolders
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.index.parentFolderPath

/**
 * Builds an [IndexSnapshot] from MediaStore only. Does not walk the filesystem.
 * [AccessLevel.None] / [AccessLevel.Partial] yield an empty but complete snapshot.
 */
fun buildMediaStoreSnapshot(
    access: AccessSnapshot,
    query: MediaStoreQuery,
    generation: Long,
    scannedAt: Long,
): IndexSnapshot {
    if (!access.level.canReadOrdinaryMedia) {
        return IndexSnapshot(
            generation = generation,
            folders = emptyList(),
            items = emptyList(),
            accessLevel = access.level,
            complete = true,
            scannedAt = scannedAt,
        )
    }
    val items = mergeMediaStoreRows(query.queryImages() + query.queryVideos())
    return IndexSnapshot(
        generation = generation,
        folders = aggregateFolders(items),
        items = items,
        accessLevel = access.level,
        complete = true,
        scannedAt = scannedAt,
    )
}

fun mergeMediaStoreRows(rows: List<MediaStoreRow>): List<MediaItem> {
    val byId = LinkedHashMap<String, MediaItem>()
    for (row in rows) {
        val item = row.toMediaItem() ?: continue
        val existing = byId[item.id]
        if (existing == null) {
            byId[item.id] = item
            continue
        }
        // Prefer the row that already carries a MediaStore id (both should); keep first non-null id.
        if (existing.mediaStoreId == null && item.mediaStoreId != null) {
            byId[item.id] = item
        }
    }
    return byId.values.toList()
}

fun MediaStoreRow.toMediaItem(): MediaItem? {
    val rawPath = absolutePath.trim()
    if (rawPath.isEmpty() || !rawPath.startsWith('/')) return null
    val id = normalizeAbsolutePath(rawPath)
    val folderPath = parentFolderPath(id)
    val folderName = folderPath.substringAfterLast('/')
    val fileName = displayName.ifBlank { id.substringAfterLast('/') }
    val ext = extensionOf(id)
    var kind = kindFromMime(mime, ext)
    if (isPortraitDirectoryName(folderName) && kind == MediaKind.Image) {
        kind = MediaKind.Portrait
    } else if (isPortraitCoverFile(folderName, fileName)) {
        kind = MediaKind.Portrait
    }
    val taken = takenAt?.takeIf { it > 0L }
    return MediaItem(
        id = id,
        displayName = fileName,
        folderPath = folderPath,
        mime = mime,
        kind = kind,
        sizeBytes = sizeBytes,
        modifiedAt = modifiedAt,
        takenAt = taken,
        durationMs = durationMs?.takeIf { it > 0L },
        mediaStoreId = mediaStoreId,
        underNomedia = false,
    )
}
