package org.fossify.gallery.next.backup

import kotlinx.serialization.Serializable
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind

@Serializable
data class PhotoConfigTransferSource(
    val kind: String,
    val path: String? = null,
    val protected: Boolean = false,
)

@Serializable
data class PhotoConfigTransferItem(
    val id: String,
    val name: String,
    val sources: List<PhotoConfigTransferSource> = emptyList(),
)

@Serializable
data class PhotoConfigTransfer(
    val format: String = FORMAT_PHOTO_CONFIGS,
    val version: Int = TRANSFER_VERSION,
    val lastOpenedId: String? = null,
    val configs: List<PhotoConfigTransferItem> = emptyList(),
)

fun photoConfigsFromStore(configs: List<PhotoConfig>, lastOpenedId: String?): PhotoConfigTransfer =
    PhotoConfigTransfer(
        lastOpenedId = lastOpenedId,
        configs = configs.map { config ->
            PhotoConfigTransferItem(
                id = config.id,
                name = config.name,
                sources = config.sources.map { source ->
                    PhotoConfigTransferSource(
                        kind = source.kind.name,
                        path = source.path,
                        protected = source.protected,
                    )
                },
            )
        },
    )

fun encodePhotoConfigs(transfer: PhotoConfigTransfer): ByteArray =
    TransferJson.encodeToString(PhotoConfigTransfer.serializer(), transfer).toByteArray(Charsets.UTF_8)

fun decodePhotoConfigs(bytes: ByteArray): PhotoConfigTransfer {
    val decoded = try {
        TransferJson.decodeFromString(PhotoConfigTransfer.serializer(), bytes.toString(Charsets.UTF_8))
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "photo configs")
    }
    if (decoded.format != FORMAT_PHOTO_CONFIGS) throw BackupCorruptException("photo configs format")
    if (decoded.version != TRANSFER_VERSION) throw BackupCorruptException("photo configs version")
    val ids = linkedSetOf<String>()
    val configs = decoded.configs.map { item ->
        val id = item.id.trim()
        val name = item.name.trim()
        if (id.isEmpty()) throw BackupCorruptException("photo configs id")
        if (!ids.add(id)) throw BackupCorruptException("photo configs id")
        if (name.isEmpty()) throw BackupCorruptException("photo configs name")
        if (item.sources.isEmpty()) throw BackupCorruptException("photo configs sources")
        PhotoConfigTransferItem(
            id = id,
            name = name,
            sources = item.sources.map { source -> source.validated() },
        )
    }
    val last = decoded.lastOpenedId?.trim()?.takeIf { it.isNotEmpty() && it in ids }
    return PhotoConfigTransfer(lastOpenedId = last, configs = configs)
}

fun PhotoConfigTransfer.toPhotoConfigs(): List<PhotoConfig> =
    configs.map { item ->
        PhotoConfig(
            id = item.id,
            name = item.name,
            sources = item.sources.map { source ->
                PhotoSource(
                    kind = PhotoSourceKind.valueOf(source.kind),
                    path = source.path,
                    protected = source.protected,
                )
            },
        )
    }

private fun PhotoConfigTransferSource.validated(): PhotoConfigTransferSource {
    val kind = runCatching { PhotoSourceKind.valueOf(this.kind) }
        .getOrElse { throw BackupCorruptException("photo configs source") }
    return when (kind) {
        PhotoSourceKind.FavoritedFiles -> PhotoConfigTransferSource(
            kind = kind.name,
            path = null,
            protected = protected,
        )
        PhotoSourceKind.Folder -> {
            val path = path?.let { normalizeAbsolutePath(it) }
            if (path.isNullOrEmpty() || !path.startsWith("/")) {
                throw BackupCorruptException("photo configs path")
            }
            PhotoConfigTransferSource(kind = kind.name, path = path, protected = protected)
        }
    }
}
