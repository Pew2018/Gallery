package org.fossify.gallery.next.system

import org.fossify.gallery.next.index.normalizeAbsolutePath

const val FOLDER_WIDGET_PREFS = "folder_widgets"

data class FolderWidgetBinding(
    val widgetId: Int,
    val folderPath: String,
    val showName: Boolean,
)

data class WidgetRenderModel(
    val missing: Boolean,
    val coverPath: String?,
    val title: String?,
)

fun widgetFolderKey(widgetId: Int): String = "widget.$widgetId.folder"

fun widgetShowNameKey(widgetId: Int): String = "widget.$widgetId.show_name"

fun widgetBindingEntries(widgetId: Int, folderPath: String, showName: Boolean): Map<String, String> {
    return mapOf(
        widgetFolderKey(widgetId) to normalizeAbsolutePath(folderPath),
        widgetShowNameKey(widgetId) to showName.toString(),
    )
}

fun removeWidgetBindingKeys(widgetId: Int): Set<String> =
    setOf(widgetFolderKey(widgetId), widgetShowNameKey(widgetId))

fun readWidgetBinding(entries: Map<String, String>, widgetId: Int): FolderWidgetBinding? {
    val raw = entries[widgetFolderKey(widgetId)] ?: return null
    if (!raw.startsWith("/")) return null
    val path = runCatching { normalizeAbsolutePath(raw) }.getOrNull() ?: return null
    val showName = entries[widgetShowNameKey(widgetId)] != "false"
    return FolderWidgetBinding(widgetId = widgetId, folderPath = path, showName = showName)
}

fun widgetIdsIn(entries: Map<String, String>): List<Int> {
    return entries.keys.mapNotNull { key ->
        if (!key.startsWith("widget.") || !key.endsWith(".folder")) return@mapNotNull null
        key.removePrefix("widget.").removeSuffix(".folder").toIntOrNull()
    }.sorted()
}

fun preferenceStrings(raw: Map<String, *>): Map<String, String> {
    val out = LinkedHashMap<String, String>(raw.size)
    for ((key, value) in raw) {
        when (value) {
            is String -> out[key] = value
            is Boolean -> out[key] = value.toString()
        }
    }
    return out
}

/**
 * Deleted folders (directory gone) render the empty state.
 * A folder that still exists shows its cover and, when requested, its name.
 */
fun renderFolderWidget(
    folderPath: String,
    showName: Boolean,
    directoryExists: Boolean,
    coverPath: String?,
): WidgetRenderModel {
    if (!directoryExists) {
        return WidgetRenderModel(missing = true, coverPath = null, title = null)
    }
    return WidgetRenderModel(
        missing = false,
        coverPath = coverPath?.takeIf { it.isNotBlank() },
        title = if (showName) folderDisplayName(folderPath) else null,
    )
}

fun folderDisplayName(path: String): String {
    val normalized = normalizeAbsolutePath(path)
    if (normalized == "/") return "/"
    return normalized.substringAfterLast('/')
}

fun widgetCoverPath(
    folderPath: String,
    coverOverride: String?,
    snapshotCover: String?,
    fileExists: (String) -> Boolean,
): String? {
    val folder = normalizeAbsolutePath(folderPath)
    val override = coverOverride?.let { runCatching { normalizeAbsolutePath(it) }.getOrNull() }
    if (override != null && (override == folder || override.startsWith("$folder/")) && fileExists(override)) {
        return override
    }
    val auto = snapshotCover?.let { runCatching { normalizeAbsolutePath(it) }.getOrNull() }
    if (auto != null && fileExists(auto)) return auto
    return null
}

/** Largest power-of-two sample size that keeps both edges within [maxEdge]. */
fun bitmapSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    if (width <= 0 || height <= 0 || maxEdge <= 0) return 1
    var sample = 1
    while (width / sample > maxEdge || height / sample > maxEdge) {
        val next = sample * 2
        if (next <= 0) return sample
        sample = next
    }
    return sample
}
