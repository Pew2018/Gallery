package org.fossify.gallery.next.backup

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class BackupCorruptException(message: String) : Exception(message)

fun buildBackupZip(entries: Map<String, ByteArray>): ByteArray {
    for (name in entries.keys) {
        if (isForbiddenBackupName(name) || !isSafeZipEntryName(name) || name !in ALLOWED_BACKUP_ENTRIES) {
            throw IllegalArgumentException(name)
        }
    }
    return writeZip(entries)
}

fun parseZipEntries(bytes: ByteArray): Map<String, ByteArray> {
    if (bytes.size < 4 || bytes[0] != 0x50.toByte() || bytes[1] != 0x4B.toByte()) {
        throw BackupCorruptException("not a zip")
    }
    val scratch = File.createTempFile("gallery-backup", ".zip")
    try {
        scratch.writeBytes(bytes)
        ZipFile(scratch).use { zip ->
            val out = linkedMapOf<String, ByteArray>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = entry.name
                if (isForbiddenBackupName(name)) {
                    throw BackupCorruptException("forbidden entry")
                }
                if (!isSafeZipEntryName(name) || name !in ALLOWED_BACKUP_ENTRIES) {
                    throw BackupCorruptException("unexpected entry")
                }
                out[name] = zip.getInputStream(entry).use { it.readBytes() }
            }
            if (out.isEmpty()) throw BackupCorruptException("empty zip")
            return out
        }
    } catch (e: BackupCorruptException) {
        throw e
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "corrupt zip")
    } finally {
        scratch.delete()
    }
}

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
