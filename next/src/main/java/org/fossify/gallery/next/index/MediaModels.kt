package org.fossify.gallery.next.index

import org.fossify.gallery.next.access.AccessLevel

enum class MediaKind {
    Image,
    Video,
    Gif,
    Raw,
    Svg,
    Portrait,
}

data class MediaItem(
    val id: String,
    val displayName: String,
    val folderPath: String,
    val mime: String,
    val kind: MediaKind,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val takenAt: Long?,
    val durationMs: Long?,
    val mediaStoreId: Long?,
    val underNomedia: Boolean,
)

data class Folder(
    val path: String,
    val name: String,
    val count: Int,
    val coverPath: String?,
    val modifiedAt: Long,
)

data class IndexSnapshot(
    val generation: Long,
    val folders: List<Folder>,
    val items: List<MediaItem>,
    val accessLevel: AccessLevel,
    val complete: Boolean,
    val scannedAt: Long,
)
