package org.fossify.gallery.next.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import org.fossify.gallery.next.ui.settings.LocalDarkTheme
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.fossify.gallery.next.userdata.MediaBackgroundMode
import org.fossify.gallery.next.userdata.backdropIsDark

/**
 * What the viewer paints behind media: the matte colour, whether it reads as dark,
 * and — when the matte is dark but the app theme is not — a dark scheme for the
 * chrome, so icons, text and the transport strip keep their contrast without
 * sprinkling conditionals through every bar.
 */
data class MediaBackdrop(
    val color: Color,
    val isDark: Boolean,
    val chromeScheme: ColorScheme?,
)

@Composable
fun rememberMediaBackdrop(mode: MediaBackgroundMode): MediaBackdrop {
    val scheme = MaterialTheme.colorScheme
    val themeIsDark = LocalDarkTheme.current
    val style = LocalThemeStyle.current
    val material2 = style == ThemeStyle.Material2
    val fluent = style == ThemeStyle.Fluent
    val m2Roles = LocalM2Roles.current
    val fluentRoles = LocalFluentRoles.current
    val isDark = backdropIsDark(mode, themeIsDark)
    val color = when (mode) {
        MediaBackgroundMode.FollowTheme -> when {
            material2 -> m2Roles.viewerStage
            fluent -> fluentRoles.viewerStage
            else -> scheme.surface
        }
        // The darkest stage that still belongs to the palette. M2 and Fluent use their
        // own matte roles instead of the M3 bridge containers; M3E keeps the lowest dark
        // container in dark mode and the inverse (dark) surface in light mode.
        MediaBackgroundMode.Dark -> when {
            material2 -> m2Roles.viewerStageDark
            fluent -> fluentRoles.viewerStageDark
            themeIsDark -> scheme.surfaceContainerLowest
            else -> scheme.inverseSurface
        }
        MediaBackgroundMode.Black -> Color.Black
    }
    val chromeScheme = if (isDark && !themeIsDark) {
        rememberAppColorScheme(darkTheme = true)
    } else {
        null
    }
    return MediaBackdrop(color = color, isDark = isDark, chromeScheme = chromeScheme)
}
