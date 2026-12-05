package org.fossify.gallery.next.index

/** Groups [MediaItem]s into [Folder] rows. Cover is the newest [MediaItem.modifiedAt] path. */
fun aggregateFolders(items: List<MediaItem>): List<Folder> {
    if (items.isEmpty()) return emptyList()
    return items
        .groupBy { it.folderPath }
        .map { (path, group) ->
            val cover = group.maxBy { it.modifiedAt }
            Folder(
                path = path,
                name = folderDisplayName(path),
                count = group.size,
                coverPath = cover.id,
                modifiedAt = cover.modifiedAt,
            )
        }
        .sortedBy { it.path }
}

fun folderDisplayName(folderPath: String): String {
    val path = normalizeAbsolutePath(folderPath)
    if (path == "/") return "/"
    return path.substringAfterLast('/')
}
