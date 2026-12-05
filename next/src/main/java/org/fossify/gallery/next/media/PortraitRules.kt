package org.fossify.gallery.next.media

/**
 * Portrait burst folders from the classic app: a directory named `img_*` whose cover
 * child is preferred when the name contains "cover" (case-insensitive), else the first child.
 */
fun isPortraitDirectoryName(name: String): Boolean = name.startsWith("img_", ignoreCase = true)

/**
 * Among [childNames] (bare file names), returns the cover child's name, or null if empty.
 */
fun portraitCoverChildName(childNames: List<String>): String? {
    if (childNames.isEmpty()) return null
    return childNames.firstOrNull { it.contains("cover", ignoreCase = true) } ?: childNames.first()
}

/**
 * True when [fileName] is the cover of a portrait directory named [directoryName].
 * Used when mapping MediaStore rows that already point at the cover file.
 */
fun isPortraitCoverFile(directoryName: String, fileName: String): Boolean {
    if (!isPortraitDirectoryName(directoryName)) return false
    return fileName.contains("cover", ignoreCase = true)
}
