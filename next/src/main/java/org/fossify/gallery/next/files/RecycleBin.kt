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
 * Paths outside the primary root are placed under `_external/<escaped>`.
 */
fun toRecyclePath(primaryStorage: String, absolutePath: String): String {
    val primary = normalizeAbsolutePath(primaryStorage)
    val path = normalizeAbsolutePath(absolutePath)
    val root = recycleRoot(primary)
    if (isUnderRecycle(path, root)) return path
    val relative = when {
        path == primary -> "_root"
        path.startsWith("$primary/") -> path.removePrefix("$primary/")
        else -> "_external/${path.trimStart('/').replace('/', '_')}"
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
        val escaped = relative.removePrefix("_external/")
        return normalizeAbsolutePath("/${escaped.replace('_', '/')}")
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

/** Moves [source] to [destination], preserving lastModified when possible. */
fun moveFilePreservingTime(source: File, destination: File): Boolean {
    if (!source.isFile) return false
    if (!ensureParentDirectories(destination)) return false
    val target = uniqueDestination(destination)
    val modified = source.lastModified()
    val renamed = source.renameTo(target)
    if (renamed) {
        if (modified > 0L) target.setLastModified(modified)
        return true
    }
    return try {
        source.copyTo(target, overwrite = false)
        if (modified > 0L) target.setLastModified(modified)
        source.delete()
    } catch (_: Exception) {
        target.delete()
        false
    }
}

fun copyFilePreservingTime(source: File, destination: File): File? {
    if (!source.isFile) return null
    if (!ensureParentDirectories(destination)) return null
    val target = uniqueDestination(destination)
    val modified = source.lastModified()
    return try {
        source.copyTo(target, overwrite = false)
        if (modified > 0L) target.setLastModified(modified)
        target
    } catch (_: Exception) {
        target.delete()
        null
    }
}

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
