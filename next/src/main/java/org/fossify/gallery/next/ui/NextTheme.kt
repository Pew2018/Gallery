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
import org.fossify.gallery.next.ui.settings.AppTypographyM2
import org.fossify.gallery.next.ui.settings.LocalDarkTheme
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeColorUtils
import org.fossify.gallery.next.ui.settings.ThemeManager
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.fossify.gallery.next.ui.settings.resolveDarkTheme
import org.fossify.gallery.next.userdata.THEME_STYLE_M2

/**
 * The app palette for this theme mode. Exposed on its own because the media viewer
 * needs the dark variant of the *same* palette when the user picks a dark browsing
 * matte on a light theme (D049).
 */
@Composable
fun rememberAppColorScheme(darkTheme: Boolean = resolveDarkTheme()): ColorScheme {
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
    val colorScheme = rememberAppColorScheme(darkTheme)
    val themeStyleCode by ThemeManager.themeStyle.collectAsState()
    val themeStyle = if (themeStyleCode == THEME_STYLE_M2) {
        ThemeStyle.Material2
    } else {
        ThemeStyle.Material3Expressive
    }
    val view = LocalView.current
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
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            // Pinned rather than inherited: the theme's default scheme is the
            // expressive one, but a silent upstream default change would move
            // every spring in the app. D040.
            motionScheme = MotionScheme.expressive(),
            typography = if (themeStyle == ThemeStyle.Material2) AppTypographyM2 else AppTypography,
        ) {
            // Pages paint a surface without a Surface composable, so text and
            // icons would otherwise stay the default black in dark mode.
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onSurface,
                LocalThemeStyle provides themeStyle,
            ) {
                // M3E is the untouched default path. Material 2 only nests its own theme
                // inside this one, so the M3 color scheme and motion scheme stay shared.
                if (themeStyle == ThemeStyle.Material2) {
                    Material2Theme(darkTheme) { content() }
                } else {
                    content()
                }
            }
        }
    }
}
