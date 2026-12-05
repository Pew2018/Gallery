package org.fossify.gallery.next.index

/**
 * Path primary-key helpers. Pure string rules — no filesystem I/O.
 *
 * [normalizeAbsolutePath] folds `.` / `..`, collapses duplicate slashes, and strips a trailing
 * slash except for the root `/`.
 */
fun normalizeAbsolutePath(raw: String): String {
    require(raw.isNotEmpty()) { "path must not be empty" }
    require(raw.startsWith('/')) { "path must be absolute: $raw" }

    val parts = ArrayList<String>()
    var i = 0
    val n = raw.length
    while (i < n) {
        while (i < n && raw[i] == '/') i++
        if (i >= n) break
        val start = i
        while (i < n && raw[i] != '/') i++
        val segment = raw.substring(start, i)
        when (segment) {
            ".", "" -> Unit
            ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
            else -> parts.add(segment)
        }
    }
    if (parts.isEmpty()) return "/"
    return buildString(n) {
        for (part in parts) {
            append('/')
            append(part)
        }
    }
}

/** Parent directory of a normalized absolute file path. Root stays `/`. */
fun parentFolderPath(normalizedFilePath: String): String {
    val path = normalizeAbsolutePath(normalizedFilePath)
    if (path == "/") return "/"
    val slash = path.lastIndexOf('/')
    return if (slash <= 0) "/" else path.substring(0, slash)
}

/**
 * True when any ancestor directory of [filePath] (after normalization) is listed in
 * [nomediaFolderPaths]. The set entries are directory paths that contain a `.nomedia` marker file.
 */
fun isUnderNomedia(filePath: String, nomediaFolderPaths: Set<String>): Boolean {
    if (nomediaFolderPaths.isEmpty()) return false
    val normalizedMarkers = nomediaFolderPaths.mapTo(HashSet()) { normalizeAbsolutePath(it) }
    var current = parentFolderPath(filePath)
    while (true) {
        if (current in normalizedMarkers) return true
        if (current == "/") return false
        current = parentFolderPath(current)
    }
}
