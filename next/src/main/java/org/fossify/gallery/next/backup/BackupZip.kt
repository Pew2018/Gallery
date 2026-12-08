package org.fossify.gallery.next.backup

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupCorruptException(message: String) : Exception(message)

fun buildNamedZip(entries: Map<String, ByteArray>): ByteArray {
    for (name in entries.keys) {
        if (isForbiddenBackupName(name) || !isSafeZipEntryName(name)) {
            throw IllegalArgumentException(name)
        }
    }
    return writeZip(entries)
}

private fun writeZip(entries: Map<String, ByteArray>): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        for (name in entries.keys.sorted()) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(entries.getValue(name))
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}
