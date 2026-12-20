package org.fossify.gallery.next.ui

import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fossify.gallery.next.ui.settings.AppTypographyM2
import org.fossify.gallery.next.ui.settings.M2ThemeColorUtils
import org.fossify.gallery.next.ui.settings.M2ThemeGroup
import org.fossify.gallery.next.ui.settings.ThemeColorUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the Material 2 skin's palette bridge, classic color catalog and type scale.
 * Material 2 has its own TiebaLite-derived palette with one accent hue and neutral surfaces,
 * so every preset × light/dark must keep text readable and M2 components must resolve to the
 * M2 type scale, not M3 defaults.
 */
class Material2SkinTest {

    @Test
    fun m2CatalogMatchesClassicTiebaLitePalette() {
        val presets = M2ThemeColorUtils.presets
        assertEquals(23, presets.size)
        assertEquals(11, presets.count { it.group == M2ThemeGroup.OXYGEN })
        assertEquals(12, presets.count { it.group == M2ThemeGroup.MATERIAL })
        assertEquals(23, presets.map { it.id }.distinct().size)
        assertEquals(23, presets.map { it.nameRes }.distinct().size)
        assertEquals(0xFF42A5F5.toInt(), M2ThemeColorUtils.preset("m2_oxygen_blue")!!.seedArgb)
        assertEquals(0xFF82C4F8.toInt(), M2ThemeColorUtils.preset("m2_oxygen_blue")!!.darkSeedArgb)
        assertEquals(0xFF2196F3.toInt(), M2ThemeColorUtils.preset("m2_material_blue")!!.seedArgb)
        assertEquals(0xFF6CBAF7.toInt(), M2ThemeColorUtils.preset("m2_material_blue")!!.darkSeedArgb)
        assertEquals("m2_material_blue", M2ThemeColorUtils.DEFAULT_SOURCE)
        assertNotNull(M2ThemeColorUtils.preset(M2ThemeColorUtils.DEFAULT_SOURCE))
        assertTrue(M2ThemeColorUtils.isValidSource("monet"))
        assertTrue(M2ThemeColorUtils.isValidSource("custom"))
        assertTrue(M2ThemeColorUtils.isValidSource("m2_oxygen_blue"))
        assertFalse(M2ThemeColorUtils.isValidSource("strawberry_cream"))
        assertEquals(null, M2ThemeColorUtils.restoreSavedSource("strawberry_cream"))
        assertFalse(presets.any { it.id == "material_purple" })
    }

    @Test
    fun m2PaletteFollowsMd2StructureAndContrast() {
        val violations = mutableListOf<String>()
        for (preset in M2ThemeColorUtils.presets) {
            for (light in listOf(true, false)) {
                val where = "${preset.id}/${if (light) "light" else "dark"}"
                val palette = buildM2ThemePalette(m2SeedSetForPreset(preset), isLight = light)
                val c = palette.colors
                val s = palette.scheme
                // Filled controls pair with white labels in light mode and dark labels on
                // the lifted 200-tone fill in dark mode (classic MD2 dark pairing). Preset
                // dark seeds are already light; custom seeds are lifted until readable.
                val expectedOnPrimary = if (light) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
                if (c.onPrimary.toArgb() != expectedOnPrimary) {
                    violations += "$where onPrimary=${Integer.toHexString(c.onPrimary.toArgb())}"
                }
                val onPrimaryRatio = contrastRatio(c.onPrimary, c.primary)
                if (onPrimaryRatio < 4.5) {
                    violations += "$where onPrimary/primary=${"%.2f".format(onPrimaryRatio)}"
                }
                if (!light) {
                    // Classic presets keep their exact dark seed as the filled-control color.
                    val expectedDarkSeed = M2ThemeColorUtils.preset(where.substringBefore('/'))!!.darkSeedArgb
                    if (c.primary.toArgb() != expectedDarkSeed) {
                        violations += "$where dark primary=${Integer.toHexString(c.primary.toArgb())} not exact dark seed"
                    }
                }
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
                fun check(name: String, fg: Color, bg: Color) {
                    val ratio = contrastRatio(fg, bg)
                    if (ratio < 4.5) violations += "$where $name=${"%.2f".format(ratio)}"
                }
                check("onPrimary/primary", c.onPrimary, c.primary)
                check("onSecondary/secondary", c.onSecondary, c.secondary)
                check("onError/error", c.onError, c.error)
                check("onSurface/surface", c.onSurface, c.surface)
                check("onBackground/background", c.onBackground, c.background)
                // The readable accent (secondary) and the M3 bridge roles used as text/icons
                // must stay >= 4.5:1 on the MD2 surface.
                check("secondary/surface", c.secondary, c.surface)
                // TiebaLite semantic roles: colored top bar, status bar, selected surfaces,
                // chips and search surfaces must all keep readable foregrounds.
                val r = palette.roles
                check("onTopBar/topBar", r.onTopBar, r.topBar)
                check("onTopBarSecondary/topBar", r.onTopBarSecondary, r.topBar)
                check("onTopBarSurface/topBarSurface", r.onTopBarSurface, r.topBarSurface)
                check("onSelectedBg/selectedBg", r.onSelectedBg, r.selectedBg)
                check("onAccentMuted/accentMuted", r.onAccentMuted, r.accentMuted)
                check("onChip/chip", r.onChip, r.chip)
                check("accentText/surface", r.accentText, c.surface)
                assertEquals(where, r.topBar, r.settingsTopBar)
                assertEquals(where, r.statusBar, r.settingsStatusBar)
                assertEquals(where, r.onTopBar, r.onSettingsTopBar)
                assertEquals(where, r.accentFill, c.primary)
                assertEquals(where, r.onAccentFill, if (light) Color.White else Color.Black)
                assertEquals(where, r.selectedBg, r.accentMuted)
                assertEquals(where, r.onSelectedBg, r.onAccentMuted)
                assertEquals(where, r.topBar, c.surface)
                assertEquals(where, r.statusBar, c.surface)
                assertEquals(where, r.settingsStatusBar, c.surface)
                assertEquals(where, r.topBarSurface, c.surface)
                // M2 viewer roles stay on MD2 tokens, never the M3 bridge containers:
                // FollowTheme = page background, Dark = #121212/#212121, chrome = surface.
                assertEquals(where, r.viewerStage, c.background)
                assertEquals(where, r.viewerChrome, c.surface)
                val expectedStageDark = if (light) 0xFF212121.toInt() else 0xFF121212.toInt()
                assertEquals(where, r.viewerStageDark.toArgb(), expectedStageDark)
                check("scheme.primary/surface", s.primary, s.surface)
                check("scheme.secondary/surface", s.secondary, s.surface)
                check("scheme.tertiary/surface", s.tertiary, s.surface)
                // Single-accent Material 2: bridge primary/tertiary mirror the readable accent,
                // and the M3 bridge exposes no third hue or container family.
                assertEquals(where, c.secondary, s.primary)
                assertEquals(where, c.secondary, s.secondary)
                assertEquals(where, c.secondary, s.tertiary)
                assertEquals(where, s.onSecondary, s.onPrimary)
                assertEquals(where, s.onSecondary, s.onTertiary)
                assertEquals(where, s.secondaryContainer, s.primaryContainer)
                assertEquals(where, s.secondaryContainer, s.tertiaryContainer)
                assertEquals(where, s.onSecondaryContainer, s.onPrimaryContainer)
                assertEquals(where, s.onSecondaryContainer, s.onTertiaryContainer)
                assertEquals(where, s.secondaryFixed, s.tertiaryFixed)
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
                if (onSurfaceVariantRatio < 3.0) {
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
    fun m2TopBarStaysNeutralSurfaceWithReadableInk() {
        val defaultLight = buildM2ThemePalette(
            m2SeedSetFor(M2ThemeColorUtils.DEFAULT_SOURCE),
            isLight = true,
        )
        val roles = defaultLight.roles
        // Top bars and status bars stay neutral surface, never the seed color.
        assertEquals(defaultLight.colors.surface, roles.topBar)
        assertEquals(defaultLight.colors.surface, roles.statusBar)
        assertEquals(defaultLight.colors.surface, roles.settingsTopBar)
        assertEquals(defaultLight.colors.surface, roles.topBarSurface)
        assertTrue(roles.topBar.toArgb() != 0xFF2196F3.toInt())
        assertTrue(contrastRatio(roles.onTopBar, roles.topBar) >= 4.5)
        assertTrue(contrastRatio(roles.onTopBarSecondary, roles.topBar) >= 4.5)
        // Muted selected surface is a soft same-hue tint, readable accent foreground.
        assertTrue(roles.selectedBg.toArgb() != roles.topBar.toArgb())
        assertTrue(contrastRatio(roles.onSelectedBg, roles.selectedBg) >= 4.5)
        // Custom seeds keep the same neutral bars.
        val custom = buildM2ThemePalette(m2SeedSetFor("custom", 0xFF00A676.toInt()), isLight = true)
        assertEquals(custom.colors.surface, custom.roles.topBar)
        assertEquals(custom.colors.surface, custom.roles.statusBar)
        assertTrue(contrastRatio(custom.roles.onTopBar, custom.roles.topBar) >= 4.5)
        assertTrue(contrastRatio(custom.roles.onTopBarSecondary, custom.roles.topBar) >= 4.5)
        // Dark mode bars use the dark neutral surface.
        val dark = buildM2ThemePalette(
            m2SeedSetFor(M2ThemeColorUtils.DEFAULT_SOURCE),
            isLight = false,
        )
        assertEquals(dark.colors.surface, dark.roles.topBar)
        assertEquals(dark.colors.surface, dark.roles.statusBar)
        assertTrue(contrastRatio(dark.roles.onTopBar, dark.roles.topBar) >= 4.5)
    }

    @Test
    fun m2SeedsCoverClassicPresetsCustomAndSystemTheme() {
        val system = M2SeedSet(0xFF1A73E8.toInt())
        assertEquals(system, m2SeedSetFor("monet", dynamicSeeds = system))
        // Without platform wallpaper colors, "monet" falls back to the default M2 preset.
        assertEquals(
            m2SeedSetForPreset(M2ThemeColorUtils.defaultPreset()),
            m2SeedSetFor("monet", dynamicSeeds = null),
        )
        val custom = m2SeedSetFor("custom", customAccentArgb = 0xFF00A676.toInt())
        assertEquals(M2SeedSet(0xFF00A676.toInt()), custom)
        val oxygen = M2ThemeColorUtils.preset("m2_oxygen_blue")!!
        assertEquals(
            M2SeedSet(oxygen.seedArgb, oxygen.darkSeedArgb),
            m2SeedSetFor("m2_oxygen_blue"),
        )
        // Old M3E preset ids or retired ids are not M2 color sources: fall back to the default.
        assertEquals(
            m2SeedSetForPreset(M2ThemeColorUtils.defaultPreset()),
            m2SeedSetFor("strawberry_cream"),
        )
        // Material 2 keeps the exact preset primary but a neutral surface, unlike M3E's tonal
        // surface generated from the same strawberry preset.
        val m3 = ThemeColorUtils.generateColorScheme(
            ThemeColorUtils.DEFAULT_SOURCE,
            isDark = false,
            style = ThemeColorUtils.paletteStyleFor(ThemeColorUtils.DEFAULT_STYLE),
        )
        val m2 = buildM2ThemePalette(m2SeedSetFor(M2ThemeColorUtils.DEFAULT_SOURCE), isLight = true)
        assertTrue(m3.surface != m2.scheme.surface)
        // Custom seeds still normalize their readable accent against the surface.
        val customPalette = buildM2ThemePalette(custom, isLight = true)
        assertTrue(contrastRatio(customPalette.colors.secondary, customPalette.colors.surface) >= 4.5)
        // Default Material blue (#2196F3) previously picked black labels by max-contrast;
        // now its light fill is darkened for white labels instead.
        val defaultLight = buildM2ThemePalette(
            m2SeedSetFor(M2ThemeColorUtils.DEFAULT_SOURCE),
            isLight = true,
        )
        assertEquals(0xFFFFFFFF.toInt(), defaultLight.colors.onPrimary.toArgb())
        assertTrue(defaultLight.colors.primary.toArgb() != 0xFF2196F3.toInt())
        assertTrue(contrastRatio(defaultLight.colors.onPrimary, defaultLight.colors.primary) >= 4.5)
        // Dark mode keeps the lifted 200-tone dark seed as the fill with dark labels, and
        // custom dark accents are held to a stronger 7:1 target so they do not wash out.
        val defaultDark = buildM2ThemePalette(
            m2SeedSetFor(M2ThemeColorUtils.DEFAULT_SOURCE),
            isLight = false,
        )
        assertEquals(
            M2ThemeColorUtils.preset(M2ThemeColorUtils.DEFAULT_SOURCE)!!.darkSeedArgb,
            defaultDark.colors.primary.toArgb(),
        )
        assertEquals(0xFF000000.toInt(), defaultDark.colors.onPrimary.toArgb())
        assertTrue(contrastRatio(defaultDark.colors.onPrimary, defaultDark.colors.primary) >= 4.5)
        val customDark = buildM2ThemePalette(custom, isLight = false)
        assertTrue(contrastRatio(customDark.colors.onPrimary, customDark.colors.primary) >= 4.5)
        assertTrue(contrastRatio(customDark.colors.secondary, customDark.colors.background) >= 7.0)
        assertTrue(contrastRatio(customDark.roles.accentText, customDark.colors.surface) >= 7.0)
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
        // Classic MD2 dialog metrics reused from TiebaLite's Compose Dialog.
        assertEquals(310, M2Tokens.DialogMaxWidth.value.toInt())
        assertEquals(24, M2Tokens.DialogPadding.value.toInt())
        assertEquals(16, M2Tokens.DialogSpacing.value.toInt())
        assertEquals(2, M2Tokens.DialogButtonCorner.value.toInt())
        assertEquals(12, M2Tokens.DialogButtonHorizontalPadding.value.toInt())
        assertEquals(4, M2Tokens.DialogButtonVerticalPadding.value.toInt())
        // TiebaLite settings row/icon/divider specs.
        assertEquals(56, M2Tokens.SettingsRowHeight.value.toInt())
        assertEquals(72, M2Tokens.SettingsDualRowHeight.value.toInt())
        assertEquals(56, M2Tokens.SettingsIconSlot.value.toInt())
        assertEquals(36, M2Tokens.SettingsIconSize.value.toInt())
        assertEquals(0.12f, M2Tokens.DividerAlpha)
        assertEquals(0.32f, M2Tokens.ScrimAlpha)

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
        for (preset in M2ThemeColorUtils.presets) {
            for (dark in listOf(false, true)) {
                val scheme = buildM2ThemePalette(
                    m2SeedSetForPreset(preset),
                    isLight = !dark,
                ).scheme
                val where = "${preset.id}/${if (dark) "dark" else "light"}"
                val highRatio = contrastRatio(scheme.onSurface, scheme.surface)
                val mediumRatio = contrastRatio(scheme.onSurfaceVariant, scheme.surface)
                if (highRatio < 4.5) {
                    violations += "$where high=${"%.2f".format(highRatio)}"
                }
                if (mediumRatio < 3.0) {
                    violations += "$where medium=${"%.2f".format(mediumRatio)}"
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
