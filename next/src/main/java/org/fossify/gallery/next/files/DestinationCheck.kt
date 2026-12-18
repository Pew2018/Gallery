package org.fossify.gallery.next.files

import java.io.File
import org.fossify.gallery.next.index.normalizeAbsolutePath

/**
 * How a destination folder is validated before anything is written.
 *
 * The picker and the text-path escape hatch both run this: the app must never create a
 * directory the user did not ask for, so a mistyped path has to fail loudly instead of
 * being silently `mkdirs`-ed (which is what shipped before this check existed).
 */
enum class DestinationProblem {
    None,

    /** Nothing exists at the path. */
    Missing,

    /** Something exists but it is a file, not a folder. */
    NotDirectory,

    /** The folder exists but cannot be written to. */
    NotWritable,

    /** Move-only: the source already lives in this folder. */
    SameParent,

    /** The destination is the source itself or one of its descendants. */
    Descendant,

    /** Folders only live in the app recycle bin. */
    InRecycle,

    /** Both sides must be on the same storage volume. */
    CrossVolume,

    /** Not enough free space for the copy. */
    LowSpace,
}

data class DestinationCheck(
    val problem: DestinationProblem,
    val path: String,
    /** Free bytes of the destination volume, when it could be read. */
    val freeBytes: Long = -1L,
    /** What the operation needs, when the caller could estimate it. */
    val neededBytes: Long = -1L,
) {
    val ok: Boolean get() = problem == DestinationProblem.None
}

/**
 * Volume root of [path], used to keep moves on one volume (a rename cannot cross volumes).
 *
 * `/storage/emulated/0` is three segments. `/storage/<uuid>` is two: DCIM and Pictures are
 * folders on that card, not part of the volume root. `/mnt/media_rw/<uuid>` stays three.
 * Anything else falls back to the first segment.
 */
fun volumeRootOf(path: String): String {
    val parts = path.split('/').filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "/"
    val take = when {
        parts.first() == "storage" && parts.getOrNull(1) == "emulated" -> 3
        parts.first() == "storage" -> 2
        parts.first() == "mnt" -> 3
        else -> 1
    }
    val end = if (take < parts.size) take else parts.size
    return "/" + parts.subList(0, end).joinToString("/")
}

fun isDescendantPath(child: String, ancestor: String): Boolean =
    descendantOf(normalizeAbsolutePath(child), normalizeAbsolutePath(ancestor))

/**
 * Plain string comparison on already-normalised paths: equal, or [child] sits under
 * [ancestor]. Kept separate so the pure range checks above stay free of path parsing.
 */
fun descendantOf(child: String, ancestor: String): Boolean {
    if (child == ancestor) return true
    val prefix = if (ancestor.endsWith('/')) ancestor else "$ancestor/"
    return child.startsWith(prefix)
}

/**
 * Whether writing [name] into [folder] would land on an existing entry.
 * Only the direct children are consulted: a copy never merges into subdirectories.
 */
fun findConflict(folder: File, name: String): File? {
    val candidate = File(folder, name)
    return if (candidate.exists()) candidate else null
}

/**
 * Validates [destination] for [sources] (files or one folder).
 *
 * [move] turns on the checks that only matter when the source leaves its place; [neededBytes]
 * is optional and only used for the free-space check. Pure apart from the `File` reads, and
 * kept out of the executor so the picker can show the same verdict the write will get.
 */
fun validateDestination(
    destination: String,
    sources: List<String>,
    move: Boolean,
    recycleRoot: String? = null,
    neededBytes: Long = -1L,
): DestinationCheck {
    val dest = destination.trimEnd('/')
    if (dest.isEmpty()) return DestinationCheck(DestinationProblem.Missing, destination)
    val dir = File(dest)
    if (!dir.exists()) return DestinationCheck(DestinationProblem.Missing, dest)
    if (!dir.isDirectory) return DestinationCheck(DestinationProblem.NotDirectory, dest)
    if (!dir.canWrite()) return DestinationCheck(DestinationProblem.NotWritable, dest)

    val recycle = recycleRoot?.trimEnd('/')
    if (recycle != null && isDescendantPath(dest, recycle)) {
        return DestinationCheck(DestinationProblem.InRecycle, dest)
    }
    for (source in sources) {
        val src = source.trimEnd('/')
        if (isDescendantPath(dest, src)) {
            return DestinationCheck(DestinationProblem.Descendant, dest)
        }
        if (move && src.substringBeforeLast('/', "") == dest) {
            return DestinationCheck(DestinationProblem.SameParent, dest)
        }
        if (volumeRootOf(src) != volumeRootOf(dest)) {
            // Copying across volumes is fine; moving is not, because rename cannot cross.
            if (move) return DestinationCheck(DestinationProblem.CrossVolume, dest)
        }
    }

    val free = runCatching { dir.usableSpace }.getOrDefault(-1L)
    if (neededBytes > 0 && free in 1 until neededBytes) {
        return DestinationCheck(
            problem = DestinationProblem.LowSpace,
            path = dest,
            freeBytes = free,
            neededBytes = neededBytes,
        )
    }
    return DestinationCheck(DestinationProblem.None, dest, freeBytes = free, neededBytes = neededBytes)
}

/** Result of an explicit "new folder" action. This is the only place that may create one. */
sealed interface CreateFolderResult {
    data class Created(val path: String) : CreateFolderResult
    data object EmptyName : CreateFolderResult
    data object AlreadyExists : CreateFolderResult
    data object InvalidName : CreateFolderResult
    data object Failed : CreateFolderResult
}

private val invalidFolderChars = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

/**
 * Creates [name] inside [parent]. Called only from the picker's "new folder" entry, i.e. a
 * user action that names the folder — never from a copy or a typed destination path.
 */
fun createFolder(parent: String, name: String): CreateFolderResult {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return CreateFolderResult.EmptyName
    if (trimmed.any { it in invalidFolderChars } || trimmed == "." || trimmed == "..") {
        return CreateFolderResult.InvalidName
    }
    val parentDir = File(parent)
    if (!parentDir.isDirectory || !parentDir.canWrite()) return CreateFolderResult.Failed
    val target = File(parentDir, trimmed)
    if (target.exists()) return CreateFolderResult.AlreadyExists
    return if (target.mkdir()) {
        CreateFolderResult.Created(target.absolutePath)
    } else {
        CreateFolderResult.Failed
    }
}
