package org.fossify.gallery.next.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.fossify.gallery.next.ui.settings.AppTypographyM2
import org.fossify.gallery.next.ui.settings.ThemeColorUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the Material 2 skin's palette bridge and type scale. The M2 skin reuses the M3
 * color scheme, so every preset × palette style × light/dark must keep body text readable
 * after mapping and M2 components must resolve to the M2 type scale, not M3 defaults.
 */
class Material2SkinTest {

    @Test
    fun m2PaletteMirrorsSchemeAndKeepsContrast() {
        val violations = mutableListOf<String>()
        for (preset in ThemeColorUtils.presets) {
            for (option in ThemeColorUtils.paletteOptions) {
                for (dark in listOf(false, true)) {
                    val scheme = ThemeColorUtils.generateColorScheme(
                        source = preset.id,
                        isDark = dark,
                        style = option.style,
                    )
                    val m2 = m2ColorsFrom(scheme, isLight = !dark)
                    val where = "${preset.id}/${option.id}/${if (dark) "dark" else "light"}"
                    assertEquals(where, scheme.primary, m2.primary)
                    assertEquals(where, scheme.primary, m2.primaryVariant)
                    assertEquals(where, scheme.secondary, m2.secondary)
                    assertEquals(where, scheme.secondary, m2.secondaryVariant)
                    assertEquals(where, scheme.surface, m2.surface)
                    assertEquals(where, scheme.surface, m2.background)
                    assertEquals(where, scheme.error, m2.error)
                    assertEquals(where, scheme.onPrimary, m2.onPrimary)
                    assertEquals(where, scheme.onSecondary, m2.onSecondary)
                    assertEquals(where, scheme.onSurface, m2.onSurface)
                    assertEquals(where, scheme.onSurface, m2.onBackground)
                    assertEquals(where, scheme.onError, m2.onError)
                    assertEquals(where, !dark, m2.isLight)
                    val ratio = contrastRatio(m2.onSurface, m2.surface)
                    if (ratio < 4.5) violations += "$where onSurface/surface=${"%.2f".format(ratio)}"
                }
            }
        }
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun m2TypographyUsesMaterial2Scale() {
        val m3 = AppTypographyM2
        assertEquals(20.sp, m3.titleLarge.fontSize)
        assertEquals(FontWeight.Medium, m3.titleLarge.fontWeight)
        assertEquals(0.5.sp, m3.bodyLarge.letterSpacing)
        assertEquals(14.sp, m3.labelLarge.fontSize)

        val m2 = m2Typography()
        assertEquals(20.sp, m2.h6.fontSize)
        assertEquals(FontWeight.Medium, m2.h6.fontWeight)
        assertEquals(FontWeight.Normal, m2.subtitle1.fontWeight)
        assertEquals(14.sp, m2.button.fontSize)
        assertEquals(1.25.sp, m2.button.letterSpacing)
        assertFalse(m2.subtitle1.fontSize == 36.sp)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** WCAG 2.1 relative luminance. */
    private fun relativeLuminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}
