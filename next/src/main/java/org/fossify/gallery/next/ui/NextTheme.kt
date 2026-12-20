package org.fossify.gallery.next.ui

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import org.fossify.gallery.next.ui.settings.AppTypography
import org.fossify.gallery.next.ui.settings.AppTypographyFluent
import org.fossify.gallery.next.ui.settings.AppTypographyM2
import org.fossify.gallery.next.ui.settings.LocalDarkTheme
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeColorUtils
import org.fossify.gallery.next.ui.settings.ThemeManager
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.fossify.gallery.next.ui.settings.resolveDarkTheme
import org.fossify.gallery.next.userdata.THEME_STYLE_FLUENT
import org.fossify.gallery.next.userdata.THEME_STYLE_M2

/**
 * The app palette for this theme mode. Exposed on its own because the media viewer
 * needs the dark variant of the *same* palette when the user picks a dark browsing
 * matte on a light theme (D049).
 */
/**
 * MD2 palette for the current color source and light/dark mode. Kept separate from the M3E
 * generator: Material 2 uses its own primary/accent + neutral-surface system for every
 * preset, custom accent and wallpaper-derived system theme.
 */
@Composable
internal fun rememberM2ThemePalette(darkTheme: Boolean): M2ThemePalette {
    val colorSource by ThemeManager.m2ColorSource.collectAsState()
    val customAccentHex by ThemeManager.m2CustomAccentHex.collectAsState()
    val context = LocalContext.current
    val customAccentArgb = ThemeColorUtils.parseAccentHex(customAccentHex)
    val dynamicSeeds = remember(colorSource, darkTheme) {
        if (colorSource == ThemeManager.COLOR_SOURCE_MONET) dynamicM2Seeds(context, darkTheme) else null
    }
    val seeds = remember(colorSource, customAccentArgb, dynamicSeeds) {
        m2SeedSetFor(colorSource, customAccentArgb, dynamicSeeds)
    }
    return remember(seeds, darkTheme) {
        buildM2ThemePalette(seeds, isLight = !darkTheme)
    }
}

/** In-picker preview of the MD2 palette for a specific source (does not change settings). */
@Composable
internal fun rememberM2PreviewPalette(
    source: String,
    customAccentArgb: Int?,
    darkTheme: Boolean,
): M2ThemePalette {
    val context = LocalContext.current
    val dynamicSeeds = remember(source, darkTheme) {
        if (source == ThemeManager.COLOR_SOURCE_MONET) dynamicM2Seeds(context, darkTheme) else null
    }
    val seeds = remember(source, customAccentArgb, dynamicSeeds) {
        m2SeedSetFor(source, customAccentArgb, dynamicSeeds)
    }
    return remember(seeds, darkTheme) {
        buildM2ThemePalette(seeds, isLight = !darkTheme)
    }
}

@Composable
fun rememberAppColorScheme(darkTheme: Boolean = resolveDarkTheme()): ColorScheme {
    val themeStyleCode by ThemeManager.themeStyle.collectAsState()
    if (themeStyleCode == THEME_STYLE_M2) {
        return rememberM2ThemePalette(darkTheme).scheme
    }
    if (themeStyleCode == THEME_STYLE_FLUENT) {
        return rememberFluentThemePalette(darkTheme).scheme
    }
    val colorSource by ThemeManager.colorSource.collectAsState()
    val customAccentHex by ThemeManager.customAccentHex.collectAsState()
    val paletteStyleId by ThemeManager.paletteStyleId.collectAsState()
    val context = LocalContext.current
    val customAccentArgb = ThemeColorUtils.parseAccentHex(customAccentHex)
    return if (
        colorSource == ThemeManager.COLOR_SOURCE_MONET &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        remember(colorSource, customAccentArgb, paletteStyleId, darkTheme) {
            ThemeColorUtils.generateColorScheme(
                source = colorSource,
                isDark = darkTheme,
                style = ThemeColorUtils.paletteStyleFor(paletteStyleId),
                customAccentArgb = customAccentArgb,
            )
        }
    }
}

@Composable
fun NextTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit,
) {
    val themeStyleCode by ThemeManager.themeStyle.collectAsState()
    val themeStyle = when (themeStyleCode) {
        THEME_STYLE_M2 -> ThemeStyle.Material2
        THEME_STYLE_FLUENT -> ThemeStyle.Fluent
        else -> ThemeStyle.Material3Expressive
    }
    val m2Palette = if (themeStyle == ThemeStyle.Material2) {
        rememberM2ThemePalette(darkTheme)
    } else {
        null
    }
    val fluentPalette = if (themeStyle == ThemeStyle.Fluent) {
        rememberFluentThemePalette(darkTheme)
    } else {
        null
    }
    val colorScheme = fluentPalette?.scheme ?: m2Palette?.scheme ?: rememberAppColorScheme(darkTheme)
    val view = LocalView.current
    // Single owner of system-bar icon appearance for the activity window. The viewer and
    // Compose dialogs publish a backdrop override through this state instead of writing
    // window flags themselves, so a recomposition can never clobber the viewer's matte.
    val systemBars = remember { SystemBarAppearanceState() }
    val backdropDark = systemBars.backdropDark
    // M2 top bars are neutral surface with no seed coloring; Fluent bars are Background1.
    // Both pick status-bar icon brightness from their status-bar role.
    val themedStatusArgb = (m2Palette?.roles?.statusBar ?: fluentPalette?.roles?.statusBar)?.toArgb()
    val themeLightStatusBars = if (themedStatusArgb != null) {
        contrastArgb(0xFF212121.toInt(), themedStatusArgb) >
            contrastArgb(0xFFFFFFFF.toInt(), themedStatusArgb)
    } else {
        !darkTheme
    }
    val lightStatusBars = backdropDark?.let { !it } ?: themeLightStatusBars
    val lightNavBars = backdropDark?.let { !it } ?: !darkTheme
    if (!view.isInEditMode) {
        // The window background comes from a resource that follows the *system*
        // night mode, while the theme can be forced dark in-app. Painting it with
        // the resolved surface keeps a cold start or an activity transition from
        // flashing white behind a dark UI.
        val windowBackground = remember(colorScheme.surface) {
            ColorDrawable(colorScheme.surface.toArgb())
        }
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            activity.window.setBackgroundDrawable(windowBackground)
            WindowCompat.getInsetsController(activity.window, view).apply {
                isAppearanceLightStatusBars = lightStatusBars
                isAppearanceLightNavigationBars = lightNavBars
            }
        }
    }
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalSystemBarAppearance provides systemBars,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            // Pinned rather than inherited: the theme's default scheme is the
            // expressive one, but a silent upstream default change would move
            // every spring in the app. D040. M2 swaps in the MD2 duration/easing
            // scheme; the M3E default stays expressive.
            motionScheme = if (themeStyle == ThemeStyle.Material2) {
                Material2MotionScheme
            } else {
                MotionScheme.expressive()
            },
            typography = when (themeStyle) {
                ThemeStyle.Material2 -> AppTypographyM2
                ThemeStyle.Fluent -> AppTypographyFluent
                ThemeStyle.Material3Expressive -> AppTypography
            },
        ) {
            // Pages paint a surface without a Surface composable, so text and
            // icons would otherwise stay the default black in dark mode.
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onSurface,
                LocalThemeStyle provides themeStyle,
            ) {
                // M3E is the untouched default path. M2 and Fluent each nest their own theme
                // inside this one; only they swap the palette (and M2 the motion scheme).
                when {
                    themeStyle == ThemeStyle.Material2 && m2Palette != null ->
                        Material2Theme(m2Palette.colors, m2Palette.roles) { content() }
                    themeStyle == ThemeStyle.Fluent && fluentPalette != null ->
                        FluentThemeHost(fluentPalette, darkTheme) { content() }
                    else -> content()
                }
            }
        }
    }
}
