package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonGroup as M3ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults as M3ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton as M3ToggleButton
import androidx.compose.material3.ToggleButtonDefaults as M3ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonElevation as M3ToggleButtonElevation
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.ButtonDefaults as M3ButtonDefaults
import androidx.compose.material3.Checkbox as M3Checkbox
import androidx.compose.material3.CheckboxDefaults as M3CheckboxDefaults
import androidx.compose.material3.FilledIconButton as M3FilledIconButton
import androidx.compose.material3.FilledTonalButton as M3FilledTonalButton
import androidx.compose.material3.FilterChip as M3FilterChip
import androidx.compose.material3.Icon as M3Icon
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.IconButtonDefaults as M3IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton as M3OutlinedButton
import androidx.compose.material3.RadioButton as M3RadioButton
import androidx.compose.material3.Slider as M3Slider
import androidx.compose.material3.SliderDefaults as M3SliderDefaults
import androidx.compose.material3.Switch as M3Switch
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.Button as M2Button
import androidx.compose.material.ButtonDefaults as M2ButtonDefaults
import androidx.compose.material.Checkbox as M2Checkbox
import androidx.compose.material.CheckboxDefaults as M2CheckboxDefaults
import androidx.compose.material.IconButton as M2IconButton
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.OutlinedButton as M2OutlinedButton
import androidx.compose.material.RadioButton as M2RadioButton
import androidx.compose.material.Slider as M2Slider
import androidx.compose.material.SliderDefaults as M2SliderDefaults
import androidx.compose.material.TextButton as M2TextButton

/**
 * Material 2 skin wrappers for the form controls. Every wrapper keeps the exact M3 call
 * in its `else` branch, so the default M3E path is unchanged; when `LocalThemeStyle` is
 * [ThemeStyle.Material2] it renders the real `androidx.compose.material` control.
 *
 * M2 components set M2's own `LocalContentColor` / `LocalTextStyle`; call sites still
 * compose M3 `Text`/`Icon`, which read the M3 locals. The button wrappers therefore
 * re-provide both M3 locals on the M2 branch so labels get the M2 color and button style.
 */
@Composable
private fun RowScope.ButtonLabel(
    color: Color,
    content: @Composable RowScope.() -> Unit,
) {
    val labelStyle = m2ButtonTextStyle()
    CompositionLocalProvider(
        LocalContentColor provides color,
        LocalTextStyle provides labelStyle,
    ) {
        content()
    }
}

@Composable
private fun M2DisabledContent(colors: androidx.compose.material.Colors): Color =
    colors.onSurface.copy(alpha = 0.38f)

/** TiebaLite MD2 buttons are flat: 4dp corners and zero elevation in every state. */
@Composable
private fun m2FlatButtonElevation() = M2ButtonDefaults.elevation(
    defaultElevation = 0.dp,
    pressedElevation = 0.dp,
    disabledElevation = 0.dp,
    hoveredElevation = 0.dp,
    focusedElevation = 0.dp,
)

@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val colors = M2MaterialTheme.colors
        val background = if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.12f)
        val foreground = if (enabled) colors.onPrimary else M2DisabledContent(colors)
        val buttonColors = M2ButtonDefaults.buttonColors(
            backgroundColor = background,
            contentColor = foreground,
            disabledBackgroundColor = background,
            disabledContentColor = foreground,
        )
        if (contentPadding != null) {
            M2Button(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                shape = RoundedCornerShape(M2Tokens.Corner),
                colors = buttonColors,
                elevation = m2FlatButtonElevation(),
                contentPadding = contentPadding,
            ) {
                ButtonLabel(foreground, content)
            }
        } else {
            M2Button(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                shape = RoundedCornerShape(M2Tokens.Corner),
                colors = buttonColors,
                elevation = m2FlatButtonElevation(),
            ) {
                ButtonLabel(foreground, content)
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentButtonSurface(
            onClick = onClick,
            kind = FluentButtonKind.Filled,
            modifier = modifier,
            enabled = enabled,
            contentPadding = contentPadding,
            content = content,
        )
        return
    }
    if (contentPadding != null) {
        M3Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            contentPadding = contentPadding,
            content = content,
        )
    } else {
        M3Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
    }
}

@Composable
fun AppFilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // M2 has no tonal button; the same role is a contained button in the accent color.
        // Light mode pairs the normalized fill with white labels; dark mode keeps the lifted
        // accent tone with dark labels (same MD2 dark pairing as filled buttons).
        val colors = M2MaterialTheme.colors
        val background = if (enabled) {
            if (colors.isLight) m2WhiteTextFill(colors.secondary) else colors.secondary
        } else {
            colors.onSurface.copy(alpha = 0.12f)
        }
        val foreground = if (enabled) {
            if (colors.isLight) Color.White else colors.onSecondary
        } else {
            M2DisabledContent(colors)
        }
        val buttonColors = M2ButtonDefaults.buttonColors(
            backgroundColor = background,
            contentColor = foreground,
            disabledBackgroundColor = background,
            disabledContentColor = foreground,
        )
        M2Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = RoundedCornerShape(M2Tokens.Corner),
            colors = buttonColors,
            elevation = m2FlatButtonElevation(),
        ) {
            ButtonLabel(foreground, content)
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentButtonSurface(
            onClick = onClick,
            kind = FluentButtonKind.Tonal,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
        return
    }
    M3FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}

@Composable
fun AppOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val colors = M2MaterialTheme.colors
        // Readable accent, not the exact primary fill: outline labels sit on the surface.
        val foreground = if (enabled) colors.secondary else M2DisabledContent(colors)
        M2OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = RoundedCornerShape(M2Tokens.Corner),
            colors = M2ButtonDefaults.outlinedButtonColors(
                contentColor = foreground,
                disabledContentColor = foreground,
            ),
            elevation = m2FlatButtonElevation(),
        ) {
            ButtonLabel(foreground, content)
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentButtonSurface(
            onClick = onClick,
            kind = FluentButtonKind.Outlined,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
        return
    }
    M3OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}

@Composable
fun AppTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
    contentColor: Color? = null,
    /** M2-only corner override; null keeps the M2 default 4dp. M3E ignores it. */
    shape: Shape? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val colors = M2MaterialTheme.colors
        // Text buttons use the readable accent on surfaces, including uncolored top bars.
        val enabledColor = contentColor ?: colors.secondary
        val disabledColor = M2DisabledContent(colors)
        val foreground = if (enabled) enabledColor else disabledColor
        val buttonColors = M2ButtonDefaults.textButtonColors(
            contentColor = enabledColor,
            disabledContentColor = disabledColor,
        )
        val resolvedShape = shape ?: M2MaterialTheme.shapes.small
        if (contentPadding != null) {
            M2TextButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                shape = resolvedShape,
                colors = buttonColors,
                contentPadding = contentPadding,
            ) {
                ButtonLabel(foreground, content)
            }
        } else {
            M2TextButton(
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                shape = resolvedShape,
                colors = buttonColors,
            ) {
                ButtonLabel(foreground, content)
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentButtonSurface(
            onClick = onClick,
            kind = FluentButtonKind.Text,
            modifier = modifier,
            enabled = enabled,
            contentPadding = contentPadding,
            contentColor = contentColor,
            content = content,
        )
        return
    }
    val colors = if (contentColor != null) {
        M3ButtonDefaults.textButtonColors(contentColor = contentColor)
    } else {
        M3ButtonDefaults.textButtonColors()
    }
    if (contentPadding != null) {
        M3TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            contentPadding = contentPadding,
            content = content,
        )
    } else {
        M3TextButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
            content = content,
        )
    }
}

@Composable
fun AppFilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    contentColor: Color,
    /**
     * Optional larger touch target around the visual button. [modifier] still carries the
     * visual size, so growing the target does not change the drawn circle or its glyph.
     */
    touchTargetSize: Dp? = null,
    /** Accessible name for the expanded target; ignored when [touchTargetSize] is null. */
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    if (touchTargetSize == null) {
        FilledIconButtonVisual(onClick, modifier, containerColor, contentColor, content)
        return
    }
    // The visual button keeps its skin styling, press indication and own 48dp hit area;
    // the outer box extends taps into the surrounding row. Clear the inner semantics so
    // accessibility exposes one button covering the whole enlarged target.
    Box(
        modifier = Modifier
            .size(touchTargetSize)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                },
            ),
        // Keep the drawn button on the start edge and vertically centred, matching the
        // original placement in the transport row; the extra hit area trails it.
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(modifier = Modifier.clearAndSetSemantics { }) {
            FilledIconButtonVisual(onClick, modifier, containerColor, contentColor, content)
        }
    }
}

@Composable
private fun FilledIconButtonVisual(
    onClick: () -> Unit,
    modifier: Modifier,
    containerColor: Color,
    contentColor: Color,
    content: @Composable () -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2IconButton(
            onClick = onClick,
            modifier = modifier
                .clip(CircleShape)
                .background(containerColor),
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentFilledIconAction(
            onClick = onClick,
            containerColor = containerColor,
            contentColor = contentColor,
            modifier = modifier,
            content = content,
        )
        return
    }
    M3FilledIconButton(
        onClick = onClick,
        modifier = modifier,
        colors = M3IconButtonDefaults.filledIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        content = content,
    )
}

/**
 * Plain icon button. M2 uses a 48dp touch target with 87% high-emphasis icon content (38%
 * disabled); M3E forwards the untouched M3 IconButton.
 */
@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val colors = M2MaterialTheme.colors
        val topBarColor = LocalM2TopBarContentColor.current
        val enabledColor = topBarColor ?: colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
        val disabledColor = topBarColor?.copy(alpha = M2Tokens.EmphasisDisabled)
            ?: colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
        val foreground = if (enabled) enabledColor else disabledColor
        M2IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        ) {
            CompositionLocalProvider(LocalContentColor provides foreground) {
                content()
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentIconAction(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content,
        )
        return
    }
    M3IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2ClassicSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentToggleSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    M3Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
    )
}

@Composable
fun AppCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Explicit M3 checked color for the one call site that matches the grid's mark. */
    checkedColor: Color? = null,
    checkmarkColor: Color? = null,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val colors = M2MaterialTheme.colors
        M2Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = M2CheckboxDefaults.colors(
                checkedColor = checkedColor ?: colors.secondary,
                uncheckedColor = colors.onSurface.copy(alpha = 0.6f),
                checkmarkColor = checkmarkColor ?: colors.surface,
            ),
        )
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    val colors = if (checkedColor == null && checkmarkColor == null) {
        M3CheckboxDefaults.colors()
    } else {
        val base = M3CheckboxDefaults.colors()
        M3CheckboxDefaults.colors(
            checkedColor = checkedColor ?: base.checkedBoxColor,
            checkmarkColor = checkmarkColor ?: base.checkedCheckmarkColor,
        )
    }
    M3Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
    )
}

@Composable
fun AppRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2RadioButton(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentRadioButton(
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    M3RadioButton(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}

/** Choice chip: official M3 FilterChip by default, the existing MD2 chip on the M2 skin. */
@Composable
fun AppChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2ChoiceChip(
            label = label,
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentChoiceChip(
            label = label,
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        )
        return
    }
    M3FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        enabled = enabled,
        leadingIcon = if (selected) {
            {
                M3Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
    )
}

@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    thumbColor: Color? = null,
    activeTrackColor: Color? = null,
    inactiveTrackColor: Color? = null,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val colors = M2MaterialTheme.colors
        val active = activeTrackColor ?: colors.secondary
        val sliderColors = M2SliderDefaults.colors(
            thumbColor = thumbColor ?: colors.secondary,
            activeTrackColor = active,
            inactiveTrackColor = inactiveTrackColor ?: active.copy(alpha = 0.24f),
        )
        M2Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = sliderColors,
        )
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        val roles = LocalFluentRoles.current
        val scheme = MaterialTheme.colorScheme
        M3Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            colors = M3SliderDefaults.colors(
                thumbColor = thumbColor ?: roles.accentFill,
                activeTrackColor = activeTrackColor ?: roles.accentFill,
                inactiveTrackColor = inactiveTrackColor ?: scheme.surfaceContainerHighest,
            ),
        )
        return
    }
    if (thumbColor == null && activeTrackColor == null && inactiveTrackColor == null) {
        M3Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
        )
        return
    }
    val base = M3SliderDefaults.colors()
    M3Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = M3SliderDefaults.colors(
            thumbColor = thumbColor ?: base.thumbColor,
            activeTrackColor = activeTrackColor ?: base.activeTrackColor,
            inactiveTrackColor = inactiveTrackColor ?: base.inactiveTrackColor,
        ),
    )
}

// ---- Toggle buttons and connected button groups ----

/** Where a button sits in a connected group; outer corners are rounded, inner ones are square. */
enum class ConnectedButtonPosition { Leading, Middle, Trailing, Single }

@Composable
fun appConnectedButtonSpacing(): Dp =
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        0.dp
    } else {
        M3ButtonGroupDefaults.ConnectedSpaceBetween
    }

private fun connectedPositionAt(index: Int, count: Int): ConnectedButtonPosition = when {
    count <= 1 -> ConnectedButtonPosition.Single
    index == 0 -> ConnectedButtonPosition.Leading
    index == count - 1 -> ConnectedButtonPosition.Trailing
    else -> ConnectedButtonPosition.Middle
}

@Composable
private fun m2ConnectedButtonShape(position: ConnectedButtonPosition): Shape {
    val corner = 4.dp
    return when (position) {
        ConnectedButtonPosition.Single -> RoundedCornerShape(corner)
        ConnectedButtonPosition.Leading -> RoundedCornerShape(
            topStart = corner,
            bottomStart = corner,
        )
        ConnectedButtonPosition.Trailing -> RoundedCornerShape(
            topEnd = corner,
            bottomEnd = corner,
        )
        ConnectedButtonPosition.Middle -> RoundedCornerShape(0.dp)
    }
}

/**
 * Shared Material 2 toggle surface: a flat 4dp-corner button that fills primary when checked and
 * keeps an outline when unchecked. [position] only rounds the outer corners of a connected group.
 * Content is drawn through M3 locals so call-site `Icon`/`Text` pick up the M2 content color and
 * button type style (same bridge as [ButtonLabel]).
 */
@Composable
private fun M2ToggleSurface(
    checked: Boolean,
    enabled: Boolean,
    position: ConnectedButtonPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val colors = M2MaterialTheme.colors
    val shape = m2ConnectedButtonShape(position)
    val background = if (checked) {
        if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.12f)
    } else {
        Color.Transparent
    }
    val contentColor = when {
        !enabled -> colors.onSurface.copy(alpha = 0.38f)
        checked -> colors.onPrimary
        else -> colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
    }
    val borderColor = if (enabled) {
        colors.onSurface.copy(alpha = 0.28f)
    } else {
        colors.onSurface.copy(alpha = 0.12f)
    }
    CompositionLocalProvider(
        LocalContentColor provides contentColor,
        LocalTextStyle provides Material2ButtonTextStyle,
    ) {
        Row(
            modifier = modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(shape)
                .background(background)
                .then(
                    if (!checked) {
                        Modifier.border(1.dp, borderColor, shape)
                    } else {
                        Modifier
                    },
                )
                .selectable(
                    selected = checked,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = onClick,
                )
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppToggleButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    position: ConnectedButtonPosition = ConnectedButtonPosition.Single,
    /** Pass `null` to drop the M3 tonal elevation, as the 40dp favourite toggle does. */
    elevation: M3ToggleButtonElevation? = M3ToggleButtonDefaults.elevation(),
    contentPadding: PaddingValues? = null,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2ToggleSurface(
            checked = checked,
            enabled = enabled,
            position = position,
            onClick = { onCheckedChange(!checked) },
            modifier = modifier,
            contentPadding = contentPadding ?: PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            content = content,
        )
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentToggleSurface(
            checked = checked,
            enabled = enabled,
            position = position,
            onClick = { onCheckedChange(!checked) },
            modifier = modifier,
            contentPadding = contentPadding ?: PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            content = content,
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val colors = M3ToggleButtonDefaults.colors(
        containerColor = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurface,
        checkedContainerColor = scheme.secondaryContainer,
        checkedContentColor = scheme.onSecondaryContainer,
    )
    val shapes: ToggleButtonShapes = when (position) {
        ConnectedButtonPosition.Leading -> M3ButtonGroupDefaults.connectedLeadingButtonShapes()
        ConnectedButtonPosition.Trailing -> M3ButtonGroupDefaults.connectedTrailingButtonShapes()
        ConnectedButtonPosition.Middle -> M3ButtonGroupDefaults.connectedMiddleButtonShapes()
        ConnectedButtonPosition.Single -> M3ToggleButtonDefaults.shapesFor(M3ToggleButtonDefaults.size)
    }
    M3ToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        shapes = shapes,
        colors = colors,
        elevation = elevation,
        contentPadding = contentPadding ?: M3ToggleButtonDefaults.contentPaddingFor(
            buttonSize = M3ToggleButtonDefaults.size,
            hasStartIcon = false,
        ),
        content = content,
    )
}

/** One item collected by [AppButtonGroup] in both skins. */
private class AppButtonGroupItem(
    val checked: Boolean,
    val label: String,
    val onCheckedChange: (Boolean) -> Unit,
    val icon: (@Composable () -> Unit)?,
    val weight: Float,
    val enabled: Boolean,
)

/** The subset of the M3 `ButtonGroupScope` the editor uses. */
interface AppButtonGroupScope {
    fun toggleableItem(
        checked: Boolean,
        label: String,
        onCheckedChange: (Boolean) -> Unit,
        icon: (@Composable () -> Unit)? = null,
        weight: Float = Float.NaN,
        enabled: Boolean = true,
    )
}

private class AppButtonGroupScopeImpl : AppButtonGroupScope {
    val items = mutableListOf<AppButtonGroupItem>()
    override fun toggleableItem(
        checked: Boolean,
        label: String,
        onCheckedChange: (Boolean) -> Unit,
        icon: (@Composable () -> Unit)?,
        weight: Float,
        enabled: Boolean,
    ) {
        items += AppButtonGroupItem(checked, label, onCheckedChange, icon, weight, enabled)
    }
}

/**
 * Connected toggle group used by the editor (tool picker, crop aspect, brush mode). M3E keeps the
 * expressive [M3ButtonGroup] and its overflow indicator; M2 draws a connected row of flat M2
 * buttons with the same labels, icons, weights, enabled state and radio semantics.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppButtonGroup(
    modifier: Modifier = Modifier,
    content: AppButtonGroupScope.() -> Unit,
) {
    val latestContent = rememberUpdatedState(content)
    val groupState = remember {
        derivedStateOf {
            AppButtonGroupScopeImpl().apply(latestContent.value)
        }
    }
    val group = groupState.value
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            group.items.forEachIndexed { index, item ->
                val itemModifier = if (!item.weight.isNaN()) {
                    Modifier.weight(item.weight)
                } else {
                    Modifier
                }
                M2ToggleSurface(
                    checked = item.checked,
                    enabled = item.enabled,
                    position = connectedPositionAt(index, group.items.size),
                    onClick = { item.onCheckedChange(!item.checked) },
                    modifier = itemModifier,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    if (item.icon != null) {
                        item.icon()
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = item.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            group.items.forEachIndexed { index, item ->
                val itemModifier = if (!item.weight.isNaN()) {
                    Modifier.weight(item.weight)
                } else {
                    Modifier
                }
                FluentToggleSurface(
                    checked = item.checked,
                    enabled = item.enabled,
                    position = connectedPositionAt(index, group.items.size),
                    onClick = { item.onCheckedChange(!item.checked) },
                    modifier = itemModifier,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    if (item.icon != null) {
                        item.icon()
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = item.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        return
    }
    M3ButtonGroup(
        overflowIndicator = { menuState ->
            M3ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
        },
        modifier = modifier,
    ) {
        group.items.forEach { item ->
            toggleableItem(
                checked = item.checked,
                label = item.label,
                onCheckedChange = item.onCheckedChange,
                icon = item.icon,
                weight = item.weight,
                enabled = item.enabled,
            )
        }
    }
}
