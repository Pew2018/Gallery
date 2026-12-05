package org.fossify.gallery.next.backup

import java.io.File
import org.fossify.gallery.next.security.FileLockStore
import org.fossify.gallery.next.security.LOCKS_SCHEMA_VERSION
import org.fossify.gallery.next.security.LockJson
import org.fossify.gallery.next.security.LocksEnvelope
import org.fossify.gallery.next.userdata.APP_SETTINGS_FILE_NAME
import org.fossify.gallery.next.userdata.APP_SETTINGS_SCHEMA_VERSION
import org.fossify.gallery.next.userdata.AppSettingsFile
import org.fossify.gallery.next.userdata.AppSettingsJson
import org.fossify.gallery.next.userdata.FAVORITES_SCHEMA_VERSION
import org.fossify.gallery.next.userdata.FOLDER_USER_SCHEMA_VERSION
import org.fossify.gallery.next.userdata.FavoriteJson
import org.fossify.gallery.next.userdata.FavoritesEnvelope
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.fossify.gallery.next.userdata.FilePhotoConfigStore
import org.fossify.gallery.next.userdata.FolderUserEnvelope
import org.fossify.gallery.next.userdata.FolderUserJson
import org.fossify.gallery.next.userdata.PHOTO_CONFIG_SCHEMA_VERSION
import org.fossify.gallery.next.userdata.PhotoConfigJson
import org.fossify.gallery.next.userdata.PhotoConfigsEnvelope
import org.fossify.gallery.next.userdata.normalized

data class RestorePreview(
    val folderCount: Int?,
    val fileFavoriteCount: Int?,
    val folderFavoriteCount: Int?,
    val photoConfigCount: Int?,
    val albumHomeKeys: Int?,
    val contentViewKeys: Int?,
    val viewerKeys: Int?,
    val includesLocks: Boolean,
    val includesAppSettings: Boolean,
)

data class ParsedBackup(
    val preview: RestorePreview,
    val userFiles: Map<String, ByteArray>,
    val preferences: Map<String, PreferenceDump>,
)

fun buildUserBackupZip(
    userDir: File,
    albumHomeJson: String,
    contentViewJson: String,
    viewerJson: String,
): ByteArray {
    val entries = linkedMapOf<String, ByteArray>()
    for (name in USER_TABLE_ENTRIES) {
        val file = File(userDir, name)
        val raw = if (file.isFile) file.readBytes() else defaultUserTable(name)
        entries[name] = validateUserTableBytes(name, raw)
    }
    entries[ENTRY_ALBUM_HOME] = preferenceBytes(albumHomeJson)
    entries[ENTRY_CONTENT_VIEW] = preferenceBytes(contentViewJson)
    entries[ENTRY_VIEWER] = preferenceBytes(viewerJson)
    return buildBackupZip(entries)
}

fun previewBackup(bytes: ByteArray): RestorePreview = parseBackup(bytes).preview

fun parseBackup(bytes: ByteArray): ParsedBackup {
    val entries = parseZipEntries(bytes)
    if (entries.keys.any { isForbiddenBackupName(it) }) {
        throw BackupCorruptException("forbidden entry")
    }
    val userFiles = linkedMapOf<String, ByteArray>()
    var folderCount: Int? = null
    var fileFavoriteCount: Int? = null
    var folderFavoriteCount: Int? = null
    var photoConfigCount: Int? = null
    var includesLocks = false
    var includesAppSettings = false
    for (name in USER_TABLE_ENTRIES) {
        val raw = entries[name] ?: continue
        val validated = validateUserTableBytes(name, raw)
        userFiles[name] = validated
        when (name) {
            FileFolderUserStore.FILE_NAME -> folderCount = folderCountOf(validated)
            FileFavoriteStore.FILE_NAME -> {
                val counts = favoriteCountsOf(validated)
                fileFavoriteCount = counts.first
                folderFavoriteCount = counts.second
            }
            FilePhotoConfigStore.FILE_NAME -> photoConfigCount = photoConfigCountOf(validated)
            FileLockStore.FILE_NAME -> includesLocks = true
            APP_SETTINGS_FILE_NAME -> includesAppSettings = true
        }
    }
    val preferences = linkedMapOf<String, PreferenceDump>()
    for (name in PREFERENCE_ENTRIES) {
        val raw = entries[name] ?: continue
        preferences[name] = parsePreferenceDump(raw.toString(Charsets.UTF_8))
    }
    if (userFiles.isEmpty() && preferences.isEmpty()) {
        throw BackupCorruptException("empty zip")
    }
    return ParsedBackup(
        preview = RestorePreview(
            folderCount = folderCount,
            fileFavoriteCount = fileFavoriteCount,
            folderFavoriteCount = folderFavoriteCount,
            photoConfigCount = photoConfigCount,
            albumHomeKeys = preferences[ENTRY_ALBUM_HOME]?.keyCount(),
            contentViewKeys = preferences[ENTRY_CONTENT_VIEW]?.keyCount(),
            viewerKeys = preferences[ENTRY_VIEWER]?.keyCount(),
            includesLocks = includesLocks,
            includesAppSettings = includesAppSettings,
        ),
        userFiles = userFiles,
        preferences = preferences,
    )
}

private fun preferenceBytes(json: String): ByteArray {
    val dump = parsePreferenceDump(json)
    return PreferenceDumpJson.encodeToString(PreferenceDump.serializer(), dump)
        .toByteArray(Charsets.UTF_8)
}

private fun defaultUserTable(name: String): ByteArray = when (name) {
    FileFolderUserStore.FILE_NAME ->
        FolderUserJson.encodeToString(FolderUserEnvelope.serializer(), FolderUserEnvelope())
    FileFavoriteStore.FILE_NAME ->
        FavoriteJson.encodeToString(FavoritesEnvelope.serializer(), FavoritesEnvelope())
    FilePhotoConfigStore.FILE_NAME ->
        PhotoConfigJson.encodeToString(PhotoConfigsEnvelope.serializer(), PhotoConfigsEnvelope())
    FileLockStore.FILE_NAME ->
        LockJson.encodeToString(LocksEnvelope.serializer(), LocksEnvelope())
    APP_SETTINGS_FILE_NAME ->
        AppSettingsJson.encodeToString(AppSettingsFile.serializer(), AppSettingsFile())
    else -> throw BackupCorruptException("unknown table")
}.toByteArray(Charsets.UTF_8)

internal fun validateUserTableBytes(name: String, raw: ByteArray): ByteArray = when (name) {
    FileFolderUserStore.FILE_NAME -> {
        folderCountOf(raw)
        raw
    }
    FileFavoriteStore.FILE_NAME -> {
        favoriteCountsOf(raw)
        raw
    }
    FilePhotoConfigStore.FILE_NAME -> {
        photoConfigCountOf(raw)
        raw
    }
    FileLockStore.FILE_NAME -> {
        decodeLocks(raw)
        raw
    }
    APP_SETTINGS_FILE_NAME -> normalizedAppSettings(raw)
    else -> throw BackupCorruptException("unknown table")
}

private fun folderCountOf(raw: ByteArray): Int {
    val envelope = decode(raw) {
        FolderUserJson.decodeFromString(FolderUserEnvelope.serializer(), it)
    }
    if (envelope.schemaVersion != FOLDER_USER_SCHEMA_VERSION) {
        throw BackupCorruptException("folders schema")
    }
    return envelope.folders.size
}

private fun favoriteCountsOf(raw: ByteArray): Pair<Int, Int> {
    val envelope = decode(raw) {
        FavoriteJson.decodeFromString(FavoritesEnvelope.serializer(), it)
    }
    if (envelope.schemaVersion != FAVORITES_SCHEMA_VERSION) {
        throw BackupCorruptException("favorites schema")
    }
    return envelope.favoriteFile.size to envelope.favoriteFolder.size
}

private fun photoConfigCountOf(raw: ByteArray): Int {
    val envelope = decode(raw) {
        PhotoConfigJson.decodeFromString(PhotoConfigsEnvelope.serializer(), it)
    }
    if (envelope.schemaVersion != PHOTO_CONFIG_SCHEMA_VERSION) {
        throw BackupCorruptException("photo config schema")
    }
    return envelope.configs.size
}

private fun decodeLocks(raw: ByteArray) {
    val envelope = decode(raw) {
        LockJson.decodeFromString(LocksEnvelope.serializer(), it)
    }
    if (envelope.schemaVersion != LOCKS_SCHEMA_VERSION) {
        throw BackupCorruptException("locks schema")
    }
}

private fun normalizedAppSettings(raw: ByteArray): ByteArray {
    val decoded = decode(raw) {
        AppSettingsJson.decodeFromString(AppSettingsFile.serializer(), it)
    }
    if (decoded.schemaVersion != APP_SETTINGS_SCHEMA_VERSION) {
        throw BackupCorruptException("app settings schema")
    }
    return AppSettingsJson.encodeToString(AppSettingsFile.serializer(), decoded.normalized())
        .toByteArray(Charsets.UTF_8)
}

private inline fun <T> decode(raw: ByteArray, parse: (String) -> T): T {
    return try {
        parse(raw.toString(Charsets.UTF_8))
    } catch (e: BackupCorruptException) {
        throw e
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "invalid json")
    }
}
