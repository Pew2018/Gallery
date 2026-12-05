package org.fossify.gallery.next.system

import org.fossify.gallery.next.browse.EXTERNAL_VIEW_KEY
import org.fossify.gallery.next.files.mimeForExtension
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.index.parentFolderPath
import org.fossify.gallery.next.media.extensionOf
import org.fossify.gallery.next.media.kindFromMime

const val ACTION_VIEW = "android.intent.action.VIEW"
const val ACTION_PICK = "android.intent.action.PICK"
const val ACTION_GET_CONTENT = "android.intent.action.GET_CONTENT"
const val ACTION_SET_WALLPAPER = "android.intent.action.SET_WALLPAPER"
const val ACTION_ATTACH_DATA = "android.intent.action.ATTACH_DATA"
const val ACTION_EDIT = "android.intent.action.EDIT"
const val ACTION_CROP = "com.android.camera.action.CROP"
const val ACTION_CAMERA_REVIEW = "com.android.camera.action.REVIEW"
const val ACTION_PROVIDER_REVIEW = "android.provider.action.REVIEW"
const val ACTION_REVIEW_SECURE = "android.provider.action.REVIEW_SECURE"
const val ACTION_APPLICATION_PREFERENCES = "android.intent.action.APPLICATION_PREFERENCES"
const val ACTION_APPWIDGET_CONFIGURE = "android.appwidget.action.APPWIDGET_CONFIGURE"
const val ACTION_OPEN_FOLDER = "org.fossify.gallery.next.OPEN_FOLDER"
const val ACTION_OPEN_CAMERA = "org.fossify.gallery.next.OPEN_CAMERA"
const val EXTRA_FOLDER_PATH = "org.fossify.gallery.next.extra.FOLDER_PATH"
const val ACTION_STILL_IMAGE_CAMERA = "android.media.action.STILL_IMAGE_CAMERA"
const val ACTION_IMAGE_CAPTURE = "android.media.action.IMAGE_CAPTURE"

/** Outgoing camera intents, tried in order. */
val CAMERA_LAUNCH_ACTIONS: List<String> = listOf(
    ACTION_STILL_IMAGE_CAMERA,
    ACTION_IMAGE_CAPTURE,
)

enum class SystemIntentKind {
    None,
    View,
    CameraReview,
    Pick,
    GetContent,
    SetWallpaper,
    Edit,
    Crop,
    AppSettings,
    WidgetConfigure,
    OpenFolder,
    OpenCamera,
}

fun classifySystemIntent(action: String?): SystemIntentKind = when (action) {
    ACTION_VIEW -> SystemIntentKind.View
    ACTION_CAMERA_REVIEW, ACTION_PROVIDER_REVIEW, ACTION_REVIEW_SECURE -> SystemIntentKind.CameraReview
    ACTION_PICK -> SystemIntentKind.Pick
    ACTION_GET_CONTENT -> SystemIntentKind.GetContent
    ACTION_SET_WALLPAPER, ACTION_ATTACH_DATA -> SystemIntentKind.SetWallpaper
    ACTION_EDIT -> SystemIntentKind.Edit
    ACTION_CROP -> SystemIntentKind.Crop
    ACTION_APPLICATION_PREFERENCES -> SystemIntentKind.AppSettings
    ACTION_APPWIDGET_CONFIGURE -> SystemIntentKind.WidgetConfigure
    ACTION_OPEN_FOLDER -> SystemIntentKind.OpenFolder
    ACTION_OPEN_CAMERA -> SystemIntentKind.OpenCamera
    else -> SystemIntentKind.None
}

fun opensSingleFile(kind: SystemIntentKind): Boolean =
    kind == SystemIntentKind.View || kind == SystemIntentKind.CameraReview

fun isEditPlaceholder(kind: SystemIntentKind): Boolean =
    kind == SystemIntentKind.Edit || kind == SystemIntentKind.Crop

fun isPicker(kind: SystemIntentKind): Boolean =
    kind == SystemIntentKind.Pick || kind == SystemIntentKind.GetContent

data class ExternalViewerTarget(
    val folderKey: String,
    val ids: List<String>,
)

/**
 * External VIEW / review always opens one id: the normalized path.
 * Other ids in the current snapshot are not added to the session.
 */
fun externalViewerTarget(path: String): ExternalViewerTarget {
    val id = normalizeAbsolutePath(path)
    return ExternalViewerTarget(folderKey = EXTERNAL_VIEW_KEY, ids = listOf(id))
}

fun mediaItemForExternalPath(
    path: String,
    mimeHint: String?,
    snapshotItems: List<MediaItem>,
): MediaItem {
    val id = normalizeAbsolutePath(path)
    snapshotItems.find { it.id == id }?.let { return it }
    val ext = extensionOf(id)
    val hinted = mimeHint?.lowercase()?.substringBefore(';')?.trim().orEmpty()
    val mime = when {
        hinted.startsWith("image/") && !hinted.endsWith("/*") -> hinted
        hinted.startsWith("video/") && !hinted.endsWith("/*") -> hinted
        else -> mimeForExtension(ext)
    }
    return MediaItem(
        id = id,
        displayName = id.substringAfterLast('/'),
        folderPath = parentFolderPath(id),
        mime = mime,
        kind = kindFromMime(mime, ext),
        sizeBytes = 0L,
        modifiedAt = 0L,
        takenAt = null,
        durationMs = null,
        mediaStoreId = null,
        underNomedia = false,
    )
}

fun snapshotForSelection(snapshot: IndexSnapshot, mimeType: String?): IndexSnapshot {
    return snapshot.copy(items = snapshot.items.filter { pickAccepts(it, mimeType) })
}

fun pickAccepts(item: MediaItem, mimeType: String?): Boolean {
    val type = mimeType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
    if (type.isEmpty() || type == "*/*") return true
    val image = item.kind != MediaKind.Video
    return when (type) {
        "image/*", "vnd.android.cursor.dir/image" -> image
        "video/*", "vnd.android.cursor.dir/video" -> !image
        else -> when {
            type.startsWith("image/") -> image && mimeMatches(item, type)
            type.startsWith("video/") -> !image && mimeMatches(item, type)
            else -> true
        }
    }
}

/**
 * Filesystem path for URI forms that do not need a content query.
 * MediaStore `content://media/...` ids return null; the caller queries those.
 */
fun pathFromUriString(uri: String, fileProviderAuthority: String): String? {
    val trimmed = uri.trim()
    if (trimmed.isEmpty()) return null
    pathFromFileUri(trimmed)?.let { return it }
    pathFromFileProviderUri(trimmed, fileProviderAuthority)?.let { return it }
    pathFromDocumentsUri(trimmed)?.let { return it }
    if (trimmed.startsWith("/")) {
        return runCatching { normalizeAbsolutePath(trimmed) }.getOrNull()
    }
    return null
}

fun pathFromFileUri(uri: String): String? {
    if (!uri.startsWith("file:", ignoreCase = true)) return null
    val withoutScheme = uri.substring(5)
    val pathPart = when {
        withoutScheme.startsWith("///") -> withoutScheme.substring(2)
        withoutScheme.startsWith("//localhost/", ignoreCase = true) ->
            withoutScheme.substring("//localhost".length)
        withoutScheme.startsWith("//") -> {
            val hostEnd = withoutScheme.indexOf('/', startIndex = 2)
            if (hostEnd < 0) return null
            withoutScheme.substring(hostEnd)
        }
        withoutScheme.startsWith("/") -> withoutScheme
        else -> return null
    }
    val bare = pathPart.substringBefore('?').substringBefore('#')
    val decoded = decodeUriPath(bare)
    if (!decoded.startsWith("/")) return null
    return runCatching { normalizeAbsolutePath(decoded) }.getOrNull()
}

fun pathFromFileProviderUri(uri: String, fileProviderAuthority: String): String? {
    val prefix = "content://$fileProviderAuthority/"
    if (!uri.startsWith(prefix)) return null
    val rest = uri.substring(prefix.length).substringBefore('?').substringBefore('#')
    val slash = rest.indexOf('/')
    if (slash <= 0) return null
    if (rest.substring(0, slash) != FILE_PROVIDER_ROOT_NAME) return null
    val decoded = decodeUriPath(rest.substring(slash))
    if (!decoded.startsWith("/")) return null
    return runCatching { normalizeAbsolutePath(decoded) }.getOrNull()
}

const val FILE_PROVIDER_ROOT_NAME = "root"

fun pathFromDocumentsUri(uri: String): String? {
    val prefix = "content://com.android.externalstorage.documents/"
    if (!uri.startsWith(prefix)) return null
    val marker = "/document/"
    val idx = uri.indexOf(marker)
    if (idx < 0) return null
    val doc = decodeUriPath(uri.substring(idx + marker.length).substringBefore('?').substringBefore('#'))
    return pathFromDocumentId(doc)
}

fun pathFromDocumentId(docId: String): String? {
    if (docId.startsWith("raw:")) {
        val raw = docId.removePrefix("raw:")
        if (!raw.startsWith("/")) return null
        return runCatching { normalizeAbsolutePath(raw) }.getOrNull()
    }
    val colon = docId.indexOf(':')
    if (colon <= 0) return null
    val volume = docId.substring(0, colon)
    val relative = docId.substring(colon + 1).trimStart('/')
    val root = if (volume == "primary") "/storage/emulated/0" else "/storage/$volume"
    val combined = if (relative.isEmpty()) root else "$root/$relative"
    return runCatching { normalizeAbsolutePath(combined) }.getOrNull()
}

/** Percent-decodes a URI path as UTF-8. `+` stays a plus. */
fun decodeUriPath(raw: String): String {
    val bytes = ArrayList<Byte>(raw.length)
    var i = 0
    while (i < raw.length) {
        val c = raw[i]
        if (c == '%' && i + 2 < raw.length) {
            val value = raw.substring(i + 1, i + 3).toIntOrNull(16)
            if (value != null) {
                bytes.add(value.toByte())
                i += 3
                continue
            }
        }
        val encoded = c.toString().encodeToByteArray()
        for (b in encoded) bytes.add(b)
        i++
    }
    return bytes.toByteArray().decodeToString()
}

private fun mimeMatches(item: MediaItem, type: String): Boolean {
    if (item.mime.equals(type, ignoreCase = true)) return true
    return mimeForExtension(extensionOf(item.id)).equals(type, ignoreCase = true)
}
