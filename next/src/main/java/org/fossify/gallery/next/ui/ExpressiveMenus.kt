package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CheckableDropdownMenuItem
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.Divider as M2Divider
import androidx.compose.material.DropdownMenu as M2DropdownMenu
import androidx.compose.material.DropdownMenuItem as M2DropdownMenuItem
import androidx.compose.material.Icon as M2Icon
import androidx.compose.material.Text as M2Text

/**
 * Thin wrappers around Material 3 Expressive menu APIs so call sites stay readable.
 * Prefer these over the legacy [androidx.compose.material3.DropdownMenu] shell.
 *
 * When the Material 2 skin is selected, the same call sites render real
 * `androidx.compose.material` menus instead; the M3E branch is the original code path.
 */
@Composable
fun ExpressiveDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
        ) {
            content()
        }
        return
    }
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) {
        // The popup only provides a window — it draws no surface. Without this container
        // every part that is not a group slab (the header, the gaps between groups, the
        // padding) was transparent, and the page showed through the menu (D072). It is also
        // where the menu's elevation and outline live, so the groups get a real backdrop to
        // step up from.
        Surface(
            // Not MenuDefaults.shape: that token is CornerExtraSmall (4dp), and the group
            // clusters are drawn with the theme's medium radius. A 4dp container would clip
            // every cluster corner and flatten the whole menu into a plain rectangle.
            shape = MaterialTheme.shapes.medium,
            color = MenuDefaults.containerColor,
            shadowElevation = MenuDefaults.ShadowElevation,
        ) {
            Column(content = content)
        }
    }
}

/**
 * Popup shell for the selection bar's custom overflow content. M3E uses the bare
 * [DropdownMenuPopup] (its single [DropdownMenuGroup] paints the surface); M2 uses the
 * real Material 2 [M2DropdownMenu] shell.
 */
@Composable
fun AppDropdownMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
        ) {
            content()
        }
    } else {
        DropdownMenuPopup(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            content = content,
        )
    }
}

@Composable
fun ExpressiveMenuGroup(
    index: Int,
    count: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        Column(content = content)
        return
    }
    DropdownMenuGroup(
        shapes = MenuDefaults.groupShape(index, count),
        content = content,
    )
}

@Composable
fun ExpressiveMenuGroupGap() {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2Divider(modifier = Modifier.padding(vertical = 8.dp))
        return
    }
    Spacer(modifier = Modifier.height(MenuDefaults.GroupSpacing))
}

/** Section divider used inside the single overflow menu; styled per skin. */
@Composable
internal fun ExpressiveMenuSectionDivider() {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2Divider(modifier = Modifier.padding(vertical = 8.dp))
    } else {
        HorizontalDivider(
            modifier = Modifier.padding(MenuDefaults.HorizontalDividerPadding),
        )
    }
}

@Composable
private fun MenuLeadingIcon(icon: ImageVector, tint: Color = Color.Unspecified) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (tint == Color.Unspecified) LocalContentColor.current else tint,
        modifier = Modifier.size(MenuDefaults.LeadingIconSize),
    )
}

/**
 * Row content shared by the M2 menu items: leading icon, label, optional trailing
 * checkmark standing in for M2's selected state. M2's own [M2Text] picks up the
 * subtitle1 style provided by `DropdownMenuItem` inside the nested M2 theme.
 */
@Composable
private fun RowScope.M2MenuRow(
    text: String,
    icon: ImageVector?,
    enabled: Boolean = true,
    color: Color? = null,
    checked: Boolean = false,
) {
    val base = color ?: LocalContentColor.current
    val tint = if (enabled) base else base.copy(alpha = 0.38f)
    if (icon != null) {
        M2Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(MenuDefaults.LeadingIconSize),
        )
        Spacer(modifier = Modifier.width(12.dp))
    }
    M2Text(
        text = text,
        color = tint,
        modifier = Modifier.weight(1f),
    )
    if (checked) {
        M2Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun ExpressiveCheckableItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    text: String,
    icon: ImageVector,
    index: Int,
    count: Int,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2DropdownMenuItem(onClick = { onCheckedChange(!checked) }) {
            M2MenuRow(text = text, icon = icon, checked = checked)
        }
        return
    }
    CheckableDropdownMenuItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        text = { Text(text = text) },
        shapes = MenuDefaults.itemShape(index, count),
        leadingIcon = { MenuLeadingIcon(icon) },
        checkedLeadingIcon = { MenuLeadingIcon(icon) },
    )
}

@Composable
fun ExpressiveSelectableItem(
    selected: Boolean,
    onClick: () -> Unit,
    text: String,
    icon: ImageVector,
    index: Int,
    count: Int,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2DropdownMenuItem(onClick = onClick) {
            M2MenuRow(text = text, icon = icon, checked = selected)
        }
        return
    }
    SelectableDropdownMenuItem(
        selected = selected,
        onClick = onClick,
        text = { Text(text = text) },
        shapes = MenuDefaults.itemShape(index, count),
        leadingIcon = { MenuLeadingIcon(icon) },
        selectedLeadingIcon = { MenuLeadingIcon(icon) },
    )
}

@Composable
fun ExpressiveActionItem(
    onClick: () -> Unit,
    text: String,
    icon: ImageVector?,
    index: Int,
    count: Int,
    enabled: Boolean = true,
    /** Explicit foreground for rows that must read as destructive. */
    color: Color? = null,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        M2DropdownMenuItem(onClick = onClick, enabled = enabled) {
            M2MenuRow(text = text, icon = icon, enabled = enabled, color = color)
        }
        return
    }
    val shape = when {
        count <= 1 -> MenuDefaults.standaloneItemShape
        index == 0 -> MenuDefaults.leadingItemShape
        index == count - 1 -> MenuDefaults.trailingItemShape
        else -> MenuDefaults.middleItemShape
    }
    DropdownMenuItem(
        onClick = onClick,
        text = {
            if (color == null) {
                Text(text = text)
            } else {
                Text(text = text, color = color)
            }
        },
        shape = shape,
        enabled = enabled,
        leadingIcon = icon?.let { vector -> { MenuLeadingIcon(vector, color ?: Color.Unspecified) } },
    )
}
