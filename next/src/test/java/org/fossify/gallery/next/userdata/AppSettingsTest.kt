package org.fossify.gallery.next.userdata

import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppSettingsTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun dateFormatsAndGroupKeys() {
        val zone = ZoneId.of("UTC")
        val epoch = LocalDate.of(2026, 12, 5).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(
            "2026-12-05 00:00",
            formatUserDateTime(epoch, DateFormatStyle.Ymd, zone, Locale.US),
        )
        assertEquals(
            "05/12/2026 00:00",
            formatUserDateTime(epoch, DateFormatStyle.Dmy, zone, Locale.US),
        )
        assertEquals(
            "12/05/2026 00:00",
            formatUserDateTime(epoch, DateFormatStyle.Mdy, zone, Locale.US),
        )
        assertEquals("2026-12-05", formatGroupKey("2026-12-05", DateFormatStyle.Ymd, Locale.US))
        assertEquals("05/12/2026", formatGroupKey("2026-12-05", DateFormatStyle.Dmy, Locale.US))
        assertEquals("12/05/2026", formatGroupKey("2026-12-05", DateFormatStyle.Mdy, Locale.US))
        assertEquals("2026-12", formatGroupKey("2026-12", DateFormatStyle.Ymd, Locale.US))
        assertEquals("trip", formatGroupKey("trip", DateFormatStyle.Dmy, Locale.US))
    }

    @Test
    fun unknownLoadPriorityIsReadAsPhase2() {
        val dir = temp.newFolder("userdata")
        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"language":"zh","dateFormat":"ymd","loadPriority":"speed"}""",
        )
        val store = FileAppSettingsStore(dir)
        assertEquals(LOAD_PRIORITY_PHASE2, store.state.value.loadPriority)
        assertEquals(AppLanguage.Zh, store.state.value.resolvedLanguage())
        assertEquals(DateFormatStyle.Ymd, store.state.value.resolvedDateFormat())
        store.setDateFormat(DateFormatStyle.Mdy)
        val reloaded = FileAppSettingsStore(dir)
        assertEquals(LOAD_PRIORITY_PHASE2, reloaded.state.value.loadPriority)
        assertEquals(DateFormatStyle.Mdy, reloaded.state.value.resolvedDateFormat())
        assertEquals(AppLanguage.Zh, reloaded.state.value.resolvedLanguage())
    }
}
