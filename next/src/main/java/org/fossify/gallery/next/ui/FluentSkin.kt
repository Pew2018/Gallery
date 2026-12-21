package org.fossify.gallery.next.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.microsoft.fluentui.theme.FluentTheme
import com.microsoft.fluentui.theme.ThemeMode
import org.fossify.gallery.next.ui.settings.FluentThemeColorUtils
import org.fossify.gallery.next.ui.settings.ThemeColorUtils
import org.fossify.gallery.next.ui.settings.ThemeManager

/**
 * Fluent skin host. Opt-in: when `LocalThemeStyle` is the default M3E or M2, nothing here is
 * composed. [NextTheme] keeps `MaterialExpressiveTheme` as the root so pages keep reading
 * `MaterialTheme.colorScheme`, and nests [FluentTheme] inside it with the explicitly built
 * palette (never the library's global `FluentTheme` ViewModel state).
 */
internal val LocalFluentRoles = staticCompositionLocalOf {
    buildFluentThemePalette(FluentThemeColorUtils.defaultPreset().seedArgb, isLight = true).roles
}

/** Foreground role for icons/actions placed inside a Fluent top bar; null outside one. */
internal val LocalFluentTopBarContentColor = staticCompositionLocalOf<Color?> { null }

/** Fluent measurements shared by wrappers and tests. */
internal object FluentTokens {
    /** Fluent medium corner radius (buttons, inputs, checkboxes). */
    val Corner = 4.dp
    /** Fluent large corner radius (cards, sheets, icon tiles); one shape family for settings. */
    val CardCorner = 8.dp
    /** Minimum accessible touch target. */
    val TouchTarget = 48.dp
    /** Compact icon action box used in dense top bars. */
    val IconActionCompact = 40.dp
    /** Fluent medium button fixed height (ButtonTokens.fixedHeight(Medium)). */
    val ButtonHeight = 36.dp
    /** Fluent chip minimum height and corner radius (CornerRadius80 = 8dp). */
    val ChipHeight = 32.dp
    val ChipCorner = 8.dp
    /** From this system font scale (FontTier.Comfortable) Fluent AppBar uses shorter type. */
    const val LargeFontScale = 1.3f
    /** Above this tier (FontTier.Large) a two-line AppBar title band would clip. */
    const val StackedFontScale = 1.5f
    /** Emphasized-disabled content alpha used where no Fluent disabled token applies. */
    const val DisabledEmphasis = 0.38f
    /** Opacity of Fluent's soft ambient/spot shadows (keeps elevation from reading as a hard black rim). */
    const val SoftShadowAlpha = 0.14f
    /** Settings icon tile (rounded square, CardCorner) and glyph sizes. */
    val IconWell = 36.dp
    val IconWellCorner = 8.dp
    val SettingsIconSize = 20.dp
    /** Checkbox/radio visual size and the 40dp row slot that centers them. */
    val ChoiceSize = 20.dp
    val ChoiceSlot = 40.dp
    /** Minimum settings row height: single-line rows and two-line rows with a description. */
    val SettingsRowMinHeight = 56.dp
    val SettingsRowDualMinHeight = 68.dp
    /** Settings row inner padding (16/12) and card outer rhythm. */
    val SettingsRowPaddingVertical = 12.dp
    val SettingsCardMarginVertical = 8.dp
    /** Section header (outside the card on Fluent) breathing room. */
    val SectionTopSpacing = 20.dp
    val SectionHeaderBottom = 8.dp
    /** Settings radio row and dialog option minimum heights. */
    val RadioRowMinHeight = 56.dp
    val DialogOptionMinHeight = 52.dp
    /** Height of a settings row: two-line rows get more vertical air than single-line rows. */
    fun settingsRowMinHeight(hasDescription: Boolean): Dp =
        if (hasDescription) SettingsRowDualMinHeight else SettingsRowMinHeight
    /** Fluent menu glyph and check sizes. */
    val MenuIconSize = 20.dp
    /** Fluent dialog metrics (DialogTokens CornerRadius120 = 8dp, padding 24dp). */
    val DialogPadding = 24.dp
    val DialogSpacing = 16.dp
    val DialogMinWidth = 280.dp
    val DialogMaxWidth = 560.dp
    /** Fluent Snackbar neutral corner radius (8dp) and horizontal margin. */
    val SnackbarCorner = 8.dp
    val SnackbarMargin = 12.dp
    /** Fluent top bar content band height and bottom-sheet top corners/handle. */
    val TopBarHeight = 56.dp
    /** Start inset of the Fluent AppBar title from the screen edge (default token is 8–12dp). */
    val TopBarTextStart = 16.dp
    /** Floating capsule shadow elevation. */
    val FloatingBarElevation = 6.dp
    val SheetCorner = 8.dp
    val SheetHandleWidth = 32.dp
    val SheetHandleHeight = 4.dp
}

/** Active Fluent palette for the current skin color, custom HEX and light/dark mode. */
@Composable
internal fun rememberFluentThemePalette(darkTheme: Boolean): FluentThemePalette {
    val colorSource by ThemeManager.fluentColorSource.collectAsState()
    val customAccentHex by ThemeManager.fluentCustomAccentHex.collectAsState()
    val customAccentArgb = ThemeColorUtils.parseAccentHex(customAccentHex)
    return remember(colorSource, customAccentArgb, darkTheme) {
        buildFluentThemePaletteForSource(colorSource, customAccentArgb, darkTheme)
    }
}

/** In-picker preview of a Fluent palette for a specific source (does not change settings). */
@Composable
internal fun rememberFluentPreviewPalette(
    source: String,
    customAccentArgb: Int?,
    darkTheme: Boolean,
): FluentThemePalette = remember(source, customAccentArgb, darkTheme) {
    buildFluentThemePaletteForSource(source, customAccentArgb, darkTheme)
}

@Composable
internal fun FluentThemeHost(
    palette: FluentThemePalette,
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalFluentRoles provides palette.roles) {
        FluentTheme(
            aliasTokens = palette.aliasTokens,
            themeMode = if (darkTheme) ThemeMode.Dark else ThemeMode.Light,
        ) {
            content()
        }
    }
}
