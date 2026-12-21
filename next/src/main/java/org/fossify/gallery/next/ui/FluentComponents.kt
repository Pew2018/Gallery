package org.fossify.gallery.next.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.microsoft.fluentui.theme.FluentTheme
import com.microsoft.fluentui.theme.token.ControlTokens.ControlType
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandBackgroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralBackgroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralStrokeColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.TypographyTokens
import com.microsoft.fluentui.theme.token.FluentColor
import com.microsoft.fluentui.theme.token.StateBrush
import com.microsoft.fluentui.theme.token.StateColor
import com.microsoft.fluentui.theme.token.controlTokens.AppBarInfo
import com.microsoft.fluentui.theme.token.controlTokens.AppBarSize
import com.microsoft.fluentui.theme.token.controlTokens.AppBarTokens
import com.microsoft.fluentui.theme.token.controlTokens.ButtonInfo
import com.microsoft.fluentui.theme.token.controlTokens.ButtonSize
import com.microsoft.fluentui.theme.token.controlTokens.ButtonStyle
import com.microsoft.fluentui.theme.token.controlTokens.ButtonTokens
import com.microsoft.fluentui.theme.token.controlTokens.CheckBoxInfo
import com.microsoft.fluentui.theme.token.controlTokens.CheckBoxTokens
import com.microsoft.fluentui.theme.token.controlTokens.ListItemInfo
import com.microsoft.fluentui.theme.token.controlTokens.ListItemTokens
import com.microsoft.fluentui.theme.token.controlTokens.RadioButtonInfo
import com.microsoft.fluentui.theme.token.controlTokens.RadioButtonTokens
import com.microsoft.fluentui.theme.token.controlTokens.ToggleSwitchInfo
import com.microsoft.fluentui.theme.token.controlTokens.ToggleSwitchTokens
import com.microsoft.fluentui.tokenized.controls.ToggleSwitch
import com.microsoft.fluentui.tokenized.listitem.ListItem

/**
 * Fluent token-driven building blocks used by the wrapper layer. Everything here reads the
 * Fluent tokens provided by [FluentThemeHost] (never hard-coded M3 colors), so the Fluent
 * branches of the wrapper files stay a thin composition layer.
 */

/** Fluent button kinds the app exposes; mapped onto Fluent's three ButtonTokens styles. */
internal enum class FluentButtonKind { Filled, Outlined, Text, Tonal }

/**
 * Tonal has no Fluent ButtonStyle: it keeps the filled sizing/padding tokens and paints a
 * neutral selected surface with neutral foreground instead of the brand fill.
 */
internal fun fluentButtonStyle(kind: FluentButtonKind): ButtonStyle = when (kind) {
    FluentButtonKind.Filled, FluentButtonKind.Tonal -> ButtonStyle.Button
    FluentButtonKind.Outlined -> ButtonStyle.OutlinedButton
    FluentButtonKind.Text -> ButtonStyle.TextButton
}

/** Corner radii (dp) for a connected control; outer corners round, inner corners stay square. */
internal data class FluentCornerRadii(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomStart: Dp,
    val bottomEnd: Dp,
)

internal fun fluentConnectedCorners(
    position: ConnectedButtonPosition,
    corner: Dp = FluentTokens.Corner,
): FluentCornerRadii = when (position) {
    ConnectedButtonPosition.Single -> FluentCornerRadii(corner, corner, corner, corner)
    ConnectedButtonPosition.Leading -> FluentCornerRadii(corner, 0.dp, corner, 0.dp)
    ConnectedButtonPosition.Trailing -> FluentCornerRadii(0.dp, corner, 0.dp, corner)
    ConnectedButtonPosition.Middle -> FluentCornerRadii(0.dp, 0.dp, 0.dp, 0.dp)
}

internal fun FluentCornerRadii.toShape(): RoundedCornerShape = RoundedCornerShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
)

/** String copy handed to Fluent's TextField (label, hint, assistive/error line). */
internal data class FluentFieldCopy(
    val label: String?,
    val hint: String?,
    val assistive: String?,
    val error: String?,
    val contentDescription: String?,
)

/**
 * Resolves the Fluent TextField copy from the composable-slot signature of AppOutlinedTextField.
 * An error replaces the assistive line (Fluent shows only one line under the field); the
 * content description falls back to the label/hint so TalkBack does not read an empty field.
 */
internal fun resolveFluentFieldCopy(
    fluentLabel: String?,
    fluentPlaceholder: String?,
    fluentSupportingText: String?,
    fluentErrorText: String?,
    isError: Boolean,
): FluentFieldCopy {
    val label = fluentLabel?.takeIf { it.isNotBlank() }
    val hint = fluentPlaceholder?.takeIf { it.isNotBlank() }
    val supporting = fluentSupportingText?.takeIf { it.isNotBlank() }
    val error = if (isError) fluentErrorText?.takeIf { it.isNotBlank() } ?: supporting else null
    return FluentFieldCopy(
        label = label,
        hint = hint,
        assistive = if (isError) null else supporting,
        error = error,
        contentDescription = label ?: hint,
    )
}

/** Evaluates a paired Fluent color token for the active theme mode. */
@Composable
internal fun fluentColor(token: FluentColor): Color = token.value(FluentTheme.themeMode)

/**
 * Fluent large-surface card: Background2 fill with the Stroke1 hairline and the shared 8dp
 * CardCorner, no drop shadow. Replaces Fluent's BasicCard in settings so every card, sheet and
 * icon tile speaks the same corners and no card casts a hard black elevation rim.
 */
@Composable
internal fun FluentCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val roles = LocalFluentRoles.current
    val shape = RoundedCornerShape(FluentTokens.CardCorner)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(roles.card)
            .border(1.dp, roles.cardStroke, shape),
        content = content,
    )
}

/** Inset hairline between Fluent list rows (Fluent's own Divider adds 8dp vertical padding). */
@Composable
internal fun FluentSectionDivider(
    modifier: Modifier = Modifier,
    startInset: Dp = 16.dp,
) {
    val roles = LocalFluentRoles.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(1.dp)
            .background(roles.divider),
    )
}

/** Soft ambient/spot shadow for elevated Fluent surfaces (floating bar, date pill). */
internal fun Modifier.fluentSoftShadow(elevation: Dp, shape: Shape): Modifier = shadow(
    elevation = elevation,
    shape = shape,
    clip = false,
    ambientColor = Color.Black.copy(alpha = FluentTokens.SoftShadowAlpha),
    spotColor = Color.Black.copy(alpha = FluentTokens.SoftShadowAlpha),
)

/**
 * Fluent button surface drawn from Fluent's ButtonTokens (background/pressed/disabled brush,
 * border stroke, foreground, corner radius, minimum height, content padding and typography).
 * Content is arbitrary RowScope composables and is drawn through the M3 content/text locals so
 * call-site `Text`/`Icon` pick up the Fluent foreground and type scale.
 */
@Composable
internal fun FluentButtonSurface(
    onClick: () -> Unit,
    kind: FluentButtonKind,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: ButtonSize = ButtonSize.Medium,
    contentPadding: PaddingValues? = null,
    contentColor: Color? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val tokens = FluentTheme.controlTokens.tokens[ControlType.ButtonControlType] as ButtonTokens
    val info = ButtonInfo(style = fluentButtonStyle(kind), size = size)
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(tokens.cornerRadius(info))
    val padding = contentPadding ?: tokens.padding(info)
    val typography = tokens.typography(info)
    val accentText = LocalFluentRoles.current.accentText

    val backgroundBrush: Brush
    val tokenContent: Color
    val borderModifier: Modifier
    if (kind == FluentButtonKind.Tonal) {
        val pressed by interactionSource.collectIsPressedAsState()
        val alias = FluentTheme.aliasTokens
        val rest = alias.neutralBackgroundColor[NeutralBackgroundColorTokens.Background1Selected]
        val pressedBrush = alias.neutralBackgroundColor[NeutralBackgroundColorTokens.Background1Pressed]
        val disabled = alias.neutralBackgroundColor[NeutralBackgroundColorTokens.Background5]
        val foreground = alias.neutralForegroundColor[NeutralForegroundColorTokens.Foreground1]
        val disabledForeground = alias.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundDisable1]
        backgroundBrush = SolidColor(
            when {
                !enabled -> fluentColor(disabled)
                pressed -> fluentColor(pressedBrush)
                else -> fluentColor(rest)
            },
        )
        tokenContent = when {
            !enabled -> fluentColor(disabledForeground)
            contentColor != null -> contentColor
            else -> fluentColor(foreground)
        }
        borderModifier = Modifier
    } else {
        backgroundBrush = tokens.backgroundBrush(info)
            .getBrushByState(enabled = enabled, selected = false, interactionSource = interactionSource)
        val tokenText = tokens.textColor(info)
            .getColorByState(enabled = enabled, selected = false, interactionSource = interactionSource)
        tokenContent = if (!enabled || contentColor == null) tokenText else contentColor
        val borders = tokens.borderStroke(info)
            .getBorderStrokeByState(enabled = enabled, selected = false, interactionSource = interactionSource)
        var borderWidth = 0.dp
        var borderBrush: Brush = SolidColor(Color.Transparent)
        borders.forEach { stroke ->
            borderWidth += stroke.width
            borderBrush = stroke.brush
        }
        borderModifier = if (borderWidth > 0.dp) {
            Modifier.border(borderWidth, borderBrush, shape)
        } else {
            Modifier
        }
    }
    // Fluent's TextButton token paints the neutral Foreground1 ink; dialog actions sit on the
    // neutral Background2 dialog like Microsoft's dialogs, so they take the brand foreground
    // as their default unless the caller overrides it (e.g. DangerForeground1 for destructive).
    val resolvedContent = if (kind == FluentButtonKind.Text && enabled && contentColor == null) {
        accentText
    } else {
        tokenContent
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = tokens.fixedHeight(info))
            .clip(shape)
            .background(backgroundBrush, shape)
            .then(borderModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides resolvedContent,
            LocalTextStyle provides typography.merge(TextStyle(color = resolvedContent)),
        ) {
            Row(
                modifier = Modifier.padding(padding),
                horizontalArrangement = Arrangement.spacedBy(
                    space = tokens.spacing(info),
                    alignment = Alignment.CenterHorizontally,
                ),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * Token-driven icon action: a circular touch target (48dp default, 40dp compact) using the
 * current content color for the glyph, Fluent's pressed neutral background and disabled alpha.
 * Fluent has no standalone IconButton, so every icon-only wrapper funnels through here.
 */
@Composable
internal fun FluentIconAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = FluentTokens.TouchTarget,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val base = LocalContentColor.current
    val foreground = if (enabled) base else base.copy(alpha = FluentTokens.DisabledEmphasis)
    val pressedBackground = if (enabled && pressed) {
        fluentColor(
            FluentTheme.aliasTokens.neutralBackgroundColor[NeutralBackgroundColorTokens.Background1Pressed],
        )
    } else {
        Color.Transparent
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(pressedBackground)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = size / 2),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides foreground) {
            content()
        }
    }
}

/** Filled circular icon button (M3 FilledIconButton role) with the caller's container colors. */
@Composable
internal fun FluentFilledIconAction(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(FluentTokens.TouchTarget)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = FluentTokens.TouchTarget / 2),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Connected toggle surface following Fluent's filled/outlined button roles: checked segments
 * fill with BrandBackground1 (ForegroundOnColor ink), unchecked segments outline with Stroke1
 * (Foreground1 ink), disabled uses Background5 / ForegroundDisable1. Used by AppToggleButton
 * and AppButtonGroup.
 */
@Composable
internal fun FluentToggleSurface(
    checked: Boolean,
    enabled: Boolean,
    position: ConnectedButtonPosition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val alias = FluentTheme.aliasTokens
    val interactionSource = remember { MutableInteractionSource() }
    val shape = fluentConnectedCorners(position).toShape()
    val background = when {
        !enabled -> fluentColor(alias.neutralBackgroundColor[NeutralBackgroundColorTokens.Background5])
        checked -> fluentColor(alias.brandBackgroundColor[BrandBackgroundColorTokens.BrandBackground1])
        else -> Color.Transparent
    }
    val foreground = when {
        !enabled -> fluentColor(alias.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundDisable1])
        checked -> fluentColor(alias.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundOnColor])
        else -> fluentColor(alias.neutralForegroundColor[NeutralForegroundColorTokens.Foreground1])
    }
    val borderColor = if (enabled) {
        fluentColor(alias.neutralStrokeColor[NeutralStrokeColorTokens.Stroke1])
    } else {
        fluentColor(alias.neutralStrokeColor[NeutralStrokeColorTokens.StrokeDisabled])
    }
    val typography = alias.typography[TypographyTokens.Body2Strong]
    CompositionLocalProvider(
        LocalContentColor provides foreground,
        LocalTextStyle provides typography.merge(TextStyle(color = foreground)),
    ) {
        Row(
            modifier = modifier
                .defaultMinSize(minHeight = FluentTokens.ButtonHeight)
                .clip(shape)
                .background(background, shape)
                .then(
                    if (checked) {
                        Modifier
                    } else {
                        Modifier.border(1.dp, borderColor, shape)
                    },
                )
                .selectable(
                    selected = checked,
                    interactionSource = interactionSource,
                    indication = ripple(),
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

/** 36dp brand-tinted settings icon tile (8dp rounded square, matching the settings cards). */
@Composable
internal fun FluentIconWell(
    image: ImageVector,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val alias = FluentTheme.aliasTokens
    val background = fluentColor(alias.brandBackgroundColor[BrandBackgroundColorTokens.BrandBackgroundTint])
    val foreground = fluentColor(alias.brandForegroundColor[BrandForegroundColorTokens.BrandForeground1])
    val alpha = if (enabled) 1f else FluentTokens.DisabledEmphasis
    val shape = RoundedCornerShape(FluentTokens.IconWellCorner)
    Box(
        modifier = modifier
            .size(FluentTokens.IconWell)
            .clip(shape)
            .background(background.copy(alpha = alpha)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = image,
            contentDescription = null,
            modifier = Modifier.size(FluentTokens.SettingsIconSize),
            tint = foreground.copy(alpha = alpha),
        )
    }
}

/**
 * Fluent menu row built on Fluent's ListItem.Item with overridden menu tokens: transparent
 * rest background (the Menu surface paints Background2), neutral pressed background, compact
 * 12/8 padding, Body1 label, and an optional destructive color override.
 */
@Composable
internal fun FluentMenuRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    checked: Boolean = false,
    enabled: Boolean = true,
    color: Color? = null,
) {
    val alias = FluentTheme.aliasTokens
    val roles = LocalFluentRoles.current
    val disabledColor = fluentColor(alias.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundDisable1])
    val iconColor = when {
        !enabled -> disabledColor
        color != null -> color
        else -> fluentColor(alias.neutralForegroundColor[NeutralForegroundColorTokens.Foreground2])
    }
    val tokens = remember(color) {
        object : ListItemTokens() {
            @Composable
            override fun backgroundBrush(listItemInfo: ListItemInfo): StateBrush = StateBrush(
                rest = SolidColor(Color.Transparent),
                pressed = SolidColor(
                    fluentColor(
                        FluentTheme.aliasTokens.neutralBackgroundColor[
                            NeutralBackgroundColorTokens.Background1Pressed,
                        ],
                    ),
                ),
                disabled = SolidColor(Color.Transparent),
            )

            @Composable
            override fun primaryTextColor(listItemInfo: ListItemInfo): StateColor = StateColor(
                rest = color ?: fluentColor(
                    FluentTheme.aliasTokens.neutralForegroundColor[
                        NeutralForegroundColorTokens.Foreground1,
                    ],
                ),
                disabled = fluentColor(
                    FluentTheme.aliasTokens.neutralForegroundColor[
                        NeutralForegroundColorTokens.ForegroundDisable1,
                    ],
                ),
            )

            @Composable
            override fun padding(listItemInfo: ListItemInfo): PaddingValues =
                PaddingValues(horizontal = 12.dp, vertical = 8.dp)

            @Composable
            override fun primaryTextTypography(listItemInfo: ListItemInfo): TextStyle =
                FluentTheme.aliasTokens.typography[TypographyTokens.Body1]

            @Composable
            override fun textOverflow(listItemInfo: ListItemInfo): TextOverflow = TextOverflow.Ellipsis
        }
    }
    ListItem.Item(
        text = text,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        selected = false,
        textMaxLines = 2,
        onClick = onClick,
        primaryTextLeadingContent = icon?.let { vector ->
            {
                Icon(
                    imageVector = vector,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(FluentTokens.MenuIconSize),
                )
            }
        },
        trailingAccessoryContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = if (enabled) roles.accentText else disabledColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        listItemTokens = tokens,
    )
}

/**
 * Fluent ToggleSwitch for interactive switches. A row-hosted switch (callback null) renders
 * the same token-driven track/knob as a static visual so the surrounding row owns the gesture
 * and accessibility node.
 */
@Composable
internal fun FluentToggleSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (onCheckedChange != null) {
        ToggleSwitch(
            modifier = modifier,
            onValueChange = { onCheckedChange(it) },
            enabledSwitch = enabled,
            checkedState = checked,
        )
        return
    }
    val tokens = FluentTheme.controlTokens.tokens[ControlType.ToggleSwitchControlType] as ToggleSwitchTokens
    val info = ToggleSwitchInfo(checked)
    val interactionSource = remember { MutableInteractionSource() }
    val track = tokens.trackColor(info).getColorByState(enabled, checked, interactionSource)
    val knob = tokens.knobColor(info).getColorByState(enabled, checked, interactionSource)
    Box(
        modifier = modifier
            .size(width = tokens.fixedTrackWidth, height = tokens.fixedTrackHeight)
            .clip(CircleShape)
            .background(track)
            .padding(tokens.restPaddingTrack),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(tokens.restKnobDiameter)
                .clip(CircleShape)
                .background(knob),
        )
    }
}

/**
 * Fluent CheckBox drawn from Fluent tokens inside a 40dp row slot: the 20dp box stays the
 * consistent checklist mark whether it is interactive or a row-hosted visual (null callback,
 * when the surrounding row owns the toggle). The slot gives a comfortable press ripple and
 * keeps checkbox rows aligned with switches and icon tiles.
 */
@Composable
internal fun FluentCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = FluentTheme.controlTokens.tokens[ControlType.CheckBoxControlType] as CheckBoxTokens
    val info = CheckBoxInfo(checked)
    val interactionSource = remember { MutableInteractionSource() }
    val visualShape = RoundedCornerShape(tokens.borderRadius(info))
    val background = tokens.backgroundBrush(info).getBrushByState(enabled, checked, interactionSource)
    val iconColor = tokens.iconColor(info).getColorByState(enabled, checked, interactionSource)
    val borders = tokens.borderStroke(info).getBorderStrokeByState(enabled, checked, interactionSource)
    var borderWidth = 0.dp
    var borderBrush: Brush = SolidColor(Color.Transparent)
    borders.forEach { stroke ->
        borderWidth += stroke.width
        borderBrush = stroke.brush
    }
    val slotModifier = if (onCheckedChange != null) {
        modifier
            .size(FluentTokens.ChoiceSlot)
            .clip(RoundedCornerShape(FluentTokens.Corner))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onValueChange = { onCheckedChange(it) },
            )
    } else {
        modifier
            .size(FluentTokens.ChoiceSlot)
            .clearAndSetSemantics { }
    }
    Box(modifier = slotModifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(FluentTokens.ChoiceSize)
                .clip(visualShape)
                .background(background)
                .then(if (borderWidth > 0.dp) Modifier.border(borderWidth, borderBrush, visualShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(tokens.iconSize(info)),
                )
            }
        }
    }
}

/**
 * Fluent RadioButton drawn from Fluent tokens in the same 40dp slot as [FluentCheckbox]:
 * a 20dp ring with the 10dp brand dot when selected. Null callback renders a non-interactive
 * visual for row-hosted radios (the row owns selection).
 */
@Composable
internal fun FluentRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = FluentTheme.controlTokens.tokens[ControlType.RadioButtonControlType] as RadioButtonTokens
    val info = RadioButtonInfo(selected)
    val interactionSource = remember { MutableInteractionSource() }
    val outerBrush = tokens.backgroundBrush(info).getBrushByState(enabled, selected, interactionSource)
    val innerColor = tokens.iconColor(info).getColorByState(enabled, selected, interactionSource)
    val visual: @Composable () -> Unit = {
        Canvas(modifier = Modifier.size(FluentTokens.ChoiceSize)) {
            val stroke = 1.5.dp.toPx()
            drawCircle(
                brush = outerBrush,
                radius = tokens.outerCircleRadius.toPx() - stroke / 2f,
                style = Stroke(stroke),
            )
            if (selected) {
                drawCircle(
                    color = innerColor,
                    radius = tokens.innerCircleRadius.toPx(),
                    style = Fill,
                )
            }
        }
    }
    val slotModifier = if (onClick != null) {
        modifier
            .size(FluentTokens.ChoiceSlot)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick,
            )
    } else {
        modifier
            .size(FluentTokens.ChoiceSlot)
            .clearAndSetSemantics { }
    }
    Box(modifier = slotModifier, contentAlignment = Alignment.Center) {
        visual()
    }
}

/** Fluent Divider wrapper (verticalPadding 8dp, token stroke color). */
@Composable
internal fun FluentDivider(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        com.microsoft.fluentui.tokenized.divider.Divider()
    }
}

/** Fluent bottom-sheet drag handle: 32x4dp pill in the Fluent stroke color, 8dp vertical pad. */
@Composable
internal fun FluentSheetHandle(modifier: Modifier = Modifier) {
    val roles = LocalFluentRoles.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(FluentTokens.SheetHandleWidth)
                .height(FluentTokens.SheetHandleHeight)
                .clip(RoundedCornerShape(50))
                .background(roles.divider),
        )
    }
}

/**
 * Fluent AppBar tokens: the Neutral default paints Background3 while the Fluent skin's top bars
 * and status strip are Background1 (roles.topBar), so unify the surface to Background1 unless
 * the caller passes a skin-specific backdrop (settings use the Canvas page colour so the large
 * page title sits on the same surface as the scrolling content). Large system fonts drop the
 * title/subtitle to shorter Fluent tokens so AppBar's fixed 56dp content band does not clip the
 * single-line title (TabBar/ListItem rows already grow by content).
 */
@Composable
internal fun rememberFluentAppBarTokens(background: Color? = null): AppBarTokens {
    val alias = FluentTheme.aliasTokens
    return remember(alias, background) {
        object : AppBarTokens() {
            @Composable
            override fun backgroundBrush(info: AppBarInfo): Brush = SolidColor(
                background ?: fluentColor(
                    alias.neutralBackgroundColor[NeutralBackgroundColorTokens.Background1],
                ),
            )

            @Composable
            override fun titleTypography(info: AppBarInfo): TextStyle {
                val large = LocalDensity.current.fontScale >= FluentTokens.LargeFontScale
                val token = when {
                    large -> TypographyTokens.Body1Strong
                    info.appBarSize == AppBarSize.Large -> TypographyTokens.Title1
                    info.appBarSize == AppBarSize.Medium -> TypographyTokens.Title2
                    else -> TypographyTokens.Body1Strong
                }
                return alias.typography[token]
            }

            @Composable
            override fun subtitleTypography(info: AppBarInfo): TextStyle {
                val large = LocalDensity.current.fontScale >= FluentTokens.LargeFontScale
                return alias.typography[
                    if (large) TypographyTokens.Caption2 else TypographyTokens.Caption1
                ]
            }

            /** Keep the leftmost top-bar text slightly inward from the screen edge. */
            @Composable
            override fun textPadding(info: AppBarInfo): PaddingValues =
                PaddingValues(start = FluentTokens.TopBarTextStart)
        }
    }
}

/**
 * Fluent choice chip drawn from Fluent tokens. Fluent's own BasicChip clears its semantics to
 * an English "Selected/Not selected" description (and drops the click action), so the wrapper
 * paints the same 8dp neutral chip with BrandBackgroundTint when selected and a localized,
 * proper `Role.Checkbox` selectable node instead.
 */
@Composable
internal fun FluentChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val alias = FluentTheme.aliasTokens
    val roles = LocalFluentRoles.current
    val background = when {
        !enabled -> fluentColor(
            alias.neutralBackgroundColor[NeutralBackgroundColorTokens.BackgroundDisabled],
        )
        selected -> fluentColor(
            alias.brandBackgroundColor[BrandBackgroundColorTokens.BrandBackgroundTint],
        )
        else -> fluentColor(
            alias.neutralBackgroundColor[NeutralBackgroundColorTokens.Background5],
        )
    }
    val contentColor = when {
        !enabled -> fluentColor(
            alias.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundDisable1],
        )
        selected -> fluentColor(
            alias.neutralForegroundColor[NeutralForegroundColorTokens.Foreground1],
        )
        else -> fluentColor(
            alias.neutralForegroundColor[NeutralForegroundColorTokens.Foreground2],
        )
    }
    val shape = RoundedCornerShape(FluentTokens.ChipCorner)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = FluentTokens.ChipHeight)
            .clip(shape)
            .background(background, shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Checkbox,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = if (enabled) roles.accentText else contentColor,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = alias.typography[TypographyTokens.Body2Strong],
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Full-width Fluent radio row for settings cards: 56dp minimum height, 16dp text keyline,
 * Background1Selected highlight when chosen and a trailing Fluent radio (brand ring + dot) so
 * selection never rests on colour alone. [indent] lets nested sub-options (fixed orientation
 * modes) align under their parent label. Dividers between rows stay with the host card.
 */
@Composable
internal fun FluentRadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    indent: Dp = 0.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val roles = LocalFluentRoles.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FluentTokens.RadioRowMinHeight)
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(start = 16.dp + indent, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) scheme.onSurface else roles.textDisabled,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FluentRadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

/**
 * Dialog list row shared by Fluent selection/action dialogs: 52dp minimum height, 16sp label
 * on the dialog's 24dp keyline and either a trailing radio (single-choice lists) or a trailing
 * chevron (action lists). Keeping the rows at the dialog padding avoids the double inset that
 * came from nesting menu rows inside the dialog body.
 */
@Composable
internal fun FluentDialogListRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    showChevron: Boolean = false,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val roles = LocalFluentRoles.current
    val interaction = if (selected != null) {
        Modifier.selectable(
            selected = selected,
            enabled = enabled,
            role = Role.RadioButton,
            onClick = onClick,
        )
    } else {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FluentTokens.DialogOptionMinHeight)
            .then(interaction)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) scheme.onSurface else roles.textDisabled,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected != null) {
            FluentRadioButton(selected = selected, onClick = null, enabled = enabled)
        } else if (showChevron) {
            Icon(
                imageVector = if (LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) {
                    Icons.Filled.ChevronLeft
                } else {
                    Icons.Filled.ChevronRight
                },
                contentDescription = null,
                tint = if (enabled) roles.textSecondary else roles.textDisabled,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
