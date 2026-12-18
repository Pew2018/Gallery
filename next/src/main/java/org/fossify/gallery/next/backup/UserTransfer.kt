package org.fossify.gallery.next.backup

import java.io.File
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.userdata.AlbumHomePreferences
import org.fossify.gallery.next.userdata.AppSettingsFile
import org.fossify.gallery.next.userdata.FavoriteFolderAdded
import org.fossify.gallery.next.userdata.FavoriteFolderPrefs
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.ViewerPrefs

enum class TransferKind(val entryName: String) {
    FavoriteMedia(ENTRY_FAVORITE_MEDIA),
    FavoriteFolders(ENTRY_FAVORITE_FOLDERS),
    Appearance(ENTRY_SETTINGS_APPEARANCE),
    Browse(ENTRY_SETTINGS_BROWSE),
    ContentSort(ENTRY_SETTINGS_CONTENT_SORT),
    Viewer(ENTRY_SETTINGS_VIEWER),
    Diagnostics(ENTRY_SETTINGS_DIAGNOSTICS),
    FavoriteFolderView(ENTRY_FAVORITE_FOLDER_VIEW),
    FolderState(ENTRY_FOLDER_STATE),
    PhotoConfigs(ENTRY_PHOTO_CONFIGS),
    ;

    companion object {
        fun fromEntryName(name: String): TransferKind? =
            entries.find { it.entryName == name }
    }
}

/** User-facing single export/import picks. Settings covers every settings TransferKind. */
enum class TransferPickCategory {
    FavoriteMedia,
    FavoriteFolders,
    FolderState,
    PhotoConfigs,
    Settings,
    ;

    fun kinds(): Set<TransferKind> = when (this) {
        FavoriteMedia -> setOf(TransferKind.FavoriteMedia)
        FavoriteFolders -> setOf(TransferKind.FavoriteFolders)
        FolderState -> setOf(TransferKind.FolderState)
        PhotoConfigs -> setOf(TransferKind.PhotoConfigs)
        Settings -> SETTINGS_TRANSFER_KINDS
    }
}

val SETTINGS_TRANSFER_KINDS: Set<TransferKind> = setOf(
    TransferKind.Appearance,
    TransferKind.Browse,
    TransferKind.ContentSort,
    TransferKind.Viewer,
    TransferKind.Diagnostics,
    TransferKind.FavoriteFolderView,
)

data class TransferSnapshot(
    val favoriteMedia: List<String> = emptyList(),
    val favoriteFolders: List<FavoriteFolderEntry> = emptyList(),
    val appearance: AppSettingsFile = AppSettingsFile(),
    val navSlots: List<HomeNavSlot> = emptyList(),
    val albumSort: AlbumSortMode = AlbumSortMode.Name,
    val albumSortDescending: Boolean = false,
    val albumLayout: AlbumLayout = AlbumLayout.Grid,
    val albumColumnsPortrait: Int = AlbumHomePreferences.DEFAULT_COLUMNS_PORTRAIT,
    val albumColumnsLandscape: Int = AlbumHomePreferences.DEFAULT_COLUMNS_LANDSCAPE,
    val albumRandomSeed: Long = 0L,
    val contentSort: List<ContentSortLocation> = emptyList(),
    val viewer: ViewerPrefs = ViewerPrefs(),
    val diagnosticsEnabled: Boolean = true,
    val favoriteFolderView: FavoriteFolderPrefs = FavoriteFolderPrefs(),
    val folderState: FolderStateTransfer = FolderStateTransfer(),
    val photoConfigs: List<PhotoConfig> = emptyList(),
    val photoConfigLastOpenedId: String? = null,
)

data class TransferPreview(
    val kinds: Set<TransferKind>,
    val favoriteMediaCount: Int? = null,
    val favoriteFolderCount: Int? = null,
    val includesAppearance: Boolean = false,
    val includesBrowse: Boolean = false,
    val includesContentSort: Boolean = false,
    val contentSortLocations: Int? = null,
    val includesViewer: Boolean = false,
    val includesDiagnostics: Boolean = false,
    val diagnosticsEnabled: Boolean? = null,
    val includesFavoriteFolderView: Boolean = false,
    val folderPinned: Int? = null,
    val folderHidden: Int? = null,
    val folderExcluded: Int? = null,
    val photoConfigCount: Int? = null,
    /** Present in the package, but the bytes did not validate. */
    val unreadable: Set<TransferKind> = emptySet(),
) {
    val includesSettings: Boolean =
        includesAppearance ||
            includesBrowse ||
            includesContentSort ||
            includesViewer ||
            includesDiagnostics ||
            includesFavoriteFolderView
}

/** Keeps only [scope] kinds in a parsed package; returns null when nothing remains. */
fun ParsedTransfer.scopedTo(scope: Set<TransferKind>): ParsedTransfer? {
    if (scope.isEmpty()) return this
    val kept = entries.filterKeys { name ->
        val kind = TransferKind.fromEntryName(name) ?: return@filterKeys false
        kind in scope
    }
    if (kept.isEmpty()) return null
    val validated = linkedMapOf<TransferKind, ByteArray>()
    for ((name, bytes) in kept) {
        val kind = TransferKind.fromEntryName(name) ?: continue
        if (runCatching { validateEntry(kind, bytes) }.isSuccess) {
            validated[kind] = bytes
        }
    }
    if (validated.isEmpty()) return null
    val unreadable = kept.keys.mapNotNull { TransferKind.fromEntryName(it) }
        .filter { it !in validated.keys }
        .toSet()
    return ParsedTransfer(preview = previewOf(validated, unreadable), entries = kept)
}

data class ParsedTransfer(
    val preview: TransferPreview,
    /** Validated entry bytes keyed by [TransferKind.entryName]. */
    val entries: Map<String, ByteArray>,
)

sealed class TransferApplyResult {
    data class Success(
        val applied: Set<TransferKind>,
        val skipped: Map<TransferKind, String> = emptyMap(),
    ) : TransferApplyResult()

    data class Failure(val reason: String) : TransferApplyResult()
}

fun buildTransferZip(snapshot: TransferSnapshot, kinds: Set<TransferKind> = TransferKind.entries.toSet()): ByteArray {
    require(kinds.isNotEmpty()) { "empty transfer" }
    val entries = linkedMapOf<String, ByteArray>()
    for (kind in TransferKind.entries) {
        if (kind !in kinds) continue
        entries[kind.entryName] = encodeKind(kind, snapshot)
    }
    return buildTransferPackage(entries)
}

fun encodeKind(kind: TransferKind, snapshot: TransferSnapshot): ByteArray = when (kind) {
    TransferKind.FavoriteMedia -> encodeFavoriteMedia(snapshot.favoriteMedia)
    TransferKind.FavoriteFolders -> encodeFavoriteFolders(snapshot.favoriteFolders)
    TransferKind.Appearance -> encodeAppearanceTransfer(snapshot.appearance)
    TransferKind.Browse -> encodeBrowseTransfer(
        snapshot.navSlots,
        snapshot.albumSort,
        snapshot.albumSortDescending,
        snapshot.albumLayout,
        snapshot.albumColumnsPortrait,
        snapshot.albumColumnsLandscape,
        snapshot.albumRandomSeed,
    )
    TransferKind.ContentSort -> encodeContentSortTransfer(snapshot.contentSort)
    TransferKind.Viewer -> encodeViewerTransfer(snapshot.viewer)
    TransferKind.Diagnostics -> encodeDiagnosticsTransfer(snapshot.diagnosticsEnabled)
    TransferKind.FavoriteFolderView -> encodeFavoriteFolderView(snapshot.favoriteFolderView)
    TransferKind.FolderState -> encodeFolderState(snapshot.folderState)
    TransferKind.PhotoConfigs -> encodePhotoConfigs(
        photoConfigsFromStore(snapshot.photoConfigs, snapshot.photoConfigLastOpenedId),
    )
}

fun buildTransferPackage(entries: Map<String, ByteArray>): ByteArray {
    for (name in entries.keys) {
        if (isForbiddenBackupName(name) || !isSafeZipEntryName(name) || name !in ALLOWED_TRANSFER_ENTRIES) {
            throw IllegalArgumentException(name)
        }
    }
    return buildNamedZip(entries)
}

fun parseTransferBytes(bytes: ByteArray, suggestedName: String? = null): ParsedTransfer {
    if (looksLikeZip(bytes)) {
        return parseTransferZip(bytes)
    }
    val kind = detectSingleKind(bytes, suggestedName)
        ?: throw BackupCorruptException("unrecognized transfer")
    // Keep raw bytes; applyTransferEntries validates. Preview needs a valid decode.
    validateEntry(kind, bytes)
    return ParsedTransfer(
        preview = previewOf(mapOf(kind to bytes)),
        entries = mapOf(kind.entryName to bytes),
    )
}

fun previewTransfer(bytes: ByteArray, suggestedName: String? = null): TransferPreview =
    parseTransferBytes(bytes, suggestedName).preview

fun parseTransferZip(bytes: ByteArray): ParsedTransfer {
    val raw = parseTransferZipEntries(bytes)
    if (raw.isEmpty()) throw BackupCorruptException("empty zip")
    val previewable = linkedMapOf<TransferKind, ByteArray>()
    for ((name, entryBytes) in raw) {
        val kind = TransferKind.fromEntryName(name) ?: continue
        if (runCatching { validateEntry(kind, entryBytes) }.isSuccess) {
            previewable[kind] = entryBytes
        }
    }
    if (previewable.isEmpty() && raw.keys.none { TransferKind.fromEntryName(it) != null }) {
        throw BackupCorruptException("no transfer entries")
    }
    if (previewable.isEmpty()) {
        throw BackupCorruptException("no valid transfer entries")
    }
    val unreadable = raw.keys.mapNotNull { TransferKind.fromEntryName(it) }
        .filter { it !in previewable.keys }
        .toSet()
    return ParsedTransfer(
        preview = previewOf(previewable, unreadable),
        // Pass every recognized entry through; apply skips corrupt ones individually.
        entries = raw.filterKeys { TransferKind.fromEntryName(it) != null },
    )
}

/**
 * Applies each validated entry independently. A bad entry in [rawEntries] is skipped
 * (existing data for that kind stays). Returns [TransferApplyResult.Failure] only when
 * nothing could be applied.
 */
suspend fun applyTransferEntries(
    rawEntries: Map<String, ByteArray>,
    apply: suspend (TransferKind, ByteArray) -> Unit,
): TransferApplyResult {
    if (rawEntries.isEmpty()) return TransferApplyResult.Failure("empty")
    val applied = linkedSetOf<TransferKind>()
    val skipped = linkedMapOf<TransferKind, String>()
    for (kind in TransferKind.entries) {
        val bytes = rawEntries[kind.entryName] ?: continue
        try {
            val validated = validateEntry(kind, bytes)
            apply(kind, validated)
            applied.add(kind)
        } catch (e: Exception) {
            skipped[kind] = e.message ?: "corrupt"
        }
    }
    if (applied.isEmpty()) {
        return TransferApplyResult.Failure(skipped.values.firstOrNull() ?: "nothing applied")
    }
    return TransferApplyResult.Success(applied = applied, skipped = skipped)
}

fun favoriteFoldersFromStore(folders: Collection<FavoriteFolderAdded>): List<FavoriteFolderEntry> =
    folders.map { FavoriteFolderEntry(path = it.path, addedAt = it.addedAt) }

fun detectSingleKind(bytes: ByteArray, suggestedName: String?): TransferKind? {
    val leaf = suggestedName
        ?.substringAfterLast('/')
        ?.substringAfterLast('\\')
        ?.lowercase()
    if (leaf != null) {
        TransferKind.entries.find { it.entryName.equals(leaf, ignoreCase = true) }?.let { return it }
        when {
            leaf.endsWith(".txt") -> return TransferKind.FavoriteMedia
            leaf.endsWith(".json") -> {
                sniffJsonKind(bytes)?.let { return it }
            }
        }
    }
    if (looksLikeFavoriteMediaText(bytes)) return TransferKind.FavoriteMedia
    return sniffJsonKind(bytes)
}

private fun sniffJsonKind(bytes: ByteArray): TransferKind? {
    val text = runCatching { bytes.toString(Charsets.UTF_8).trimStart() }.getOrNull() ?: return null
    if (!text.startsWith("{")) return null
    return when {
        text.contains("\"format\":\"$FORMAT_FAVORITE_FOLDERS\"") ||
            text.contains("\"format\": \"$FORMAT_FAVORITE_FOLDERS\"") -> TransferKind.FavoriteFolders
        text.contains("\"format\":\"$FORMAT_SETTINGS_APPEARANCE\"") ||
            text.contains("\"format\": \"$FORMAT_SETTINGS_APPEARANCE\"") -> TransferKind.Appearance
        text.contains("\"format\":\"$FORMAT_SETTINGS_BROWSE\"") ||
            text.contains("\"format\": \"$FORMAT_SETTINGS_BROWSE\"") -> TransferKind.Browse
        text.contains("\"format\":\"$FORMAT_SETTINGS_CONTENT_SORT\"") ||
            text.contains("\"format\": \"$FORMAT_SETTINGS_CONTENT_SORT\"") -> TransferKind.ContentSort
        text.contains("\"format\":\"$FORMAT_SETTINGS_VIEWER\"") ||
            text.contains("\"format\": \"$FORMAT_SETTINGS_VIEWER\"") -> TransferKind.Viewer
        text.contains("\"format\":\"$FORMAT_SETTINGS_DIAGNOSTICS\"") ||
            text.contains("\"format\": \"$FORMAT_SETTINGS_DIAGNOSTICS\"") -> TransferKind.Diagnostics
        text.contains("\"format\":\"$FORMAT_FAVORITE_FOLDER_VIEW\"") ||
            text.contains("\"format\": \"$FORMAT_FAVORITE_FOLDER_VIEW\"") -> TransferKind.FavoriteFolderView
        text.contains("\"format\":\"$FORMAT_FOLDER_STATE\"") ||
            text.contains("\"format\": \"$FORMAT_FOLDER_STATE\"") -> TransferKind.FolderState
        text.contains("\"format\":\"$FORMAT_PHOTO_CONFIGS\"") ||
            text.contains("\"format\": \"$FORMAT_PHOTO_CONFIGS\"") -> TransferKind.PhotoConfigs
        else -> null
    }
}

private fun looksLikeFavoriteMediaText(bytes: ByteArray): Boolean {
    val text = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull() ?: return false
    val lines = text.split('\n', '\r').map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return true
    return lines.all { it.startsWith("/") }
}

private fun looksLikeZip(bytes: ByteArray): Boolean =
    bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

internal fun validateEntry(kind: TransferKind, bytes: ByteArray): ByteArray {
    when (kind) {
        TransferKind.FavoriteMedia -> decodeFavoriteMedia(bytes)
        TransferKind.FavoriteFolders -> decodeFavoriteFolders(bytes)
        TransferKind.Appearance -> decodeAppearanceTransfer(bytes)
        TransferKind.Browse -> decodeBrowseTransfer(bytes)
        TransferKind.ContentSort -> decodeContentSortTransfer(bytes)
        TransferKind.Viewer -> decodeViewerTransfer(bytes)
        TransferKind.Diagnostics -> decodeDiagnosticsTransfer(bytes)
        TransferKind.FavoriteFolderView -> decodeFavoriteFolderView(bytes)
        TransferKind.FolderState -> decodeFolderState(bytes)
        TransferKind.PhotoConfigs -> decodePhotoConfigs(bytes)
    }
    return bytes
}

fun ParsedTransfer.selecting(selected: Set<TransferKind>): Map<String, ByteArray> =
    entries.filterKeys { name -> TransferKind.fromEntryName(name) in selected }

private fun previewOf(
    validated: Map<TransferKind, ByteArray>,
    unreadable: Set<TransferKind> = emptySet(),
): TransferPreview {
    var mediaCount: Int? = null
    var folderCount: Int? = null
    var contentLocations: Int? = null
    var appearance = false
    var browse = false
    var content = false
    var viewer = false
    var diagnostics = false
    var diagnosticsEnabled: Boolean? = null
    var favoriteFolderView = false
    var folderPinned: Int? = null
    var folderHidden: Int? = null
    var folderExcluded: Int? = null
    var photoConfigCount: Int? = null
    for ((kind, bytes) in validated) {
        when (kind) {
            TransferKind.FavoriteMedia -> mediaCount = decodeFavoriteMedia(bytes).size
            TransferKind.FavoriteFolders -> folderCount = decodeFavoriteFolders(bytes).size
            TransferKind.Appearance -> appearance = true
            TransferKind.Browse -> browse = true
            TransferKind.ContentSort -> {
                content = true
                contentLocations = decodeContentSortTransfer(bytes).locations.size
            }
            TransferKind.Viewer -> viewer = true
            TransferKind.Diagnostics -> {
                diagnostics = true
                diagnosticsEnabled = decodeDiagnosticsTransfer(bytes)
            }
            TransferKind.FavoriteFolderView -> favoriteFolderView = true
            TransferKind.FolderState -> {
                val state = decodeFolderState(bytes)
                folderPinned = state.pinned.size
                folderHidden = state.hidden.size
                folderExcluded = state.excluded.size
            }
            TransferKind.PhotoConfigs -> photoConfigCount = decodePhotoConfigs(bytes).configs.size
        }
    }
    return TransferPreview(
        kinds = validated.keys,
        favoriteMediaCount = mediaCount,
        favoriteFolderCount = folderCount,
        includesAppearance = appearance,
        includesBrowse = browse,
        includesContentSort = content,
        contentSortLocations = contentLocations,
        includesViewer = viewer,
        includesDiagnostics = diagnostics,
        diagnosticsEnabled = diagnosticsEnabled,
        includesFavoriteFolderView = favoriteFolderView,
        folderPinned = folderPinned,
        folderHidden = folderHidden,
        folderExcluded = folderExcluded,
        photoConfigCount = photoConfigCount,
        unreadable = unreadable,
    )
}

fun parseTransferZipEntries(bytes: ByteArray): Map<String, ByteArray> {
    if (!looksLikeZip(bytes)) throw BackupCorruptException("not a zip")
    val scratch = File.createTempFile("gallery-transfer", ".zip")
    try {
        scratch.writeBytes(bytes)
        java.util.zip.ZipFile(scratch).use { zip ->
            val out = linkedMapOf<String, ByteArray>()
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = entry.name
                if (isForbiddenBackupName(name)) {
                    throw BackupCorruptException("forbidden entry")
                }
                if (!isSafeZipEntryName(name)) {
                    throw BackupCorruptException("unsafe entry")
                }
                // Ignore unknown names so older/extra files do not block restore.
                if (name !in ALLOWED_TRANSFER_ENTRIES) continue
                out[name] = zip.getInputStream(entry).use { it.readBytes() }
            }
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
