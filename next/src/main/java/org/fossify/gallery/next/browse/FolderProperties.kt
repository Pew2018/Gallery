package org.fossify.gallery.next.browse

/** Read-only folder properties assembled for the UI; never written back to disk. */
data class FolderPropertiesView(
    val path: String,
    val name: String,
    val count: Int,
    val modifiedAt: Long,
    val sizeBytes: Long,
    val hidden: Boolean,
    val excluded: Boolean,
)

fun folderPropertiesView(
    album: PresentedAlbum,
    hiddenPaths: Set<String>,
    excludedPrefixes: Collection<String>,
): FolderPropertiesView {
    val path = album.path
    val excluded = excludedPrefixes.any { prefix ->
        path == prefix || path.startsWith("$prefix/")
    }
    return FolderPropertiesView(
        path = path,
        name = album.name,
        count = album.count,
        modifiedAt = album.modifiedAt,
        sizeBytes = album.sizeBytes,
        hidden = isDirectlyHiddenFolder(path, hiddenPaths),
        excluded = excluded,
    )
}
