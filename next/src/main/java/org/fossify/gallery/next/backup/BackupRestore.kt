package org.fossify.gallery.next.backup

import java.io.File

sealed class RestoreResult {
    data class Success(val preview: RestorePreview) : RestoreResult()
    data class Failure(val reason: String) : RestoreResult()
}

/**
 * Validates [zipBytes] fully, writes the replacement into a sibling staging directory,
 * and only then replaces files in [userDir]. [applyPreferences] runs after the file
 * swap. If it throws, the previous files are copied back and the result is [RestoreResult.Failure].
 */
fun restoreBackup(
    userDir: File,
    zipBytes: ByteArray,
    applyPreferences: (Map<String, PreferenceDump>) -> Unit = {},
): RestoreResult {
    val parsed = try {
        parseBackup(zipBytes)
    } catch (e: BackupCorruptException) {
        return RestoreResult.Failure(e.message ?: "corrupt")
    }
    val parent = userDir.absoluteFile.parentFile
        ?: return RestoreResult.Failure("no parent")
    val staging = File(parent, "userdata.restore-staging")
    val previous = File(parent, "userdata.restore-previous")
    var swapped = false
    try {
        if (staging.exists() && !staging.deleteRecursively()) {
            return RestoreResult.Failure("staging")
        }
        staging.mkdirs()
        for ((name, bytes) in parsed.userFiles) {
            if (name !in USER_TABLE_ENTRIES || isForbiddenBackupName(name)) {
                throw BackupCorruptException("refusing $name")
            }
            File(staging, name).writeBytes(bytes)
        }
        for ((name, bytes) in parsed.userFiles) {
            val staged = File(staging, name).readBytes()
            if (!staged.contentEquals(bytes)) throw BackupCorruptException("staging mismatch")
            validateUserTableBytes(name, staged)
        }
        if (previous.exists() && !previous.deleteRecursively()) {
            throw BackupCorruptException("previous")
        }
        previous.mkdirs()
        userDir.mkdirs()
        for (name in parsed.userFiles.keys) {
            val current = File(userDir, name)
            if (current.isFile) {
                current.copyTo(File(previous, name), overwrite = true)
            } else {
                File(previous, "$name.missing").writeText("1")
            }
        }
        swapped = true
        for ((name, bytes) in parsed.userFiles) {
            replaceFile(File(userDir, name), bytes)
        }
        applyPreferences(parsed.preferences)
        previous.deleteRecursively()
        staging.deleteRecursively()
        return RestoreResult.Success(parsed.preview)
    } catch (e: Exception) {
        if (swapped) {
            rollback(userDir, previous, parsed.userFiles.keys)
        }
        staging.deleteRecursively()
        previous.deleteRecursively()
        val reason = if (e is BackupCorruptException) e.message ?: "corrupt" else e.message ?: "restore failed"
        return RestoreResult.Failure(reason)
    }
}

private fun replaceFile(target: File, bytes: ByteArray) {
    val parent = target.parentFile ?: throw BackupCorruptException("no parent")
    val tmp = File(parent, ".${target.name}.restoretmp")
    tmp.writeBytes(bytes)
    if (!tmp.renameTo(target)) {
        target.writeBytes(bytes)
        tmp.delete()
    }
}

private fun rollback(userDir: File, previous: File, names: Set<String>) {
    for (name in names) {
        val target = File(userDir, name)
        if (File(previous, "$name.missing").isFile) {
            target.delete()
        } else {
            val backup = File(previous, name)
            if (backup.isFile) backup.copyTo(target, overwrite = true)
        }
    }
}
