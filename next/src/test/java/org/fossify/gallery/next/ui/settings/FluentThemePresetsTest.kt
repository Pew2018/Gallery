package org.fossify.gallery.next.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the Fluent color catalog: 8 curated brand presets plus custom HEX, stored separately
 * from M3E/M2 sources and never accepting another skin's preset id or a wallpaper monet source.
 */
class FluentThemePresetsTest {

    @Test
    fun fluentCatalogHasEightUniquePresetsWithBlueDefault() {
        val presets = FluentThemeColorUtils.presets
        assertEquals(8, presets.size)
        assertEquals(8, presets.map { it.id }.distinct().size)
        assertEquals(8, presets.map { it.nameRes }.distinct().size)
        assertEquals("fluent_blue", FluentThemeColorUtils.DEFAULT_SOURCE)
        assertEquals(FluentThemeColorUtils.DEFAULT_SOURCE, presets.first().id)
        assertEquals(0xFF0F6CBD.toInt(), FluentThemeColorUtils.preset("fluent_blue")!!.seedArgb)
        assertNotNull(FluentThemeColorUtils.preset(FluentThemeColorUtils.DEFAULT_SOURCE))
        assertEquals("fluent_blue", FluentThemeColorUtils.defaultPreset().id)
    }

    @Test
    fun fluentSourcesAcceptPresetsAndCustomOnly() {
        for (preset in FluentThemeColorUtils.presets) {
            assertTrue(preset.id, FluentThemeColorUtils.isValidSource(preset.id))
            assertEquals(preset.id, FluentThemeColorUtils.restoreSavedSource(preset.id))
        }
        assertTrue(FluentThemeColorUtils.isValidSource(ThemeManager.COLOR_SOURCE_CUSTOM))
        assertEquals(
            ThemeManager.COLOR_SOURCE_CUSTOM,
            FluentThemeColorUtils.restoreSavedSource(ThemeManager.COLOR_SOURCE_CUSTOM),
        )
        // Fluent is deliberately 8 presets + custom HEX; no wallpaper monet source.
        assertFalse(FluentThemeColorUtils.isValidSource(ThemeManager.COLOR_SOURCE_MONET))
        assertNull(FluentThemeColorUtils.restoreSavedSource(ThemeManager.COLOR_SOURCE_MONET))
        // Other skins' preset ids and unknown ids are rejected.
        assertFalse(FluentThemeColorUtils.isValidSource(ThemeColorUtils.DEFAULT_SOURCE))
        assertFalse(FluentThemeColorUtils.isValidSource(M2ThemeColorUtils.DEFAULT_SOURCE))
        assertFalse(FluentThemeColorUtils.isValidSource("m2_oxygen_blue"))
        assertNull(FluentThemeColorUtils.restoreSavedSource("strawberry_cream"))
        assertNull(FluentThemeColorUtils.restoreSavedSource("not_a_source"))
        assertNull(FluentThemeColorUtils.restoreSavedSource(null))
    }

    @Test
    fun fluentPresetIdsDoNotCollideWithM3eOrM2() {
        val fluentIds = FluentThemeColorUtils.presets.map { it.id }.toSet()
        assertTrue(fluentIds.none { it in ThemeColorUtils.presets.map { p -> p.id } })
        assertTrue(fluentIds.none { it in M2ThemeColorUtils.presets.map { p -> p.id } })
    }

    @Test
    fun fluentSeedResolutionHandlesCustomAndFallsBackToDefault() {
        val custom = 0xFF00A676.toInt()
        assertEquals(
            custom,
            FluentThemeColorUtils.seedArgbFor(ThemeManager.COLOR_SOURCE_CUSTOM, custom),
        )
        // Custom without a parsed HEX falls back to the default preset seed.
        assertEquals(
            FluentThemeColorUtils.defaultPreset().seedArgb,
            FluentThemeColorUtils.seedArgbFor(ThemeManager.COLOR_SOURCE_CUSTOM, null),
        )
        assertEquals(
            FluentThemeColorUtils.preset("fluent_teal")!!.seedArgb,
            FluentThemeColorUtils.seedArgbFor("fluent_teal", custom),
        )
        assertEquals(
            FluentThemeColorUtils.defaultPreset().seedArgb,
            FluentThemeColorUtils.seedArgbFor("m2_oxygen_blue", custom),
        )
        assertEquals(
            FluentThemeColorUtils.defaultPreset().seedArgb,
            FluentThemeColorUtils.seedArgbFor(ThemeManager.COLOR_SOURCE_MONET, custom),
        )
    }
}
