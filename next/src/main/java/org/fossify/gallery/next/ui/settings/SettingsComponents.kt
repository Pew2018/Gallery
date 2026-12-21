package org.fossify.gallery.next.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Surface as M2Surface
import androidx.compose.material.Text as M2Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.ui.AppRadioButton
import org.fossify.gallery.next.ui.AppSwitch
import org.fossify.gallery.next.ui.HierarchicalDismissController
import org.fossify.gallery.next.ui.LocalHierarchicalDismissController
import org.fossify.gallery.next.ui.AppAlertDialog
import org.fossify.gallery.next.ui.AppDialogButton
import org.fossify.gallery.next.ui.AppOutlinedTextField
import org.fossify.gallery.next.ui.AppIconButton
import org.fossify.gallery.next.ui.LocalM2Roles
import org.fossify.gallery.next.ui.M2Tokens
import org.fossify.gallery.next.ui.M2TopBarSlotLocals
import org.fossify.gallery.next.ui.FluentCard
import org.fossify.gallery.next.ui.FluentDialogListRow
import org.fossify.gallery.next.ui.FluentIconWell
import org.fossify.gallery.next.ui.FluentRadioRow
import org.fossify.gallery.next.ui.FluentSectionDivider
import org.fossify.gallery.next.ui.FluentTokens
import org.fossify.gallery.next.ui.LocalFluentRoles
import org.fossify.gallery.next.ui.fluentColor
import com.microsoft.fluentui.theme.FluentTheme
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralBackgroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.TypographyTokens
import com.microsoft.fluentui.theme.token.FluentIcon
import com.microsoft.fluentui.theme.token.FluentStyle
import com.microsoft.fluentui.theme.token.StateBrush
import com.microsoft.fluentui.theme.token.StateColor
import com.microsoft.fluentui.theme.token.controlTokens.AppBarSize
import com.microsoft.fluentui.theme.token.controlTokens.ListItemInfo
import com.microsoft.fluentui.theme.token.controlTokens.ListItemTokens
import com.microsoft.fluentui.tokenized.AppBar as FluentAppBar
import com.microsoft.fluentui.tokenized.listitem.ListItem as FluentListItem

/**
 * Top-bar back. A present controller plays that card's settle.
 * Falling through to [onBackClick] would remove the page in one frame.
 * An unbound controller does not fall through either.
 */
internal fun dispatchSettingsUp(
    controller: HierarchicalDismissController?,
    onBackClick: () -> Unit,
) {
    if (controller != null) {
        controller.dismiss()
    } else {
        onBackClick()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String,
    onBackClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    val dismissController = LocalHierarchicalDismissController.current
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // MD2 standard app bar on the neutral surface (no seed coloring): 56dp bar with 4dp
        // elevation, 48dp navigation target and a 20sp Medium ink title on the 72dp keyline.
        val roles = LocalM2Roles.current
        M2Surface(
            color = roles.settingsTopBar,
            contentColor = roles.onSettingsTopBar,
            elevation = M2Tokens.TopBarElevation,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(roles.settingsStatusBar),
                )
                M2TopBarSlotLocals {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(M2Tokens.TopBarHeight)
                            .background(roles.settingsTopBar)
                            .padding(start = 4.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconButton(onClick = { dispatchSettingsUp(dismissController, onBackClick) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.settings_back),
                            )
                        }
                        M2Text(
                            text = title,
                            style = M2MaterialTheme.typography.h6,
                            color = roles.onSettingsTopBar,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 20.dp),
                        )
                    }
                }
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        val roles = LocalFluentRoles.current
        val backLabel = stringResource(R.string.settings_back)
        val onUp: () -> Unit = { dispatchSettingsUp(dismissController, onBackClick) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(roles.settingsTopBar),
        ) {
            // Fluent AppBar has no windowInsets parameter; paint the status-bar strip first.
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(roles.settingsStatusBar),
            )
            FluentAppBar(
                title = title,
                appBarSize = AppBarSize.Large,
                style = FluentStyle.Neutral,
                navigationIcon = FluentIcon(
                    light = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = backLabel,
                    // Fluent's own Icon ignores the vector's auto-mirror flag unless asked.
                    flipOnRtl = true,
                    onClick = onUp,
                ),
                appBarTokens = org.fossify.gallery.next.ui.rememberFluentAppBarTokens(
                    background = roles.settingsTopBar,
                ),
            )
        }
        return
    }
    LargeTopAppBar(
        expandedHeight = 152.dp,
        title = { Text(text = title) },
        navigationIcon = {
            IconButton(onClick = { dispatchSettingsUp(dismissController, onBackClick) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.settings_back),
                )
            }
        },
        colors = TopAppBarDefaults.largeTopAppBarColors(
            containerColor = containerColor,
            scrolledContainerColor = containerColor,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

/** Tonal container that groups related preference rows without elevation shadows. */
@Composable
fun AppSettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // TiebaLite-style Material 2 settings are a flat list on the page surface: section
        // headers and dividers carry the grouping instead of raised rounded cards.
        Column(modifier = modifier.fillMaxWidth(), content = content)
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentCard(
            modifier = modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = FluentTokens.SettingsCardMarginVertical,
                ),
            content = content,
        )
        return
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/**
 * Windows 11-style settings section. On the Fluent skin the group title sits outside the card
 * on the Canvas page backdrop (Body1Strong, 16dp left keyline, optional trailing value such as
 * the selected palette name) and the rows live in one FluentCard. M2 and M3E keep the original
 * "header inside the tonal card" markup unchanged.
 */
@Composable
fun AppSettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        val roles = LocalFluentRoles.current
        val titleStyle = FluentTheme.aliasTokens.typography[TypographyTokens.Body1Strong]
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = FluentTokens.SectionTopSpacing),
        ) {
            if (title.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = FluentTokens.SectionHeaderBottom,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = titleStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (!value.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall,
                            color = roles.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            FluentCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                content = content,
            )
        }
        return
    }
    AppSettingsCard(modifier = modifier) {
        PreferenceGroupHeader(title = title)
        content()
    }
}

/** MD2 1dp 12% divider between settings rows; a no-op for the M3E skin. */
@Composable
fun SettingsDivider(
    modifier: Modifier = Modifier,
    /** Fluent only: start inset of the hairline so it clears leading icons. */
    startInset: androidx.compose.ui.unit.Dp = 16.dp,
) {
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        FluentSectionDivider(modifier = modifier, startInset = startInset)
        return
    }
    if (LocalThemeStyle.current != ThemeStyle.Material2) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalM2Roles.current.divider),
    )
}

@Composable
fun NavigationBarsSpacer(modifier: Modifier = Modifier) {
    Spacer(modifier = modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

@Composable
fun PreferenceGroupHeader(title: String, modifier: Modifier = Modifier) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // TiebaLite GroupHeader: 12sp Medium accent label above each flat settings group.
        M2Text(
            text = title,
            style = TextStyle(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
            ),
            color = LocalM2Roles.current.accentText,
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
        return
    }
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

/**
 * Fluent settings row tokens: Background1Pressed press state, 16/12 padding, Body1 title
 * (Body1Strong when [emphasized]) and Caption1 summary, so rows inside the cards read as one
 * Fluent list. [titleColor] carries the DangerForeground1 ink for destructive action rows.
 */
@Composable
private fun rememberFluentSettingsRowTokens(
    emphasized: Boolean,
    titleColor: Color?,
): ListItemTokens {
    val alias = FluentTheme.aliasTokens
    return remember(alias, emphasized, titleColor) {
        object : ListItemTokens() {
            @Composable
            override fun backgroundBrush(listItemInfo: ListItemInfo): StateBrush = StateBrush(
                rest = SolidColor(Color.Transparent),
                pressed = SolidColor(
                    fluentColor(
                        alias.neutralBackgroundColor[NeutralBackgroundColorTokens.Background1Pressed],
                    ),
                ),
                disabled = SolidColor(Color.Transparent),
            )

            @Composable
            override fun padding(listItemInfo: ListItemInfo): PaddingValues =
                PaddingValues(
                    horizontal = 16.dp,
                    vertical = FluentTokens.SettingsRowPaddingVertical,
                )

            @Composable
            override fun primaryTextColor(listItemInfo: ListItemInfo): StateColor = StateColor(
                rest = titleColor ?: fluentColor(
                    alias.neutralForegroundColor[NeutralForegroundColorTokens.Foreground1],
                ),
                disabled = fluentColor(
                    alias.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundDisable1],
                ),
            )

            @Composable
            override fun subTextColor(listItemInfo: ListItemInfo): StateColor = StateColor(
                rest = fluentColor(
                    alias.neutralForegroundColor[NeutralForegroundColorTokens.Foreground2],
                ),
                disabled = fluentColor(
                    alias.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundDisable1],
                ),
            )

            @Composable
            override fun primaryTextTypography(listItemInfo: ListItemInfo): TextStyle =
                alias.typography[
                    if (emphasized) TypographyTokens.Body1Strong else TypographyTokens.Body1,
                ]

            @Composable
            override fun subTextTypography(listItemInfo: ListItemInfo): TextStyle =
                alias.typography[TypographyTokens.Caption1]

            @Composable
            override fun textOverflow(listItemInfo: ListItemInfo): TextOverflow = TextOverflow.Ellipsis
        }
    }
}

/** Trailing navigation chevron (20dp, Foreground2, RTL aware) for Fluent settings rows. */
@Composable
private fun FluentChevronGlyph(enabled: Boolean = true) {
    val roles = LocalFluentRoles.current
    Icon(
        imageVector = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
            Icons.Filled.ChevronLeft
        } else {
            Icons.Filled.ChevronRight
        },
        contentDescription = null,
        tint = if (enabled) roles.textSecondary else roles.textDisabled,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun SettingsItemRow(
    icon: ImageVector?,
    title: String,
    description: String?,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    clickRole: Role? = null,
    toggleState: Boolean? = null,
    iconWell: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
    /** Fluent only: navigation chevron at the trailing edge. */
    showChevron: Boolean = false,
    /** Fluent only: Body1Strong title for top-level home categories. */
    emphasized: Boolean = false,
    /** Fluent only: ink override (DangerForeground1 for destructive action rows). */
    titleColorOverride: Color? = null,
) {
    val titleColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    val descriptionColor = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    val rowInteraction = when {
        toggleState != null -> Modifier.toggleable(
            value = toggleState,
            enabled = enabled && onClick != null,
            role = clickRole,
            onValueChange = { onClick?.invoke() },
        )
        onClick != null -> Modifier.clickable(enabled = enabled, onClick = onClick, role = clickRole)
        else -> Modifier
    }
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // TiebaLite PrefsListItem: 56/72dp row, 16dp outer padding, a 36dp accent glyph in a
        // 56dp keyline slot, 16sp subtitle1 title over 14sp body2 summary and a 24dp gap before
        // trailing controls. Same click/toggle semantics and callbacks as the M3 ListItem.
        val m2 = M2MaterialTheme.colors
        val m2TitleColor = if (enabled) {
            m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
        } else {
            m2.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
        }
        val m2DescriptionColor = if (enabled) {
            m2.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
        } else {
            m2.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
        }
        Row(
            modifier = modifier
                .fillMaxWidth()
                .then(rowInteraction)
                .heightIn(
                    min = if (description.isNullOrEmpty()) {
                        M2Tokens.SettingsRowHeight
                    } else {
                        M2Tokens.SettingsDualRowHeight
                    },
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier.width(M2Tokens.SettingsIconSlot),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier.size(M2Tokens.SettingsIconSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = if (enabled) {
                                m2.secondary
                            } else {
                                m2.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
                            },
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                M2Text(
                    text = title,
                    color = m2TitleColor,
                    style = M2MaterialTheme.typography.subtitle1,
                )
                if (!description.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    M2Text(
                        text = description,
                        color = m2DescriptionColor,
                        style = M2MaterialTheme.typography.body2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(24.dp))
                trailing()
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        val roles = LocalFluentRoles.current
        val trailingSlot: (@Composable () -> Unit)? = trailing ?: if (showChevron) {
            { FluentChevronGlyph(enabled = enabled) }
        } else {
            null
        }
        FluentListItem.Item(
            text = title,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = FluentTokens.settingsRowMinHeight(!description.isNullOrEmpty()))
                .then(rowInteraction),
            subText = description?.takeIf { it.isNotEmpty() },
            enabled = enabled,
            selected = false,
            textMaxLines = 2,
            subTextMaxLines = 2,
            leadingAccessoryContent = icon?.let { image ->
                {
                    if (iconWell) {
                        FluentIconWell(image = image, enabled = enabled)
                    } else {
                        Icon(
                            imageVector = image,
                            contentDescription = null,
                            modifier = Modifier.size(FluentTokens.SettingsIconSize),
                            tint = if (enabled) roles.textSecondary else roles.textDisabled,
                        )
                    }
                }
            },
            trailingAccessoryContent = trailingSlot,
            listItemTokens = rememberFluentSettingsRowTokens(
                emphasized = emphasized,
                titleColor = titleColorOverride,
            ),
        )
        return
    }
    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .then(rowInteraction),
        enabled = enabled,
        leadingContent = icon?.let { image ->
            {
                if (iconWell) {
                    SettingsIconWellIcon(
                        image = image,
                        enabled = enabled,
                    )
                } else {
                    Icon(
                        imageVector = image,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = if (enabled) MaterialTheme.colorScheme.primary else titleColor,
                    )
                }
            }
        },
        trailingContent = trailing,
        supportingContent = if (!description.isNullOrEmpty()) {
            {
                Text(
                    text = description,
                    color = descriptionColor,
                    maxLines = 2,
                )
            }
        } else {
            null
        },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
        ),
        content = {
            Text(text = title, color = titleColor)
        },
    )
}

@Composable
fun SettingsEditItem(
    title: String,
    value: String,
    onValueChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    keyboardNumber: Boolean = false,
) {
    var showDialog by remember { mutableStateOf(false) }
    val description = if (isPassword) {
        if (value.isEmpty()) null else "******"
    } else {
        value.ifEmpty { null }
    }
    SettingsItemRow(
        icon = icon,
        title = title,
        description = description,
        enabled = enabled,
        onClick = if (enabled) {
            { showDialog = true }
        } else {
            null
        },
        modifier = modifier,
    )
    if (showDialog) {
        var text by remember { mutableStateOf(value) }
        InputDialog(
            title = title,
            fields = listOf(
                InputField(
                    label = title,
                    value = text,
                    keyboardOptions = if (keyboardNumber) {
                        KeyboardOptions(keyboardType = KeyboardType.Number)
                    } else {
                        KeyboardOptions.Default
                    },
                ),
            ),
            onFieldChange = { _, next -> text = next },
            confirmText = stringResource(R.string.action_ok),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                showDialog = false
                onValueChanged(text)
            },
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
fun SettingsListItem(
    title: String,
    entries: List<String>,
    values: List<String>,
    selectedValue: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    showNavigationChevron: Boolean = false,
    /** Overrides the trailing summary; defaults to the selected option's label. */
    summary: String? = null,
) {
    var showDialog by remember { mutableStateOf(false) }
    val options = entries.zip(values)
    val selectedOption = options.find { it.second == selectedValue } ?: options.firstOrNull()
    val summaryText = summary ?: selectedOption?.first.orEmpty()
    val showChevron = showNavigationChevron && LocalThemeStyle.current != ThemeStyle.Material2
    val fluentChevron = LocalThemeStyle.current == ThemeStyle.Fluent
    SettingsItemRow(
        icon = icon,
        title = title,
        description = summaryText.ifEmpty { null },
        enabled = enabled,
        onClick = if (enabled) {
            { showDialog = true }
        } else {
            null
        },
        modifier = modifier,
        showChevron = showChevron && fluentChevron,
        trailing = if (showChevron && !fluentChevron) {
            {
                Box(
                    modifier = Modifier.width(52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (LocalLayoutDirection.current == LayoutDirection.Rtl) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = if (enabled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        },
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        } else {
            null
        },
    )
    if (showDialog) {
        SelectListDialog(
            title = title,
            options = options,
            optionText = { it.first },
            selectedOption = selectedOption,
            onSelected = { option ->
                showDialog = false
                onSelected(option.second)
            },
            onDismiss = { showDialog = false },
            showRadio = true,
        )
    }
}

@Composable
fun SettingsMenuItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    iconWell: Boolean = false,
    /** Fluent only: trailing navigation chevron. */
    showChevron: Boolean = false,
    /** Fluent only: Body1Strong title for top-level home categories. */
    emphasized: Boolean = false,
    /** Fluent only: destructive ink (DangerForeground1). */
    danger: Boolean = false,
) {
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    val roles = LocalFluentRoles.current
    val fluentTrailing: (@Composable () -> Unit)? = if (fluent && (danger || showChevron)) {
        {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (danger) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = roles.dangerText,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    FluentChevronGlyph()
                }
            }
        }
    } else {
        null
    }
    SettingsItemRow(
        icon = icon,
        title = title,
        description = subtitle,
        enabled = true,
        onClick = onClick,
        modifier = modifier,
        iconWell = iconWell,
        trailing = fluentTrailing,
        emphasized = emphasized,
        titleColorOverride = if (fluent && danger) roles.dangerText else null,
    )
}

/** 40dp circle. Every settings-home icon uses the same secondary container. */
@Composable
private fun SettingsIconWellIcon(
    image: ImageVector,
    enabled: Boolean,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // M2 settings icons are plain accent glyphs, not tonal circles.
        val m2 = M2MaterialTheme.colors
        Icon(
            imageVector = image,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (enabled) {
                LocalM2Roles.current.accentText
            } else {
                m2.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
            },
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    val container = scheme.secondaryContainer
    val content = scheme.onSecondaryContainer
    val alpha = if (enabled) 1f else 0.38f
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(container.copy(alpha = alpha)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = image,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = content.copy(alpha = alpha),
        )
    }
}

@Composable
fun SettingsSwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    summary: String? = null,
    enabled: Boolean = true,
) {
    SettingsItemRow(
        icon = icon,
        title = title,
        description = summary,
        enabled = enabled,
        onClick = if (enabled) {
            { onCheckedChange(!checked) }
        } else {
            null
        },
        modifier = modifier,
        clickRole = Role.Switch,
        toggleState = checked,
        trailing = {
            val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
            AppSwitch(
                checked = checked,
                // Fluent's toggle switch is token-drawn as a static visual here so the whole row
                // stays the single toggleable target (same click, ripple and semantics).
                onCheckedChange = if (fluent) null else onCheckedChange,
                enabled = enabled,
                modifier = Modifier.clearAndSetSemantics {},
            )
        },
    )
}

data class InputField(
    val label: String,
    val value: String,
    val singleLine: Boolean = true,
    val keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
)

@Composable
fun InputDialog(
    title: String,
    fields: List<InputField>,
    onFieldChange: (Int, String) -> Unit,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    val confirmOnce = {
        if (!confirming) {
            confirming = true
            onConfirm()
        }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                fields.forEachIndexed { index, field ->
                    AppOutlinedTextField(
                        value = field.value,
                        onValueChange = { onFieldChange(index, it) },
                        label = { Text(field.label) },
                        fluentLabel = field.label,
                        singleLine = field.singleLine,
                        keyboardOptions = field.keyboardOptions,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            AppDialogButton(onClick = confirmOnce) { Text(confirmText) }
        },
        dismissButton = {
            AppDialogButton(onClick = onDismiss) { Text(dismissText) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

/**
 * When [showRadio] is true, each row is a radio. Otherwise the row is a plain click.
 * [selectedOption] highlights the current row only when [showRadio] is true.
 */
@Composable
fun <T> SelectListDialog(
    options: List<T>,
    optionText: @Composable (T) -> String,
    onSelected: (T) -> Unit,
    onDismiss: () -> Unit,
    title: String? = null,
    selectedOption: T? = null,
    showRadio: Boolean = false,
) {
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = {
            if (fluent) {
                // Fluent single-choice / action list: 52dp rows on the dialog's 24dp keyline,
                // trailing radio for single-choice or chevron for action lists.
                LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                    items(options) { option ->
                        val text = optionText(option)
                        if (showRadio) {
                            FluentDialogListRow(
                                label = text,
                                selected = option == selectedOption,
                                onClick = { onSelected(option) },
                            )
                        } else {
                            FluentDialogListRow(
                                label = text,
                                showChevron = true,
                                onClick = { onSelected(option) },
                            )
                        }
                    }
                }
            } else if (material2) {
                // TiebaLite ListSinglePicker: 56dp rows, 10% accent highlight on the current
                // item, accent bold label and a trailing check instead of a radio column.
                val m2 = M2MaterialTheme.colors
                val roles = LocalM2Roles.current
                val accent = roles.accentText
                LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                    items(options) { option ->
                        val isSelected = showRadio && option == selectedOption
                        val rowModifier = if (showRadio) {
                            Modifier.selectable(
                                selected = isSelected,
                                onClick = { onSelected(option) },
                                role = Role.RadioButton,
                            )
                        } else {
                            Modifier.clickable { onSelected(option) }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSelected) roles.selectedBg else Color.Transparent,
                                )
                                .then(rowModifier)
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            M2Text(
                                text = optionText(option),
                                color = if (isSelected) {
                                    roles.onSelectedBg
                                } else {
                                    m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
                                },
                                style = TextStyle(
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    letterSpacing = 0.15.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(16.dp))
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 480.dp)) {
                    items(options) { option ->
                        val isSelected = option == selectedOption
                        val rowModifier = if (showRadio) {
                            Modifier.selectable(
                                selected = isSelected,
                                onClick = { onSelected(option) },
                                role = Role.RadioButton,
                            )
                        } else {
                            Modifier.clickable { onSelected(option) }
                        }
                        val selectedBackground = showRadio && isSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(MaterialTheme.shapes.large)
                                .background(
                                    if (selectedBackground) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .then(rowModifier)
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showRadio) {
                                AppRadioButton(selected = isSelected, onClick = null)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = optionText(option),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AppDialogButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        m2FullBleedText = material2,
    )
}


/**
 * TiebaLite CustomColorPickerContent: a 40dp circular preview beside the HEX field, with
 * inline validation. The row itself follows the flat settings list.
 */
@Composable
fun SettingsColorEditItem(
    title: String,
    value: String,
    onValueChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Fluent only: live brand swatch (falls back to the bridge primary) beside the title. */
    swatch: Color? = null,
) {
    var showDialog by remember { mutableStateOf(false) }
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    val fluentSwatch = swatch ?: MaterialTheme.colorScheme.primary
    val fluentBorder = LocalFluentRoles.current.textDisabled
    SettingsItemRow(
        icon = null,
        title = title,
        description = value.ifEmpty { null },
        enabled = true,
        onClick = { showDialog = true },
        modifier = modifier,
        trailing = if (fluent) {
            {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(fluentSwatch)
                        .border(1.dp, fluentBorder, CircleShape)
                        .clearAndSetSemantics { },
                )
            }
        } else {
            null
        },
    )
    if (showDialog) {
        var text by remember(value) { mutableStateOf(value) }
        val parsed = ThemeColorUtils.parseAccentHex(text)
        val m2 = M2MaterialTheme.colors
        val scheme = MaterialTheme.colorScheme
        val fallback = if (fluent) {
            scheme.onSurface.copy(alpha = 0.12f)
        } else {
            m2.onSurface.copy(alpha = 0.12f)
        }
        val borderColor = if (fluent) scheme.outlineVariant else m2.onSurface.copy(alpha = 0.12f)
        val invalidHex = text.isNotEmpty() && parsed == null
        AppAlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(title) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val preview = parsed?.let { Color(it) } ?: fallback
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(preview)
                                .border(
                                    width = 1.dp,
                                    color = borderColor,
                                    shape = CircleShape,
                                ),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        AppOutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text(stringResource(R.string.edit_color_hex)) },
                            fluentLabel = stringResource(R.string.edit_color_hex),
                            singleLine = true,
                            isError = invalidHex,
                            fluentErrorText = if (invalidHex) {
                                stringResource(R.string.error_invalid_accent_hex)
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    // Fluent TextField renders the error line itself; keep the external line for
                    // the M3E and M2 skins only.
                    if (invalidHex && !fluent) {
                        Text(
                            text = stringResource(R.string.error_invalid_accent_hex),
                            color = m2.error,
                            style = M2MaterialTheme.typography.caption,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        showDialog = false
                        onValueChanged(text)
                    },
                    enabled = parsed != null,
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                AppDialogButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
