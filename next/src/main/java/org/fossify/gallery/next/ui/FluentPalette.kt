package org.fossify.gallery.next.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import com.materialkolor.ktx.from
import com.materialkolor.palettes.TonalPalette
import com.microsoft.fluentui.theme.token.AliasTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandBackgroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.ErrorAndStatusColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralBackgroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralStrokeColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.TypographyTokens
import com.microsoft.fluentui.theme.token.FluentColor
import com.microsoft.fluentui.theme.token.TokenSet
import org.fossify.gallery.next.ui.settings.FluentThemeColorUtils

/**
 * Fluent UI v2 color system for the third skin (`ThemeStyle.Fluent`).
 *
 * Fluent is a single-brand-hue system: brand backgrounds/foregrounds/strokes are all derived
 * from a 16-step `brandColor` ramp (Color10 darkest … Color160 lightest), neutrals are the
 * fixed Fluent grey scale, and status colors come from Fluent's shared red/green/yellow sets.
 * [GalleryAliasTokens] replaces only `brandColor` with a ramp generated from the chosen seed;
 * every brand-derived token follows automatically. The Material 3 [ColorScheme] is then
 * bridged from the evaluated Fluent tokens so existing pages that read
 * `MaterialTheme.colorScheme` follow Fluent colors without any per-page branching.
 */
internal data class FluentThemePalette(
    val aliasTokens: AliasTokens,
    /** M3 role bridge over the Fluent tokens (what pages read via MaterialTheme.colorScheme). */
    val scheme: ColorScheme,
    /** Fluent semantic roles for self-drawn chrome (top/bottom bars, sheets, chips, viewer). */
    val roles: FluentRoles,
    val typography: Typography,
)

/** Fluent semantic roles. Mirrors [M2Roles] so wrappers and viewers read one role set per skin. */
internal data class FluentRoles(
    val topBar: Color,
    val onTopBar: Color,
    val onTopBarSecondary: Color,
    val statusBar: Color,
    /** Settings page backdrop: CanvasBackground, one step below the white/raised cards. */
    val settingsPage: Color,
    val settingsTopBar: Color,
    val settingsStatusBar: Color,
    /** Secondary ink for descriptions, navigation chevrons and list summaries. */
    val textSecondary: Color,
    /** Disabled ink from Fluent's ForegroundDisable1 token (never an alpha wash). */
    val textDisabled: Color,
    /** Destructive ink from Fluent's DangerForeground1 token. */
    val dangerText: Color,
    val bottomBar: Color,
    val onBottomBar: Color,
    val onBottomBarSelected: Color,
    val indicator: Color,
    val sheet: Color,
    /** 40% black scrim (Fluent background overlay). */
    val scrim: Color,
    val card: Color,
    /** Fluent Stroke2 hairline for card and tile outlines on the Canvas page backdrop. */
    val cardStroke: Color,
    val divider: Color,
    val accentFill: Color,
    val onAccentFill: Color,
    val accentText: Color,
    val selectedBg: Color,
    val onSelectedBg: Color,
    val chip: Color,
    val onChip: Color,
    val progressColor: Color,
    /** Viewer matte when it follows the theme: page background. */
    val viewerStage: Color,
    /** Viewer matte when the user picks the dark browsing background, in both themes. */
    val viewerStageDark: Color,
    /** Viewer chrome bar surface. */
    val viewerChrome: Color,
)

internal const val FLUENT_RAMP_SIZE = 16
private const val FluentLightAnchorTone = 44
private const val FluentViewerStageDarkArgb = 0xFF141414.toInt()
private const val FluentScrimArgb = 0x66000000.toInt()

/**
 * 16-step Fluent brand ramp (Color10 … Color160) generated from [seedArgb] with the project's
 * materialKolor HCT palette. Tone of Color80 is anchored so white body text on the light-mode
 * brand fill stays at WCAG AA (>= 4.5:1); if gamut clipping ever makes it fall short the whole
 * ramp shifts darker, keeping the 70/60/… steps darker and 90/100/… lighter than Color80.
 * Dark mode uses Color100 as the brand fill, which stays light enough for dark labels.
 */
internal fun buildFluentBrandRamp(seedArgb: Int): List<Color> {
    val palette = TonalPalette.from(Color(seedArgb))
    var anchor = FluentLightAnchorTone
    while (anchor > 20 && contrastArgb(0xFFFFFFFF.toInt(), palette.tone(anchor)) < 4.5) {
        anchor--
    }
    val offsets = intArrayOf(-38, -31, -24, -18, -12, -7, -3, 0, 10, 19, 26, 32, 37, 42, 46, 50)
    val tones = IntArray(FLUENT_RAMP_SIZE)
    var previous = -1
    offsets.forEachIndexed { index, offset ->
        val tone = (anchor + offset).coerceIn(4, 99).coerceAtLeast(previous + 1)
        tones[index] = tone
        previous = tone
    }
    return tones.map { Color(palette.tone(it)) }
}

/** Fluent [AliasTokens] whose brand ramp comes from the selected color; everything else is default. */
internal class GalleryAliasTokens(val ramp: List<Color>) : AliasTokens() {
    override val brandColor: TokenSet<BrandColorTokens, Color> = TokenSet { token ->
        ramp[token.ordinal]
    }
}

/** Fluent type scale mapped onto the M3 `Typography` role names pages already read. */
internal fun buildFluentTypography(aliasTokens: AliasTokens = AliasTokens()): Typography {
    val t = aliasTokens.typography
    val display = t[TypographyTokens.Display]
    val largeTitle = t[TypographyTokens.LargeTitle]
    val title1 = t[TypographyTokens.Title1]
    val title2 = t[TypographyTokens.Title2]
    val title3 = t[TypographyTokens.Title3]
    val body1Strong = t[TypographyTokens.Body1Strong]
    val body1 = t[TypographyTokens.Body1]
    val body2Strong = t[TypographyTokens.Body2Strong]
    val body2 = t[TypographyTokens.Body2]
    val caption1Strong = t[TypographyTokens.Caption1Strong]
    val caption1 = t[TypographyTokens.Caption1]
    val caption2 = t[TypographyTokens.Caption2]
    return Typography(
        displayLarge = display,
        displayMedium = largeTitle,
        displaySmall = title1,
        headlineLarge = title1,
        headlineMedium = title2,
        headlineSmall = title3,
        titleLarge = title3,
        titleMedium = body1Strong,
        titleSmall = body2Strong,
        bodyLarge = body1,
        bodyMedium = body2,
        bodySmall = caption1,
        labelLarge = body2Strong,
        labelMedium = caption1Strong,
        labelSmall = caption2,
    )
}

internal fun buildFluentThemePaletteForSource(
    source: String,
    customAccentArgb: Int?,
    darkTheme: Boolean,
): FluentThemePalette = buildFluentThemePalette(
    seedArgb = FluentThemeColorUtils.seedArgbFor(source, customAccentArgb),
    isLight = !darkTheme,
)

internal fun buildFluentThemePalette(seedArgb: Int, isLight: Boolean): FluentThemePalette =
    buildFluentThemePalette(GalleryAliasTokens(buildFluentBrandRamp(seedArgb)), isLight)

internal fun buildFluentThemePalette(
    aliasTokens: AliasTokens,
    isLight: Boolean,
): FluentThemePalette {
    fun FluentColor.pick(): Color = if (isLight) light else dark

    val neutralBackground = aliasTokens.neutralBackgroundColor
    val neutralForeground = aliasTokens.neutralForegroundColor
    val neutralStroke = aliasTokens.neutralStrokeColor
    val brandBackground = aliasTokens.brandBackgroundColor
    val brandForeground = aliasTokens.brandForegroundColor
    val errorAndStatus = aliasTokens.errorAndStatusColor

    val background1 = neutralBackground[NeutralBackgroundColorTokens.Background1].pick()
    val background2 = neutralBackground[NeutralBackgroundColorTokens.Background2].pick()
    val background3 = neutralBackground[NeutralBackgroundColorTokens.Background3].pick()
    val background4 = neutralBackground[NeutralBackgroundColorTokens.Background4].pick()
    val background5 = neutralBackground[NeutralBackgroundColorTokens.Background5].pick()
    val backgroundSelected = neutralBackground[NeutralBackgroundColorTokens.Background1Selected].pick()
    val canvasBackground = neutralBackground[NeutralBackgroundColorTokens.CanvasBackground].pick()
    val invertedBackground = neutralBackground[NeutralBackgroundColorTokens.BackgroundInverted].pick()

    val foreground1 = neutralForeground[NeutralForegroundColorTokens.Foreground1].pick()
    val foreground2 = neutralForeground[NeutralForegroundColorTokens.Foreground2].pick()
    val foregroundDisabled = neutralForeground[NeutralForegroundColorTokens.ForegroundDisable1].pick()
    val foregroundOnColor = neutralForeground[NeutralForegroundColorTokens.ForegroundOnColor].pick()

    val strokeAccessible = neutralStroke[NeutralStrokeColorTokens.StrokeAccessible].pick()
    val stroke2 = neutralStroke[NeutralStrokeColorTokens.Stroke2].pick()

    val brandFill = brandBackground[BrandBackgroundColorTokens.BrandBackground1].pick()
    val brandTint = brandBackground[BrandBackgroundColorTokens.BrandBackgroundTint].pick()
    val brandInk = brandForeground[BrandForegroundColorTokens.BrandForeground1].pick()
    val ramp = BrandColorTokens.entries.map { aliasTokens.brandColor[it] }

    val dangerContainer = errorAndStatus[ErrorAndStatusColorTokens.DangerBackground1].pick()
    val dangerInk = errorAndStatus[ErrorAndStatusColorTokens.DangerForeground1].pick()

    val roles = FluentRoles(
        topBar = background1,
        onTopBar = foreground1,
        onTopBarSecondary = foreground2,
        statusBar = background1,
        // Settings sits on the Canvas backdrop (light #F5F5F5 / dark #141414) so the
        // Background2 cards read as white/raised surfaces without relying on heavy borders.
        settingsPage = canvasBackground,
        settingsTopBar = canvasBackground,
        settingsStatusBar = canvasBackground,
        textSecondary = foreground2,
        textDisabled = foregroundDisabled,
        dangerText = dangerInk,
        bottomBar = background1,
        onBottomBar = foreground1,
        onBottomBarSelected = brandInk,
        indicator = brandFill,
        sheet = background2,
        scrim = Color(FluentScrimArgb),
        card = background2,
        cardStroke = stroke2,
        divider = stroke2,
        accentFill = brandFill,
        onAccentFill = foregroundOnColor,
        accentText = brandInk,
        selectedBg = backgroundSelected,
        onSelectedBg = foreground1,
        chip = backgroundSelected,
        onChip = foreground2,
        progressColor = brandInk,
        viewerStage = background1,
        viewerStageDark = Color(FluentViewerStageDarkArgb),
        viewerChrome = background1,
    )

    val inversePrimary = if (isLight) ramp[9] else ramp[7]
    val inverseOnSurface = if (isLight) Color.White else Color.Black
    val fixedAccent = ramp[7]
    val fixedAccentDim = ramp[6]
    val onFixedAccent = Color.White
    val fixedNeutral = backgroundSelected
    val fixedNeutralDim = background4
    val onFixedNeutral = foreground1

    val scheme = ColorScheme(
        primary = brandFill,
        onPrimary = foregroundOnColor,
        primaryContainer = brandTint,
        onPrimaryContainer = foreground1,
        inversePrimary = inversePrimary,
        secondary = brandInk,
        onSecondary = foregroundOnColor,
        // No second hue in Fluent: selection surfaces use the neutral selected background.
        secondaryContainer = backgroundSelected,
        onSecondaryContainer = foreground1,
        tertiary = brandInk,
        onTertiary = foregroundOnColor,
        tertiaryContainer = backgroundSelected,
        onTertiaryContainer = foreground1,
        background = background1,
        onBackground = foreground1,
        surface = background1,
        onSurface = foreground1,
        surfaceVariant = background4,
        onSurfaceVariant = foreground2,
        surfaceTint = Color.Transparent,
        inverseSurface = invertedBackground,
        inverseOnSurface = inverseOnSurface,
        error = dangerInk,
        onError = foregroundOnColor,
        errorContainer = dangerContainer,
        onErrorContainer = dangerInk,
        outline = strokeAccessible,
        outlineVariant = stroke2,
        scrim = Color(0xFF000000),
        surfaceBright = if (isLight) background1 else background4,
        surfaceDim = if (isLight) canvasBackground else background1,
        surfaceContainerLowest = background1,
        surfaceContainerLow = background2,
        surfaceContainer = background3,
        surfaceContainerHigh = background4,
        surfaceContainerHighest = background5,
        primaryFixed = fixedAccent,
        primaryFixedDim = fixedAccentDim,
        onPrimaryFixed = onFixedAccent,
        onPrimaryFixedVariant = onFixedAccent,
        secondaryFixed = fixedNeutral,
        secondaryFixedDim = fixedNeutralDim,
        onSecondaryFixed = onFixedNeutral,
        onSecondaryFixedVariant = onFixedNeutral,
        tertiaryFixed = fixedNeutral,
        tertiaryFixedDim = fixedNeutralDim,
        onTertiaryFixed = onFixedNeutral,
        onTertiaryFixedVariant = onFixedNeutral,
    )

    return FluentThemePalette(
        aliasTokens = aliasTokens,
        scheme = scheme,
        roles = roles,
        typography = buildFluentTypography(aliasTokens),
    )
}
