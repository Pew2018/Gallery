package org.fossify.gallery.next.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.ui.AppRadioButton
import org.fossify.gallery.next.ui.AppSwitch
import org.fossify.gallery.next.ui.HierarchicalDismissController
import org.fossify.gallery.next.ui.LocalHierarchicalDismissController
import org.fossify.gallery.next.ui.AppAlertDialog
import org.fossify.gallery.next.ui.AppDialogButton
import org.fossify.gallery.next.ui.AppOutlinedTextField
import org.fossify.gallery.next.ui.AppIconButton
import org.fossify.gallery.next.ui.M2Tokens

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
        // MD2 standard app bar: 56dp high, 4dp elevation, 48dp navigation target and a
        // 20sp Medium 87% title on the 72dp keyline when a back icon is present.
        val m2Colors = M2MaterialTheme.colors
        M2Surface(
            color = containerColor,
            contentColor = m2Colors.onSurface,
            elevation = M2Tokens.TopBarElevation,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(M2Tokens.TopBarHeight)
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
                        color = m2Colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 20.dp),
                    )
                }
            }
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
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val cardColor = if (material2) {
        if (LocalDarkTheme.current) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        }
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = if (material2) RoundedCornerShape(4.dp) else MaterialTheme.shapes.extraLarge,
        color = cardColor,
        shadowElevation = if (material2) 1.dp else 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/** MD2 1dp 12% divider between settings rows; a no-op for the M3E skin. */
@Composable
fun SettingsDivider(modifier: Modifier = Modifier) {
    if (LocalThemeStyle.current != ThemeStyle.Material2) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
    )
}

@Composable
fun NavigationBarsSpacer(modifier: Modifier = Modifier) {
    Spacer(modifier = modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

@Composable
fun PreferenceGroupHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = if (LocalThemeStyle.current == ThemeStyle.Material2) {
            MaterialTheme.typography.labelLarge
        } else {
            MaterialTheme.typography.titleSmall
        },
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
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
        // M2 settings row: plain primary icon, 16dp leading padding, 16sp title over 14sp
        // summary. Same click/toggle semantics and callbacks as the M3 ListItem below.
        Row(
            modifier = modifier
                .fillMaxWidth()
                .then(rowInteraction)
                .heightIn(min = if (description.isNullOrEmpty()) 56.dp else 72.dp)
                .padding(
                    horizontal = 16.dp,
                    vertical = if (description.isNullOrEmpty()) 8.dp else 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                if (iconWell) {
                    SettingsIconWellIcon(image = icon, enabled = enabled)
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = if (enabled) MaterialTheme.colorScheme.primary else titleColor,
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = titleColor,
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (!description.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = description,
                        color = descriptionColor,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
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
) {
    var showDialog by remember { mutableStateOf(false) }
    val options = entries.zip(values)
    val selectedOption = options.find { it.second == selectedValue } ?: options.firstOrNull()
    val summary = selectedOption?.first.orEmpty()
    SettingsItemRow(
        icon = icon,
        title = title,
        description = summary.ifEmpty { null },
        enabled = enabled,
        onClick = if (enabled) {
            { showDialog = true }
        } else {
            null
        },
        modifier = modifier,
        trailing = if (showNavigationChevron) {
            {
                Box(modifier = Modifier.width(52.dp), contentAlignment = Alignment.Center) {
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
) {
    SettingsItemRow(
        icon = icon,
        title = title,
        description = subtitle,
        enabled = true,
        onClick = onClick,
        modifier = modifier,
        iconWell = iconWell,
    )
}

/** 40dp circle. Every settings-home icon uses the same secondary container. */
@Composable
private fun SettingsIconWellIcon(
    image: ImageVector,
    enabled: Boolean,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // M2 settings icons are plain primary glyphs, not tonal circles.
        Icon(
            imageVector = image,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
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
            AppSwitch(
                checked = checked,
                onCheckedChange = null,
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
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = {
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
                    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
                    val selectedBackground = showRadio && isSelected && !material2
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (material2) {
                                    Modifier.heightIn(min = 48.dp)
                                } else {
                                    Modifier.padding(vertical = 2.dp)
                                },
                            )
                            .clip(
                                if (material2) {
                                    RoundedCornerShape(4.dp)
                                } else {
                                    MaterialTheme.shapes.large
                                },
                            )
                            .background(
                                if (selectedBackground) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    Color.Transparent
                                },
                            )
                            .then(rowModifier)
                            .padding(
                                vertical = if (material2) 0.dp else 10.dp,
                                horizontal = if (material2) 0.dp else 8.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showRadio) {
                            AppRadioButton(selected = isSelected, onClick = null)
                            Spacer(modifier = Modifier.width(if (material2) 12.dp else 8.dp))
                        }
                        Text(
                            text = optionText(option),
                            style = if (material2) {
                                MaterialTheme.typography.bodyLarge
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            modifier = Modifier.weight(1f),
                        )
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
    )
}
