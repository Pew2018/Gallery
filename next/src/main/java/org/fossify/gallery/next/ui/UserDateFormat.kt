package org.fossify.gallery.next.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.ZoneId
import java.util.Locale
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.formatGroupKey
import org.fossify.gallery.next.userdata.formatUserDateTime

val LocalDateFormatStyle = staticCompositionLocalOf { DateFormatStyle.System }

@androidx.compose.runtime.Composable
fun formatEpochMillis(epochMs: Long): String = formatUserDateTime(
    epochMs = epochMs,
    style = LocalDateFormatStyle.current,
    zone = ZoneId.systemDefault(),
    locale = Locale.getDefault(),
)

@androidx.compose.runtime.Composable
fun formatGroupLabel(key: String): String = formatGroupKey(
    key = key,
    style = LocalDateFormatStyle.current,
    locale = Locale.getDefault(),
)
