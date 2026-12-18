package org.fossify.gallery.next.browse

import org.fossify.gallery.next.files.isUnderRecycle
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.IndexSnapshot
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.userdata.FavoriteState
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind

const val FAVORITES_CONTENT_KEY = "__favorites__"
const val PHOTO_CONFIG_KEY_PREFIX = "photo:"

fun photoConfigContentKey(id: String): String = "$PHOTO_CONFIG_KEY_PREFIX$id"

fun isSyntheticContentKey(folderKey: String): Boolean {
    return folderKey == ALL_CONTENT_KEY ||
        folderKey == FAVORITES_CONTENT_KEY ||
        folderKey == SEARCH_CONTENT_KEY ||
        folderKey == EXTERNAL_VIEW_KEY ||
        folderKey.startsWith(PHOTO_CONFIG_KEY_PREFIX)
}

enum class SourceStatus { Available, Unavailable, Protected }

data class ResolvedSource(
    val source: PhotoSource,
    val status: SourceStatus,
)

data class ResolvedPhotoConfig(
    val config: PhotoConfig,
    val sources: List<ResolvedSource>,
    val items: List<MediaItem>,
)

data class ResolvedFavorites(
    val files: List<MediaItem>,
    val unavailableFiles: List<String>,
    val folders: List<Folder>,
    val unavailableFolders: List<String>,
)

fun resolvePhotoConfig(
    config: PhotoConfig,
    snapshot: IndexSnapshot,
    favoriteFilePaths: Set<String>,
    hiddenPaths: Set<String> = emptySet(),
    recycleRoot: String? = null,
    /**
     * True when [org.fossify.gallery.next.security.LockKind.PhotoConfigs] is Off or unlocked
     * in this process. Protected sources only hide media while this is false.
     */
    photoConfigsUnlocked: Boolean = true,
): ResolvedPhotoConfig {
    val recycle = recycleRoot?.let { normalizeAbsolutePath(it) }
    val byId = LinkedHashMap<String, MediaItem>()
    val resolvedSources = ArrayList<ResolvedSource>(config.sources.size)
    val folderPaths = snapshot.folders.mapTo(HashSet()) { it.path }
    val itemsByFolder = snapshot.items.groupBy { it.folderPath }

    for (source in config.sources) {
        when {
            source.protected && !photoConfigsUnlocked -> {
                resolvedSources.add(ResolvedSource(source, SourceStatus.Protected))
            }
            source.kind == PhotoSourceKind.FavoritedFiles -> {
                resolvedSources.add(ResolvedSource(source, SourceStatus.Available))
                for (path in favoriteFilePaths) {
                    val item = snapshot.items.find { it.id == path } ?: continue
                    if (!isVisible(item, hiddenPaths, recycle)) continue
                    byId.putIfAbsent(item.id, item)
                }
            }
            source.kind == PhotoSourceKind.Folder -> {
                val path = source.path?.let { normalizeAbsolutePath(it) }
                if (path == null) {
                    resolvedSources.add(ResolvedSource(source, SourceStatus.Unavailable))
                    continue
                }
                val present = path in folderPaths || itemsByFolder.containsKey(path)
                if (!present) {
                    resolvedSources.add(ResolvedSource(source, SourceStatus.Unavailable))
                    continue
                }
                resolvedSources.add(ResolvedSource(source, SourceStatus.Available))
                for (item in itemsByFolder[path].orEmpty()) {
                    if (!isVisible(item, hiddenPaths, recycle)) continue
                    byId.putIfAbsent(item.id, item)
                }
            }
        }
    }
    return ResolvedPhotoConfig(
        config = config,
        sources = resolvedSources,
        items = byId.values.toList(),
    )
}

fun resolveFavorites(
    snapshot: IndexSnapshot,
    favorites: FavoriteState,
    hiddenPaths: Set<String> = emptySet(),
    recycleRoot: String? = null,
): ResolvedFavorites {
    val recycle = recycleRoot?.let { normalizeAbsolutePath(it) }
    val itemsById = snapshot.items.associateBy { it.id }
    val foldersByPath = snapshot.folders.associateBy { it.path }
    val ignored = favorites.ignoredUnavailable
    val files = ArrayList<MediaItem>()
    val unavailableFiles = ArrayList<String>()
    for (path in favorites.files) {
        val item = itemsById[path]
        when {
            item == null -> if (path !in ignored) unavailableFiles.add(path)
            !isVisible(item, hiddenPaths, recycle) -> Unit
            else -> files.add(item)
        }
    }
    val folders = ArrayList<Folder>()
    val unavailableFolders = ArrayList<String>()
    for (path in favorites.folders) {
        val folder = foldersByPath[path]
        when {
            folder == null -> if (path !in ignored) unavailableFolders.add(path)
            recycle != null && isUnderRecycle(path, recycle) -> Unit
            isPathHidden(path, hiddenPaths) -> Unit
            else -> folders.add(folder)
        }
    }
    return ResolvedFavorites(
        files = files,
        unavailableFiles = unavailableFiles,
        folders = folders,
        unavailableFolders = unavailableFolders,
    )
}

/**
 * Favorite folders in stored order, using the album list's cover when the folder is present.
 * Album sort and layout are not applied: those belong to the album page.
 */
fun presentFavoriteFolders(
    folders: List<Folder>,
    albums: List<PresentedAlbum>,
): List<PresentedAlbum> {
    if (folders.isEmpty()) return emptyList()
    val byPath = HashMap<String, PresentedAlbum>(albums.size)
    for (album in albums) byPath[album.path] = album
    return folders.map { folder ->
        byPath[folder.path] ?: PresentedAlbum(
            path = folder.path,
            name = folder.name,
            count = folder.count,
            coverPath = folder.coverPath,
            modifiedAt = folder.modifiedAt,
            sizeBytes = 0L,
            takenAt = null,
            pinned = false,
            customOrder = null,
        )
    }
}

private fun isVisible(
    item: MediaItem,
    hiddenPaths: Set<String>,
    recycle: String?,
): Boolean {
    if (recycle != null && isUnderRecycle(item.id, recycle)) return false
    if (isPathHidden(item.id, hiddenPaths) || isPathHidden(item.folderPath, hiddenPaths)) return false
    return true
}
