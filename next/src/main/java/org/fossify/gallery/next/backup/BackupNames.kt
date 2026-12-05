package org.fossify.gallery.next.backup

import org.fossify.gallery.next.security.FileLockStore
import org.fossify.gallery.next.userdata.APP_SETTINGS_FILE_NAME
import org.fossify.gallery.next.userdata.FileFavoriteStore
import org.fossify.gallery.next.userdata.FileFolderUserStore
import org.fossify.gallery.next.userdata.FilePhotoConfigStore

const val ENTRY_ALBUM_HOME = "album_home.json"
const val ENTRY_CONTENT_VIEW = "content_view.json"
const val ENTRY_VIEWER = "viewer.json"

val USER_TABLE_ENTRIES: List<String> = listOf(
    FileFolderUserStore.FILE_NAME,
    FileFavoriteStore.FILE_NAME,
    FilePhotoConfigStore.FILE_NAME,
    FileLockStore.FILE_NAME,
    APP_SETTINGS_FILE_NAME,
)

val PREFERENCE_ENTRIES: List<String> = listOf(
    ENTRY_ALBUM_HOME,
    ENTRY_CONTENT_VIEW,
    ENTRY_VIEWER,
)

val ALLOWED_BACKUP_ENTRIES: Set<String> = (USER_TABLE_ENTRIES + PREFERENCE_ENTRIES).toSet()

/** Old app database. Backup code must not read, write, or pack this name. */
const val LEGACY_DATABASE_NAME = "gallery.db"

fun isForbiddenBackupName(entryName: String): Boolean {
    val leaf = entryName.substringAfterLast('/').substringAfterLast('\\')
    return leaf.equals(LEGACY_DATABASE_NAME, ignoreCase = true)
}

fun isSafeZipEntryName(entryName: String): Boolean {
    if (entryName.isBlank()) return false
    if (entryName.startsWith("/") || entryName.startsWith("\\")) return false
    if (entryName.contains('\\') || entryName.contains('\u0000')) return false
    if (entryName.split('/').any { it == ".." || it == "." }) return false
    return true
}
