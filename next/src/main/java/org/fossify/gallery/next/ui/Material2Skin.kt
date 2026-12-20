@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package org.fossify.gallery.next.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ElevationOverlay
import androidx.compose.material.LocalElevationOverlay
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fossify.gallery.next.ui.settings.AppTypographyM2
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.Colors as M2Colors
import androidx.compose.material.LocalContentAlpha as M2LocalContentAlpha
import androidx.compose.material.LocalContentColor as M2LocalContentColor
import androidx.compose.material.LocalTextStyle as M2LocalTextStyle
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Shapes as M2Shapes
import androidx.compose.material.Typography as M2Typography
import androidx.compose.material3.LocalTextStyle as M3LocalTextStyle

/**
 * Material 2 skin. Everything here is opt-in: when `LocalThemeStyle` is the default
 * [ThemeStyle.Material3Expressive], [NextTheme] keeps its original path and only these
 * helpers' `else` branches (which reproduce the M3E values) are reachable.
 *
 * The root stays `MaterialExpressiveTheme` so every page's `MaterialTheme.colorScheme`,
 * shapes and `MotionScheme` are untouched. M2 components read `androidx.compose.material`
 * theme locals, so [Material2Theme] nests an M2 theme inside the M3E root and maps the
 * current M3 palette into M2 `Colors`; no second palette system exists.
 */
internal val LocalM2Roles = staticCompositionLocalOf {
    buildM2ThemePalette(m2SeedSetFor(org.fossify.gallery.next.ui.settings.M2ThemeColorUtils.DEFAULT_SOURCE), isLight = true).roles
}

/**
 * Non-null while composing the slots of an M2 top bar (title, navigation icon, actions).
 * Icon/text buttons read it to switch from surface ink to the top-bar foreground color.
 */
internal val LocalM2TopBarContentColor = staticCompositionLocalOf<Color?> { null }

/**
 * Material 2 colors are already final: dark surfaces are #121212 and elevation is expressed by
 * explicit role tokens, never by Material 2's white elevation overlay. The library's default
 * overlay lightened a 4dp top bar to #282828 while the status bar stayed #121212, a 16dp sheet
 * to #353535 and a 24dp dialog to #393939 — gray, washed-out dark surfaces. Keep every M2
 * surface at the palette color it asked for.
 */
private object M2FlatElevationOverlay : ElevationOverlay {
    @Composable
    override fun apply(color: Color, elevation: Dp): Color = color
}

@Composable
internal fun Material2Theme(
    m2Colors: M2Colors,
    m2Roles: M2Roles,
    content: @Composable () -> Unit,
) {
    val m2Typography = remember { m2Typography() }
    M2MaterialTheme(
        colors = m2Colors,
        typography = m2Typography,
        shapes = M2Shapes(),
    ) {
        CompositionLocalProvider(
            LocalElevationOverlay provides M2FlatElevationOverlay,
            // M2 components apply LocalContentAlpha themselves; M3 text/icons only read
            // LocalContentColor, so give them the MD2 high-emphasis ink (87%) instead of
            // pure white/black, which looked brighter and mismatched beside M2 text.
            LocalContentColor provides m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
            M2LocalContentColor provides m2Colors.onSurface,
            LocalM2Roles provides m2Roles,
        ) {
            content()
        }
    }
}

/** Shared Material 2 measurements so wrappers and tests read one set of values. */
internal object M2Tokens {
    const val EmphasisHigh = 0.87f
    const val EmphasisMedium = 0.60f
    const val EmphasisDisabled = 0.38f

    val Corner = 4.dp
    val TopBarHeight = 56.dp
    val TouchTarget = 48.dp
    val MenuItemHeight = 48.dp
    val MenuMinWidth = 112.dp
    val MenuMaxWidth = 280.dp
    val MenuVerticalPadding = 8.dp
    val MenuHorizontalPadding = 16.dp
    val MenuElevation = 8.dp
    val TopBarElevation = 4.dp
    val SheetHeaderHeight = 56.dp
    val SheetPadding = 16.dp
    val ButtonHeight = 36.dp
    val ChipHeight = 32.dp
    val TabHeight = 48.dp
    // Classic MD2 dialog metrics (reused from TiebaLite's Compose Dialog wrapper).
    val DialogMaxWidth = 310.dp
    val DialogPadding = 24.dp
    val DialogSpacing = 16.dp
    val DialogButtonCorner = 2.dp
    val DialogButtonHorizontalPadding = 12.dp
    val DialogButtonVerticalPadding = 4.dp
    // TiebaLite settings dimensions (PrefsListItem / GroupHeader / classic switch).
    val SettingsRowHeight = 56.dp
    val SettingsDualRowHeight = 72.dp
    val SettingsIconSlot = 56.dp
    val SettingsIconSize = 36.dp
    const val DividerAlpha = 0.12f
    const val ScrimAlpha = 0.32f
}

/** M2 button text style; Latin label tracking is 1.25sp per MD2 (CJK uses 0.4sp). */
internal val Material2ButtonTextStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 16.sp,
    letterSpacing = 1.25.sp,
)

/** Menu label: MD2 menus use 14sp Medium at high emphasis rather than M2's 16sp subtitle1. */
internal val M2MenuTextStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

internal val M2SheetTitleStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.15.sp,
)

internal val M2SheetBodyStyle = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.5.sp,
)

/** Material 2 tooltip label: 12sp regular, no tracking, on the dark/light tooltip surface. */
internal val M2TooltipTextStyle = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.4.sp,
)

internal val M2TabTextStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

private val CjkLanguages = setOf("zh", "ja", "ko")

/** MD2 buttons track Latin labels 1.25sp; CJK labels read loose at that tracking. */
@Composable
internal fun m2ButtonTextStyle(): TextStyle {
    val language = LocalConfiguration.current.locales[0].language
    val spacing = if (language in CjkLanguages) 0.4f else 1.25f
    return remember(spacing) { Material2ButtonTextStyle.copy(letterSpacing = spacing.sp) }
}

/**
 * M2 type scale for M2 components (dialogs, menus, buttons). The M3 token values live in
 * [AppTypographyM2]; this is the M2 `Typography` view of the same scale.
 */
internal fun m2Typography(): M2Typography {
    val body = AppTypographyM2
    return M2Typography(
        h1 = TextStyle(
            fontWeight = FontWeight.Light,
            fontSize = 96.sp,
            lineHeight = 112.sp,
            letterSpacing = (-1.5).sp,
        ),
        h2 = TextStyle(
            fontWeight = FontWeight.Light,
            fontSize = 60.sp,
            lineHeight = 72.sp,
            letterSpacing = (-0.5).sp,
        ),
        h3 = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 48.sp,
            lineHeight = 56.sp,
            letterSpacing = 0.sp,
        ),
        h4 = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 34.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.25.sp,
        ),
        h5 = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp,
        ),
        h6 = TextStyle(
            fontWeight = FontWeight.Medium,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
        ),
        subtitle1 = body.titleMedium.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
        ),
        subtitle2 = body.titleSmall.copy(
            fontSize = 14.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.1.sp,
        ),
        body1 = body.bodyLarge,
        body2 = body.bodyMedium,
        button = Material2ButtonTextStyle,
        caption = body.bodySmall,
        overline = TextStyle(
            fontWeight = FontWeight.Normal,
            fontSize = 10.sp,
            lineHeight = 16.sp,
            letterSpacing = 1.5.sp,
        ),
    )
}

/**
 * Color an M3 `Text`/`Icon` in an M2 slot should draw with: M2's current content color with
 * M2's current content alpha applied, matching what M2 `Text`/`Icon` would compute themselves.
 */
@Composable
internal fun m2SlotContentColor(): Color {
    return M2LocalContentColor.current.copy(alpha = M2LocalContentAlpha.current)
}

/**
 * Re-provides the M2 content color/text style currently in scope to the M3 locals, for a slot
 * whose call site composes M3 `Text`/`Icon` but is drawn by an M2 component (TopAppBar label,
 * TextField label, button content).
 */
@Composable
internal fun M2SlotLocals(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContentColor provides m2SlotContentColor(),
        M3LocalTextStyle provides M2LocalTextStyle.current,
        content = content,
    )
}

internal fun m2WrappedSlot(slot: @Composable () -> Unit): @Composable () -> Unit = {
    M2SlotLocals(slot)
}

internal fun m2WrappedTopBarSlot(slot: @Composable () -> Unit): @Composable () -> Unit = {
    M2TopBarSlotLocals(slot)
}

/**
 * Re-provides M3 locals for a top bar slot whose emphasis is fixed by the MD2 bar (87% for
 * title, navigation icon and actions), rather than inheriting whatever alpha M2's slot
 * machinery happened to leave in scope.
 */
@Composable
internal fun M2TopBarSlotLocals(content: @Composable () -> Unit) {
    val roles = LocalM2Roles.current
    CompositionLocalProvider(
        LocalContentColor provides roles.onTopBar,
        M2LocalContentColor provides roles.onTopBar,
        M2LocalContentAlpha provides 1f,
        LocalM2TopBarContentColor provides roles.onTopBar,
        M3LocalTextStyle provides M2LocalTextStyle.current,
        content = content,
    )
}

/**
 * Root locals for M2 popup layers (menus, dialogs, sheets). A popup composed inside a top bar
 * action lambda would otherwise inherit that slot's M2 content alpha and M3 content color; this
 * resets both to an opaque on-surface color plus a high-emphasis M2 alpha.
 */
@Composable
internal fun M2LayerLocals(content: @Composable () -> Unit) {
    val colors = M2MaterialTheme.colors
    CompositionLocalProvider(
        LocalContentColor provides colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
        M2LocalContentColor provides colors.onSurface,
        M2LocalContentAlpha provides M2Tokens.EmphasisHigh,
        LocalM2TopBarContentColor provides null,
        M3LocalTextStyle provides M2LocalTextStyle.current,
        content = content,
    )
}

// ---- Bottom sheet tokens (M3 ModalBottomSheet shell stays in place; only appearance) ----

@Composable
internal fun appSheetShape(): Shape {
    return when (LocalThemeStyle.current) {
        ThemeStyle.Material2 -> RoundedCornerShape(topStart = M2Tokens.Corner, topEnd = M2Tokens.Corner)
        ThemeStyle.Fluent -> RoundedCornerShape(
            topStart = FluentTokens.SheetCorner,
            topEnd = FluentTokens.SheetCorner,
        )
        else -> BottomSheetDefaults.ExpandedShape
    }
}

@Composable
internal fun appSheetDragHandle(): (@Composable () -> Unit)? {
    return when (LocalThemeStyle.current) {
        ThemeStyle.Material2 -> null
        ThemeStyle.Fluent -> { { FluentSheetHandle() } }
        else -> { { BottomSheetDefaults.DragHandle() } }
    }
}

@Composable
internal fun appSheetContainerColor(
    m3Default: Color = BottomSheetDefaults.ContainerColor,
): Color {
    return when (LocalThemeStyle.current) {
        ThemeStyle.Material2 -> M2MaterialTheme.colors.surface
        ThemeStyle.Fluent -> LocalFluentRoles.current.sheet
        else -> m3Default
    }
}
