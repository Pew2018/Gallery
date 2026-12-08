package org.fossify.gallery.next.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fossify.gallery.next.index.normalizeAbsolutePath

@Serializable
data class FavoriteFolderEntry(
    val path: String,
    val addedAt: Long,
)

@Serializable
data class FavoriteFoldersFile(
    val format: String = FORMAT_FAVORITE_FOLDERS,
    val version: Int = TRANSFER_VERSION,
    val folders: List<FavoriteFolderEntry> = emptyList(),
)

internal val TransferJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

fun encodeFavoriteFolders(folders: Collection<FavoriteFolderEntry>): ByteArray {
    val normalized = linkedMapOf<String, Long>()
    for (entry in folders) {
        val path = normalizeAbsolutePath(entry.path)
        if (path.isEmpty() || !path.startsWith("/")) continue
        val addedAt = entry.addedAt.takeIf { it >= 0L } ?: 0L
        normalized.putIfAbsent(path, addedAt)
    }
    val payload = FavoriteFoldersFile(
        format = FORMAT_FAVORITE_FOLDERS,
        version = TRANSFER_VERSION,
        folders = normalized.map { FavoriteFolderEntry(it.key, it.value) },
    )
    return TransferJson.encodeToString(FavoriteFoldersFile.serializer(), payload)
        .toByteArray(Charsets.UTF_8)
}

fun decodeFavoriteFolders(bytes: ByteArray): List<FavoriteFolderEntry> {
    val decoded = try {
        TransferJson.decodeFromString(FavoriteFoldersFile.serializer(), bytes.toString(Charsets.UTF_8))
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "favorite folders json")
    }
    if (decoded.format != FORMAT_FAVORITE_FOLDERS) {
        throw BackupCorruptException("favorite folders format")
    }
    if (decoded.version != TRANSFER_VERSION) {
        throw BackupCorruptException("favorite folders version")
    }
    val out = linkedMapOf<String, Long>()
    for (entry in decoded.folders) {
        if (entry.addedAt < 0L) throw BackupCorruptException("favorite folders addedAt")
        val path = normalizeAbsolutePath(entry.path)
        if (path.isEmpty() || !path.startsWith("/")) {
            throw BackupCorruptException("favorite folders path")
        }
        out.putIfAbsent(path, entry.addedAt)
    }
    return out.map { FavoriteFolderEntry(it.key, it.value) }
}
