package org.fossify.gallery.next.userdata

import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun floatingGroupKeyPrefersTodayYesterday() {
        val today = LocalDate.of(2026, 12, 7)
        assertEquals(
            "Today",
            formatFloatingGroupKey(
                key = "2026-12-07",
                style = DateFormatStyle.System,
                locale = Locale.US,
                todayLabel = "Today",
                yesterdayLabel = "Yesterday",
                today = today,
            ),
        )
        assertEquals(
            "Yesterday",
            formatFloatingGroupKey(
                key = "2026-12-06",
                style = DateFormatStyle.Ymd,
                locale = Locale.US,
                todayLabel = "Today",
                yesterdayLabel = "Yesterday",
                today = today,
            ),
        )
        assertEquals(
            "Sat, Dec 5",
            formatFloatingGroupKey(
                key = "2026-12-05",
                style = DateFormatStyle.System,
                locale = Locale.US,
                todayLabel = "Today",
                yesterdayLabel = "Yesterday",
                today = today,
            ),
        )
        assertEquals(
            "2025-11-08",
            formatFloatingGroupKey(
                key = "2025-11-08",
                style = DateFormatStyle.Ymd,
                locale = Locale.US,
                todayLabel = "Today",
                yesterdayLabel = "Yesterday",
                today = today,
            ),
        )
        assertEquals(
            "2026-12",
            formatFloatingGroupKey(
                key = "2026-12",
                style = DateFormatStyle.Ymd,
                locale = Locale.US,
                todayLabel = "Today",
                yesterdayLabel = "Yesterday",
                today = today,
            ),
        )
    }

    @Test
    fun unknownLoadPriorityIsReadAsPhase2() {
        val dir = temp.newFolder("userdata")
        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"language":"zh","dateFormat":"ymd","loadPriority":"speed"}""",
        )
        val store = FileAppSettingsStore(dir)
        assertEquals(LOAD_PRIORITY_PHASE2, store.state.value.loadPriority)
        assertEquals(AppLanguage.ZhHans, store.state.value.resolvedLanguage())
        assertEquals("zh-rCN", store.state.value.language)
        assertEquals(DateFormatStyle.Ymd, store.state.value.resolvedDateFormat())
        assertEquals(UI_MODE_FOLLOW_SYSTEM, store.state.value.uiModeNight)
        assertEquals(THEME_SOURCE_MONET, store.state.value.themeColorSource)
        assertEquals("m2_material_blue", store.state.value.m2ThemeColorSource)
        assertEquals("expressive", store.state.value.themePaletteStyle)
        assertEquals(THEME_ACCENT_DEFAULT, store.state.value.customAccentHex)
        store.setDateFormat(DateFormatStyle.Mdy)
        val reloaded = FileAppSettingsStore(dir)
        assertEquals(LOAD_PRIORITY_PHASE2, reloaded.state.value.loadPriority)
        assertEquals(DateFormatStyle.Mdy, reloaded.state.value.resolvedDateFormat())
        assertEquals(AppLanguage.ZhHans, reloaded.state.value.resolvedLanguage())
        assertEquals("zh-rCN", reloaded.state.value.language)
    }

    @Test
    fun legacyLanguageCodesMigrateOnReadAndWrite() {
        val dir = temp.newFolder("userdata-lang")
        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"language":"system"}""",
        )
        val systemStore = FileAppSettingsStore(dir)
        assertEquals(AppLanguage.FollowSystem, systemStore.state.value.resolvedLanguage())
        assertEquals(LANGUAGE_AUTO, systemStore.state.value.language)

        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"language":"zh","dateFormat":"system"}""",
        )
        val zhStore = FileAppSettingsStore(dir)
        assertEquals(AppLanguage.ZhHans, zhStore.state.value.resolvedLanguage())
        assertEquals("zh-rCN", zhStore.state.value.language)
        zhStore.setDateFormat(DateFormatStyle.Ymd)
        val text = File(dir, APP_SETTINGS_FILE_NAME).readText()
        assertTrue(text.contains("\"language\":\"zh-rCN\""))
        assertFalse(text.contains("\"language\":\"zh\""))
        assertFalse(text.contains("\"language\":\"system\""))
    }

    @Test
    fun elevenLanguageCodesRoundTrip() {
        assertEquals(11, AppLanguage.entries.size)
        assertEquals(LANGUAGE_AUTO, AppLanguage.FollowSystem.code)
        assertNull(AppLanguage.FollowSystem.locale)
        assertEquals("zh-CN", AppLanguage.ZhHans.locale?.toLanguageTag())
        assertEquals("zh-TW", AppLanguage.ZhHant.locale?.toLanguageTag())
        assertEquals("bqi-IR", AppLanguage.Bakhtiari.locale?.toLanguageTag())
        assertEquals(AppLanguage.ZhHans, AppLanguage.fromCode("zh-rCN"))
        assertEquals(AppLanguage.FollowSystem, AppLanguage.fromCode("nope"))

        val dir = temp.newFolder("userdata-codes")
        val store = FileAppSettingsStore(dir)
        AppLanguage.entries.forEach { language ->
            store.setLanguage(language)
            assertEquals(language, store.state.value.resolvedLanguage())
            assertEquals(language.code, store.state.value.language)
        }
        val reloaded = FileAppSettingsStore(dir)
        assertEquals(AppLanguage.Bakhtiari, reloaded.state.value.resolvedLanguage())
    }

    @Test
    fun themeFieldsNormalizeAndPersist() {
        val dir = temp.newFolder("userdata-theme")
        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"uiModeNight":"9","themeColorSource":"rose","themePaletteStyle":"nope","customAccentHex":"pink"}""",
        )
        val store = FileAppSettingsStore(dir)
        assertEquals(UI_MODE_FOLLOW_SYSTEM, store.state.value.uiModeNight)
        assertEquals("strawberry_cream", store.state.value.themeColorSource)
        assertEquals("expressive", store.state.value.themePaletteStyle)
        assertEquals(THEME_ACCENT_DEFAULT, store.state.value.customAccentHex)

        store.setUiModeNight(UI_MODE_DARK)
        store.setThemeColorSource("mint_jelly")
        store.setThemePaletteStyle("neutral")
        store.setCustomAccentHex("#abc123")
        val reloaded = FileAppSettingsStore(dir)
        assertEquals(UI_MODE_DARK, reloaded.state.value.uiModeNight)
        assertEquals("mint_jelly", reloaded.state.value.themeColorSource)
        assertEquals("neutral", reloaded.state.value.themePaletteStyle)
        assertEquals("#ABC123", reloaded.state.value.customAccentHex)

        store.setThemeColorSource("pixel_blue")
        assertEquals("cloudy_sky", store.state.value.themeColorSource)
        assertFalse(store.setCustomAccentHex("not-a-color"))
        assertEquals("#ABC123", store.state.value.customAccentHex)
    }

    @Test
    fun themeStyleDefaultsToM3eNormalizesAndPersists() {
        val dir = temp.newFolder("userdata-theme-style")
        File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1}""")
        assertEquals(THEME_STYLE_M3E, FileAppSettingsStore(dir).state.value.themeStyle)
        val store = FileAppSettingsStore(dir)
        store.setThemeStyle(THEME_STYLE_M2)
        assertEquals(THEME_STYLE_M2, FileAppSettingsStore(dir).state.value.themeStyle)
        store.setThemeStyle("material2")
        assertEquals(THEME_STYLE_M2, store.state.value.themeStyle)

        File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1,"themeStyle":"nope"}""")
        val fallback = FileAppSettingsStore(dir)
        assertEquals(THEME_STYLE_M3E, fallback.state.value.themeStyle)
        fallback.setThemeStyle("garbage")
        assertEquals(THEME_STYLE_M3E, fallback.state.value.themeStyle)
    }

    @Test
    fun m2ThemeColorSourceDefaultsNormalizesAndPersists() {
        val dir = temp.newFolder("userdata-m2-color")
        File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1}""")
        assertEquals("m2_material_blue", FileAppSettingsStore(dir).state.value.m2ThemeColorSource)

        val store = FileAppSettingsStore(dir)
        store.setM2ThemeColorSource("m2_oxygen_blue")
        assertEquals("m2_oxygen_blue", FileAppSettingsStore(dir).state.value.m2ThemeColorSource)
        store.setM2ThemeColorSource("custom")
        assertEquals("custom", FileAppSettingsStore(dir).state.value.m2ThemeColorSource)
        store.setM2ThemeColorSource("monet")
        assertEquals("monet", FileAppSettingsStore(dir).state.value.m2ThemeColorSource)
        // M3E preset ids and retired ids are not valid M2 sources.
        store.setM2ThemeColorSource("strawberry_cream")
        assertEquals("m2_material_blue", store.state.value.m2ThemeColorSource)
        store.setM2ThemeColorSource("material_purple")
        assertEquals("m2_material_blue", store.state.value.m2ThemeColorSource)

        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"m2ThemeColorSource":"not_a_source"}""",
        )
        val fallback = FileAppSettingsStore(dir)
        assertEquals("m2_material_blue", fallback.state.value.m2ThemeColorSource)
    }

    @Test
    fun scanBarDefaultsOnAndPersists() {
        val dir = temp.newFolder("userdata-scan-bar")
        File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1}""")
        val store = FileAppSettingsStore(dir)
        assertTrue(store.state.value.showScanBar)
        store.setShowScanBar(false)
        assertFalse(FileAppSettingsStore(dir).state.value.showScanBar)
        store.setShowScanBar(true)
        assertTrue(File(dir, APP_SETTINGS_FILE_NAME).readText().contains("\"showScanBar\":true"))
        assertTrue(FileAppSettingsStore(dir).state.value.showScanBar)
    }

    @Test
    fun floatingBottomBarDefaultsOnAndPersists() {
        val dir = temp.newFolder("userdata-floating-bottom-bar")
        File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1}""")
        val store = FileAppSettingsStore(dir)
        assertTrue(store.state.value.floatingBottomBar)
        store.setFloatingBottomBar(false)
        assertFalse(FileAppSettingsStore(dir).state.value.floatingBottomBar)
        assertTrue(File(dir, APP_SETTINGS_FILE_NAME).readText().contains("\"floatingBottomBar\":false"))
        store.setFloatingBottomBar(true)
        assertTrue(FileAppSettingsStore(dir).state.value.floatingBottomBar)
    }

    @Test
    fun floatingBottomBarSwitchesAreIndependentForM3eAndFluent() {
        val dir = temp.newFolder("userdata-floating-bottom-bar-per-skin")
        File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1}""")
        val store = FileAppSettingsStore(dir)
        assertTrue(store.state.value.floatingBottomBar)
        assertTrue(store.state.value.fluentFloatingBottomBar)

        store.setFluentFloatingBottomBar(false)
        assertFalse(store.state.value.fluentFloatingBottomBar)
        assertTrue(store.state.value.floatingBottomBar)
        val reloaded = FileAppSettingsStore(dir)
        assertFalse(reloaded.state.value.fluentFloatingBottomBar)
        assertTrue(reloaded.state.value.floatingBottomBar)
        assertTrue(File(dir, APP_SETTINGS_FILE_NAME).readText().contains("\"fluentFloatingBottomBar\":false"))

        reloaded.setFloatingBottomBar(false)
        reloaded.setFluentFloatingBottomBar(true)
        assertFalse(reloaded.state.value.floatingBottomBar)
        assertTrue(reloaded.state.value.fluentFloatingBottomBar)
        val final = FileAppSettingsStore(dir).state.value
        assertFalse(final.floatingBottomBar)
        assertTrue(final.fluentFloatingBottomBar)
    }

    @Test
    fun customAccentHexesAreIndependentPerSkin() {
        val dir = temp.newFolder("userdata-custom-accent-per-skin")
        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"m2CustomAccentHex":"bad","fluentCustomAccentHex":"also-bad"}""",
        )
        val store = FileAppSettingsStore(dir)
        assertEquals(THEME_ACCENT_DEFAULT, store.state.value.customAccentHex)
        assertEquals(THEME_ACCENT_DEFAULT, store.state.value.m2CustomAccentHex)
        assertEquals(THEME_ACCENT_DEFAULT, store.state.value.fluentCustomAccentHex)

        assertTrue(store.setCustomAccentHex("#abc123"))
        assertTrue(store.setM2CustomAccentHex("#00a676"))
        assertTrue(store.setFluentCustomAccentHex("#0f6cbd"))
        assertEquals("#ABC123", store.state.value.customAccentHex)
        assertEquals("#00A676", store.state.value.m2CustomAccentHex)
        assertEquals("#0F6CBD", store.state.value.fluentCustomAccentHex)

        assertFalse(store.setM2CustomAccentHex("pink"))
        assertEquals("#00A676", store.state.value.m2CustomAccentHex)
        assertEquals("#ABC123", store.state.value.customAccentHex)
        assertEquals("#0F6CBD", store.state.value.fluentCustomAccentHex)

        val reloaded = FileAppSettingsStore(dir).state.value
        assertEquals("#ABC123", reloaded.customAccentHex)
        assertEquals("#00A676", reloaded.m2CustomAccentHex)
        assertEquals("#0F6CBD", reloaded.fluentCustomAccentHex)
    }

    @Test
    fun fluentThemeStyleAndColorSourceNormalizeAndPersist() {
        val dir = temp.newFolder("userdata-fluent-theme")
        File(dir, APP_SETTINGS_FILE_NAME).writeText("""{"schemaVersion":1}""")
        assertEquals(THEME_STYLE_M3E, FileAppSettingsStore(dir).state.value.themeStyle)
        assertEquals("fluent_blue", FileAppSettingsStore(dir).state.value.fluentThemeColorSource)

        val store = FileAppSettingsStore(dir)
        store.setThemeStyle(THEME_STYLE_FLUENT)
        assertEquals(THEME_STYLE_FLUENT, FileAppSettingsStore(dir).state.value.themeStyle)
        // Fluent keeps its own color field; M3E and M2 fields are untouched.
        assertEquals("monet", store.state.value.themeColorSource)
        assertEquals("m2_material_blue", store.state.value.m2ThemeColorSource)

        store.setFluentThemeColorSource("fluent_teal")
        assertEquals("fluent_teal", FileAppSettingsStore(dir).state.value.fluentThemeColorSource)
        store.setFluentThemeColorSource("custom")
        assertEquals("custom", store.state.value.fluentThemeColorSource)
        assertEquals("monet", store.state.value.themeColorSource)
        assertEquals("m2_material_blue", store.state.value.m2ThemeColorSource)

        // Fluent is 8 presets + custom HEX: monet and other skins' ids fall back to the default.
        store.setFluentThemeColorSource("monet")
        assertEquals("fluent_blue", store.state.value.fluentThemeColorSource)
        store.setFluentThemeColorSource("strawberry_cream")
        assertEquals("fluent_blue", store.state.value.fluentThemeColorSource)
        store.setFluentThemeColorSource("m2_oxygen_blue")
        assertEquals("fluent_blue", store.state.value.fluentThemeColorSource)

        File(dir, APP_SETTINGS_FILE_NAME).writeText(
            """{"schemaVersion":1,"themeStyle":"fluent","fluentThemeColorSource":"not_a_source"}""",
        )
        val fallback = FileAppSettingsStore(dir)
        assertEquals(THEME_STYLE_FLUENT, fallback.state.value.themeStyle)
        assertEquals("fluent_blue", fallback.state.value.fluentThemeColorSource)
        // Unknown style ids are rejected without resetting the stored skin.
        fallback.setThemeStyle("fluent2")
        assertEquals(THEME_STYLE_FLUENT, fallback.state.value.themeStyle)
    }
}
