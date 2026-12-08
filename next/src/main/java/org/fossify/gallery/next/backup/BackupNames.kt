package org.fossify.gallery.next.backup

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
