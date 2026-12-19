package org.fossify.gallery.next.browse

import org.fossify.gallery.next.index.normalizeAbsolutePath

/** Album selection split for the menu's hide and unhide rows. */
data class HiddenFolderSelection(
    /** Paths stored in the hidden set themselves; unhide removes exactly these. */
    val directlyHidden: List<String>,
    /** Selected paths not hidden by their own entry. */
    val other: List<String>,
)

/**
 * True when the folder's own normalized path is stored in [hiddenPaths].
 *
 * A folder hidden only because an ancestor path is in the set returns false: removing the
 * child's path would not make it visible, and removing the ancestor would expose siblings.
 */
fun isDirectlyHiddenFolder(path: String, hiddenPaths: Set<String>): Boolean {
    if (hiddenPaths.isEmpty()) return false
    val key = normalizeAbsolutePath(path)
    return hiddenPaths.any { normalizeAbsolutePath(it) == key }
}

/**
 * Stored hidden entries that are folders in the current index, sorted by path.
 *
 * `hiddenPaths` also holds hidden photos and videos and may keep paths that no longer
 * exist. Only direct entries present in [folderPaths] are shown: a folder hidden through
 * an ancestor path is not stored itself, and unhide removes only exact stored paths.
 * A hidden folder that is also excluded is absent from the index, so it stays out of
 * this list until it is included again.
 */
fun hiddenFolderPaths(
    hiddenPaths: Set<String>,
    folderPaths: Collection<String>,
): List<String> {
    if (hiddenPaths.isEmpty() || folderPaths.isEmpty()) return emptyList()
    val folders = folderPaths.mapTo(HashSet(folderPaths.size)) { normalizeAbsolutePath(it) }
    return hiddenPaths
        .mapTo(LinkedHashSet(hiddenPaths.size)) { normalizeAbsolutePath(it) }
        .filter { it in folders }
        .sorted()
}

/**
 * Splits selected album paths into those that can be unhidden directly and the rest.
 * Order inside each list follows [paths].
 */
fun splitHiddenSelectedFolders(
    paths: List<String>,
    hiddenPaths: Set<String>,
): HiddenFolderSelection {
    if (hiddenPaths.isEmpty()) return HiddenFolderSelection(emptyList(), paths)
    val normalizedHidden = hiddenPaths.mapTo(HashSet(hiddenPaths.size)) { normalizeAbsolutePath(it) }
    val hidden = ArrayList<String>()
    val other = ArrayList<String>()
    for (path in paths) {
        if (normalizeAbsolutePath(path) in normalizedHidden) hidden.add(path) else other.add(path)
    }
    return HiddenFolderSelection(hidden, other)
}
