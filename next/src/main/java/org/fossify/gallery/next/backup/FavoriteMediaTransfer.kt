package org.fossify.gallery.next.backup

import org.fossify.gallery.next.index.normalizeAbsolutePath

/**
 * Favorite media interchange: plain text, one absolute path per line.
 * Blank lines are ignored. Paths are normalized on parse.
 */
fun encodeFavoriteMedia(paths: Collection<String>): ByteArray {
    val lines = paths
        .map { normalizeAbsolutePath(it) }
        .filter { it.isNotEmpty() && it.startsWith("/") }
        .distinct()
        .sorted()
    val text = if (lines.isEmpty()) "" else lines.joinToString("\n", postfix = "\n")
    return text.toByteArray(Charsets.UTF_8)
}

fun decodeFavoriteMedia(bytes: ByteArray): List<String> {
    val text = try {
        bytes.toString(Charsets.UTF_8)
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "favorite media encoding")
    }
    val out = linkedSetOf<String>()
    for (raw in text.split('\n', '\r')) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        if (!line.startsWith("/")) {
            throw BackupCorruptException("favorite media path")
        }
        val normalized = normalizeAbsolutePath(line)
        if (normalized.isEmpty() || !normalized.startsWith("/")) {
            throw BackupCorruptException("favorite media path")
        }
        out.add(normalized)
    }
    return out.toList()
}
