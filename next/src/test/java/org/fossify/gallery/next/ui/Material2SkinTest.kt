package org.fossify.gallery.next.ui

import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    fun m2PaletteFollowsMd2StructureAndContrast() {
        val violations = mutableListOf<String>()
        for (preset in ThemeColorUtils.presets) {
            for (light in listOf(true, false)) {
                val where = "${preset.id}/${if (light) "light" else "dark"}"
                val palette = buildM2ThemePalette(m2SeedSetForPreset(preset), isLight = light)
                val c = palette.colors
                val s = palette.scheme
                // MD2 neutral surfaces: #FAFAFA background / #FFFFFF surface, or #121212 dark.
                val expectedBackground = if (light) 0xFFFAFAFA.toInt() else 0xFF121212.toInt()
                val expectedSurface = if (light) 0xFFFFFFFF.toInt() else 0xFF121212.toInt()
                if (c.background.toArgb() != expectedBackground) {
                    violations += "$where background=${Integer.toHexString(c.background.toArgb())}"
                }
                if (c.surface.toArgb() != expectedSurface) {
                    violations += "$where surface=${Integer.toHexString(c.surface.toArgb())}"
                }
                assertEquals(where, light, c.isLight)
                // MD2 fixed error roles.
                val expectedError = if (light) 0xFFB00020.toInt() else 0xFFCF6679.toInt()
                if (c.error.toArgb() != expectedError) {
                    violations += "$where error=${Integer.toHexString(c.error.toArgb())}"
                }
                // Pure on-colors; emphasis is carried by alpha tokens, not baked into colors.
                val expectedOn = if (light) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
                if (c.onSurface.toArgb() != expectedOn || c.onBackground.toArgb() != expectedOn) {
                    violations += "$where onSurface/onBackground not pure"
                }
                // Every MD2 pair must meet AA for normal text.
                fun check(name: String, fg: Color, bg: Color) {
                    val ratio = contrastRatio(fg, bg)
                    if (ratio < 4.5) violations += "$where $name=${"%.2f".format(ratio)}"
                }
                check("onPrimary/primary", c.onPrimary, c.primary)
                check("onSecondary/secondary", c.onSecondary, c.secondary)
                check("onError/error", c.onError, c.error)
                check("onSurface/surface", c.onSurface, c.surface)
                check("onBackground/background", c.onBackground, c.background)
                check("primary/surface", c.primary, c.surface)
                check("secondary/surface", c.secondary, c.surface)
                // Bridged M3 roles keep the MD2 accents and neutral surfaces so pages follow
                // the MD2 palette rather than a Material You tonal scheme.
                assertEquals(where, c.primary, s.primary)
                assertEquals(where, c.secondary, s.secondary)
                if (s.background.toArgb() != expectedBackground) {
                    violations += "$where scheme.background=${Integer.toHexString(s.background.toArgb())}"
                }
                if (s.surface.toArgb() != expectedBackground) {
                    violations += "$where scheme.surface=${Integer.toHexString(s.surface.toArgb())}"
                }
                val onSurfaceRatio = contrastRatio(s.onSurface, s.surface)
                if (onSurfaceRatio < 4.5) {
                    violations += "$where scheme.onSurface=${"%.2f".format(onSurfaceRatio)}"
                }
                val onSurfaceVariantRatio = contrastRatio(s.onSurfaceVariant, s.surface)
                if (onSurfaceVariantRatio < 4.5) {
                    violations += "$where scheme.onSurfaceVariant=${"%.2f".format(onSurfaceVariantRatio)}"
                }
                if (light) {
                    if (s.surfaceContainerLowest.toArgb() != 0xFFFFFFFF.toInt()) {
                        violations += "$where light surfaceContainerLowest not white"
                    }
                } else {
                    if (s.surfaceContainerLowest.toArgb() != 0xFF121212.toInt()) {
                        violations += "$where dark surfaceContainerLowest not #121212"
                    }
                }
            }
        }
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun m2SeedsCoverPresetsCustomAndSystemTheme() {
        val system = M2SeedSet(0xFF1A73E8.toInt())
        assertEquals(system, m2SeedSetFor("monet", dynamicSeeds = system))
        // Without platform wallpaper colors, "monet" falls back to the default preset palette.
        assertEquals(
            m2SeedSetForPreset(ThemeColorUtils.preset(ThemeColorUtils.DEFAULT_SOURCE)!!),
            m2SeedSetFor("monet", dynamicSeeds = null),
        )
        val custom = m2SeedSetFor("custom", customAccentArgb = 0xFF00A676.toInt())
        assertEquals(0xFF00A676.toInt(), custom.primaryArgb)
        val pride = ThemeColorUtils.preset("rainbow_pride")!!
        val seeds = m2SeedSetForPreset(pride)
        assertEquals(pride.secondaryArgb, seeds.secondaryArgb)
        assertEquals(pride.tertiaryArgb, seeds.tertiaryArgb)
        val sweet = ThemeColorUtils.preset("strawberry_cream")!!
        assertEquals(null, m2SeedSetForPreset(sweet).secondaryArgb)
        // Preset palettes differ from the raw M3E Material You surface.
        val m3 = ThemeColorUtils.generateColorScheme(
            "strawberry_cream",
            isDark = false,
            style = ThemeColorUtils.paletteStyleFor(ThemeColorUtils.DEFAULT_STYLE),
        )
        val m2 = buildM2ThemePalette(m2SeedSetForPreset(sweet), isLight = true)
        assertTrue(m3.surface != m2.scheme.surface)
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

    @Test
    fun m2RefinementTokensMatchMaterialDesign2() {
        assertEquals(0.87f, M2Tokens.EmphasisHigh)
        assertEquals(0.60f, M2Tokens.EmphasisMedium)
        assertEquals(0.38f, M2Tokens.EmphasisDisabled)
        assertEquals(4, M2Tokens.Corner.value.toInt())
        assertEquals(56, M2Tokens.TopBarHeight.value.toInt())
        assertEquals(48, M2Tokens.MenuItemHeight.value.toInt())
        assertEquals(48, M2Tokens.TouchTarget.value.toInt())
        assertEquals(56, M2Tokens.SheetHeaderHeight.value.toInt())
        assertEquals(16, M2Tokens.SheetPadding.value.toInt())

        // MD2 menus use 14sp Medium at high emphasis, not M2's 16sp subtitle1.
        assertEquals(14.sp, M2MenuTextStyle.fontSize)
        assertEquals(20.sp, M2MenuTextStyle.lineHeight)
        assertEquals(FontWeight.Medium, M2MenuTextStyle.fontWeight)
        assertEquals(16.sp, M2SheetTitleStyle.fontSize)
        assertEquals(FontWeight.Medium, M2SheetTitleStyle.fontWeight)
        assertEquals(16.sp, M2SheetBodyStyle.fontSize)
        assertEquals(FontWeight.Normal, M2SheetBodyStyle.fontWeight)
        assertEquals(14.sp, M2TabTextStyle.fontSize)
        assertEquals(FontWeight.Medium, M2TabTextStyle.fontWeight)
    }

    @Test
    fun m2MotionSchemeUsesMd2DurationAndStandardEasing() {
        assertEquals(150, Material2Motion.FastDurationMs)
        assertEquals(250, Material2Motion.DefaultDurationMs)
        assertEquals(300, Material2Motion.SlowDurationMs)
        assertEquals(4.dp, M2Tokens.Corner)
        assertEquals(12.sp, M2TooltipTextStyle.fontSize)
        assertEquals(FontWeight.Normal, M2TooltipTextStyle.fontWeight)

        fun check(spec: androidx.compose.animation.core.FiniteAnimationSpec<Float>, duration: Int) {
            val tween = spec as TweenSpec<Float>
            assertEquals(duration, tween.durationMillis)
            assertEquals(Material2Motion.StandardEasing, tween.easing)
        }
        check(Material2MotionScheme.fastSpatialSpec(), 150)
        check(Material2MotionScheme.defaultSpatialSpec(), 250)
        check(Material2MotionScheme.slowSpatialSpec(), 300)
        check(Material2MotionScheme.fastEffectsSpec(), 150)
        check(Material2MotionScheme.defaultEffectsSpec(), 250)
        check(Material2MotionScheme.slowEffectsSpec(), 300)
    }

    @Test
    fun m2EmphasisTextKeepsContrastOnEveryPreset() {
        val violations = mutableListOf<String>()
        for (preset in ThemeColorUtils.presets) {
            for (option in ThemeColorUtils.paletteOptions) {
                for (dark in listOf(false, true)) {
                    val scheme = ThemeColorUtils.generateColorScheme(
                        source = preset.id,
                        isDark = dark,
                        style = option.style,
                    )
                    val where = "${preset.id}/${option.id}/${if (dark) "dark" else "light"}"
                    val high = scheme.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
                        .compositeOver(scheme.surface)
                    val medium = scheme.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
                        .compositeOver(scheme.surface)
                    val highRatio = contrastRatio(high, scheme.surface)
                    val mediumRatio = contrastRatio(medium, scheme.surface)
                    if (highRatio < 4.5) {
                        violations += "$where high=${"%.2f".format(highRatio)}"
                    }
                    if (mediumRatio < 3.0) {
                        violations += "$where medium=${"%.2f".format(mediumRatio)}"
                    }
                }
            }
        }
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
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
