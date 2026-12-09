package org.fossify.gallery.next.files

import java.io.File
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
    data class Copy(val paths: List<String>, val destinationFolder: String) : MediaChange()
    data class Move(val paths: List<String>, val destinationFolder: String) : MediaChange()
    data class Rename(val path: String, val newDisplayName: String) : MediaChange()
    data class Rotate(val paths: List<String>, val degreesClockwise: Int) : MediaChange()
    data class Resize(val paths: List<String>, val maxWidth: Int, val maxHeight: Int) : MediaChange()
    data class FixTakenAt(val paths: List<String>, val takenAtEpochMs: Long) : MediaChange()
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
    val message: String? = null,
    val affectedFolderPaths: Set<String> = emptySet(),
    /** User-table-only changes (hide/exclude) — no snapshot patch. */
    val userOnly: Boolean = false,
    val hiddenPaths: Set<String>? = null,
    val excludedPrefixes: List<String>? = null,
    val pathRemap: Map<String, String> = emptyMap(),
    /** File ids removed by a permanent delete. Empty for every other change. */
    val removedIds: Set<String> = emptySet(),
)

data class DiskMutationEffect(
    val removedIds: Set<String> = emptySet(),
    val upserted: List<MediaItem> = emptyList(),
    val pathRemap: Map<String, String> = emptyMap(),
)

fun patchSnapshot(
    snapshot: IndexSnapshot,
    effect: DiskMutationEffect,
    generation: Long,
    scannedAt: Long = snapshot.scannedAt,
): IndexSnapshot {
    if (effect.removedIds.isEmpty() && effect.upserted.isEmpty() && effect.pathRemap.isEmpty()) {
        return snapshot.copy(generation = generation, complete = true, scannedAt = scannedAt)
    }
    val remapped = snapshot.items.mapNotNull { item ->
        when {
            item.id in effect.removedIds -> null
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
 * [imageEditor] is optional; when null, rotate/resize return a failure message.
 */
class FileMediaChangeExecutor(
    private val primaryStorage: String,
    private val recycleRootPath: String = recycleRoot(primaryStorage),
    private val imageEditor: ImageFileEditor? = null,
) {
    fun apply(change: MediaChange, snapshot: IndexSnapshot): Pair<MediaChangeResult, DiskMutationEffect?> {
        return when (change) {
            is MediaChange.DeleteToRecycle -> deleteToRecycle(change.paths, snapshot)
            is MediaChange.DeletePermanently -> deletePermanently(change.paths)
            is MediaChange.RestoreFromRecycle -> restore(change.paths, snapshot)
            MediaChange.EmptyRecycle -> emptyRecycle(snapshot)
            is MediaChange.Copy -> copyItems(change.paths, change.destinationFolder, snapshot)
            is MediaChange.Move -> moveItems(change.paths, change.destinationFolder, snapshot)
            is MediaChange.Rename -> renameItem(change.path, change.newDisplayName, snapshot)
            is MediaChange.Rotate -> rotateItems(change.paths, change.degreesClockwise, snapshot)
            is MediaChange.Resize -> resizeItems(change.paths, change.maxWidth, change.maxHeight, snapshot)
            is MediaChange.FixTakenAt -> fixTakenAt(change.paths, change.takenAtEpochMs, snapshot)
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
        val upserted = ArrayList<MediaItem>()
        val remap = LinkedHashMap<String, String>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            if (isUnderRecycle(id, recycleRootPath)) {
                // Already in recycle: permanent delete.
                val file = File(id)
                if (deleteRecursivelyQuiet(file)) {
                    removed.add(id)
                    affected.add(parentFolderPath(id))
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
            val dest = File(destPath)
            val unique = uniqueDestination(dest)
            if (!moveFilePreservingTime(source, unique)) {
                failures++
                continue
            }
            val old = byId[id]
            val moved = mediaItemFromFile(
                unique,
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
            return MediaChangeResult(ok = false, message = "无法移入回收站") to null
        }
        val message = if (failures > 0) "部分项目未能移入回收站（$failures）" else null
        return MediaChangeResult(
            ok = true,
            message = message,
            affectedFolderPaths = affected,
            pathRemap = remap,
        ) to DiskMutationEffect(removedIds = removed, upserted = upserted, pathRemap = remap)
    }

    private fun deletePermanently(
        paths: List<String>,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val removed = LinkedHashSet<String>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            if (deleteRecursivelyQuiet(File(id))) {
                removed.add(id)
                affected.add(parentFolderPath(id))
            } else {
                failures++
            }
        }
        if (removed.isEmpty()) {
            return MediaChangeResult(ok = false, message = "无法删除") to null
        }
        val message = if (failures > 0) "部分项目未能删除（$failures）" else null
        return MediaChangeResult(
            ok = true,
            message = message,
            affectedFolderPaths = affected,
            removedIds = removed,
        ) to DiskMutationEffect(removedIds = removed)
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
            if (!moveFilePreservingTime(source, dest)) {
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
            return MediaChangeResult(ok = false, message = "无法恢复") to null
        }
        val message = if (failures > 0) "部分项目未能恢复（$failures）" else null
        return MediaChangeResult(
            ok = true,
            message = message,
            affectedFolderPaths = affected,
            pathRemap = remap,
        ) to DiskMutationEffect(removedIds = removed, upserted = upserted, pathRemap = remap)
    }

    private fun emptyRecycle(
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val root = File(recycleRootPath)
        val items = recycleItems(snapshot.items, recycleRootPath)
        val removed = items.mapTo(LinkedHashSet()) { it.id }
        if (!deleteRecursivelyQuiet(root)) {
            // Still try to clear whatever remains listed.
            var ok = true
            for (item in items) {
                if (!deleteRecursivelyQuiet(File(item.id))) ok = false
            }
            if (!ok && removed.isEmpty()) {
                return MediaChangeResult(ok = false, message = "无法清空回收站") to null
            }
        }
        root.mkdirs()
        return MediaChangeResult(
            ok = true,
            affectedFolderPaths = setOf(recycleRootPath),
        ) to DiskMutationEffect(removedIds = removed)
    }

    private fun copyItems(
        paths: List<String>,
        destinationFolder: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val destFolder = normalizeAbsolutePath(destinationFolder)
        val byId = snapshot.items.associateBy { it.id }
        val upserted = ArrayList<MediaItem>()
        val affected = linkedSetOf(destFolder)
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val source = File(id)
            if (!source.isFile) {
                failures++
                continue
            }
            val dest = File(destFolder, source.name)
            val copied = copyFilePreservingTime(source, dest)
            if (copied == null) {
                failures++
                continue
            }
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
        if (upserted.isEmpty()) {
            return MediaChangeResult(ok = false, message = "无法复制") to null
        }
        return MediaChangeResult(
            ok = true,
            message = if (failures > 0) "部分项目未能复制（$failures）" else null,
            affectedFolderPaths = affected,
        ) to DiskMutationEffect(upserted = upserted)
    }

    private fun moveItems(
        paths: List<String>,
        destinationFolder: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val destFolder = normalizeAbsolutePath(destinationFolder)
        val byId = snapshot.items.associateBy { it.id }
        val removed = LinkedHashSet<String>()
        val upserted = ArrayList<MediaItem>()
        val remap = LinkedHashMap<String, String>()
        val affected = linkedSetOf(destFolder)
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val source = File(id)
            if (!source.isFile) {
                failures++
                continue
            }
            val dest = File(destFolder, source.name)
            val unique = uniqueDestination(dest)
            if (!moveFilePreservingTime(source, unique)) {
                failures++
                continue
            }
            val old = byId[id]
            val moved = mediaItemFromFile(
                unique,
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
        if (removed.isEmpty()) {
            return MediaChangeResult(ok = false, message = "无法移动") to null
        }
        return MediaChangeResult(
            ok = true,
            message = if (failures > 0) "部分项目未能移动（$failures）" else null,
            affectedFolderPaths = affected,
            pathRemap = remap,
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
            return MediaChangeResult(ok = false, message = "文件名无效") to null
        }
        val source = File(id)
        if (!source.isFile) {
            return MediaChangeResult(ok = false, message = "文件不存在") to null
        }
        val dest = uniqueDestination(File(source.parentFile, name))
        if (!moveFilePreservingTime(source, dest)) {
            return MediaChangeResult(ok = false, message = "无法重命名") to null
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
            ?: return MediaChangeResult(ok = false, message = "当前环境无法旋转图片") to null
        val degrees = ((degreesClockwise % 360) + 360) % 360
        if (degrees == 0) {
            return MediaChangeResult(ok = true, message = "无需旋转") to DiskMutationEffect()
        }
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
            return MediaChangeResult(ok = false, message = "无法旋转") to null
        }
        return MediaChangeResult(
            ok = true,
            message = if (failures > 0) "部分项目未能旋转（$failures）" else null,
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
            ?: return MediaChangeResult(ok = false, message = "当前环境无法改尺寸") to null
        if (maxWidth <= 0 || maxHeight <= 0) {
            return MediaChangeResult(ok = false, message = "尺寸无效") to null
        }
        val byId = snapshot.items.associateBy { it.id }
        val upserted = ArrayList<MediaItem>()
        val affected = LinkedHashSet<String>()
        var failures = 0
        for (raw in paths) {
            val id = normalizeAbsolutePath(raw)
            val item = byId[id]
            if (item == null || item.kind == MediaKind.Video || item.kind == MediaKind.Svg) {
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
            return MediaChangeResult(ok = false, message = "无法改尺寸") to null
        }
        return MediaChangeResult(
            ok = true,
            message = if (failures > 0) "部分项目未能改尺寸（$failures）" else null,
            affectedFolderPaths = affected,
        ) to DiskMutationEffect(upserted = upserted)
    }

    private fun fixTakenAt(
        paths: List<String>,
        takenAtEpochMs: Long,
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
            if (item == null) {
                failures++
                continue
            }
            if (editor != null && item.kind != MediaKind.Video) {
                editor.writeTakenAt(File(id), takenAtEpochMs)
            }
            upserted.add(item.copy(takenAt = takenAtEpochMs))
            affected.add(item.folderPath)
        }
        if (upserted.isEmpty()) {
            return MediaChangeResult(ok = false, message = "无法修正拍摄时间") to null
        }
        return MediaChangeResult(
            ok = true,
            message = if (failures > 0) "部分项目未能修正（$failures）" else null,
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
            return MediaChangeResult(ok = false, message = "无法删除空文件夹") to null
        }
        return MediaChangeResult(
            ok = true,
            message = if (failures > 0) "部分空文件夹未能删除（$failures）" else null,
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
        val name = sourceFolder.substringAfterLast('/')
        val destFolder = normalizeAbsolutePath("$destParent/$name")
        val ids = snapshot.items.filter { it.folderPath == sourceFolder }.map { it.id }
        if (ids.isEmpty()) {
            // Copy directory tree media recursively from disk.
            val files = listMediaFilesRecursively(File(sourceFolder))
            if (files.isEmpty()) {
                return MediaChangeResult(ok = false, message = "文件夹没有可复制的媒体") to null
            }
            File(destFolder).mkdirs()
            val upserted = ArrayList<MediaItem>()
            for (file in files) {
                val relative = file.absolutePath.removePrefix(sourceFolder).trimStart('/')
                val dest = File(destFolder, relative)
                val copied = copyFilePreservingTime(file, dest) ?: continue
                upserted.add(mediaItemFromFile(copied))
            }
            if (upserted.isEmpty()) {
                return MediaChangeResult(ok = false, message = "无法复制文件夹") to null
            }
            return MediaChangeResult(
                ok = true,
                affectedFolderPaths = setOf(destFolder),
            ) to DiskMutationEffect(upserted = upserted)
        }
        File(destFolder).mkdirs()
        return copyItems(ids, destFolder, snapshot)
    }

    private fun moveFolder(
        folderPath: String,
        destinationParent: String,
        snapshot: IndexSnapshot,
    ): Pair<MediaChangeResult, DiskMutationEffect?> {
        val sourceFolder = normalizeAbsolutePath(folderPath)
        val destParent = normalizeAbsolutePath(destinationParent)
        val name = sourceFolder.substringAfterLast('/')
        val destFolder = normalizeAbsolutePath("$destParent/$name")
        val ids = snapshot.items.filter {
            it.folderPath == sourceFolder || it.id.startsWith("$sourceFolder/")
        }.map { it.id }
        if (ids.isEmpty()) {
            return MediaChangeResult(ok = false, message = "文件夹没有可移动的媒体") to null
        }
        File(destFolder).mkdirs()
        val result = moveItems(ids, destFolder, snapshot)
        // Remap folder-level keys via pathRemap of children; also note old→new folder.
        val folderRemap = mapOf(sourceFolder to destFolder)
        val (changeResult, effect) = result
        if (effect == null) return result
        return changeResult.copy(
            pathRemap = changeResult.pathRemap + folderRemap,
            affectedFolderPaths = changeResult.affectedFolderPaths + sourceFolder + destFolder,
        ) to effect.copy(pathRemap = effect.pathRemap + folderRemap)
    }
}

/** Android-backed image edits; null in JVM tests. */
interface ImageFileEditor {
    fun rotateInPlace(file: File, degreesClockwise: Int): Boolean
    fun resizeInPlace(file: File, maxWidth: Int, maxHeight: Int): Boolean
    fun writeTakenAt(file: File, takenAtEpochMs: Long): Boolean
}
