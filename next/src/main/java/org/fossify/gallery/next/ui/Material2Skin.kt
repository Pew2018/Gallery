@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package org.fossify.gallery.next.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
@Composable
internal fun Material2Theme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val m2Colors = remember(scheme, darkTheme) {
        m2ColorsFrom(scheme, isLight = !darkTheme)
    }
    val m2Typography = remember { m2Typography() }
    M2MaterialTheme(
        colors = m2Colors,
        typography = m2Typography,
        shapes = M2Shapes(),
    ) {
        CompositionLocalProvider(
            LocalContentColor provides m2Colors.onSurface,
            M2LocalContentColor provides m2Colors.onSurface,
        ) {
            content()
        }
    }
}

/** Pure mapping so JVM tests can check every preset × light/dark without Compose UI. */
internal fun m2ColorsFrom(scheme: ColorScheme, isLight: Boolean): M2Colors = M2Colors(
    primary = scheme.primary,
    // M2 variants stay in the same dark-on-light / light-on-dark range as the base
    // colors. Container tones are pale in light mode and would wash out M2's checked
    // switch thumb, which defaults to `secondaryVariant`.
    primaryVariant = scheme.primary,
    secondary = scheme.secondary,
    secondaryVariant = scheme.secondary,
    background = scheme.surface,
    surface = scheme.surface,
    error = scheme.error,
    onPrimary = scheme.onPrimary,
    onSecondary = scheme.onSecondary,
    onBackground = scheme.onSurface,
    onSurface = scheme.onSurface,
    onError = scheme.onError,
    isLight = isLight,
)

/** M2 button text style; also re-provided as the M3 local for M3 `Text` labels. */
internal val Material2ButtonTextStyle = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 16.sp,
    letterSpacing = 1.25.sp,
)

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

// ---- Bottom sheet tokens (M3 ModalBottomSheet shell stays in place; only appearance) ----

@Composable
internal fun appSheetShape(): Shape {
    return if (LocalThemeStyle.current == ThemeStyle.Material2) {
        RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)
    } else {
        BottomSheetDefaults.ExpandedShape
    }
}

@Composable
internal fun appSheetDragHandle(): (@Composable () -> Unit)? {
    return if (LocalThemeStyle.current == ThemeStyle.Material2) {
        null
    } else {
        { BottomSheetDefaults.DragHandle() }
    }
}

@Composable
internal fun appSheetContainerColor(
    m3Default: Color = BottomSheetDefaults.ContainerColor,
): Color {
    return if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2MaterialTheme.colors.surface
    } else {
        m3Default
    }
}
