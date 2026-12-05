package org.fossify.gallery.next.system

import android.content.ContentResolver
import android.net.Uri
import android.provider.MediaStore
import org.fossify.gallery.next.index.normalizeAbsolutePath

/**
 * Resolves an incoming media URI to a normalized absolute path.
 * File, FileProvider, and external-storage document URIs stay in [pathFromUriString].
 * MediaStore content URIs are read through [resolver].
 */
fun resolveIncomingMediaPath(
    resolver: ContentResolver,
    fileProviderAuthority: String,
    candidates: List<Uri?>,
    extraPath: String?,
): String? {
    for (uri in candidates) {
        if (uri == null) continue
        pathFromUriString(uri.toString(), fileProviderAuthority)?.let { return it }
        queryMediaStorePath(resolver, uri)?.let { return it }
    }
    if (!extraPath.isNullOrBlank() && extraPath.startsWith("/")) {
        return runCatching { normalizeAbsolutePath(extraPath) }.getOrNull()
    }
    return null
}

private fun queryMediaStorePath(resolver: ContentResolver, uri: Uri): String? {
    if (!uri.scheme.equals("content", ignoreCase = true)) return null
    return try {
        resolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DATA),
            null,
            null,
            null,
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val index = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
            if (index < 0) return null
            val data = cursor.getString(index) ?: return null
            if (!data.startsWith("/")) return null
            normalizeAbsolutePath(data)
        }
    } catch (_: Exception) {
        null
    }
}
