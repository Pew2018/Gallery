package org.fossify.gallery.next.backup

import kotlinx.serialization.Serializable
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.ContentGroupGranularity
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.browse.DEFAULT_CONTENT_SHORTCUTS
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.DEFAULT_NAV_SLOTS
import org.fossify.gallery.next.browse.MAX_CONTENT_SHORTCUTS
import org.fossify.gallery.next.browse.defaultAlbumSortDescending
import org.fossify.gallery.next.browse.sanitizeNavSlots
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.AlbumHomePreferences
import org.fossify.gallery.next.ui.settings.FluentThemeColorUtils
import org.fossify.gallery.next.ui.settings.M2ThemeColorUtils
import org.fossify.gallery.next.ui.settings.ThemeColorUtils
import org.fossify.gallery.next.userdata.APP_SETTINGS_SCHEMA_VERSION
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.AppSettingsFile
import org.fossify.gallery.next.userdata.DATE_FORMAT_DMY
import org.fossify.gallery.next.userdata.DATE_FORMAT_MDY
import org.fossify.gallery.next.userdata.DATE_FORMAT_SYSTEM
import org.fossify.gallery.next.userdata.DATE_FORMAT_YMD
import org.fossify.gallery.next.userdata.LANGUAGE_AUTO
import org.fossify.gallery.next.userdata.LANGUAGE_LEGACY_SYSTEM
import org.fossify.gallery.next.userdata.LANGUAGE_LEGACY_ZH
import org.fossify.gallery.next.userdata.THEME_ACCENT_DEFAULT
import org.fossify.gallery.next.userdata.THEME_SOURCE_MONET
import org.fossify.gallery.next.userdata.THEME_STYLE_FLUENT
import org.fossify.gallery.next.userdata.THEME_STYLE_M2
import org.fossify.gallery.next.userdata.THEME_STYLE_M3E
import org.fossify.gallery.next.userdata.UI_MODE_DARK
import org.fossify.gallery.next.userdata.UI_MODE_FOLLOW_SYSTEM
import org.fossify.gallery.next.userdata.UI_MODE_LIGHT
import org.fossify.gallery.next.userdata.VIDEO_THUMBNAIL_CACHE_LIMIT_MAX_MB
import org.fossify.gallery.next.userdata.VIDEO_THUMBNAIL_CACHE_LIMIT_MIN_MB
import org.fossify.gallery.next.userdata.MediaBackgroundMode
import org.fossify.gallery.next.userdata.mediaBackgroundModeOf
import org.fossify.gallery.next.userdata.mediaBackgroundStored
import org.fossify.gallery.next.userdata.resolvedMediaBackground
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.userdata.frameExportLocationOf
import org.fossify.gallery.next.viewer.FrameExportLocation
import org.fossify.gallery.next.userdata.normalized

private val UI_MODES = setOf(UI_MODE_FOLLOW_SYSTEM, UI_MODE_LIGHT, UI_MODE_DARK)
private val DATE_FORMATS = setOf(DATE_FORMAT_SYSTEM, DATE_FORMAT_YMD, DATE_FORMAT_DMY, DATE_FORMAT_MDY)
private val THEME_STYLES = setOf(THEME_STYLE_M3E, THEME_STYLE_M2, THEME_STYLE_FLUENT)

@Serializable
data class AppearanceTransfer(
    val format: String = FORMAT_SETTINGS_APPEARANCE,
    val version: Int = TRANSFER_VERSION,
    val uiModeNight: String = UI_MODE_FOLLOW_SYSTEM,
    val themeColorSource: String = THEME_SOURCE_MONET,
    val m2ThemeColorSource: String = M2ThemeColorUtils.DEFAULT_SOURCE,
    /** Missing in backups written before the Fluent skin: restores as the default Fluent blue. */
    val fluentThemeColorSource: String = FluentThemeColorUtils.DEFAULT_SOURCE,
    val themePaletteStyle: String = ThemeColorUtils.DEFAULT_STYLE,
    /** M3E custom HEX; each skin exports its own custom accent. */
    val customAccentHex: String = THEME_ACCENT_DEFAULT,
    /** Missing in older backups: restores as the default custom accent. */
    val m2CustomAccentHex: String = THEME_ACCENT_DEFAULT,
    val fluentCustomAccentHex: String = THEME_ACCENT_DEFAULT,
    /** Missing in older backup files: those restore as the M3E default. */
    val themeStyle: String = THEME_STYLE_M3E,
    val language: String = LANGUAGE_AUTO,
    val dateFormat: String = DATE_FORMAT_SYSTEM,
    val mediaBackground: String = MediaBackgroundMode.FollowTheme.name,
    /** Same default as [org.fossify.gallery.next.userdata.AppSettingsFile.showScanBar]. */
    val showScanBar: Boolean = true,
    /** Missing in older backups: restores as the floating M3E bar default. */
    val floatingBottomBar: Boolean = true,
    /** Fluent bottom bar switch, exported independently from M3E's. */
    val fluentFloatingBottomBar: Boolean = true,
    /** Null on backups written before the video cover cache budget existed. */
    val videoThumbnailCacheLimitMb: Int? = null,
)

@Serializable
data class BrowseTransfer(
    val format: String = FORMAT_SETTINGS_BROWSE,
    val version: Int = TRANSFER_VERSION,
    val navSlots: List<String> = DEFAULT_NAV_SLOTS.map { it.name },
    val albumSort: String = AlbumSortMode.Name.name,
    val albumSortDescending: Boolean = false,
    /** Null when an older backup did not record album-home layout. */
    val layout: String? = null,
    val columnsPortrait: Int? = null,
    val columnsLandscape: Int? = null,
    val randomSeed: Long? = null,
)

@Serializable
data class ContentSortLocation(
    val key: String,
    val sort: String,
    val sortDescending: Boolean,
    /** Null on backups that only stored sort. New files always fill these. */
    val group: String? = null,
    val showCount: Boolean? = null,
    val layout: String? = null,
    val columnsPortrait: Int? = null,
    val columnsLandscape: Int? = null,
    val showFileName: Boolean? = null,
    val filter: List<String>? = null,
    val shortcuts: List<String>? = null,
    val randomSeed: Long? = null,
)

@Serializable
data class ContentSortTransfer(
    val format: String = FORMAT_SETTINGS_CONTENT_SORT,
    val version: Int = TRANSFER_VERSION,
    /**
     * False on older files that only stored sort. Those imports leave grouping,
     * layout, columns, names, filters, shortcuts, and seeds alone.
     */
    val includesView: Boolean = false,
    val locations: List<ContentSortLocation> = emptyList(),
)

@Serializable
data class ViewerTransfer(
    val format: String = FORMAT_SETTINGS_VIEWER,
    val version: Int = TRANSFER_VERSION,
    val allowZoom: Boolean = true,
    val allowDoubleTap: Boolean = true,
    val allowOneToOne: Boolean = true,
    val allowRotate: Boolean = true,
    val allowSwipeDownClose: Boolean = true,
    val orientation: String = ViewerOrientationMode.FollowSystem.name,
    val maxBrightness: Boolean = false,
    val keepScreenOn: Boolean = false,
    val showInCutout: Boolean = false,
    val useSystemVideoPlayer: Boolean = false,
    val videoAutostart: Boolean = true,
    val videoLoop: Boolean = false,
    val videoMuted: Boolean = false,
    val frameExportConfigured: Boolean = false,
    val frameExportLocation: String = FrameExportLocation.CurrentFolder.name,
    val frameExportFolder: String = "",
)

@Serializable
data class DiagnosticsTransfer(
    val format: String = FORMAT_SETTINGS_DIAGNOSTICS,
    val version: Int = TRANSFER_VERSION,
    val enabled: Boolean = true,
)

fun encodeAppearanceTransfer(settings: AppSettingsFile): ByteArray {
    val n = settings.normalized()
    val payload = AppearanceTransfer(
        uiModeNight = n.uiModeNight,
        themeColorSource = n.themeColorSource,
        m2ThemeColorSource = n.m2ThemeColorSource,
        fluentThemeColorSource = n.fluentThemeColorSource,
        themePaletteStyle = n.themePaletteStyle,
        customAccentHex = n.customAccentHex,
        m2CustomAccentHex = n.m2CustomAccentHex,
        fluentCustomAccentHex = n.fluentCustomAccentHex,
        themeStyle = n.themeStyle,
        language = n.language,
        dateFormat = n.dateFormat,
        mediaBackground = n.resolvedMediaBackground().name,
        showScanBar = n.showScanBar,
        floatingBottomBar = n.floatingBottomBar,
        fluentFloatingBottomBar = n.fluentFloatingBottomBar,
        videoThumbnailCacheLimitMb = n.videoThumbnailCacheLimitMb,
    )
    return encode(payload, AppearanceTransfer.serializer())
}

fun decodeAppearanceTransfer(bytes: ByteArray): AppearanceTransfer {
    val decoded = decode(bytes, AppearanceTransfer.serializer())
    if (decoded.format != FORMAT_SETTINGS_APPEARANCE) {
        throw BackupCorruptException("appearance format")
    }
    if (decoded.version != TRANSFER_VERSION) {
        throw BackupCorruptException("appearance version")
    }
    if (decoded.uiModeNight !in UI_MODES) throw BackupCorruptException("appearance uiMode")
    if (ThemeColorUtils.restoreSavedSource(decoded.themeColorSource) == null) {
        throw BackupCorruptException("appearance theme source")
    }
    if (M2ThemeColorUtils.restoreSavedSource(decoded.m2ThemeColorSource) == null) {
        throw BackupCorruptException("appearance m2 theme source")
    }
    if (FluentThemeColorUtils.restoreSavedSource(decoded.fluentThemeColorSource) == null) {
        throw BackupCorruptException("appearance fluent theme source")
    }
    if (!ThemeColorUtils.isValidPaletteStyle(decoded.themePaletteStyle)) {
        throw BackupCorruptException("appearance palette")
    }
    if (ThemeColorUtils.normalizeAccentHex(decoded.customAccentHex) == null) {
        throw BackupCorruptException("appearance accent")
    }
    if (ThemeColorUtils.normalizeAccentHex(decoded.m2CustomAccentHex) == null) {
        throw BackupCorruptException("appearance m2 accent")
    }
    if (ThemeColorUtils.normalizeAccentHex(decoded.fluentCustomAccentHex) == null) {
        throw BackupCorruptException("appearance fluent accent")
    }
    if (decoded.themeStyle !in THEME_STYLES) throw BackupCorruptException("appearance theme style")
    val language = when (decoded.language) {
        LANGUAGE_LEGACY_SYSTEM -> LANGUAGE_AUTO
        LANGUAGE_LEGACY_ZH -> AppLanguage.ZhHans.code
        else -> decoded.language
    }
    if (AppLanguage.entries.none { it.code == language }) {
        throw BackupCorruptException("appearance language")
    }
    if (decoded.dateFormat !in DATE_FORMATS) throw BackupCorruptException("appearance dateFormat")
    val mediaBackground = runCatching { MediaBackgroundMode.valueOf(decoded.mediaBackground) }
        .getOrElse { throw BackupCorruptException("appearance media background") }
    val cacheLimit = decoded.videoThumbnailCacheLimitMb
    if (cacheLimit != null && cacheLimit !in VIDEO_THUMBNAIL_CACHE_LIMIT_MIN_MB..VIDEO_THUMBNAIL_CACHE_LIMIT_MAX_MB) {
        throw BackupCorruptException("appearance thumbnail cache limit")
    }
    return decoded.copy(language = language, mediaBackground = mediaBackground.name)
}

fun appearanceToAppSettings(transfer: AppearanceTransfer, base: AppSettingsFile): AppSettingsFile =
    base.copy(
        schemaVersion = APP_SETTINGS_SCHEMA_VERSION,
        uiModeNight = transfer.uiModeNight,
        themeColorSource = transfer.themeColorSource,
        m2ThemeColorSource = transfer.m2ThemeColorSource,
        fluentThemeColorSource = transfer.fluentThemeColorSource,
        themePaletteStyle = transfer.themePaletteStyle,
        customAccentHex = transfer.customAccentHex,
        m2CustomAccentHex = transfer.m2CustomAccentHex,
        fluentCustomAccentHex = transfer.fluentCustomAccentHex,
        themeStyle = transfer.themeStyle,
        language = transfer.language,
        dateFormat = transfer.dateFormat,
        mediaBackground = mediaBackgroundStored(mediaBackgroundModeOf(transfer.mediaBackground)),
        showScanBar = transfer.showScanBar,
        floatingBottomBar = transfer.floatingBottomBar,
        fluentFloatingBottomBar = transfer.fluentFloatingBottomBar,
        videoThumbnailCacheLimitMb = transfer.videoThumbnailCacheLimitMb
            ?: base.videoThumbnailCacheLimitMb,
        diagnosticsEnabled = base.diagnosticsEnabled,
        loadPriority = base.loadPriority,
    ).normalized()

fun encodeBrowseTransfer(
    navSlots: List<HomeNavSlot>,
    albumSort: AlbumSortMode,
    albumSortDescending: Boolean,
    layout: AlbumLayout,
    columnsPortrait: Int,
    columnsLandscape: Int,
    randomSeed: Long,
): ByteArray {
    val slots = sanitizeNavSlots(navSlots.map { it.name })
    val payload = BrowseTransfer(
        navSlots = slots.map { it.name },
        albumSort = albumSort.name,
        albumSortDescending = albumSortDescending,
        layout = layout.name,
        columnsPortrait = columnsPortrait,
        columnsLandscape = columnsLandscape,
        randomSeed = randomSeed,
    )
    return encode(payload, BrowseTransfer.serializer())
}

fun decodeBrowseTransfer(bytes: ByteArray): BrowseTransfer {
    val decoded = decode(bytes, BrowseTransfer.serializer())
    if (decoded.format != FORMAT_SETTINGS_BROWSE) {
        throw BackupCorruptException("browse format")
    }
    if (decoded.version != TRANSFER_VERSION) {
        throw BackupCorruptException("browse version")
    }
    val slots = sanitizeNavSlots(decoded.navSlots)
    if (slots.size !in 2..4) throw BackupCorruptException("browse navSlots")
    runCatching { AlbumSortMode.valueOf(decoded.albumSort) }
        .getOrElse { throw BackupCorruptException("browse albumSort") }
    val layout = decoded.layout?.let { name ->
        runCatching { AlbumLayout.valueOf(name) }.getOrElse {
            throw BackupCorruptException("browse layout")
        }.name
    }
    return decoded.copy(
        navSlots = slots.map { it.name },
        layout = layout,
        columnsPortrait = decoded.columnsPortrait?.let { requireColumns(it, "browse columns") },
        columnsLandscape = decoded.columnsLandscape?.let { requireColumns(it, "browse columns") },
        randomSeed = decoded.randomSeed?.let { requireSeed(it, "browse seed") },
    )
}

fun browseNavSlots(transfer: BrowseTransfer): List<HomeNavSlot> =
    sanitizeNavSlots(transfer.navSlots)

fun browseAlbumSort(transfer: BrowseTransfer): Pair<AlbumSortMode, Boolean> {
    val sort = AlbumSortMode.valueOf(transfer.albumSort)
    val descending = when (sort) {
        AlbumSortMode.Random, AlbumSortMode.Custom -> defaultAlbumSortDescending(sort)
        else -> transfer.albumSortDescending
    }
    return sort to descending
}

fun encodeContentSortTransfer(locations: List<ContentSortLocation>): ByteArray {
    val payload = ContentSortTransfer(
        includesView = true,
        locations = locations.map { it.withViewDefaults() }.sortedBy { it.key },
    )
    return encode(payload, ContentSortTransfer.serializer())
}

fun decodeContentSortTransfer(bytes: ByteArray): ContentSortTransfer {
    val decoded = decode(bytes, ContentSortTransfer.serializer())
    if (decoded.format != FORMAT_SETTINGS_CONTENT_SORT) {
        throw BackupCorruptException("content sort format")
    }
    if (decoded.version != TRANSFER_VERSION) {
        throw BackupCorruptException("content sort version")
    }
    val out = linkedMapOf<String, ContentSortLocation>()
    for (loc in decoded.locations) {
        if (loc.key.isBlank()) throw BackupCorruptException("content sort key")
        runCatching { ContentSortMode.valueOf(loc.sort) }
            .getOrElse { throw BackupCorruptException("content sort mode") }
        out[loc.key] = if (decoded.includesView) loc.validatedView() else loc
    }
    return ContentSortTransfer(includesView = decoded.includesView, locations = out.values.toList())
}

private fun ContentSortLocation.withViewDefaults(): ContentSortLocation = copy(
    group = group ?: ContentGroupGranularity.None.name,
    showCount = showCount ?: true,
    layout = layout ?: AlbumLayout.Grid.name,
    columnsPortrait = columnsPortrait ?: AlbumHomePreferences.DEFAULT_COLUMNS_PORTRAIT,
    columnsLandscape = columnsLandscape ?: AlbumHomePreferences.DEFAULT_COLUMNS_LANDSCAPE,
    showFileName = showFileName ?: false,
    filter = filter ?: emptyList(),
    shortcuts = shortcuts ?: DEFAULT_CONTENT_SHORTCUTS.map { it.name },
    randomSeed = randomSeed ?: 0L,
)

private fun ContentSortLocation.validatedView(): ContentSortLocation {
    val groupName = group ?: throw BackupCorruptException("content group")
    val groupMode = runCatching { ContentGroupGranularity.valueOf(groupName) }
        .getOrElse { throw BackupCorruptException("content group") }
    val show = showCount ?: throw BackupCorruptException("content count")
    val layoutName = layout ?: throw BackupCorruptException("content layout")
    val layoutMode = runCatching { AlbumLayout.valueOf(layoutName) }
        .getOrElse { throw BackupCorruptException("content layout") }
    val portrait = columnsPortrait?.let { requireColumns(it, "content columns") }
        ?: throw BackupCorruptException("content columns")
    val landscape = columnsLandscape?.let { requireColumns(it, "content columns") }
        ?: throw BackupCorruptException("content columns")
    val names = showFileName ?: throw BackupCorruptException("content names")
    val kinds = filter ?: throw BackupCorruptException("content filter")
    kinds.forEach { name ->
        runCatching { MediaKind.valueOf(name) }.getOrElse {
            throw BackupCorruptException("content filter")
        }
    }
    val actions = shortcuts ?: throw BackupCorruptException("content shortcuts")
    if (actions.size != actions.distinct().size || actions.size > MAX_CONTENT_SHORTCUTS) {
        throw BackupCorruptException("content shortcuts")
    }
    actions.forEach { name ->
        runCatching { ContentShortcutAction.valueOf(name) }.getOrElse {
            throw BackupCorruptException("content shortcuts")
        }
    }
    val seed = randomSeed?.let { requireSeed(it, "content seed") }
        ?: throw BackupCorruptException("content seed")
    return copy(
        group = groupMode.name,
        showCount = show,
        layout = layoutMode.name,
        columnsPortrait = portrait,
        columnsLandscape = landscape,
        showFileName = names,
        filter = kinds,
        shortcuts = actions,
        randomSeed = seed,
    )
}

private fun requireColumns(value: Int, reason: String): Int {
    if (value !in AlbumHomePreferences.MIN_COLUMNS..AlbumHomePreferences.MAX_COLUMNS) {
        throw BackupCorruptException(reason)
    }
    return value
}

private fun requireSeed(value: Long, reason: String): Long {
    if (value < 0L) throw BackupCorruptException(reason)
    return value
}

fun encodeViewerTransfer(prefs: ViewerPrefs): ByteArray {
    val payload = ViewerTransfer(
        allowZoom = prefs.allowZoom,
        allowDoubleTap = prefs.allowDoubleTap,
        allowOneToOne = prefs.allowOneToOne,
        allowRotate = prefs.allowRotate,
        allowSwipeDownClose = prefs.allowSwipeDownClose,
        orientation = prefs.orientation.name,
        maxBrightness = prefs.maxBrightness,
        keepScreenOn = prefs.keepScreenOn,
        showInCutout = prefs.showInCutout,
        useSystemVideoPlayer = prefs.useSystemVideoPlayer,
        videoAutostart = prefs.videoAutostart,
        videoLoop = prefs.videoLoop,
        videoMuted = prefs.videoMuted,
        frameExportConfigured = prefs.frameExportConfigured,
        frameExportLocation = prefs.frameExportLocation.name,
        frameExportFolder = prefs.frameExportFolder,
    )
    return encode(payload, ViewerTransfer.serializer())
}

fun decodeViewerTransfer(bytes: ByteArray): ViewerPrefs {
    val decoded = decode(bytes, ViewerTransfer.serializer())
    if (decoded.format != FORMAT_SETTINGS_VIEWER) {
        throw BackupCorruptException("viewer format")
    }
    if (decoded.version != TRANSFER_VERSION) {
        throw BackupCorruptException("viewer version")
    }
    val orientation = runCatching { ViewerOrientationMode.valueOf(decoded.orientation) }
        .getOrElse { throw BackupCorruptException("viewer orientation") }
    return ViewerPrefs(
        allowZoom = decoded.allowZoom,
        allowDoubleTap = decoded.allowDoubleTap,
        allowOneToOne = decoded.allowOneToOne,
        allowRotate = decoded.allowRotate,
        allowSwipeDownClose = decoded.allowSwipeDownClose,
        orientation = orientation,
        maxBrightness = decoded.maxBrightness,
        keepScreenOn = decoded.keepScreenOn,
        showInCutout = decoded.showInCutout,
        useSystemVideoPlayer = decoded.useSystemVideoPlayer,
        videoAutostart = decoded.videoAutostart,
        videoLoop = decoded.videoLoop,
        videoMuted = decoded.videoMuted,
        frameExportConfigured = decoded.frameExportConfigured,
        frameExportLocation = frameExportLocationOf(decoded.frameExportLocation),
        frameExportFolder = decoded.frameExportFolder,
    )
}

fun encodeDiagnosticsTransfer(enabled: Boolean): ByteArray =
    encode(DiagnosticsTransfer(enabled = enabled), DiagnosticsTransfer.serializer())

fun decodeDiagnosticsTransfer(bytes: ByteArray): Boolean {
    val decoded = decode(bytes, DiagnosticsTransfer.serializer())
    if (decoded.format != FORMAT_SETTINGS_DIAGNOSTICS) {
        throw BackupCorruptException("diagnostics format")
    }
    if (decoded.version != TRANSFER_VERSION) {
        throw BackupCorruptException("diagnostics version")
    }
    return decoded.enabled
}

private fun <T> encode(value: T, serializer: kotlinx.serialization.SerializationStrategy<T>): ByteArray =
    TransferJson.encodeToString(serializer, value).toByteArray(Charsets.UTF_8)

private fun <T> decode(bytes: ByteArray, deserializer: kotlinx.serialization.DeserializationStrategy<T>): T {
    return try {
        TransferJson.decodeFromString(deserializer, bytes.toString(Charsets.UTF_8))
    } catch (e: BackupCorruptException) {
        throw e
    } catch (e: Exception) {
        throw BackupCorruptException(e.message ?: "settings json")
    }
}

/** Kept for callers that only need the encoded nav string. */
fun contentSortDescendingOrDefault(sort: ContentSortMode, descending: Boolean): Boolean =
    if (sort == ContentSortMode.Random) false else descending

fun contentSortModeOrThrow(name: String): ContentSortMode =
    runCatching { ContentSortMode.valueOf(name) }
        .getOrElse { throw BackupCorruptException("content sort mode") }
