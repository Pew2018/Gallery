package org.fossify.gallery.next.files

import java.io.File
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.index.parentFolderPath

/** Contract path under primary external storage (release package id, not debug suffix). */
const val RECYCLE_RELATIVE_PATH = "Android/media/org.fossify.gallery.next/recycle"

fun recycleRoot(primaryStorage: String): String {
    val root = normalizeAbsolutePath(primaryStorage)
    return normalizeAbsolutePath("$root/$RECYCLE_RELATIVE_PATH")
}

fun isUnderRecycle(path: String, recycleRoot: String): Boolean {
    val p = normalizeAbsolutePath(path)
    val root = normalizeAbsolutePath(recycleRoot)
    return p == root || p.startsWith("$root/")
}

/**
 * Maps an absolute path under [primaryStorage] into the recycle tree, preserving the relative path.
 * Paths outside the primary root keep their directories under `_external/`.
 */
fun toRecyclePath(primaryStorage: String, absolutePath: String): String {
    val primary = normalizeAbsolutePath(primaryStorage)
    val path = normalizeAbsolutePath(absolutePath)
    val root = recycleRoot(primary)
    if (isUnderRecycle(path, root)) return path
    val relative = when {
        path == primary -> "_root"
        path.startsWith("$primary/") -> path.removePrefix("$primary/")
        else -> "_external/${path.trimStart('/')}"
    }
    return normalizeAbsolutePath("$root/$relative")
}

/** Inverse of [toRecyclePath]. Returns null when the recycle path is not a mapped trash entry. */
fun fromRecyclePath(primaryStorage: String, recyclePath: String): String? {
    val primary = normalizeAbsolutePath(primaryStorage)
    val path = normalizeAbsolutePath(recyclePath)
    val root = recycleRoot(primary)
    if (!isUnderRecycle(path, root) || path == root) return null
    val relative = path.removePrefix("$root/")
    if (relative == "_root") return primary
    if (relative.startsWith("_external/")) {
        val rest = relative.removePrefix("_external/")
        return normalizeAbsolutePath("/$rest")
    }
    return normalizeAbsolutePath("$primary/$relative")
}

/** If [desired] exists, appends ` (n)` before the extension until free. */
fun uniqueDestination(desired: File): File {
    if (!desired.exists()) return desired
    val parent = desired.parentFile ?: return desired
    val name = desired.name
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    var n = 1
    while (true) {
        val candidate = File(parent, "$base ($n)$ext")
        if (!candidate.exists()) return candidate
        n++
    }
}

fun ensureParentDirectories(file: File): Boolean {
    val parent = file.parentFile ?: return true
    return parent.exists() || parent.mkdirs()
}

/**
 * Moves [source] onto [dest]. [dest] must not exist.
 * A cross-volume rename falls back to copy-then-delete. If the copy lands and deleting
 * [source] fails, the copied [dest] is kept and this returns false.
 * True only when [dest] exists and [source] is gone.
 */
fun moveFileExact(source: File, dest: File): Boolean {
    if (!source.isFile || dest.exists()) return false
    if (!ensureParentDirectories(dest)) return false
    val modified = source.lastModified()
    val sourceLength = source.length()
    if (source.renameTo(dest)) {
        if (modified > 0L) dest.setLastModified(modified)
        return dest.exists() && !source.exists()
    }
    val copied = try {
        source.copyTo(dest, overwrite = false)
        if (modified > 0L) dest.setLastModified(modified)
        dest.isFile && dest.length() == sourceLength
    } catch (_: Exception) {
        if (dest.exists()) dest.delete()
        false
    }
    if (!copied) return false
    if (!source.delete()) return false
    return dest.exists() && !source.exists()
}

/** Copies [source] to [dest]. [dest] must not exist. A partial [dest] is deleted on failure. */
fun copyFileExact(source: File, dest: File): Boolean {
    if (!source.isFile || dest.exists()) return false
    if (!ensureParentDirectories(dest)) return false
    val modified = source.lastModified()
    val sourceLength = source.length()
    return try {
        source.copyTo(dest, overwrite = false)
        if (modified > 0L) dest.setLastModified(modified)
        if (!dest.isFile || dest.length() != sourceLength) {
            dest.delete()
            false
        } else {
            true
        }
    } catch (_: Exception) {
        if (dest.exists()) dest.delete()
        false
    }
}

/**
 * Replaces [dest] with the bytes of [source] without truncating [dest] first.
 * [source] is staged to a temp in [dest]'s directory, [dest] is renamed aside, then the
 * temp takes its name. The backup is deleted only after the new file is in place.
 * On failure the backup is renamed back when [dest] is missing, and [source] is restored
 * when this call had already renamed it away.
 */
fun replaceFileWith(source: File, dest: File): Boolean {
    if (!source.isFile) return false
    if (!dest.exists()) return moveFileExact(source, dest)
    val parent = dest.parentFile ?: return false
    if (!parent.isDirectory && !parent.mkdirs()) return false
    val token = System.nanoTime()
    val temp = File(parent, ".${dest.name}.$token.replacing")
    val bak = File(parent, ".${dest.name}.$token.bak")
    val modified = source.lastModified()
    val sourceLength = source.length()
    val renamed = source.renameTo(temp)
    if (!renamed) {
        val copied = try {
            source.copyTo(temp, overwrite = false)
            temp.isFile && temp.length() == sourceLength
        } catch (_: Exception) {
            if (temp.exists()) temp.delete()
            false
        }
        if (!copied) return false
    }
    if (!temp.isFile) return false
    if (modified > 0L) temp.setLastModified(modified)
    if (bak.exists() && !bak.delete()) {
        restoreStagedSource(source, temp, renamed)
        return false
    }
    if (!dest.renameTo(bak)) {
        restoreStagedSource(source, temp, renamed)
        return false
    }
    if (!temp.renameTo(dest)) {
        if (!dest.exists()) bak.renameTo(dest)
        restoreStagedSource(source, temp, renamed)
        return false
    }
    if (!dest.isFile) {
        if (!dest.exists()) bak.renameTo(dest)
        return false
    }
    bak.delete()
    if (!renamed && source.exists() && !source.delete()) return false
    return dest.isFile && !source.exists()
}

private fun restoreStagedSource(source: File, temp: File, renamedAway: Boolean) {
    if (!temp.exists()) return
    if (renamedAway && !source.exists()) {
        if (!temp.renameTo(source)) temp.delete()
    } else {
        temp.delete()
    }
}

/** Moves [source] to [destination], which must not already exist. */
fun moveFilePreservingTime(source: File, destination: File): Boolean =
    moveFileExact(source, destination)

/** Copies [source] to [destination], which must not already exist. */
fun copyFilePreservingTime(source: File, destination: File): File? =
    if (copyFileExact(source, destination)) destination else null

fun deleteRecursivelyQuiet(file: File): Boolean {
    if (!file.exists()) return true
    if (file.isDirectory) {
        file.listFiles()?.forEach { child ->
            if (!deleteRecursivelyQuiet(child)) return false
        }
    }
    return file.delete()
}

fun listMediaFilesRecursively(root: File): List<File> {
    if (!root.exists()) return emptyList()
    val out = ArrayList<File>()
    fun walk(dir: File) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            when {
                child.isDirectory -> walk(child)
                child.isFile && isWhitelistedMediaFile(child.name) -> out.add(child)
            }
        }
    }
    if (root.isFile && isWhitelistedMediaFile(root.name)) {
        out.add(root)
    } else if (root.isDirectory) {
        walk(root)
    }
    return out
}

fun folderPathOf(normalizedFilePath: String): String = parentFolderPath(normalizedFilePath)
