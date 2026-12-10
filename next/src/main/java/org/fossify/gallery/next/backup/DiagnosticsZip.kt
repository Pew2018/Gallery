package org.fossify.gallery.next.backup

import java.io.File

fun buildDiagnosticsZip(
    versions: Map<String, String>,
    logDirectory: File?,
): ByteArray {
    val entries = linkedMapOf<String, ByteArray>()
    val versionText = versions.entries
        .sortedBy { it.key }
        .joinToString(separator = "\n") { (key, value) -> "$key=$value" }
    entries["versions.txt"] = versionText.toByteArray(Charsets.UTF_8)
    val logs = collectLogFiles(logDirectory)
    if (logs.isEmpty()) {
        entries["logs/none.txt"] = "No log files\n".toByteArray(Charsets.UTF_8)
    } else {
        for ((name, bytes) in logs) {
            entries["logs/$name"] = bytes
        }
    }
    return buildNamedZip(entries)
}

fun collectLogFiles(directory: File?): List<Pair<String, ByteArray>> {
    if (directory == null || !directory.isDirectory) return emptyList()
    val files = directory.listFiles() ?: return emptyList()
    return files
        .filter { file ->
            file.isFile &&
                isSafeZipEntryName(file.name) &&
                !isForbiddenBackupName(file.name)
        }
        .sortedBy { it.name }
        .map { it.name to it.readBytes() }
}
