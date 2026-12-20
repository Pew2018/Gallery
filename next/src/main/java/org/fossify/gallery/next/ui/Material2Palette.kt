package org.fossify.gallery.next.ui

import android.content.Context
import android.os.Build
import androidx.compose.material.Colors as M2Colors
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.roundToInt
import org.fossify.gallery.next.ui.settings.M2ThemeColorUtils
import org.fossify.gallery.next.ui.settings.M2ThemePreset
import org.fossify.gallery.next.ui.settings.ThemeManager

/**
 * Material 2 color system.
 *
 * The M3E skin uses Material You tonal palettes (tinted surfaces, pastel secondary/tertiary
 * roles). Material 2 does not: classic MD2 themes (the TiebaLite 经典配色 / Material Design
 * 配色 catalog) use one accent hue: the exact seed for primary fills and a readable variant of
 * the same hue for accent text / controls, on neutral #FAFAFA / #FFFFFF or #121212 surfaces.
 * There is no third accent hue. The M3 role names pages still read are bridged from that MD2
 * palette, with `tertiary` and its containers aliased to the single accent.
 */
internal data class M2SeedSet(
    val primaryArgb: Int,
    /** Exact dark-mode primary from a classic M2 preset; null derives one from the seed. */
    val darkPrimaryArgb: Int? = null,
)

internal data class M2ThemePalette(
    val colors: M2Colors,
    /** M3 role bridge over [colors] so pages stay style-agnostic. */
    val scheme: ColorScheme,
    /** TiebaLite-style MD2 semantic roles (top bars, selected surfaces, chips, progress). */
    val roles: M2Roles,
)

/**
 * Material 2 semantic color roles derived from the single seed. All foreground/background
 * pairs are contrast checked: top bars and status bars stay on the neutral surface with
 * MD2 ink content (no seed coloring), selected surfaces use the muted accent blend.
 */
internal data class M2Roles(
    val topBar: Color,
    val onTopBar: Color,
    val onTopBarSecondary: Color,
    val statusBar: Color,
    val topBarSurface: Color,
    val onTopBarSurface: Color,
    val settingsTopBar: Color,
    val settingsStatusBar: Color,
    val onSettingsTopBar: Color,
    val onSettingsTopBarSecondary: Color,
    val accentFill: Color,
    val onAccentFill: Color,
    val accentText: Color,
    val accentMuted: Color,
    val onAccentMuted: Color,
    val selectedBg: Color,
    val onSelectedBg: Color,
    val chip: Color,
    val onChip: Color,
    val progressColor: Color,
    val bottomBar: Color,
    val bottomBarSurface: Color,
    val onBottomBarSurface: Color,
    val card: Color,
    val floorCard: Color,
    val divider: Color,
    val shadow: Color,
    val indicator: Color,
    val unselected: Color,
    val placeholder: Color,
    val selected: Color,
    /** Viewer matte when it follows the theme: page background. */
    val viewerStage: Color,
    /** Viewer matte when the user picks the dark browsing background, in both themes. */
    val viewerStageDark: Color,
    /** MD2 viewer chrome bar surface: white in light theme, #121212 in dark theme. */
    val viewerChrome: Color,
)

private data class Hsl(val h: Float, val s: Float, val l: Float)

private const val ArgBWhite = 0xFFFFFFFF.toInt()
private const val ArgBBlack = 0xFF000000.toInt()
private const val Md2LightBackground = 0xFFFAFAFA.toInt()
private const val Md2LightSurface = 0xFFFFFFFF.toInt()
private const val Md2DarkSurface = 0xFF121212.toInt()
private const val Md2LightError = 0xFFB00020.toInt()
private const val Md2DarkError = 0xFFCF6679.toInt()

/** Resolves the seed set for a color source. System wallpaper colors arrive as [dynamicSeeds]. */
internal fun m2SeedSetFor(
    source: String,
    customAccentArgb: Int? = null,
    dynamicSeeds: M2SeedSet? = null,
): M2SeedSet {
    if (source == ThemeManager.COLOR_SOURCE_MONET) {
        if (dynamicSeeds != null) return dynamicSeeds
        return m2SeedSetForPreset(M2ThemeColorUtils.defaultPreset())
    }
    if (source == ThemeManager.COLOR_SOURCE_CUSTOM && customAccentArgb != null) {
        return M2SeedSet(customAccentArgb)
    }
    val preset = M2ThemeColorUtils.preset(source)
    if (preset != null) return m2SeedSetForPreset(preset)
    return m2SeedSetForPreset(M2ThemeColorUtils.defaultPreset())
}

internal fun m2SeedSetForPreset(preset: M2ThemePreset): M2SeedSet =
    M2SeedSet(primaryArgb = preset.seedArgb, darkPrimaryArgb = preset.darkSeedArgb)

/**
 * Wallpaper accents on Android 12+. Uses the wallpaper's base accent (not its Material You
 * tonal roles) as the single MD2 accent seed so the MD2 palette keeps neutral surfaces while
 * following wallpaper hue. Returns null below API 31 or if the platform resource is unavailable.
 */
internal fun dynamicM2Seeds(context: Context, isDark: Boolean = false): M2SeedSet? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    // Dark mode already needs a light accent text tone; starting from the medium 500 tone
    // forced the readability pass to lift it toward pastel white. Start dark from the 300
    // tone (and keep 500 for light) so the wallpaper accent stays recognisable in both.
    val tone = if (isDark) {
        android.R.color.system_accent1_300
    } else {
        android.R.color.system_accent1_500
    }
    return runCatching {
        M2SeedSet(primaryArgb = context.getColor(tone))
    }.getOrNull()
}

/** Builds the MD2 palette and its M3 role bridge for the given seeds and light/dark mode. */
internal fun buildM2ThemePalette(seeds: M2SeedSet, isLight: Boolean): M2ThemePalette {
    val exactPreset = seeds.darkPrimaryArgb != null
    val rawFill = when {
        !exactPreset -> if (isLight) md2Accent(seeds.primaryArgb) else md2DarkAccent(seeds.primaryArgb)
        isLight -> seeds.primaryArgb
        else -> seeds.darkPrimaryArgb!!
    }
    // Classic MD2 light themes fill controls with the seed and pair white labels; dark themes
    // use the lifted 200-tone seed with dark labels. Forcing white labels in dark mode darkened
    // the fill into a saturated 600/700-tone block (e.g. #0B79D0) while accent text stayed
    // pastel (#6CBAF7), which read muddy and washed out. Keep the MD2 dark pairing instead.
    val primary = if (isLight) md2WhiteTextFillArgb(rawFill) else md2DarkTextFillArgb(rawFill)
    val background = if (isLight) Md2LightBackground else Md2DarkSurface
    val surface = if (isLight) Md2LightSurface else Md2DarkSurface
    val error = if (isLight) Md2LightError else Md2DarkError
    val onBackground = if (isLight) ArgBBlack else ArgBWhite
    // One accent hue: readable variant of the active primary seed for text, outline buttons,
    // dialog buttons, radios and selected tabs; primary itself is the control fill.
    // Classic presets already ship a readable dark seed; custom and wallpaper seeds need a
    // stronger target in dark mode so the accent does not wash out to pale pastel.
    val accentInput = if (exactPreset && !isLight) seeds.darkPrimaryArgb!! else seeds.primaryArgb
    val secondary = if (exactPreset) {
        md2ReadableAccent(accentInput, background, isLight, minContrast = 4.6)
    } else {
        md2ReadableAccent(accentInput, background, isLight, minContrast = if (isLight) 4.6 else 7.0)
    }
    val onPrimary = if (isLight) ArgBWhite else ArgBBlack
    val onSecondary = bestOnColor(secondary)
    val colors = M2Colors(
        primary = Color(primary),
        primaryVariant = Color(variantArgb(primary, isLight)),
        secondary = Color(secondary),
        secondaryVariant = Color(variantArgb(secondary, isLight)),
        background = Color(background),
        surface = Color(surface),
        error = Color(error),
        onPrimary = Color(onPrimary),
        onSecondary = Color(onSecondary),
        onBackground = Color(onBackground),
        onSurface = Color(onBackground),
        onError = Color(if (isLight) ArgBWhite else ArgBBlack),
        isLight = isLight,
    )
    val scheme = m3SchemeFromM2(
        colors = colors,
        isLight = isLight,
        accentSeed = secondary,
        inversePrimary = md2Accent(seeds.primaryArgb),
    )
    val roles = buildM2Roles(
        seeds = seeds,
        colors = colors,
        isLight = isLight,
        accentInput = accentInput,
        accentTextArgb = secondary,
    )
    return M2ThemePalette(colors = colors, scheme = scheme, roles = roles)
}

private fun buildM2Roles(
    seeds: M2SeedSet,
    colors: M2Colors,
    isLight: Boolean,
    accentInput: Int,
    accentTextArgb: Int,
): M2Roles {
    val background = colors.background.toArgbInt()
    val surface = colors.surface.toArgbInt()
    val onBackground = colors.onBackground.toArgbInt()
    // Top bars stay neutral MD2 surface (white light / #121212 dark) with ink content; the
    // status bar shares the same surface instead of a darker seed-colored strip.
    val topBar = surface
    val onTopBar = compositeArgb(onBackground, surface, M2Tokens.EmphasisHigh)
    val onTopBarSecondary = compositeArgb(onBackground, surface, M2Tokens.EmphasisMedium)
    val statusBar = surface
    val topBarSurface = surface
    val onTopBarSurface = compositeArgb(onBackground, surface, M2Tokens.EmphasisHigh)
    val accentMuted = m2MutedAccentBgArgb(accentInput, background)
    val onAccentMuted = md2ReadableAccent(accentInput, accentMuted, isLight)
    val chip = if (isLight) {
        0xFFF0F0F0.toInt()
    } else {
        compositeArgb(ArgBWhite, Md2DarkSurface, 0.10f)
    }
    val chipContentAlpha = if (isLight) M2Tokens.EmphasisMedium else 0.70f
    val onChip = compositeArgb(onBackground, chip, chipContentAlpha)
    val onSurfaceHigh = compositeArgb(onBackground, background, M2Tokens.EmphasisHigh)
    val unselected = compositeArgb(onBackground, background, M2Tokens.EmphasisMedium)
    val divider = compositeArgb(onBackground, background, M2Tokens.DividerAlpha)
    val floorCard = if (isLight) 0xFFF5F5F5.toInt() else compositeArgb(ArgBWhite, Md2DarkSurface, 0.05f)
    val placeholder = if (isLight) 0xFFE0E0E0.toInt() else compositeArgb(ArgBWhite, Md2DarkSurface, 0.14f)
    return M2Roles(
        topBar = Color(topBar),
        onTopBar = Color(onTopBar),
        onTopBarSecondary = Color(onTopBarSecondary),
        statusBar = Color(statusBar),
        topBarSurface = Color(topBarSurface),
        onTopBarSurface = Color(onTopBarSurface),
        settingsTopBar = Color(topBar),
        settingsStatusBar = Color(statusBar),
        onSettingsTopBar = Color(onTopBar),
        onSettingsTopBarSecondary = Color(onTopBarSecondary),
        accentFill = colors.primary,
        onAccentFill = colors.onPrimary,
        accentText = Color(accentTextArgb),
        accentMuted = Color(accentMuted),
        onAccentMuted = Color(onAccentMuted),
        selectedBg = Color(accentMuted),
        onSelectedBg = Color(onAccentMuted),
        chip = Color(chip),
        onChip = Color(onChip),
        progressColor = Color(accentTextArgb),
        bottomBar = colors.surface,
        bottomBarSurface = colors.surface,
        onBottomBarSurface = Color(onSurfaceHigh),
        card = colors.surface,
        floorCard = Color(floorCard),
        divider = Color(divider),
        shadow = Color(ArgBBlack),
        indicator = Color(accentMuted),
        unselected = Color(unselected),
        placeholder = Color(placeholder),
        selected = Color(accentTextArgb),
        viewerStage = colors.background,
        viewerStageDark = Color(
            if (isLight) {
                compositeArgb(ArgBBlack, surface, M2Tokens.EmphasisHigh)
            } else {
                Md2DarkSurface
            },
        ),
        viewerChrome = colors.surface,
    )
}

/** TiebaLite mutedAccentBgInt: a soft same-hue tint of the seed over the page background. */
internal fun m2MutedAccentBgArgb(seedArgb: Int, backgroundArgb: Int): Int {
    val towardDark = relativeLuminanceArgb(backgroundArgb) <= 0.5
    val base = if (towardDark) {
        blendArgb(seedArgb, ArgBBlack, 0.55f)
    } else {
        blendArgb(seedArgb, ArgBWhite, 0.82f)
    }
    return blendArgb(base, backgroundArgb, 0.55f)
}

/**
 * Bridges the MD2 palette into the Material 3 role names pages use. Surfaces are neutral
 * (no tonal tinting), on-surface roles are pre-composited to MD2's 87%/60% emphasis because
 * page code reads them as solid colors, and container roles are simple alpha composites of
 * the single MD2 accent over the MD2 surface. The bridge's primary/secondary/tertiary roles
 * all use the readable accent so page text and icons stay at >= 4.5:1 on the MD2 surface;
 * M2 components read the exact primary fill from [M2Colors.primary] instead.
 */
private fun m3SchemeFromM2(
    colors: M2Colors,
    isLight: Boolean,
    accentSeed: Int,
    inversePrimary: Int,
): ColorScheme {
    val surface = colors.surface.toArgbInt()
    val background = colors.background.toArgbInt()
    val onSurfaceRaw = colors.onSurface.toArgbInt()
    val onBackgroundRaw = colors.onBackground.toArgbInt()
    val onSurfaceHigh = compositeArgb(onSurfaceRaw, surface, M2Tokens.EmphasisHigh)
    val onBackgroundHigh = compositeArgb(onBackgroundRaw, background, M2Tokens.EmphasisHigh)
    val onSurfaceMedium = compositeArgb(onSurfaceRaw, surface, M2Tokens.EmphasisMedium)
    val containerAlpha = if (isLight) 0.12f else 0.22f
    val accentContainer = compositeArgb(accentSeed, surface, containerAlpha)
    val onAccentContainer = if (isLight) {
        variantArgb(accentSeed, isLight = true)
    } else {
        compositeArgb(ArgBWhite, accentContainer, M2Tokens.EmphasisHigh)
    }
    val errorContainer = compositeArgb(colors.error.toArgbInt(), surface, containerAlpha)
    val onErrorContainer = if (isLight) {
        colors.error.toArgbInt()
    } else {
        compositeArgb(ArgBWhite, errorContainer, M2Tokens.EmphasisHigh)
    }
    val surfaceVariant = if (isLight) 0xFFF5F5F5.toInt() else 0xFF2A2A2A.toInt()
    val inverseSurface = if (isLight) {
        compositeArgb(ArgBBlack, surface, M2Tokens.EmphasisHigh)
    } else {
        compositeArgb(ArgBWhite, background, M2Tokens.EmphasisHigh)
    }
    val inverseOnSurface = if (isLight) Md2LightBackground else Md2DarkSurface
    val surfaceBright = if (isLight) Md2LightSurface else compositeArgb(ArgBWhite, Md2DarkSurface, 0.15f)
    val surfaceDim = if (isLight) compositeArgb(ArgBBlack, Md2LightBackground, 0.14f) else Md2DarkSurface
    val surfaceContainerLowest = if (isLight) Md2LightSurface else Md2DarkSurface
    val surfaceContainerLow = if (isLight) Md2LightSurface else compositeArgb(ArgBWhite, Md2DarkSurface, 0.05f)
    val surfaceContainer = if (isLight) 0xFFF5F5F5.toInt() else compositeArgb(ArgBWhite, Md2DarkSurface, 0.08f)
    val surfaceContainerHigh = if (isLight) 0xFFEEEEEE.toInt() else compositeArgb(ArgBWhite, Md2DarkSurface, 0.11f)
    val surfaceContainerHighest = if (isLight) 0xFFE0E0E0.toInt() else compositeArgb(ArgBWhite, Md2DarkSurface, 0.14f)
    val outline = compositeArgb(onSurfaceRaw, surface, M2Tokens.EmphasisDisabled)
    val outlineVariant = compositeArgb(onSurfaceRaw, surface, 0.12f)
    val fixedAccent = accentSeed
    val fixedAccentDim = variantArgb(fixedAccent, isLight = true)
    val onFixedAccent = colors.onSecondary.toArgbInt()

    return ColorScheme(
        // Page text/icons read the readable accent; M2 fills read M2Colors.primary exact seed.
        primary = colors.secondary,
        onPrimary = colors.onSecondary,
        primaryContainer = Color(accentContainer),
        onPrimaryContainer = Color(onAccentContainer),
        inversePrimary = Color(inversePrimary),
        secondary = colors.secondary,
        onSecondary = colors.onSecondary,
        secondaryContainer = Color(accentContainer),
        onSecondaryContainer = Color(onAccentContainer),
        // No third accent hue in Material 2: tertiary mirrors the single accent family.
        tertiary = colors.secondary,
        onTertiary = colors.onSecondary,
        tertiaryContainer = Color(accentContainer),
        onTertiaryContainer = Color(onAccentContainer),
        background = colors.background,
        onBackground = Color(onBackgroundHigh),
        surface = colors.background,
        onSurface = Color(onSurfaceHigh),
        surfaceVariant = Color(surfaceVariant),
        onSurfaceVariant = Color(onSurfaceMedium),
        surfaceTint = colors.surface,
        inverseSurface = Color(inverseSurface),
        inverseOnSurface = Color(inverseOnSurface),
        error = colors.error,
        onError = colors.onError,
        errorContainer = Color(errorContainer),
        onErrorContainer = Color(onErrorContainer),
        outline = Color(outline),
        outlineVariant = Color(outlineVariant),
        scrim = Color(ArgBBlack),
        surfaceBright = Color(surfaceBright),
        surfaceDim = Color(surfaceDim),
        surfaceContainer = Color(surfaceContainer),
        surfaceContainerHigh = Color(surfaceContainerHigh),
        surfaceContainerHighest = Color(surfaceContainerHighest),
        surfaceContainerLow = Color(surfaceContainerLow),
        surfaceContainerLowest = Color(surfaceContainerLowest),
        primaryFixed = Color(fixedAccent),
        primaryFixedDim = Color(fixedAccentDim),
        onPrimaryFixed = Color(onFixedAccent),
        onPrimaryFixedVariant = Color(onFixedAccent),
        secondaryFixed = Color(fixedAccent),
        secondaryFixedDim = Color(fixedAccentDim),
        onSecondaryFixed = Color(onFixedAccent),
        onSecondaryFixedVariant = Color(onFixedAccent),
        tertiaryFixed = Color(fixedAccent),
        tertiaryFixedDim = Color(fixedAccentDim),
        onTertiaryFixed = Color(onFixedAccent),
        onTertiaryFixedVariant = Color(onFixedAccent),
    )
}

/** Picks pure white or pure black for the higher contrast (MD2 on-color pairing). */
private fun bestOnColor(backgroundArgb: Int): Int =
    if (contrastArgb(ArgBWhite, backgroundArgb) >= contrastArgb(ArgBBlack, backgroundArgb)) {
        ArgBWhite
    } else {
        ArgBBlack
    }

/**
 * Readable accent text for the single MD2 accent hue: keeps the seed when it already reaches
 * 4.6:1 on [backgroundArgb], otherwise moves lightness toward the opposite end while keeping
 * hue and saturation (the same rule TiebaLite uses for accentText).
 */
private fun md2ReadableAccent(
    seedArgb: Int,
    backgroundArgb: Int,
    isLight: Boolean,
    minContrast: Double = 4.6,
): Int {
    if (contrastArgb(seedArgb, backgroundArgb) >= minContrast) return seedArgb
    val seed = argbToHsl(seedArgb)
    return if (isLight) {
        var lo = 0f
        var hi = seed.l
        var best = 0f
        repeat(24) {
            val mid = (lo + hi) / 2f
            if (contrastArgb(hslToArgb(seed.h, seed.s, mid), backgroundArgb) >= minContrast) {
                best = mid
                lo = mid
            } else {
                hi = mid
            }
        }
        hslToArgb(seed.h, seed.s, best)
    } else {
        var lo = seed.l
        var hi = 1f
        var best = 1f
        repeat(24) {
            val mid = (lo + hi) / 2f
            if (contrastArgb(hslToArgb(seed.h, seed.s, mid), backgroundArgb) >= minContrast) {
                best = mid
                hi = mid
            } else {
                lo = mid
            }
        }
        hslToArgb(seed.h, seed.s, best)
    }
}

/**
 * Normalizes a custom / wallpaper seed into an MD2 control fill that keeps its hue and white
 * label readable. Pastel seeds become rich 600/700-style primaries; the same rule is used in
 * light and dark mode because the control label is white in both.
 */
private fun md2Accent(seedArgb: Int): Int {
    val seed = argbToHsl(seedArgb)
    val saturation = if (seed.s < 0.10f) {
        seed.s
    } else {
        seed.s.coerceIn(0.40f, 0.90f)
    }
    val normalized = hslToArgb(seed.h, saturation, seed.l)
    return md2WhiteTextFillArgb(normalized)
}

/**
 * Material 2 filled controls use white labels. Keeps [argb] when it already reaches 4.5:1
 * against white; otherwise searches down in HSL lightness (same hue/saturation) for the
 * lightest tone that still passes, so the fill stays as close to the theme color as possible.
 */
private fun md2WhiteTextFillArgb(argb: Int): Int {
    if (contrastArgb(ArgBWhite, argb) >= 4.5) return argb
    val hsl = argbToHsl(argb)
    var lo = 0f
    var hi = hsl.l
    var best = 0f
    repeat(28) {
        val mid = (lo + hi) / 2f
        if (contrastArgb(hslToArgb(hsl.h, hsl.s, mid), ArgBWhite) >= 4.5) {
            best = mid
            lo = mid
        } else {
            hi = mid
        }
    }
    return hslToArgb(hsl.h, hsl.s, best)
}

/**
 * Dark-mode control fill: MD2 dark primaries are light 200-tone colors with dark labels.
 * Normalizes a custom / wallpaper seed to a saturated color that still clears 4.5:1 against
 * black, lifting lightness along the same hue only when a darker seed falls short.
 */
private fun md2DarkAccent(seedArgb: Int): Int {
    val seed = argbToHsl(seedArgb)
    val saturation = if (seed.s < 0.10f) {
        seed.s
    } else {
        seed.s.coerceIn(0.40f, 0.90f)
    }
    val normalized = hslToArgb(seed.h, saturation, seed.l)
    return md2DarkTextFillArgb(normalized)
}

private fun md2DarkTextFillArgb(argb: Int): Int {
    if (contrastArgb(ArgBBlack, argb) >= 4.5) return argb
    val hsl = argbToHsl(argb)
    var lo = hsl.l
    var hi = 1f
    var best = 1f
    repeat(28) {
        val mid = (lo + hi) / 2f
        if (contrastArgb(hslToArgb(hsl.h, hsl.s, mid), ArgBBlack) >= 4.5) {
            best = mid
            hi = mid
        } else {
            lo = mid
        }
    }
    return hslToArgb(hsl.h, hsl.s, best)
}

/** Color overload used by wrappers that fill a control with a role color behind white text. */
internal fun m2WhiteTextFill(color: Color): Color = Color(
    md2WhiteTextFillArgb(
        (0xFF shl 24) or
            ((color.red * 255f + 0.5f).toInt().coerceIn(0, 255) shl 16) or
            ((color.green * 255f + 0.5f).toInt().coerceIn(0, 255) shl 8) or
            (color.blue * 255f + 0.5f).toInt().coerceIn(0, 255),
    ),
)

/** Channel-wise blend toward [target]: amount 0 keeps [color], 1 returns [target]. */
internal fun blendArgb(color: Int, target: Int, amount: Float): Int {
    val a = amount.coerceIn(0f, 1f)
    fun ch(shift: Int): Int {
        val from = (color shr shift) and 0xFF
        val to = (target shr shift) and 0xFF
        return (from + (to - from) * a).roundToInt().coerceIn(0, 255)
    }
    return ArgBBlack or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

internal fun darkenArgb(color: Int, amount: Float): Int = blendArgb(color, ArgBBlack, amount)

private fun variantArgb(baseArgb: Int, isLight: Boolean): Int {
    val base = argbToHsl(baseArgb)
    val lightness = if (isLight) {
        (base.l - 0.13f).coerceAtLeast(0.05f)
    } else {
        (base.l + 0.10f).coerceAtMost(0.95f)
    }
    return hslToArgb(base.h, base.s, lightness)
}


private fun argbToHsl(argb: Int): Hsl {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val lightness = (max + min) / 2f
    if (max == min) return Hsl(0f, 0f, lightness)
    val d = max - min
    val saturation = if (lightness > 0.5f) {
        d / (2f - max - min)
    } else {
        d / (max + min)
    }
    val hue = when (max) {
        r -> ((g - b) / d + if (g < b) 6f else 0f)
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    return Hsl(hue, saturation, lightness)
}

private fun hslToArgb(hueDegrees: Float, saturation: Float, lightness: Float): Int {
    val h = ((hueDegrees % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return ArgBBlack or
        (((r1 + m) * 255f).roundToInt().coerceIn(0, 255) shl 16) or
        (((g1 + m) * 255f).roundToInt().coerceIn(0, 255) shl 8) or
        ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
}

internal fun relativeLuminanceArgb(argb: Int): Double {
    fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)
}

internal fun contrastArgb(a: Int, b: Int): Double {
    val la = relativeLuminanceArgb(a)
    val lb = relativeLuminanceArgb(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}

private fun compositeArgb(foregroundArgb: Int, backgroundArgb: Int, alpha: Float): Int {
    val a = alpha.coerceIn(0f, 1f)
    fun channel(shift: Int): Int {
        val fg = (foregroundArgb shr shift) and 0xFF
        val bg = (backgroundArgb shr shift) and 0xFF
        return (fg * a + bg * (1f - a)).roundToInt().coerceIn(0, 255)
    }
    return ArgBBlack or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

private fun Color.toArgbInt(): Int {
    val alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
    val r = (red * 255f).roundToInt().coerceIn(0, 255)
    val g = (green * 255f).roundToInt().coerceIn(0, 255)
    val b = (blue * 255f).roundToInt().coerceIn(0, 255)
    return (alpha shl 24) or (r shl 16) or (g shl 8) or b
}
