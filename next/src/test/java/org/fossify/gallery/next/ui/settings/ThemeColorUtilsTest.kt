package org.fossify.gallery.next.ui.settings

import com.materialkolor.PaletteStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeColorUtilsTest {
    @Test
    fun parsesOnlyOpaqueSixDigitHexColors() {
        assertEquals(0xFF4285F4.toInt(), ThemeColorUtils.parseAccentHex("#4285F4"))
        assertEquals(0xFFABCDEF.toInt(), ThemeColorUtils.parseAccentHex(" #abcdef "))
        assertNull(ThemeColorUtils.parseAccentHex("#FFF"))
        assertNull(ThemeColorUtils.parseAccentHex("#11223344"))
        assertNull(ThemeColorUtils.parseAccentHex("112233"))
        assertNull(ThemeColorUtils.parseAccentHex("#12GG33"))
    }

    @Test
    fun catalogContainsFifteenPersonalAndFivePrideThemesWithUniqueSeeds() {
        val presets = ThemeColorUtils.presets
        assertEquals(20, presets.size)
        assertEquals(15, presets.count { it.family != ThemeFamily.PRIDE })
        assertEquals(5, presets.count { it.family == ThemeFamily.PRIDE })
        assertEquals(20, presets.map { it.id }.distinct().size)
        assertEquals(
            15,
            presets.filter { it.family != ThemeFamily.PRIDE }.map { it.seedArgb }.distinct().size,
        )
        presets.forEach { preset ->
            assertEquals(preset.seedArgb, ThemeColorUtils.presetAccentArgb(preset.id))
        }
        assertNull(ThemeColorUtils.presetAccentArgb("not_present"))
    }

    @Test
    fun previouslyStoredPresetIdsMigrateWithoutChangingCustomOrMonet() {
        val migrated = mapOf(
            "pixel_blue" to "cloudy_sky",
            "material_purple" to "lavender_dream",
            "teal" to "mint_jelly",
            "rose" to "strawberry_cream",
            "amber" to "honey_yuzu",
            "indigo" to "blueberry_foam",
        )
        migrated.forEach { (old, new) ->
            assertEquals(new, ThemeColorUtils.restoreSavedSource(old))
            assertTrue(ThemeColorUtils.isValidSource(new))
        }
        assertEquals("monet", ThemeColorUtils.restoreSavedSource("monet"))
        assertEquals("custom", ThemeColorUtils.restoreSavedSource("custom"))
        assertNull(ThemeColorUtils.restoreSavedSource("nonsense"))
    }

    @Test
    fun sixPaletteModesMapToRealMaterialKolorVariants() {
        val options = ThemeColorUtils.paletteOptions
        assertEquals(
            listOf("tonal_spot", "vibrant", "expressive", "rainbow", "fruit_salad", "neutral"),
            options.map { it.id },
        )
        assertEquals(
            listOf(
                PaletteStyle.TonalSpot,
                PaletteStyle.Vibrant,
                PaletteStyle.Expressive,
                PaletteStyle.Rainbow,
                PaletteStyle.FruitSalad,
                PaletteStyle.Neutral,
            ),
            options.map { it.style },
        )
        assertEquals(PaletteStyle.Expressive, ThemeColorUtils.paletteStyleFor("unrecognized"))
        assertTrue(ThemeColorUtils.isValidPaletteStyle("fruit_salad"))
    }

    @Test
    fun prideFlagsKeepRecognizableStripeShapesWhileUsingMultipleKeyColors() {
        val flags = ThemeColorUtils.presets.filter { it.family == ThemeFamily.PRIDE }
        assertEquals(listOf(6, 7, 7, 3, 5), flags.map { it.flagStripes.size })
        assertEquals(listOf(1, 1, 1, 1, 1, 1), flags[0].flagStripes.map { it.weight })
        assertEquals(listOf(2, 1, 2), flags[3].flagStripes.map { it.weight })
        assertEquals(flags[4].flagStripes[0].argb, flags[4].flagStripes[4].argb)
        assertEquals(flags[4].flagStripes[1].argb, flags[4].flagStripes[3].argb)
        flags.forEach { flag ->
            assertTrue(flag.secondaryArgb != null)
            assertTrue(flag.tertiaryArgb != null)
            assertNotEquals(flag.seedArgb, flag.secondaryArgb)
        }
    }
}
