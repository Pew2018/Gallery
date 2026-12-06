package org.fossify.gallery.next.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import java.time.ZoneId
import java.util.Locale
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.formatGroupKey
import org.fossify.gallery.next.userdata.formatUserDateTime

val LocalDateFormatStyle = staticCompositionLocalOf { DateFormatStyle.System }

@Composable
fun formatEpochMillis(epochMs: Long): String = formatUserDateTime(
    epochMs = epochMs,
    style = LocalDateFormatStyle.current,
    zone = ZoneId.systemDefault(),
    locale = currentConfigurationLocale(),
)

@Composable
fun formatGroupLabel(key: String): String = formatGroupKey(
    key = key,
    style = LocalDateFormatStyle.current,
    locale = currentConfigurationLocale(),
)

@Composable
private fun currentConfigurationLocale(): Locale {
    val locales = LocalConfiguration.current.locales
    return if (locales.isEmpty) Locale.getDefault() else locales[0]
}
