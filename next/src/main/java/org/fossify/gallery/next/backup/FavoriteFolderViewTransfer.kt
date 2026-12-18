package org.fossify.gallery.next.backup

import kotlinx.serialization.Serializable
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.userdata.AlbumHomePreferences
import org.fossify.gallery.next.userdata.FavoriteFolderPrefs

@Serializable
data class FavoriteFolderViewTransfer(
    val format: String = FORMAT_FAVORITE_FOLDER_VIEW,
    val version: Int = TRANSFER_VERSION,
    val layout: String = AlbumLayout.Grid.name,
    val columnsPortrait: Int = AlbumHomePreferences.DEFAULT_COLUMNS_PORTRAIT,
    val columnsLandscape: Int = AlbumHomePreferences.DEFAULT_COLUMNS_LANDSCAPE,
)

fun encodeFavoriteFolderView(prefs: FavoriteFolderPrefs): ByteArray {
    val payload = FavoriteFolderViewTransfer(
        layout = prefs.layout.name,
        columnsPortrait = prefs.columnsPortrait,
        columnsLandscape = prefs.columnsLandscape,
    )
    return TransferJson.encodeToString(FavoriteFolderViewTransfer.serializer(), payload)
        .toByteArray(Charsets.UTF_8)
}

fun decodeFavoriteFolderView(bytes: ByteArray): FavoriteFolderPrefs {
    val decoded = try {
        TransferJson.decodeFromString(FavoriteFolderViewTransfer.serializer(), bytes.toString(Charsets.UTF_8))
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "favorite folder view")
    }
    if (decoded.format != FORMAT_FAVORITE_FOLDER_VIEW) {
        throw BackupCorruptException("favorite folder view format")
    }
    if (decoded.version != TRANSFER_VERSION) {
        throw BackupCorruptException("favorite folder view version")
    }
    val layout = runCatching { AlbumLayout.valueOf(decoded.layout) }
        .getOrElse { throw BackupCorruptException("favorite folder view layout") }
    if (decoded.columnsPortrait !in AlbumHomePreferences.MIN_COLUMNS..AlbumHomePreferences.MAX_COLUMNS ||
        decoded.columnsLandscape !in AlbumHomePreferences.MIN_COLUMNS..AlbumHomePreferences.MAX_COLUMNS
    ) {
        throw BackupCorruptException("favorite folder view columns")
    }
    return FavoriteFolderPrefs(
        layout = layout,
        columnsPortrait = decoded.columnsPortrait,
        columnsLandscape = decoded.columnsLandscape,
    )
}
