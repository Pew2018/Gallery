package org.fossify.gallery.next.backup

import kotlinx.serialization.Serializable
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.userdata.FolderUserRecord
import org.fossify.gallery.next.userdata.FolderUserState

@Serializable
data class FolderStateTransfer(
    val format: String = FORMAT_FOLDER_STATE,
    val version: Int = TRANSFER_VERSION,
    val order: List<String> = emptyList(),
    val pinned: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
    val excluded: List<String> = emptyList(),
)

fun folderStateFromStore(state: FolderUserState): FolderStateTransfer {
    val order = state.folders.entries
        .filter { it.value.customOrder != null }
        .sortedWith(compareBy<Map.Entry<String, FolderUserRecord>> { it.value.customOrder }.thenBy { it.key })
        .map { it.key }
    val pinned = state.folders.filterValues { it.pinned }.keys.sorted()
    return FolderStateTransfer(
        order = order,
        pinned = pinned,
        hidden = state.hiddenPaths.sorted(),
        excluded = state.excludedPrefixes,
    )
}

fun encodeFolderState(transfer: FolderStateTransfer): ByteArray =
    TransferJson.encodeToString(FolderStateTransfer.serializer(), transfer).toByteArray(Charsets.UTF_8)

fun decodeFolderState(bytes: ByteArray): FolderStateTransfer {
    val decoded = try {
        TransferJson.decodeFromString(FolderStateTransfer.serializer(), bytes.toString(Charsets.UTF_8))
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "folder state")
    }
    if (decoded.format != FORMAT_FOLDER_STATE) throw BackupCorruptException("folder state format")
    if (decoded.version != TRANSFER_VERSION) throw BackupCorruptException("folder state version")
    return FolderStateTransfer(
        order = uniquePaths(decoded.order, "folder state order"),
        pinned = uniquePaths(decoded.pinned, "folder state pinned"),
        hidden = uniquePaths(decoded.hidden, "folder state hidden"),
        excluded = uniquePaths(decoded.excluded, "folder state excluded"),
    )
}

fun FolderStateTransfer.toFolderUserState(): FolderUserState {
    val pinnedSet = pinned.toSet()
    val folders = linkedMapOf<String, FolderUserRecord>()
    order.forEachIndexed { index, path ->
        folders[path] = FolderUserRecord(pinned = path in pinnedSet, customOrder = index)
    }
    for (path in pinned) {
        if (path !in folders) folders[path] = FolderUserRecord(pinned = true)
    }
    return FolderUserState(
        folders = folders,
        hiddenPaths = hidden.toCollection(LinkedHashSet()),
        excludedPrefixes = excluded,
    )
}

private fun uniquePaths(paths: List<String>, reason: String): List<String> {
    val out = linkedSetOf<String>()
    for (raw in paths) {
        val path = normalizeAbsolutePath(raw)
        if (path.isEmpty() || !path.startsWith("/")) throw BackupCorruptException(reason)
        out.add(path)
    }
    return out.toList()
}
