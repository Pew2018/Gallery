package org.fossify.gallery.next.userdata

import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fossify.gallery.next.ui.settings.FluentThemeColorUtils
import org.fossify.gallery.next.ui.settings.M2ThemeColorUtils
import org.fossify.gallery.next.ui.settings.ThemeColorUtils

const val APP_SETTINGS_SCHEMA_VERSION = 1
const val APP_SETTINGS_FILE_NAME = "app_settings.json"

/** Written value. Legacy files may still say [LANGUAGE_LEGACY_SYSTEM]. */
const val LANGUAGE_AUTO = "auto"
const val LANGUAGE_LEGACY_SYSTEM = "system"
const val LANGUAGE_LEGACY_ZH = "zh"

const val DATE_FORMAT_SYSTEM = "system"
const val DATE_FORMAT_YMD = "ymd"
const val DATE_FORMAT_DMY = "dmy"
const val DATE_FORMAT_MDY = "mdy"

/** Only shipped load tier. Other stored values are read back as this one. */
const val LOAD_PRIORITY_PHASE2 = "phase2"

/** `0` follow system, `1` light, `2` dark. */
const val UI_MODE_FOLLOW_SYSTEM = "0"
const val UI_MODE_LIGHT = "1"
const val UI_MODE_DARK = "2"

const val THEME_SOURCE_MONET = "monet"
const val THEME_ACCENT_DEFAULT = "#D97197"

/** Theme skins. [THEME_STYLE_M3E] is the untouched default; M2 and Fluent are opt-in skins. */
/** Video first-frame cover disk cache budget, in MB. */
const val VIDEO_THUMBNAIL_CACHE_LIMIT_MIN_MB = 50
const val VIDEO_THUMBNAIL_CACHE_LIMIT_MAX_MB = 3072
const val VIDEO_THUMBNAIL_CACHE_LIMIT_DEFAULT_MB = 300

const val THEME_STYLE_M3E = "m3e"
const val THEME_STYLE_M2 = "m2"
const val THEME_STYLE_FLUENT = "fluent"
private val THEME_STYLES = setOf(THEME_STYLE_M3E, THEME_STYLE_M2, THEME_STYLE_FLUENT)

private val UI_MODES = setOf(UI_MODE_FOLLOW_SYSTEM, UI_MODE_LIGHT, UI_MODE_DARK)

/**
 * Eleven in-app languages. [code] is what `app_settings.json` stores
 * (MaterialNG codes). [languageTag] is the BCP-47 tag applied to the context.
 */
enum class AppLanguage(val code: String, val languageTag: String) {
    FollowSystem("auto", ""),
    English("en", "en"),
    ZhHans("zh-rCN", "zh-CN"),
    ZhHant("zh-rTW", "zh-TW"),
    Vietnamese("vi", "vi"),
    Russian("ru", "ru"),
    Persian("fa", "fa"),
    Arabic("ar", "ar"),
    Azerbaijani("az", "az"),
    Bangla("bn", "bn"),
    Bakhtiari("bqi-rIR", "bqi-IR"),
    ;

    val locale: Locale?
        get() = languageTag.takeIf { it.isNotEmpty() }?.let(Locale::forLanguageTag)

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.find { it.code == code } ?: FollowSystem
    }
}

enum class DateFormatStyle { System, Ymd, Dmy, Mdy }

@Serializable
data class AppSettingsFile(
    val schemaVersion: Int = APP_SETTINGS_SCHEMA_VERSION,
    val language: String = LANGUAGE_AUTO,
    val dateFormat: String = DATE_FORMAT_SYSTEM,
    val loadPriority: String = LOAD_PRIORITY_PHASE2,
    val uiModeNight: String = UI_MODE_FOLLOW_SYSTEM,
    val themeColorSource: String = THEME_SOURCE_MONET,
    /** Material 2 color source; separate so each skin keeps its own selected theme color. */
    val m2ThemeColorSource: String = M2ThemeColorUtils.DEFAULT_SOURCE,
    /** Fluent color source (8 curated presets or custom HEX); never shared with M3E/M2. */
    val fluentThemeColorSource: String = FluentThemeColorUtils.DEFAULT_SOURCE,
    val themePaletteStyle: String = ThemeColorUtils.DEFAULT_STYLE,
    /** M3E custom HEX; each skin keeps its own custom accent. */
    val customAccentHex: String = THEME_ACCENT_DEFAULT,
    val m2CustomAccentHex: String = THEME_ACCENT_DEFAULT,
    val fluentCustomAccentHex: String = THEME_ACCENT_DEFAULT,
    /** Missing in files written before the M2 skin existed; those stay on M3E. */
    val themeStyle: String = THEME_STYLE_M3E,
    val diagnosticsEnabled: Boolean = true,
    /**
     * Library scan bar. Off hides the indicator only; scanning still runs.
     * Missing keys stay on, which is how every existing file behaved.
     */
    val showScanBar: Boolean = true,
    /**
     * M3E bottom bar style. On keeps the floating pill toolbar; off uses the official
     * Material 3 bottom NavigationBar docked to the window edge. M2 ignores it.
     */
    val floatingBottomBar: Boolean = true,
    /** Fluent bottom bar style, independent from M3E's [floatingBottomBar]. */
    val fluentFloatingBottomBar: Boolean = true,
    /**
     * [MEDIA_BACKGROUND_UNSET] until the user (or the legacy viewer key) chooses a
     * matte; the viewer resolves it to follow-theme meanwhile.
     */
    val mediaBackground: String = MEDIA_BACKGROUND_UNSET,
    /**
     * Total budget for the disk cache of video first-frame covers, in MB.
     * Older files without the key get the 300 MB default.
     */
    val videoThumbnailCacheLimitMb: Int = VIDEO_THUMBNAIL_CACHE_LIMIT_DEFAULT_MB,
)

fun AppSettingsFile.resolvedLanguage(): AppLanguage = when (language) {
    LANGUAGE_LEGACY_SYSTEM, LANGUAGE_AUTO -> AppLanguage.FollowSystem
    LANGUAGE_LEGACY_ZH -> AppLanguage.ZhHans
    else -> AppLanguage.fromCode(language)
}

/** Follow-theme until the user or the legacy video key picks a matte. */
fun AppSettingsFile.resolvedMediaBackground(): MediaBackgroundMode =
    if (mediaBackground.isBlank()) {
        MediaBackgroundMode.FollowTheme
    } else {
        mediaBackgroundModeOf(mediaBackground)
    }

fun AppSettingsFile.resolvedDateFormat(): DateFormatStyle = when (dateFormat) {
    DATE_FORMAT_YMD -> DateFormatStyle.Ymd
    DATE_FORMAT_DMY -> DateFormatStyle.Dmy
    DATE_FORMAT_MDY -> DateFormatStyle.Mdy
    else -> DateFormatStyle.System
}

fun AppSettingsFile.normalized(): AppSettingsFile = copy(
    schemaVersion = APP_SETTINGS_SCHEMA_VERSION,
    language = resolvedLanguage().code,
    dateFormat = when (dateFormat) {
        DATE_FORMAT_YMD, DATE_FORMAT_DMY, DATE_FORMAT_MDY -> dateFormat
        else -> DATE_FORMAT_SYSTEM
    },
    loadPriority = LOAD_PRIORITY_PHASE2,
    uiModeNight = if (uiModeNight in UI_MODES) uiModeNight else UI_MODE_FOLLOW_SYSTEM,
    themeColorSource = ThemeColorUtils.restoreSavedSource(themeColorSource) ?: THEME_SOURCE_MONET,
    m2ThemeColorSource = M2ThemeColorUtils.restoreSavedSource(m2ThemeColorSource)
        ?: M2ThemeColorUtils.DEFAULT_SOURCE,
    fluentThemeColorSource = FluentThemeColorUtils.restoreSavedSource(fluentThemeColorSource)
        ?: FluentThemeColorUtils.DEFAULT_SOURCE,
    themePaletteStyle = themePaletteStyle.takeIf(ThemeColorUtils::isValidPaletteStyle)
        ?: ThemeColorUtils.DEFAULT_STYLE,
    customAccentHex = ThemeColorUtils.normalizeAccentHex(customAccentHex) ?: THEME_ACCENT_DEFAULT,
    m2CustomAccentHex = ThemeColorUtils.normalizeAccentHex(m2CustomAccentHex) ?: THEME_ACCENT_DEFAULT,
    fluentCustomAccentHex = ThemeColorUtils.normalizeAccentHex(fluentCustomAccentHex) ?: THEME_ACCENT_DEFAULT,
    themeStyle = if (themeStyle in THEME_STYLES) themeStyle else THEME_STYLE_M3E,
    diagnosticsEnabled = diagnosticsEnabled,
    showScanBar = showScanBar,
    floatingBottomBar = floatingBottomBar,
    fluentFloatingBottomBar = fluentFloatingBottomBar,
    mediaBackground = if (mediaBackground.isBlank()) {
        MEDIA_BACKGROUND_UNSET
    } else {
        mediaBackgroundStored(mediaBackgroundModeOf(mediaBackground))
    },
    videoThumbnailCacheLimitMb = videoThumbnailCacheLimitMb.coerceIn(
        VIDEO_THUMBNAIL_CACHE_LIMIT_MIN_MB,
        VIDEO_THUMBNAIL_CACHE_LIMIT_MAX_MB,
    ),
)

class FileAppSettingsStore(
    private val directory: File,
    private val json: Json = AppSettingsJson,
) {
    private val file get() = File(directory, APP_SETTINGS_FILE_NAME)
    private val mutable = MutableStateFlow(readFile())
    val state: StateFlow<AppSettingsFile> = mutable.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        update { it.copy(language = language.code) }
    }

    fun setUiModeNight(mode: String) {
        update { it.copy(uiModeNight = mode) }
    }

    fun setThemeColorSource(source: String) {
        update { it.copy(themeColorSource = source) }
    }

    fun setM2ThemeColorSource(source: String) {
        update { it.copy(m2ThemeColorSource = source) }
    }

    fun setFluentThemeColorSource(source: String) {
        update { it.copy(fluentThemeColorSource = source) }
    }

    fun setThemePaletteStyle(style: String) {
        update { it.copy(themePaletteStyle = style) }
    }

    fun setThemeStyle(style: String) {
        if (style !in THEME_STYLES) return
        update { it.copy(themeStyle = style) }
    }

    fun setCustomAccentHex(hex: String): Boolean {
        val normalized = ThemeColorUtils.normalizeAccentHex(hex) ?: return false
        update { it.copy(customAccentHex = normalized) }
        return true
    }

    fun setM2CustomAccentHex(hex: String): Boolean {
        val normalized = ThemeColorUtils.normalizeAccentHex(hex) ?: return false
        update { it.copy(m2CustomAccentHex = normalized) }
        return true
    }

    fun setFluentCustomAccentHex(hex: String): Boolean {
        val normalized = ThemeColorUtils.normalizeAccentHex(hex) ?: return false
        update { it.copy(fluentCustomAccentHex = normalized) }
        return true
    }

    fun setDateFormat(style: DateFormatStyle) {
        val stored = when (style) {
            DateFormatStyle.System -> DATE_FORMAT_SYSTEM
            DateFormatStyle.Ymd -> DATE_FORMAT_YMD
            DateFormatStyle.Dmy -> DATE_FORMAT_DMY
            DateFormatStyle.Mdy -> DATE_FORMAT_MDY
        }
        update { it.copy(dateFormat = stored) }
    }

    fun setDiagnosticsEnabled(enabled: Boolean) {
        update { it.copy(diagnosticsEnabled = enabled) }
    }

    fun setShowScanBar(shown: Boolean) {
        update { it.copy(showScanBar = shown) }
    }

    fun setFloatingBottomBar(enabled: Boolean) {
        update { it.copy(floatingBottomBar = enabled) }
    }

    fun setFluentFloatingBottomBar(enabled: Boolean) {
        update { it.copy(fluentFloatingBottomBar = enabled) }
    }

    fun setMediaBackground(mode: MediaBackgroundMode) {
        update { it.copy(mediaBackground = mediaBackgroundStored(mode)) }
    }

    fun setVideoThumbnailCacheLimitMb(mb: Int) {
        update { it.copy(videoThumbnailCacheLimitMb = mb) }
    }

    fun replace(settings: AppSettingsFile) {
        val next = settings.normalized()
        write(next)
        mutable.value = next
    }

    fun reload() {
        mutable.value = readFile()
        noteAppSettingsChanged()
    }

    private fun update(transform: (AppSettingsFile) -> AppSettingsFile) {
        val next = transform(mutable.value).normalized()
        write(next)
        mutable.value = next
    }

    private fun write(settings: AppSettingsFile) {
        directory.mkdirs()
        val payload = json.encodeToString(AppSettingsFile.serializer(), settings.normalized())
        val tmp = File(directory, "$APP_SETTINGS_FILE_NAME.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(file)) {
            file.writeText(payload)
            tmp.delete()
        }
        noteAppSettingsChanged()
    }

    private fun readFile(): AppSettingsFile {
        if (!file.isFile) return AppSettingsFile()
        return try {
            val decoded = json.decodeFromString(AppSettingsFile.serializer(), file.readText())
            if (decoded.schemaVersion != APP_SETTINGS_SCHEMA_VERSION) {
                AppSettingsFile()
            } else {
                decoded.normalized()
            }
        } catch (_: Exception) {
            AppSettingsFile()
        }
    }
}

private object AppSettingsPeekCache {
    var generation: Int = 0
    var key: String? = null
    var value: AppSettingsFile? = null
}

private fun noteAppSettingsChanged() {
    AppSettingsPeekCache.generation++
}

/**
 * Language for a new activity. The file is parsed once per process until it
 * changes; every folder, search, and editor launch used to read it on the main
 * thread before the first frame.
 */
fun peekAppSettings(directory: File): AppSettingsFile {
    val file = File(directory, APP_SETTINGS_FILE_NAME)
    val key = "${file.absolutePath}:${file.lastModified()}:${file.length()}:${AppSettingsPeekCache.generation}"
    val cached = AppSettingsPeekCache.value
    if (AppSettingsPeekCache.key == key && cached != null) return cached
    val value = FileAppSettingsStore(directory).state.value
    AppSettingsPeekCache.key = key
    AppSettingsPeekCache.value = value
    return value
}

fun formatUserDateTime(
    epochMs: Long,
    style: DateFormatStyle,
    zone: ZoneId,
    locale: Locale,
): String {
    val zoned = Instant.ofEpochMilli(epochMs).atZone(zone)
    val formatter = when (style) {
        DateFormatStyle.System ->
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
        DateFormatStyle.Ymd -> DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
        DateFormatStyle.Dmy -> DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.US)
        DateFormatStyle.Mdy -> DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm", Locale.US)
    }
    return formatter.format(zoned)
}

fun formatGroupKey(key: String, style: DateFormatStyle, locale: Locale): String {
    val day = DAY_KEY.matchEntire(key)
    if (day != null) {
        val date = LocalDate.of(
            day.groupValues[1].toInt(),
            day.groupValues[2].toInt(),
            day.groupValues[3].toInt(),
        )
        val formatter = when (style) {
            DateFormatStyle.System ->
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
            DateFormatStyle.Ymd -> DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
            DateFormatStyle.Dmy -> DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)
            DateFormatStyle.Mdy -> DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US)
        }
        return formatter.format(date)
    }
    val month = MONTH_KEY.matchEntire(key)
    if (month != null) {
        val year = month.groupValues[1].toInt()
        val monthValue = month.groupValues[2].toInt()
        return when (style) {
            DateFormatStyle.Ymd -> key
            DateFormatStyle.Dmy, DateFormatStyle.Mdy ->
                "%02d/%04d".format(Locale.US, monthValue, year)
            DateFormatStyle.System ->
                DateTimeFormatter.ofPattern("MMM yyyy", locale).format(YearMonth.of(year, monthValue))
        }
    }
    return key
}

/**
 * Floating date pill label: Today / Yesterday when possible, else a short same-year
 * weekday form for System style, otherwise [formatGroupKey].
 */
fun formatFloatingGroupKey(
    key: String,
    style: DateFormatStyle,
    locale: Locale,
    todayLabel: String,
    yesterdayLabel: String,
    today: LocalDate = LocalDate.now(),
): String {
    val day = DAY_KEY.matchEntire(key) ?: return formatGroupKey(key, style, locale)
    val date = LocalDate.of(
        day.groupValues[1].toInt(),
        day.groupValues[2].toInt(),
        day.groupValues[3].toInt(),
    )
    when (ChronoUnit.DAYS.between(date, today)) {
        0L -> return todayLabel
        1L -> return yesterdayLabel
    }
    if (style == DateFormatStyle.System && date.year == today.year) {
        return DateTimeFormatter.ofPattern("EEE, MMM d", locale).format(date)
    }
    return formatGroupKey(key, style, locale)
}

private val DAY_KEY = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")
private val MONTH_KEY = Regex("""^(\d{4})-(\d{2})$""")

internal val AppSettingsJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}
