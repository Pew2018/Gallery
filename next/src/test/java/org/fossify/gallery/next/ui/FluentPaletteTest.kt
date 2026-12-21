package org.fossify.gallery.next.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.microsoft.fluentui.theme.token.AliasTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens
import org.fossify.gallery.next.ui.settings.AppTypographyFluent
import org.fossify.gallery.next.ui.settings.FluentThemeColorUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the Fluent skin's palette: 16-step brand ramp, M3 role bridge and semantic roles must
 * keep readable foreground/background pairs on every preset in light and dark mode, and custom
 * HEX seeds (including light yellow/green) must still produce a white-readable Color80.
 */
class FluentPaletteTest {

    @Test
    fun brandRampIsCompleteMonotonicAndWhiteReadable() {
        val seeds = FluentThemeColorUtils.presets.map { it.seedArgb } +
            listOf(0xFFFFEB3B.toInt(), 0xFF8BC34A.toInt(), 0xFF00BCD4.toInt(), 0xFFF5F5F5.toInt())
        val violations = mutableListOf<String>()
        for (seed in seeds) {
            val where = "#%06X".format(0xFFFFFF and seed)
            val ramp = buildFluentBrandRamp(seed)
            if (ramp.size != FLUENT_RAMP_SIZE) {
                violations += "$where ramp size ${ramp.size}"
                continue
            }
            for (i in 1 until ramp.size) {
                if (luminance(ramp[i]) <= luminance(ramp[i - 1])) {
                    violations += "$where ramp not strictly lighter at $i"
                }
            }
            val whiteContrast = contrastRatio(Color.White, ramp[7]) // Color80
            if (whiteContrast < 4.5) {
                violations += "$where Color80/white=${"%.2f".format(whiteContrast)}"
            }
            // Dark mode uses Color100 as the brand fill with dark labels.
            val blackContrast = contrastRatio(Color.Black, ramp[9]) // Color100
            if (blackContrast < 4.5) {
                violations += "$where Color100/black=${"%.2f".format(blackContrast)}"
            }
        }
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun everyPresetKeepsReadableRolesAndSchemeBridge() {
        val violations = mutableListOf<String>()
        for (preset in FluentThemeColorUtils.presets) {
            val ramp = buildFluentBrandRamp(preset.seedArgb)
            for (light in listOf(true, false)) {
                val where = "${preset.id}/${if (light) "light" else "dark"}"
                val palette = buildFluentThemePalette(preset.seedArgb, isLight = light)
                val s = palette.scheme
                val r = palette.roles

                fun check(name: String, fg: Color, bg: Color, min: Double = 4.5) {
                    val ratio = contrastRatio(fg, bg)
                    if (ratio < min) {
                        violations += "$where $name=${"%.2f".format(ratio)} (${hex(fg)} on ${hex(bg)})"
                    }
                }

                // Brand fill: light Color80 + white text, dark Color100 + black text.
                val expectedFill = if (light) ramp[7] else ramp[9]
                if (s.primary.toArgb() != expectedFill.toArgb()) {
                    violations += "$where primary=${hex(s.primary)} expected ${hex(expectedFill)}"
                }
                val expectedOn = if (light) Color.White else Color.Black
                if (s.onPrimary.toArgb() != expectedOn.toArgb()) {
                    violations += "$where onPrimary=${hex(s.onPrimary)}"
                }
                if (r.accentFill.toArgb() != expectedFill.toArgb()) {
                    violations += "$where accentFill=${hex(r.accentFill)}"
                }
                if (r.onAccentFill.toArgb() != expectedOn.toArgb()) {
                    violations += "$where onAccentFill=${hex(r.onAccentFill)}"
                }

                check("onPrimary/primary", s.onPrimary, s.primary)
                check("onSecondary/secondary", s.onSecondary, s.secondary)
                check("secondaryContainer/onPrimaryContainer", s.onPrimaryContainer, s.primaryContainer)
                check("onSecondaryContainer/secondaryContainer", s.onSecondaryContainer, s.secondaryContainer)
                check("onTertiaryContainer/tertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer)
                check("onBackground/background", s.onBackground, s.background)
                check("onSurface/surface", s.onSurface, s.surface)
                check("onSurfaceVariant/surface", s.onSurfaceVariant, s.surface, min = 3.0)
                check("error/surface", s.error, s.surface)
                check("onError/error", s.onError, s.error)
                check("onErrorContainer/errorContainer", s.onErrorContainer, s.errorContainer)
                check("onTertiary/tertiary", s.onTertiary, s.tertiary)

                // One brand hue: tertiary mirrors secondary, secondary/tertiary containers are neutral.
                if (s.secondary.toArgb() != s.tertiary.toArgb()) violations += "$where secondary != tertiary"
                if (s.secondaryContainer.toArgb() != s.tertiaryContainer.toArgb()) {
                    violations += "$where secondaryContainer != tertiaryContainer"
                }
                if (s.surfaceTint.alpha != 0f) violations += "$where surfaceTint not transparent"
                val expectedInverseOn = if (light) Color.White else Color.Black
                if (s.inverseOnSurface.toArgb() != expectedInverseOn.toArgb()) {
                    violations += "$where inverseOnSurface=${hex(s.inverseOnSurface)}"
                }

                // Semantic roles.
                check("onTopBar/topBar", r.onTopBar, r.topBar)
                check("onTopBarSecondary/topBar", r.onTopBarSecondary, r.topBar)
                check("onBottomBar/bottomBar", r.onBottomBar, r.bottomBar)
                check("onBottomBarSelected/bottomBar", r.onBottomBarSelected, r.bottomBar)
                check("onAccentFill/accentFill", r.onAccentFill, r.accentFill)
                check("accentText/surface", r.accentText, s.surface)
                check("onSelectedBg/selectedBg", r.onSelectedBg, r.selectedBg)
                check("onChip/chip", r.onChip, r.chip)
                check("progressColor/bottomBar", r.progressColor, r.bottomBar)

                assertEquals(where, r.topBar, r.statusBar)
                // Settings sit on the Canvas backdrop (one step below the cards).
                // Settings sit on the Canvas backdrop (one step below the white/dark cards),
                // while the regular top bar and bottom bar stay on Background1.
                assertTrue(
                    "$where settingsPage=${hex(r.settingsPage)} card=${hex(r.card)} statusBar=${hex(r.settingsStatusBar)}",
                    r.settingsPage.toArgb() == r.settingsStatusBar.toArgb() &&
                        r.settingsPage.toArgb() != r.card.toArgb(),
                )
                assertEquals(
                    where,
                    r.settingsPage.toArgb(),
                    palette.aliasTokens.neutralBackgroundColor[
                        FluentAliasTokens.NeutralBackgroundColorTokens.CanvasBackground
                    ].let { if (light) it.light else it.dark }.toArgb(),
                )
                assertTrue(where + " ", r.settingsPage.toArgb() != r.card.toArgb())
                assertEquals(
                    where,
                    palette.aliasTokens.neutralStrokeColor[
                        FluentAliasTokens.NeutralStrokeColorTokens.Stroke2
                    ].let { if (light) it.light else it.dark }.toArgb(),
                    r.cardStroke.toArgb(),
                )
                check("textSecondary/card", r.textSecondary, r.card, min = 3.0)
                check("textDisabled/settingsPage", r.textDisabled, r.settingsPage, min = 1.5)
                check("dangerText/card", r.dangerText, r.card)
                assertEquals(where, s.background, r.topBar)
                assertEquals(where, s.surface, r.viewerStage)
                assertEquals(where, s.surfaceContainerLow, r.card)
                assertEquals(where, s.surfaceContainerLow, r.sheet)
                assertEquals(where, s.outlineVariant, r.divider)
                assertEquals(where, s.primary, r.accentFill)
                assertEquals(where, s.onPrimary, r.onAccentFill)
                assertEquals(where, s.secondary, r.accentText)
                assertEquals(where, s.secondaryContainer, r.selectedBg)
                assertEquals(where, 0xFF141414.toInt(), r.viewerStageDark.toArgb())
                assertEquals(where, r.scrim.alpha, 0x66 / 255f, 0.01f)

                // Surface ladder: light goes white -> grey, dark goes black -> grey.
                val ladder = listOf(
                    s.surfaceContainerLowest,
                    s.surfaceContainerLow,
                    s.surfaceContainer,
                    s.surfaceContainerHigh,
                    s.surfaceContainerHighest,
                )
                for (i in 1 until ladder.size) {
                    val prev = luminance(ladder[i - 1])
                    val next = luminance(ladder[i])
                    if (light && next > prev + 1e-6) {
                        violations += "$where light ladder brightens at $i"
                    }
                    if (!light && next < prev - 1e-6) {
                        violations += "$where dark ladder darkens at $i"
                    }
                }
                if (luminance(ladder.last()) == luminance(ladder.first())) {
                    violations += "$where container ladder is flat"
                }
            }
        }
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun customHexSeedsKeepReadableBridgeRoles() {
        val customSeeds = listOf(
            0xFFFFEB3B.toInt(), // yellow
            0xFF8BC34A.toInt(), // light green
            0xFF00BCD4.toInt(), // cyan
            0xFFF5F5F5.toInt(), // near white
            0xFF101010.toInt(), // near black
        )
        val violations = mutableListOf<String>()
        for (seed in customSeeds) {
            for (light in listOf(true, false)) {
                val where = "#%06X/${if (light) "light" else "dark"}".format(0xFFFFFF and seed)
                val palette = buildFluentThemePalette(seed, isLight = light)
                val s = palette.scheme
                fun check(name: String, fg: Color, bg: Color) {
                    val ratio = contrastRatio(fg, bg)
                    if (ratio < 4.5) {
                        violations += "$where $name=${"%.2f".format(ratio)}"
                    }
                }
                check("onPrimary/primary", s.onPrimary, s.primary)
                check("onSecondary/secondary", s.onSecondary, s.secondary)
                check("onSurface/surface", s.onSurface, s.surface)
                check("onBackground/background", s.onBackground, s.background)
                check("onPrimaryContainer/primaryContainer", s.onPrimaryContainer, s.primaryContainer)
                check("onSecondaryContainer/secondaryContainer", s.onSecondaryContainer, s.secondaryContainer)
                check("accentText/surface", palette.roles.accentText, s.surface)
                check("onSelectedBg/selectedBg", palette.roles.onSelectedBg, palette.roles.selectedBg)
                check("onErrorContainer/errorContainer", s.onErrorContainer, s.errorContainer)
            }
        }
        assertTrue(violations.joinToString("\n"), violations.isEmpty())
    }

    @Test
    fun fluentTypographyMapsFluentTypeRamps() {
        val t = AliasTokens().typography
        assertEquals(t[FluentAliasTokens.TypographyTokens.Display], AppTypographyFluent.displayLarge)
        assertEquals(t[FluentAliasTokens.TypographyTokens.LargeTitle], AppTypographyFluent.displayMedium)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Title1], AppTypographyFluent.headlineLarge)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Title2], AppTypographyFluent.headlineMedium)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Title3], AppTypographyFluent.titleLarge)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Body1Strong], AppTypographyFluent.titleMedium)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Body2Strong], AppTypographyFluent.titleSmall)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Body1], AppTypographyFluent.bodyLarge)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Body2], AppTypographyFluent.bodyMedium)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Caption1], AppTypographyFluent.bodySmall)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Body2Strong], AppTypographyFluent.labelLarge)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Caption1Strong], AppTypographyFluent.labelMedium)
        assertEquals(t[FluentAliasTokens.TypographyTokens.Caption2], AppTypographyFluent.labelSmall)
        assertTrue(AppTypographyFluent.titleLarge.fontSize.value < AppTypographyFluent.headlineLarge.fontSize.value)
        assertTrue(AppTypographyFluent.labelSmall.fontSize.value < AppTypographyFluent.bodyLarge.fontSize.value)
    }

    private fun hex(color: Color): String = "#%06X".format(0xFFFFFF and color.toArgb())

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** WCAG 2.1 relative luminance. */
    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}
