package org.fossify.gallery.next.ui

import android.content.Context
import android.os.Build
import androidx.compose.material.Colors as M2Colors
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.roundToInt
import org.fossify.gallery.next.ui.settings.ThemeColorUtils
import org.fossify.gallery.next.ui.settings.ThemeFamily
import org.fossify.gallery.next.ui.settings.ThemePreset

/**
 * Material 2 color system.
 *
 * The M3E skin uses Material You tonal palettes (tinted surfaces, pastel secondary/tertiary
 * roles). Material 2 does not: it expects a strong primary/accent pair on neutral
 * white/#FAFAFA or #121212 surfaces, with emphasis carried by content alpha rather than by
 * tonal roles. So every preset, custom accent and wallpaper-derived system theme gets its own
 * MD2 palette instead of copying the M3 scheme, and the M3 role names pages still read are
 * bridged from that MD2 palette.
 */
internal data class M2SeedSet(
    val primaryArgb: Int,
    val secondaryArgb: Int? = null,
    val tertiaryArgb: Int? = null,
)

internal data class M2ThemePalette(
    val colors: M2Colors,
    /** M3 role bridge over [colors] so pages stay style-agnostic. */
    val scheme: ColorScheme,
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
    if (source == "monet") {
        if (dynamicSeeds != null) return dynamicSeeds
        return m2SeedSetForPreset(
            ThemeColorUtils.preset(ThemeColorUtils.DEFAULT_SOURCE)
                ?: error("default preset missing"),
        )
    }
    val preset = ThemeColorUtils.preset(source)
    if (preset != null) return m2SeedSetForPreset(preset)
    if (source == "custom" && customAccentArgb != null) return M2SeedSet(customAccentArgb)
    return m2SeedSetForPreset(
        ThemeColorUtils.preset(ThemeColorUtils.DEFAULT_SOURCE) ?: error("default preset missing"),
    )
}

internal fun m2SeedSetForPreset(preset: ThemePreset): M2SeedSet {
    // Only multi-color pride flags provide real secondary/tertiary seeds; ordinary presets
    // derive a contrasting MD2 accent from the primary hue.
    val multifamily = preset.family == ThemeFamily.PRIDE
    return M2SeedSet(
        primaryArgb = preset.seedArgb,
        secondaryArgb = if (multifamily) preset.secondaryArgb else null,
        tertiaryArgb = if (multifamily) preset.tertiaryArgb else null,
    )
}

/**
 * Wallpaper accents on Android 12+. Uses the wallpaper's base accents (not its Material You
 * tonal roles) so the MD2 palette keeps neutral MD2 surfaces while following wallpaper hue.
 * Returns null below API 31 or if the platform resources are unavailable.
 */
internal fun dynamicM2Seeds(context: Context): M2SeedSet? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    return runCatching {
        M2SeedSet(
            primaryArgb = context.getColor(android.R.color.system_accent1_500),
            secondaryArgb = null,
            tertiaryArgb = context.getColor(android.R.color.system_accent3_500),
        )
    }.getOrNull()
}

/** Builds the MD2 palette and its M3 role bridge for the given seeds and light/dark mode. */
internal fun buildM2ThemePalette(seeds: M2SeedSet, isLight: Boolean): M2ThemePalette {
    val seedHsl = argbToHsl(seeds.primaryArgb)
    val primary = md2Accent(seeds.primaryArgb, isLight)
    val secondarySeed = seeds.secondaryArgb ?: derivedAccentArgb(seedHsl, shift = 160f)
    val secondary = md2Accent(secondarySeed, isLight)
    val tertiarySeed = seeds.tertiaryArgb ?: derivedAccentArgb(seedHsl, shift = 60f)
    val tertiary = md2Accent(tertiarySeed, isLight)

    val background = if (isLight) Md2LightBackground else Md2DarkSurface
    val surface = if (isLight) Md2LightSurface else Md2DarkSurface
    val error = if (isLight) Md2LightError else Md2DarkError
    val onBackground = if (isLight) ArgBBlack else ArgBWhite
    val colors = M2Colors(
        primary = Color(primary),
        primaryVariant = Color(variantArgb(primary, isLight)),
        secondary = Color(secondary),
        secondaryVariant = Color(variantArgb(secondary, isLight)),
        background = Color(background),
        surface = Color(surface),
        error = Color(error),
        // Light accents are normalized dark enough for white labels; dark accents are
        // pastel enough for black labels (same pairing MD2 uses for its dark themes).
        onPrimary = Color(if (isLight) ArgBWhite else ArgBBlack),
        onSecondary = Color(if (isLight) ArgBWhite else ArgBBlack),
        onBackground = Color(onBackground),
        onSurface = Color(onBackground),
        onError = Color(if (isLight) ArgBWhite else ArgBBlack),
        isLight = isLight,
    )
    val scheme = m3SchemeFromM2(
        colors = colors,
        isLight = isLight,
        primarySeed = primary,
        secondarySeed = secondary,
        tertiarySeed = tertiary,
        inversePrimary = md2Accent(seeds.primaryArgb, isLight = !isLight),
    )
    return M2ThemePalette(colors = colors, scheme = scheme)
}

/**
 * Bridges the MD2 palette into the Material 3 role names pages use. Surfaces are neutral
 * (no tonal tinting), on-surface roles are pre-composited to MD2's 87%/60% emphasis because
 * page code reads them as solid colors, and container roles are simple alpha composites of
 * the MD2 accents over the MD2 surface.
 */
private fun m3SchemeFromM2(
    colors: M2Colors,
    isLight: Boolean,
    primarySeed: Int,
    secondarySeed: Int,
    tertiarySeed: Int,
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
    val primaryContainer = compositeArgb(primarySeed, surface, containerAlpha)
    val secondaryContainer = compositeArgb(secondarySeed, surface, containerAlpha)
    val tertiaryContainer = compositeArgb(tertiarySeed, surface, containerAlpha)
    val onPrimaryContainer = if (isLight) {
        variantArgb(primarySeed, isLight = true)
    } else {
        compositeArgb(ArgBWhite, primaryContainer, M2Tokens.EmphasisHigh)
    }
    val onSecondaryContainer = if (isLight) {
        variantArgb(secondarySeed, isLight = true)
    } else {
        compositeArgb(ArgBWhite, secondaryContainer, M2Tokens.EmphasisHigh)
    }
    val onTertiaryContainer = if (isLight) {
        variantArgb(tertiarySeed, isLight = true)
    } else {
        compositeArgb(ArgBWhite, tertiaryContainer, M2Tokens.EmphasisHigh)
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
    val primaryFixed = md2Accent(primarySeed, isLight = true)
    val secondaryFixed = md2Accent(secondarySeed, isLight = true)
    val tertiaryFixed = md2Accent(tertiarySeed, isLight = true)

    return ColorScheme(
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        primaryContainer = Color(primaryContainer),
        onPrimaryContainer = Color(onPrimaryContainer),
        inversePrimary = Color(inversePrimary),
        secondary = colors.secondary,
        onSecondary = colors.onSecondary,
        secondaryContainer = Color(secondaryContainer),
        onSecondaryContainer = Color(onSecondaryContainer),
        tertiary = Color(tertiarySeed),
        onTertiary = Color(if (isLight) ArgBWhite else ArgBBlack),
        tertiaryContainer = Color(tertiaryContainer),
        onTertiaryContainer = Color(onTertiaryContainer),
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
        primaryFixed = Color(primaryFixed),
        primaryFixedDim = Color(variantArgb(primaryFixed, isLight = true)),
        onPrimaryFixed = Color(ArgBWhite),
        onPrimaryFixedVariant = Color(ArgBWhite),
        secondaryFixed = Color(secondaryFixed),
        secondaryFixedDim = Color(variantArgb(secondaryFixed, isLight = true)),
        onSecondaryFixed = Color(ArgBWhite),
        onSecondaryFixedVariant = Color(ArgBWhite),
        tertiaryFixed = Color(tertiaryFixed),
        tertiaryFixedDim = Color(variantArgb(tertiaryFixed, isLight = true)),
        onTertiaryFixed = Color(ArgBWhite),
        onTertiaryFixedVariant = Color(ArgBWhite),
    )
}

/**
 * Normalizes a seed into an MD2 accent that reads on the MD2 surface and keeps its chosen
 * on-color at >= 4.5:1 contrast. Light mode picks the lightest tone that still passes white
 * text (so pastel seeds become rich 600/700-style primaries); dark mode picks the darkest
 * tone that reads on #121212 and keeps black text readable (MD2 dark primary).
 */
private fun md2Accent(seedArgb: Int, isLight: Boolean): Int {
    val seed = argbToHsl(seedArgb)
    val saturation = if (seed.s < 0.10f) {
        seed.s
    } else {
        seed.s.coerceIn(0.40f, 0.90f)
    }
    return if (isLight) {
        var lo = 0.12f
        var hi = 0.74f
        var best = lo
        repeat(28) {
            val mid = (lo + hi) / 2f
            if (contrastArgb(hslToArgb(seed.h, saturation, mid), ArgBWhite) >= 4.6) {
                best = mid
                lo = mid
            } else {
                hi = mid
            }
        }
        hslToArgb(seed.h, saturation, best)
    } else {
        var lo = 0.28f
        var hi = 0.95f
        var best = hi
        repeat(28) {
            val mid = (lo + hi) / 2f
            val candidate = hslToArgb(seed.h, saturation, mid)
            if (
                contrastArgb(candidate, Md2DarkSurface) >= 4.5 &&
                contrastArgb(candidate, ArgBBlack) >= 4.5
            ) {
                best = mid
                hi = mid
            } else {
                lo = mid
            }
        }
        hslToArgb(seed.h, saturation, best)
    }
}

/** Secondary/tertiary accent derived from the primary hue when no explicit seed exists. */
private fun derivedAccentArgb(primary: Hsl, shift: Float): Int {
    val hue = (primary.h + shift) % 360f
    val saturation = if (primary.s < 0.12f) {
        0.55f
    } else {
        (primary.s * 0.95f).coerceIn(0.45f, 0.90f)
    }
    return hslToArgb(hue, saturation, 0.5f)
}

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
