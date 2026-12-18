package org.fossify.gallery.next.files

import java.io.File
import org.fossify.gallery.next.R
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.aggregateFolders
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.index.parentFolderPath
import org.fossify.gallery.next.media.extensionOf

sealed class MediaChange {
    data class DeleteToRecycle(val paths: List<String>) : MediaChange()
    /** Deletes the files. Does not move them into the recycle bin. */
    data class DeletePermanently(val paths: List<String>) : MediaChange()
    data class RestoreFromRecycle(val paths: List<String>) : MediaChange()
    data object EmptyRecycle : MediaChange()
    data class Copy(
        val paths: List<String>,
        val destinationFolder: String,
        /** Null keeps the historical behaviour: every incoming name is uniquified. */
        val conflicts: ConflictPolicy? = null,
    ) : MediaChange()
    data class Move(
        val paths: List<String>,
        val destinationFolder: String,
        val conflicts: ConflictPolicy? = null,
    ) : MediaChange()
    data class Rename(val path: String, val newDisplayName: String) : MediaChange()
    data class Rotate(val paths: List<String>, val degreesClockwise: Int) : MediaChange()
    data class Resize(val paths: List<String>, val maxWidth: Int, val maxHeight: Int) : MediaChange()
    data class FixTakenAt(
        val paths: List<String>,
        val takenAtEpochMs: Long,
        /**
         * Also stamp the file's own modified time, which is what the grid sorts by, so the
         * photo moves to where the new date puts it. Off by default: it is a second change
         * to the file, and it reorders every library that sorts by date modified.
         */
        val setModifiedTime: Boolean = false,
    ) : MediaChange()
    data class DeleteEmptyFolders(val folderPaths: List<String>) : MediaChange()
    data class DeleteFoldersToRecycle(val folderPaths: List<String>) : MediaChange()
    data class CopyFolder(val folderPath: String, val destinationParent: String) : MediaChange()
    data class MoveFolder(val folderPath: String, val destinationParent: String) : MediaChange()
    data class Hide(val paths: List<String>) : MediaChange()
    data class Unhide(val paths: List<String>) : MediaChange()
    data class Exclude(val prefixes: List<String>) : MediaChange()
    data class Unexclude(val prefixes: List<String>) : MediaChange()
}

data class MediaChangeResult(
    val ok: Boolean,
    /** Localised message; [messageCount] fills its %1$d when needed. */
    val messageRes: Int? = null,
    val messageCount: Int = 0,
    val affectedFolderPaths: Set<String> = emptySet(),
    /** User-table-only changes (hide/exclude) — no snapshot patch. */
    val userOnly: Boolean = false,
    val hiddenPaths: Set<String>? = null,
    val excludedPrefixes: List<String>? = null,
    val pathRemap: Map<String, String> = emptyMap(),
    /** File ids removed by a permanent delete. Empty for every other change. */
    val removedIds: Set<String> = emptySet(),
    /** Items left alone because the user chose "skip" for a name conflict. */
    val skippedCount: Int = 0,
    /** Items whose name had to be changed because the destination already had it. */
    val renamedCount: Int = 0,
    /** Directories removed from disk; every row under one is gone from the index too. */
    val removedPrefixes: Set<String> = emptySet(),
)

data class DiskMutationEffect(
    val removedIds: Set<String> = emptySet(),
    val upserted: List<MediaItem> = emptyList(),
    val pathRemap: Map<String, String> = emptyMap(),
    /**
     * Directories that no longer exist. A directory delete removes a whole subtree, and the
     * index holds one row per *file*, so dropping only the directory's own path left every
     * child behind as a ghost row (D071).
     */
    val removedPrefixes: Set<String> = emptySet(),
)

fun patchSnapshot(
    snapshot: IndexSnapshot,
    effect: DiskMutationEffect,
    generation: Long,
    scannedAt: Long = snapshot.scannedAt,
): IndexSnapshot {
    if (effect.removedIds.isEmpty() && effect.upserted.isEmpty() &&
        effect.pathRemap.isEmpty() && effect.removedPrefixes.isEmpty()
    ) {
        return snapshot.copy(generation = generation, complete = true, scannedAt = scannedAt)
    }
    // Deletes are the common case and the only change that never adds a row, so they skip
    // the two extra maps below: on a large library the rebuild held three copies of every
    // item, which is what made a delete the easiest place to hit an OOM.
    if (effect.upserted.isEmpty() && effect.pathRemap.isEmpty()) {
        val kept = snapshot.items.filterNot { item ->
            item.id in effect.removedIds || isUnderAnyPrefix(item.id, effect.removedPrefixes)
        }
        return IndexSnapshot(
            generation = generation,
            folders = aggregateFolders(kept),
            items = kept,
            accessLevel = snapshot.accessLevel,
            complete = true,
            scannedAt = scannedAt,
        )
    }
    val remapped = snapshot.items.mapNotNull { item ->
        when {
            item.id in effect.removedIds -> null
            isUnderAnyPrefix(item.id, effect.removedPrefixes) -> null
            effect.pathRemap.containsKey(item.id) -> {
                // Will be replaced by upserted entry when present.
                if (effect.upserted.any { it.id == effect.pathRemap[item.id] }) null else {
                    val newId = effect.pathRemap.getValue(item.id)
                    item.copy(
                        id = newId,
                        displayName = newId.substringAfterLast('/'),
                        folderPath = parentFolderPath(newId),
                    )
                }
            }
            else -> item
        }
    }
    val byId = LinkedHashMap<String, MediaItem>()
    for (item in remapped) byId[item.id] = item
    for (item in effect.upserted) byId[item.id] = item
    for (id in effect.removedIds) byId.remove(id)
    val items = byId.values.toList()
    return IndexSnapshot(
        generation = generation,
        folders = aggregateFolders(items),
        items = items,
        accessLevel = snapshot.accessLevel,
        complete = true,
        scannedAt = scannedAt,
    )
}

/** True when [id] is [prefix] itself or a file inside it. Used for directory deletes. */
fun isUnderAnyPrefix(id: String, prefixes: Set<String>): Boolean {
    if (prefixes.isEmpty()) return false
    for (prefix in prefixes) {
        if (id == prefix || id.startsWith("$prefix/")) return true
    }
    return false
}

fun filterItemsOutsideRecycle(items: List<MediaItem>, recycleRoot: String): List<MediaItem> {
    val root = normalizeAbsolutePath(recycleRoot)
    return items.filterNot { isUnderRecycle(it.id, root) }
}

fun recycleItems(items: List<MediaItem>, recycleRoot: String): List<MediaItem> {
    val root = normalizeAbsolutePath(recycleRoot)
    return items.filter { isUnderRecycle(it.id, root) }
}

fun mediaItemFromFile(
    file: File,
    underNomedia: Boolean = false,
    mediaStoreId: Long? = null,
    takenAt: Long? = null,
    durationMs: Long? = null,
    kindOverride: MediaKind? = null,
): MediaItem {
    val id = normalizeAbsolutePath(file.absolutePath)
    val ext = extensionOf(file.name)
    val mime = mimeForExtension(ext)
    return MediaItem(
        id = id,
        displayName = file.name,
        folderPath = parentFolderPath(id),
        mime = mime,
        kind = kindOverride ?: kindForFilesystemPath(id),
        sizeBytes = file.length(),
        modifiedAt = file.lastModified().coerceAtLeast(0L),
        takenAt = takenAt,
        durationMs = durationMs,
        mediaStoreId = mediaStoreId,
        underNomedia = underNomedia,
    )
}

/**
 * Applies disk-mutating changes with java.io. Hide/Exclude are not handled here.
 * [imageEditor] is optional; when null, rotate, resize and fix-taken-at return a failure
 * message instead of patching the row.
 */
class FileMediaChangeExecutor(
    private val primaryStorage: String,
    private val recycleRootPath: String = recycleRoot(primaryStorage),
    private val imageEditor: ImageFileEditor? = null,
    private val beforeApply: (() -> Unit)? = null,
) {
    fun apply(change: MediaChange, snapshot: IndexSnapshot): Pair<MediaChangeResult, DiskMutationEffect?> {
        beforeApply?.invoke()
        return when (change) {
            is MediaChange.DeleteToRecycle -> deleteToRecycle(change.paths, snapshot)
            is MediaChange.DeletePermanently -> deletePermanently(change.paths, snapshot)
            is MediaChange.RestoreFromRecycle -> restore(change.paths, snapshot)
            MediaChange.EmptyRecycle -> emptyRecycle(snapshot)
            is MediaChange.Copy -> copyItems(
                change.paths,
                change.destinationFolder,
                snapshot,
                change.conflicts,
            )
            is MediaChange.Move -> moveItems(
                change.paths,
                change.destinationFolder,
                snapshot,
                change.conflicts,
            )
            is MediaChange.Rename -> renameItem(change.path, change.newDisplayName, snapshot)
            is MediaChange.Rotate -> rotateItems(change.paths, change.degreesClockwise, snapshot)
            is MediaChange.Resize -> resizeItems(change.paths, change.maxWidth, change.maxHeight, snapshot)
            is MediaChange.FixTakenAt ->
                fixTakenAt(change.paths, change.takenAtEpochMs, change.setModifiedTime, snapshot)
            is MediaChange.DeleteEmptyFolders -> deleteEmptyFolders(change.folderPaths)
            is MediaChange.DeleteFoldersToRecycle -> deleteFoldersToRecycle(change.folderPaths, snapshot)
            is MediaChange.CopyFolder -> copyFolder(change.folderPath, change.destinationParent, snapshot)
            is MediaChange.MoveFolder -> moveFolder(change.folderPath, change.destinationParent, snapshot)
            is MediaChange.Hide,
            is MediaChange.Unhide,
            is MediaChange.Exclude,
            is MediaChange.Unexclude,
            -> MediaChangeResult(ok = true, userOnly = true) to null
        }
    }

    private fun deleteToRecycle(
        paths: List<String>,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val byId = snapshot.items.associateBy { it.id }
        val removed = LinkedHashSet<String>()
        // Ids that left the disk for good (already in the bin). Moved files stay out of this
        // set: the host uses it to drop selection and favourites, and a move still has a row.
        val permanentlyRemoved = LinkedHashSet<String>()
        val prefixes = LinkedHashSet<String>()
        val upserted = ArrayList<MediaItem>()
        val remap = LinkedHashMap<String, String>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = runCatching { normalizeAbsolutePath(raw) }.getOrNull()
            // A path that cannot be an absolute file path must never make the whole change
            // throw before any disk work: it is one refused target, not a broken operation.
            if (id == null || isProtectedDeleteTarget(id)) {
                failures++
                continue
            }
            if (isUnderRecycle(id, recycleRootPath)) {
                // Already in recycle: permanent delete. Same root guard as DeletePermanently —
                // this branch used to recurse into the recycle root and delete the bin itself.
                val file = File(id)
                val directory = file.isDirectory
                if (deleteRecursivelyQuiet(file)) {
                    removed.add(id)
                    permanentlyRemoved.add(id)
                    affected.add(parentFolderPath(id))
                    if (directory) prefixes.add(id)
                } else {
                    failures++
                }
                continue
            }
            val source = File(id)
            if (!source.isFile) {
                failures++
                continue
            }
            val destPath = toRecyclePath(primaryStorage, id)
            val dest = uniqueDestination(File(destPath))
            if (!moveFileExact(source, dest)) {
                failures++
                continue
            }
            val old = byId[id]
            val moved = mediaItemFromFile(
                dest,
                underNomedia = old?.underNomedia ?: false,
                mediaStoreId = null,
                takenAt = old?.takenAt,
                durationMs = old?.durationMs,
                kindOverride = old?.kind,
            )
            removed.add(id)
            upserted.add(moved)
            remap[id] = moved.id
            affected.add(parentFolderPath(id))
            affected.add(moved.folderPath)
        }
        if (removed.isEmpty() && upserted.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_recycle_move_failed) to null
        }
        val messageRes = if (failures > 0) R.string.error_recycle_move_partial else null
        return MediaChangeResult(
            ok = true,
            messageRes = messageRes,
            messageCount = failures,
            affectedFolderPaths = affected,
            pathRemap = remap,
            removedIds = permanentlyRemoved,
            removedPrefixes = prefixes,
        ) to DiskMutationEffect(
            removedIds = removed,
            upserted = upserted,
            pathRemap = remap,
            removedPrefixes = prefixes,
        )
    }

    /**
     * Permanently deletes [paths] and reports exactly what left the index.
     *
     * A path may be a directory: the recursive delete takes the whole subtree, so every row
     * below it has to leave the snapshot in the same pass. Storage roots and the recycle root
     * are refused instead of emptied, and an unusable path is a counted failure rather than a
     * throw — this used to escape the executor and take the whole process down.
     */
    private fun deletePermanently(
        paths: List<String>,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val removed = LinkedHashSet<String>()
        val prefixes = LinkedHashSet<String>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = runCatching { normalizeAbsolutePath(raw) }.getOrNull()
            if (id == null || isProtectedDeleteTarget(id)) {
                failures++
                continue
            }
            val target = File(id)
            val directory = target.isDirectory
            if (!deleteRecursivelyQuiet(target)) {
                failures++
                continue
            }
            removed.add(id)
            affected.add(parentFolderPath(id))
            if (!directory) continue
            prefixes.add(id)
            for (item in snapshot.items) {
                if (item.id == id || item.id.startsWith("$id/")) {
                    removed.add(item.id)
                    affected.add(item.folderPath)
                }
            }
        }
        if (removed.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_delete_failed) to null
        }
        val messageRes = if (failures > 0) R.string.error_delete_partial else null
        return MediaChangeResult(
            ok = true,
            messageRes = messageRes,
            messageCount = failures,
            affectedFolderPaths = affected,
            removedIds = removed,
            removedPrefixes = prefixes,
        ) to DiskMutationEffect(removedIds = removed, removedPrefixes = prefixes)
    }

    /**
     * Roots a media change must never delete: the filesystem root, a storage volume root and
     * the recycle bin itself (that one has its own "empty" change).
     */
    private fun isProtectedDeleteTarget(path: String): Boolean {
        if (path == "/") return true
        if (path == normalizeAbsolutePath(recycleRootPath)) return true
        if (path == normalizeAbsolutePath(primaryStorage)) return true
        if (File(path).parentFile == null) return true
        val parts = path.split('/').filter { it.isNotEmpty() }
        if (parts.firstOrNull() != "storage") return false
        return when {
            parts.size == 1 -> true
            parts[1] == "emulated" -> parts.size <= 3
            else -> parts.size <= 2
        }
    }

    private fun restore(
        paths: List<String>,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val byId = snapshot.items.associateBy { it.id }
        val removed = LinkedHashSet<String>()
        val upserted = ArrayList<MediaItem>()
        val remap = LinkedHashMap<String, String>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            if (!isUnderRecycle(id, recycleRootPath)) {
                failures++
                continue
            }
            val original = fromRecyclePath(primaryStorage, id)
            if (original == null) {
                failures++
                continue
            }
            val source = File(id)
            if (!source.isFile) {
                failures++
                continue
            }
            val dest = uniqueDestination(File(original))
            if (!moveFileExact(source, dest)) {
                failures++
                continue
            }
            val old = byId[id]
            val restored = mediaItemFromFile(
                dest,
                underNomedia = old?.underNomedia ?: false,
                mediaStoreId = null,
                takenAt = old?.takenAt,
                durationMs = old?.durationMs,
                kindOverride = old?.kind,
            )
            removed.add(id)
            upserted.add(restored)
            remap[id] = restored.id
            affected.add(parentFolderPath(id))
            affected.add(restored.folderPath)
        }
        if (removed.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_restore_failed) to null
        }
        val messageRes = if (failures > 0) R.string.error_restore_partial else null
        return MediaChangeResult(
            ok = true,
            messageRes = messageRes,
            messageCount = failures,
            affectedFolderPaths = affected,
            pathRemap = remap,
        ) to DiskMutationEffect(removedIds = removed, upserted = upserted, pathRemap = remap)
    }

    private fun emptyRecycle(
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val root = File(recycleRootPath)
        val items = recycleItems(snapshot.items, recycleRootPath)
        val present = items.map { it.id }.filter { File(it).exists() }
        val removed = LinkedHashSet<String>()
        var failures = 0
        if (deleteRecursivelyQuiet(root)) {
            for (id in present) {
                if (!File(id).exists()) removed.add(id) else failures++
            }
        } else {
            for (id in present) {
                if (deleteRecursivelyQuiet(File(id))) removed.add(id) else failures++
            }
        }
        if (!root.exists()) root.mkdirs()
        if (removed.isEmpty() && (present.isNotEmpty() || failures > 0)) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_empty_recycle_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_delete_partial else null,
            messageCount = failures,
            affectedFolderPaths = setOf(recycleRootPath),
            removedIds = removed,
        ) to DiskMutationEffect(removedIds = removed)
    }

    private fun copyItems(
        paths: List<String>,
        destinationFolder: String,
        snapshot: IndexSnapshot,
        conflicts: ConflictPolicy?,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val destFolder = normalizeAbsolutePath(destinationFolder)
        val destination = File(destFolder)
        // A typo'd path used to be created by ensureParentDirectories, which put the copies
        // into a folder the user could not see in the app. Refuse instead of inventing it.
        if (!destination.isDirectory) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_missing) to null
        }
        val policy = conflicts ?: ConflictPolicy.Rename
        val byId = snapshot.items.associateBy { it.id }
        val preexisting = destination.list()?.toSet() ?: emptySet()
        val written = HashSet<String>()
        val upserted = ArrayList<MediaItem>()
        val affected = linkedSetOf(destFolder)
        var failures = 0
        var skipped = 0
        var renamed = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val source = File(id)
            if (!source.isFile) {
                failures++
                continue
            }
            if (isDescendantPath(destFolder, id)) {
                failures++
                continue
            }
            val desired = File(destFolder, source.name)
            val target = resolveBatchTarget(desired, policy, preexisting, written) ?: run {
                skipped++
                null
            }
            if (target == null) continue
            val replacing = target.name in preexisting && target.name !in written &&
                policy == ConflictPolicy.Replace
            val copied = if (replacing && target.exists()) {
                copyReplacing(source, target)
            } else if (copyFileExact(source, target)) {
                target
            } else {
                null
            }
            if (copied == null) {
                failures++
                continue
            }
            written.add(copied.name)
            if (copied.name != source.name) renamed++
            val old = byId[id]
            upserted.add(
                mediaItemFromFile(
                    copied,
                    underNomedia = false,
                    mediaStoreId = null,
                    takenAt = old?.takenAt,
                    durationMs = old?.durationMs,
                    kindOverride = old?.kind,
                ),
            )
        }
        if (upserted.isEmpty() && skipped == 0) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_copy_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_copy_partial else null,
            messageCount = failures,
            affectedFolderPaths = affected,
            skippedCount = skipped,
            renamedCount = renamed,
        ) to DiskMutationEffect(upserted = upserted)
    }


    private fun moveItems(
        paths: List<String>,
        destinationFolder: String,
        snapshot: IndexSnapshot,
        conflicts: ConflictPolicy?,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val destFolder = normalizeAbsolutePath(destinationFolder)
        val destination = File(destFolder)
        if (!destination.isDirectory) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_missing) to null
        }
        val policy = conflicts ?: ConflictPolicy.Rename
        val byId = snapshot.items.associateBy { it.id }
        val preexisting = destination.list()?.toSet() ?: emptySet()
        val written = HashSet<String>()
        val removed = LinkedHashSet<String>()
        val upserted = ArrayList<MediaItem>()
        val remap = LinkedHashMap<String, String>()
        val affected = linkedSetOf(destFolder)
        var failures = 0
        var skipped = 0
        var renamed = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val source = File(id)
            if (!source.isFile) {
                failures++
                continue
            }
            if (isDescendantPath(destFolder, id)) {
                failures++
                continue
            }
            val desired = File(destFolder, source.name)
            val target = resolveBatchTarget(desired, policy, preexisting, written) ?: run {
                skipped++
                null
            }
            if (target == null) continue
            val replacing = target.name in preexisting && target.name !in written &&
                policy == ConflictPolicy.Replace
            val movedOk = if (replacing && target.exists()) {
                replaceFileWith(source, target)
            } else {
                moveFileExact(source, target)
            }
            if (!movedOk) {
                failures++
                continue
            }
            written.add(target.name)
            if (target.name != source.name) renamed++
            val old = byId[id]
            val moved = mediaItemFromFile(
                target,
                underNomedia = old?.underNomedia ?: false,
                mediaStoreId = null,
                takenAt = old?.takenAt,
                durationMs = old?.durationMs,
                kindOverride = old?.kind,
            )
            removed.add(id)
            upserted.add(moved)
            remap[id] = moved.id
            affected.add(parentFolderPath(id))
        }
        if (removed.isEmpty() && skipped == 0) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_move_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_move_partial else null,
            messageCount = failures,
            affectedFolderPaths = affected,
            pathRemap = remap,
            skippedCount = skipped,
            renamedCount = renamed,
        ) to DiskMutationEffect(removedIds = removed, upserted = upserted, pathRemap = remap)
    }

    private fun renameItem(
        path: String,
        newDisplayName: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val id = normalizeAbsolutePath(path)
        val name = newDisplayName.trim()
        if (name.isEmpty() || name.contains('/') || name == "." || name == "..") {
            return MediaChangeResult(ok = false, messageRes = R.string.error_name_invalid) to null
        }
        val source = File(id)
        if (!source.isFile) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_file_missing) to null
        }
        val parent = source.parentFile
            ?: return MediaChangeResult(ok = false, messageRes = R.string.error_rename_failed) to null
        val dest = File(parent, name)
        val destId = normalizeAbsolutePath(dest.absolutePath)
        if (dest.exists() && destId != id) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_rename_failed) to null
        }
        if (destId == id) {
            return MediaChangeResult(
                ok = true,
                affectedFolderPaths = setOf(parentFolderPath(id)),
            ) to DiskMutationEffect()
        }
        if (!moveFileExact(source, dest)) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_rename_failed) to null
        }
        val old = snapshot.items.find { it.id == id }
        val renamed = mediaItemFromFile(
            dest,
            underNomedia = old?.underNomedia ?: false,
            mediaStoreId = null,
            takenAt = old?.takenAt,
            durationMs = old?.durationMs,
            kindOverride = old?.kind,
        )
        return MediaChangeResult(
            ok = true,
            affectedFolderPaths = setOf(renamed.folderPath),
            pathRemap = mapOf(id to renamed.id),
        ) to DiskMutationEffect(
            removedIds = setOf(id),
            upserted = listOf(renamed),
            pathRemap = mapOf(id to renamed.id),
        )
    }

    private fun rotateItems(
        paths: List<String>,
        degreesClockwise: Int,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val editor = imageEditor
            ?: return MediaChangeResult(ok = false, messageRes = R.string.error_rotate_unavailable) to null
        val degrees = ((degreesClockwise % 360) + 360) % 360
        if (degrees == 0) {
            return MediaChangeResult(ok = true, messageRes = R.string.error_rotate_noop) to DiskMutationEffect()
        }
        val byId = snapshot.items.associateBy { it.id }
        val upserted = ArrayList<MediaItem>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val item = byId[id]
            if (item == null || item.kind == MediaKind.Video ||
                inPlaceEditRefused(extensionOf(id), item.kind)
            ) {
                failures++
                continue
            }
            val file = File(id)
            if (!editor.rotateInPlace(file, degrees)) {
                failures++
                continue
            }
            upserted.add(
                item.copy(
                    sizeBytes = file.length(),
                    modifiedAt = file.lastModified().coerceAtLeast(0L),
                ),
            )
            affected.add(item.folderPath)
        }
        if (upserted.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_rotate_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_rotate_partial else null,
            messageCount = failures,
            affectedFolderPaths = affected,
        ) to DiskMutationEffect(upserted = upserted)
    }

    private fun resizeItems(
        paths: List<String>,
        maxWidth: Int,
        maxHeight: Int,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val editor = imageEditor
            ?: return MediaChangeResult(ok = false, messageRes = R.string.error_resize_unavailable) to null
        if (maxWidth <= 0 || maxHeight <= 0) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_resize_invalid) to null
        }
        val byId = snapshot.items.associateBy { it.id }
        val upserted = ArrayList<MediaItem>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val item = byId[id]
            if (item == null || item.kind == MediaKind.Video ||
                inPlaceEditRefused(extensionOf(id), item.kind)
            ) {
                failures++
                continue
            }
            val file = File(id)
            if (!editor.resizeInPlace(file, maxWidth, maxHeight)) {
                failures++
                continue
            }
            upserted.add(
                item.copy(
                    sizeBytes = file.length(),
                    modifiedAt = file.lastModified().coerceAtLeast(0L),
                ),
            )
            affected.add(item.folderPath)
        }
        if (upserted.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_resize_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_resize_partial else null,
            messageCount = failures,
            affectedFolderPaths = affected,
        ) to DiskMutationEffect(upserted = upserted)
    }

    /**
     * Stamps one instant on every still in [paths] (D079).
     *
     * The instant comes from the date-and-time dialog, so a whole selection can be folded onto
     * one moment: "these were all taken at the same party". A file whose EXIF write fails is
     * counted as a failure and keeps its old row, because patching it would show a date the
     * file does not have.
     */
    private fun fixTakenAt(
        paths: List<String>,
        takenAtEpochMs: Long,
        setModifiedTime: Boolean,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val editor = imageEditor
        val byId = snapshot.items.associateBy { it.id }
        val upserted = ArrayList<MediaItem>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val item = byId[id]
            if (item == null || item.kind == MediaKind.Video) {
                failures++
                continue
            }
            // The file is the truth: a row that says "changed" while the EXIF still holds the
            // old date is worse than a failure the user can see, so an unwritten file counts
            // as a failure and is left out of the patch.
            val file = File(id)
            if (editor == null || !editor.writeTakenAt(file, takenAtEpochMs)) {
                failures++
                continue
            }
            // Optional second change (D084). The grid's default order is date modified, so a
            // library that sorts that way would otherwise not move the photo at all. A refused
            // setLastModified is not a failure: the capture date, the part the user asked for,
            // did land.
            val modified = if (setModifiedTime && file.setLastModified(takenAtEpochMs)) {
                takenAtEpochMs
            } else {
                item.modifiedAt
            }
            upserted.add(item.copy(takenAt = takenAtEpochMs, modifiedAt = modified))
            affected.add(item.folderPath)
        }
        if (upserted.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_taken_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_taken_partial else null,
            messageCount = failures,
            affectedFolderPaths = affected,
        ) to DiskMutationEffect(upserted = upserted)
    }

    private fun deleteEmptyFolders(
        folderPaths: List<String>,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in folderPaths) {
            val path = normalizeAbsolutePath(raw)
            if (isUnderRecycle(path, recycleRootPath)) {
                failures++
                continue
            }
            val dir = File(path)
            if (!dir.isDirectory) {
                failures++
                continue
            }
            val children = dir.listFiles()
            if (children != null && children.isNotEmpty()) {
                failures++
                continue
            }
            if (!dir.delete()) {
                failures++
                continue
            }
            affected.add(parentFolderPath(path))
        }
        if (affected.isEmpty() && failures > 0) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_empty_folder_delete_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_empty_folder_delete_partial else null,
            messageCount = failures,
            affectedFolderPaths = affected,
        ) to DiskMutationEffect()
    }

    private fun deleteFoldersToRecycle(
        folderPaths: List<String>,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val ids = snapshot.items
            .filter { item ->
                folderPaths.any { folder ->
                    val f = normalizeAbsolutePath(folder)
                    item.folderPath == f || item.id.startsWith("$f/")
                }
            }
            .map { it.id }
        return deleteToRecycle(ids, snapshot)
    }

    private fun copyFolder(
        folderPath: String,
        destinationParent: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val sourceFolder = normalizeAbsolutePath(folderPath)
        val destParent = normalizeAbsolutePath(destinationParent)
        if (!File(destParent).isDirectory) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_missing) to null
        }
        if (isDescendantPath(destParent, sourceFolder)) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_descendant) to null
        }
        val name = sourceFolder.substringAfterLast('/')
        val destFolder = normalizeAbsolutePath("$destParent/$name")
        if (File(destFolder).exists()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_exists) to null
        }
        val files = listMediaFilesRecursively(File(sourceFolder))
        if (files.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_folder_copy_empty) to null
        }
        val byId = snapshot.items.associateBy { it.id }
        val upserted = ArrayList<MediaItem>()
        var failures = 0
        for (file in files) {
            val relative = relativeUnder(sourceFolder, file)
            if (relative.isEmpty()) {
                failures++
                continue
            }
            val dest = File(destFolder, relative)
            if (!copyFileExact(file, dest)) {
                failures++
                continue
            }
            val old = byId[normalizeAbsolutePath(file.absolutePath)]
            upserted.add(
                mediaItemFromFile(
                    dest,
                    underNomedia = false,
                    takenAt = old?.takenAt,
                    durationMs = old?.durationMs,
                    kindOverride = old?.kind,
                ),
            )
        }
        if (upserted.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_folder_copy_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_copy_partial else null,
            messageCount = failures,
            affectedFolderPaths = setOf(destFolder),
        ) to DiskMutationEffect(upserted = upserted)
    }

    private fun moveFolder(
        folderPath: String,
        destinationParent: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val sourceFolder = normalizeAbsolutePath(folderPath)
        val destParent = normalizeAbsolutePath(destinationParent)
        if (!File(destParent).isDirectory) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_missing) to null
        }
        if (isDescendantPath(destParent, sourceFolder)) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_descendant) to null
        }
        val name = sourceFolder.substringAfterLast('/')
        val destFolder = normalizeAbsolutePath("$destParent/$name")
        if (File(destFolder).exists()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_dest_exists) to null
        }
        val sourceDir = File(sourceFolder)
        if (!sourceDir.isDirectory) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_folder_move_empty) to null
        }
        val sameVolume = volumeRootOf(sourceFolder) == volumeRootOf(destFolder)
        if (sameVolume && sourceDir.renameTo(File(destFolder))) {
            return movedDirectoryResult(sourceFolder, destFolder, snapshot)
        }
        return moveFolderFileByFile(sourceFolder, destFolder, snapshot)
    }

    private fun movedDirectoryResult(
        sourceFolder: String,
        destFolder: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect> {
        val remap = LinkedHashMap<String, String>()
        remap[sourceFolder] = destFolder
        val removed = LinkedHashSet<String>()
        val upserted = ArrayList<MediaItem>()
        val seen = HashSet<String>()
        for (item in snapshot.items) {
            if (item.id != sourceFolder && !item.id.startsWith("$sourceFolder/")) continue
            val relative = item.id.removePrefix(sourceFolder)
            val newId = normalizeAbsolutePath(destFolder + relative)
            remap[item.id] = newId
            removed.add(item.id)
            seen.add(newId)
            val file = File(newId)
            upserted.add(
                item.copy(
                    id = newId,
                    displayName = newId.substringAfterLast('/'),
                    folderPath = parentFolderPath(newId),
                    sizeBytes = if (file.isFile) file.length() else item.sizeBytes,
                    modifiedAt = if (file.isFile) file.lastModified().coerceAtLeast(0L) else item.modifiedAt,
                ),
            )
        }
        for (file in listMediaFilesRecursively(File(destFolder))) {
            val id = normalizeAbsolutePath(file.absolutePath)
            if (id in seen) continue
            upserted.add(mediaItemFromFile(file))
        }
        return MediaChangeResult(
            ok = true,
            affectedFolderPaths = setOf(sourceFolder, destFolder),
            pathRemap = remap,
        ) to DiskMutationEffect(removedIds = removed, upserted = upserted, pathRemap = remap)
    }

    private fun moveFolderFileByFile(
        sourceFolder: String,
        destFolder: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val files = listMediaFilesRecursively(File(sourceFolder))
        if (files.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_folder_move_empty) to null
        }
        val byId = snapshot.items.associateBy { it.id }
        val removed = LinkedHashSet<String>()
        val upserted = ArrayList<MediaItem>()
        val remap = LinkedHashMap<String, String>()
        remap[sourceFolder] = destFolder
        var failures = 0
        for (file in files) {
            val relative = relativeUnder(sourceFolder, file)
            if (relative.isEmpty()) {
                failures++
                continue
            }
            val dest = File(destFolder, relative)
            val sourceId = normalizeAbsolutePath(file.absolutePath)
            if (!moveFileExact(file, dest)) {
                failures++
                continue
            }
            val newId = normalizeAbsolutePath(dest.absolutePath)
            val old = byId[sourceId]
            val moved = if (old == null) {
                mediaItemFromFile(dest)
            } else {
                old.copy(
                    id = newId,
                    displayName = dest.name,
                    folderPath = parentFolderPath(newId),
                    sizeBytes = dest.length(),
                    modifiedAt = dest.lastModified().coerceAtLeast(0L),
                )
            }
            removed.add(sourceId)
            upserted.add(moved)
            remap[sourceId] = newId
        }
        if (failures == 0) removeEmptyDirectories(File(sourceFolder))
        if (upserted.isEmpty()) {
            return MediaChangeResult(ok = false, messageRes = R.string.error_move_failed) to null
        }
        return MediaChangeResult(
            ok = true,
            messageRes = if (failures > 0) R.string.error_move_partial else null,
            messageCount = failures,
            affectedFolderPaths = setOf(sourceFolder, destFolder),
            pathRemap = remap,
        ) to DiskMutationEffect(removedIds = removed, upserted = upserted, pathRemap = remap)
    }
}

/** Copies [source] onto the existing [dest] via a temp file, leaving [source] in place. */
private fun copyReplacing(source: File, dest: File): File? {
    val parent = dest.parentFile ?: return null
    val temp = File(parent, ".${dest.name}.${System.nanoTime()}.copying")
    if (!copyFileExact(source, temp)) return null
    if (!replaceFileWith(temp, dest)) {
        if (temp.exists()) temp.delete()
        return null
    }
    return if (dest.isFile) dest else null
}

private fun relativeUnder(root: String, file: File): String {
    val path = normalizeAbsolutePath(file.absolutePath)
    val base = normalizeAbsolutePath(root)
    if (path == base) return ""
    if (!path.startsWith("$base/")) return ""
    return path.removePrefix("$base/")
}

private fun removeEmptyDirectories(dir: File) {
    if (!dir.isDirectory) return
    dir.listFiles()?.forEach { child ->
        if (child.isDirectory) removeEmptyDirectories(child)
    }
    if (dir.listFiles()?.isEmpty() != false) dir.delete()
}

/**
 * Turns a desired destination into the file the copy will actually write, or null when the
 * policy is "skip". Rename falls back to the historical uniquifier, so an operation with no
 * conflict behaves exactly as before.
 */
fun resolveTarget(desired: File, policy: ConflictPolicy): File? {
    if (!desired.exists()) return desired
    return when (policy) {
        ConflictPolicy.Rename -> uniqueDestination(desired)
        ConflictPolicy.Skip -> null
        ConflictPolicy.Replace -> desired
    }
}

/**
 * Replace applies only to names that already existed before this batch.
 * A name written earlier in the same batch is given a unique destination instead,
 * so the batch cannot delete a file it just wrote.
 */
fun resolveBatchTarget(
    desired: File,
    policy: ConflictPolicy,
    preexisting: Set<String>,
    written: Set<String>,
): File? {
    val name = desired.name
    if (name in written) return uniqueDestination(desired)
    if (name !in preexisting) return desired
    return when (policy) {
        ConflictPolicy.Rename -> uniqueDestination(desired)
        ConflictPolicy.Skip -> null
        ConflictPolicy.Replace -> desired
    }
}

/** Android-backed image edits; null in JVM tests. */
interface ImageFileEditor {
    fun rotateInPlace(file: File, degreesClockwise: Int): Boolean
    fun resizeInPlace(file: File, maxWidth: Int, maxHeight: Int): Boolean
    fun writeTakenAt(file: File, takenAtEpochMs: Long): Boolean
}
