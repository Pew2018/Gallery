package org.fossify.gallery.next.browse

import org.fossify.gallery.next.media.extensionOf

/**
 * One typed base name for a whole selection. Each file keeps its own extension, and when more
 * than one item is selected every name after the first gets a running number.
 *
 * Pure so the numbering rules ("holiday.jpg, holiday-2.jpg, holiday-10.jpg") can be tested
 * without touching the file system. An empty name leaves that entry alone.
 */
/** Filename without its extension. This is what the rename field is prefilled with. */
fun renameBaseName(path: String): String {
    val fileName = path.substringAfterLast('/')
    val dot = fileName.lastIndexOf('.')
    return if (dot > 0) fileName.substring(0, dot) else fileName
}

fun batchRenameNames(paths: List<String>, typedName: String): List<Pair<String, String>> {
    val base = typedName.trim()
    if (base.isEmpty()) return paths.map { it to "" }
    return paths.mapIndexed { index, path ->
        val ext = extensionOf(path)
        val suffix = when {
            paths.size == 1 -> ""
            index == 0 -> ""
            else -> "-${index + 1}"
        }
        val name = if (ext.isEmpty()) {
            "$base$suffix"
        } else {
            "$base$suffix.$ext"
        }
        path to name
    }
}
