package org.fossify.gallery.next.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrushColorsTest {

    @Test
    fun primaryAndNeutralCornerCases() {
        assertEquals(0xFFFF0000.toInt(), hsvToArgb(0f, 1f, 1f))
        assertEquals(0xFF00FF00.toInt(), hsvToArgb(120f, 1f, 1f))
        assertEquals(0xFF0000FF.toInt(), hsvToArgb(240f, 1f, 1f))
        assertEquals(0xFFFFFFFF.toInt(), hsvToArgb(0f, 0f, 1f))
        assertEquals(0xFF000000.toInt(), hsvToArgb(0f, 1f, 0f))
    }

    @Test
    fun hueWrapsAndSaturationClamps() {
        assertEquals(0xFFFF0000.toInt(), hsvToArgb(360f, 1f, 1f))
        assertEquals(0xFFFF0000.toInt(), hsvToArgb(-360f, 1f, 1f))
        assertEquals(0xFFFF0000.toInt(), hsvToArgb(0f, 4f, 4f))
    }

    @Test
    fun argbRoundTripKeepsTheColour() {
        val samples = listOf(
            0xFFE53935.toInt(),
            0xFF1E88E5.toInt(),
            0xFF43A047.toInt(),
            0xFFFDD835.toInt(),
            0xFF8E24AA.toInt(),
            0xFF123456.toInt(),
        )
        for (argb in samples) {
            val hsv = argbToHsv(argb)
            assertEquals(
                "#%06X".format(argb and 0xFFFFFF),
                "#%06X".format(hsvToArgb(hsv.hue, hsv.saturation, hsv.value) and 0xFFFFFF),
            )
        }
    }

    @Test
    fun hexAcceptsTheFormsAUserTypes() {
        assertEquals(0xFF1E88E5.toInt(), parseBrushHex("#1E88E5"))
        assertEquals(0xFF1E88E5.toInt(), parseBrushHex("1e88e5"))
        assertEquals(0xFF1E88E5.toInt(), parseBrushHex("  #1e88e5  "))
        assertEquals(0xFFFFFFFF.toInt(), parseBrushHex("#fff"))
        assertEquals(0xFF000000.toInt(), parseBrushHex("000"))
    }

    @Test
    fun hexRejectsEverythingElse() {
        assertNull(parseBrushHex(""))
        assertNull(parseBrushHex("#"))
        assertNull(parseBrushHex("#12345"))
        assertNull(parseBrushHex("#1234567"))
        assertNull(parseBrushHex("#GGGGGG"))
        assertNull(parseBrushHex("蓝色"))
    }

    @Test
    fun hexFormattingIsStable() {
        assertEquals("#E53935", formatBrushHex(0xFFE53935.toInt()))
        assertEquals("#000000", formatBrushHex(0xFF000000.toInt()))
    }

    @Test
    fun recentColoursAreOpaqueUniqueAndCapped() {
        val palette = listOf(0xFF112233, 0xFF445566, 0xFF778899, 0xFFAABBCC, 0xFFDDEEFF, 0xFF010203)
        palette.forEach { BrushPaletteMemory.remember(it.toInt()) }
        val recent = BrushPaletteMemory.recent()
        assertEquals(5, recent.size)
        assertEquals(0xFF010203.toInt(), recent.first())
        assertEquals(recent.distinct(), recent)
        // Re-picking an old colour moves it to the front instead of duplicating it.
        BrushPaletteMemory.remember(0xFF778899.toInt())
        assertEquals(0xFF778899.toInt(), BrushPaletteMemory.recent().first())
        assertEquals(5, BrushPaletteMemory.recent().size)
    }
}
