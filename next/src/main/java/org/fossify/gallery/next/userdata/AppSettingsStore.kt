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

const val APP_SETTINGS_SCHEMA_VERSION = 1
const val APP_SETTINGS_FILE_NAME = "app_settings.json"

const val LANGUAGE_SYSTEM = "system"
const val LANGUAGE_ZH = "zh"

const val DATE_FORMAT_SYSTEM = "system"
const val DATE_FORMAT_YMD = "ymd"
const val DATE_FORMAT_DMY = "dmy"
const val DATE_FORMAT_MDY = "mdy"

/** Only shipped load tier. Other stored values are read back as this one. */
const val LOAD_PRIORITY_PHASE2 = "phase2"

enum class AppLanguage { FollowSystem, Zh }

enum class DateFormatStyle { System, Ymd, Dmy, Mdy }

@Serializable
data class AppSettingsFile(
    val schemaVersion: Int = APP_SETTINGS_SCHEMA_VERSION,
    val language: String = LANGUAGE_SYSTEM,
    val dateFormat: String = DATE_FORMAT_SYSTEM,
    val loadPriority: String = LOAD_PRIORITY_PHASE2,
)

fun AppSettingsFile.resolvedLanguage(): AppLanguage =
    if (language == LANGUAGE_ZH) AppLanguage.Zh else AppLanguage.FollowSystem

fun AppSettingsFile.resolvedDateFormat(): DateFormatStyle = when (dateFormat) {
    DATE_FORMAT_YMD -> DateFormatStyle.Ymd
    DATE_FORMAT_DMY -> DateFormatStyle.Dmy
    DATE_FORMAT_MDY -> DateFormatStyle.Mdy
    else -> DateFormatStyle.System
}

fun AppSettingsFile.normalized(): AppSettingsFile = copy(
    schemaVersion = APP_SETTINGS_SCHEMA_VERSION,
    language = if (language == LANGUAGE_ZH) LANGUAGE_ZH else LANGUAGE_SYSTEM,
    dateFormat = when (dateFormat) {
        DATE_FORMAT_YMD, DATE_FORMAT_DMY, DATE_FORMAT_MDY -> dateFormat
        else -> DATE_FORMAT_SYSTEM
    },
    loadPriority = LOAD_PRIORITY_PHASE2,
)

class FileAppSettingsStore(
    private val directory: File,
    private val json: Json = AppSettingsJson,
) {
    private val file get() = File(directory, APP_SETTINGS_FILE_NAME)
    private val mutable = MutableStateFlow(readFile())
    val state: StateFlow<AppSettingsFile> = mutable.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        update {
            it.copy(language = if (language == AppLanguage.Zh) LANGUAGE_ZH else LANGUAGE_SYSTEM)
        }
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

    fun reload() {
        mutable.value = readFile()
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

fun peekAppSettings(directory: File): AppSettingsFile = FileAppSettingsStore(directory).state.value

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
