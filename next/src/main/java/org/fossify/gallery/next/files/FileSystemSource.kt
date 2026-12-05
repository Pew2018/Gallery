package org.fossify.gallery.next.files

import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.isUnderNomedia
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.index.parentFolderPath
import org.fossify.gallery.next.media.isPortraitDirectoryName
import org.fossify.gallery.next.media.portraitCoverChildName
import java.io.File

/**
 * Walks [roots] only when [accessLevel] is [AccessLevel.AllFiles].
 * Continues under `.nomedia` directories; skips `Android/data` and `Android/obb`.
 */
fun collectFilesystemMedia(
    accessLevel: AccessLevel,
    roots: List<File>,
): List<MediaItem> {
    if (accessLevel != AccessLevel.AllFiles) return emptyList()
    val nomediaFolders = LinkedHashSet<String>()
    val items = LinkedHashMap<String, MediaItem>()
    for (root in roots) {
        if (!root.isDirectory) continue
        walk(root, nomediaFolders, items)
    }
    // Recompute underNomedia now that the full marker set is known.
    return items.values.map { item ->
        val under = isUnderNomedia(item.id, nomediaFolders)
        if (item.underNomedia == under) item else item.copy(underNomedia = under)
    }
}

private fun walk(
    dir: File,
    nomediaFolders: MutableSet<String>,
    items: MutableMap<String, MediaItem>,
) {
    val dirPath = try {
        normalizeAbsolutePath(dir.absolutePath)
    } catch (_: IllegalArgumentException) {
        return
    }
    if (shouldSkipDirectory(dirPath)) return

    val children = dir.listFiles() ?: return
    if (children.any { it.isFile && it.name == ".nomedia" }) {
        nomediaFolders.add(dirPath)
    }

    // Portrait burst folders: surface the cover file as Portrait.
    if (isPortraitDirectoryName(dir.name)) {
        val childNames = children.filter { it.isFile }.map { it.name }
        val coverName = portraitCoverChildName(childNames)
        if (coverName != null) {
            val cover = File(dir, coverName)
            addFile(cover, nomediaFolders, items, forcePortrait = true)
        }
        // Still scan non-cover media? Classic app replaces the directory with the cover only.
        // Do not descend further into portrait dirs for additional media entries.
        return
    }

    for (child in children) {
        when {
            child.isDirectory -> walk(child, nomediaFolders, items)
            child.isFile -> addFile(child, nomediaFolders, items, forcePortrait = false)
        }
    }
}

private fun addFile(
    file: File,
    nomediaFolders: Set<String>,
    items: MutableMap<String, MediaItem>,
    forcePortrait: Boolean,
) {
    if (!file.isFile) return
    val absolute = file.absolutePath
    if (!absolute.startsWith('/')) return
    if (!isWhitelistedMediaFile(absolute) && !forcePortrait) return
    // Portrait cover may be any image-like file; still require whitelist unless forced and whitelisted.
    if (forcePortrait && !isWhitelistedMediaFile(absolute)) return
    val id = try {
        normalizeAbsolutePath(absolute)
    } catch (_: IllegalArgumentException) {
        return
    }
    if (shouldSkipDirectory(parentFolderPath(id))) return
    val folderPath = parentFolderPath(id)
    val ext = absolute.substringAfterLast('.', missingDelimiterValue = "")
    val mime = mimeForExtension(ext)
    val kind = if (forcePortrait) MediaKind.Portrait else kindForFilesystemPath(id)
    val under = isUnderNomedia(id, nomediaFolders)
    val item = MediaItem(
        id = id,
        displayName = file.name,
        folderPath = folderPath,
        mime = mime,
        kind = kind,
        sizeBytes = file.length(),
        modifiedAt = file.lastModified(),
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = under,
    )
    items.putIfAbsent(id, item)
}

fun shouldSkipDirectory(normalizedPath: String): Boolean {
    val path = normalizeAbsolutePath(normalizedPath)
    val markers = listOf("/Android/data", "/Android/obb")
    return markers.any { marker ->
        path == marker || path.endsWith(marker) || path.contains("$marker/")
    }
}
