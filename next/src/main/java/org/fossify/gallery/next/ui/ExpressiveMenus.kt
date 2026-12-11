package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CheckableDropdownMenuItem
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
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

/**
 * Thin wrappers around Material 3 Expressive menu APIs so call sites stay readable.
 * Prefer these over the legacy [androidx.compose.material3.DropdownMenu] shell.
 */
@Composable
fun ExpressiveDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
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

@Composable
fun ExpressiveMenuGroup(
    index: Int,
    count: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenuGroup(
        shapes = MenuDefaults.groupShape(index, count),
        content = content,
    )
}

/**
 * One section of a menu: its own cluster, one surface step above the popup (D064).
 *
 * Material 3 Expressive draws each group as a rounded cluster on the menu container, and that
 * step is the only thing telling one group from the next once the captions are gone. The group
 * carries the surface instead of the individual items so the trailing/leading item shapes keep
 * their rounded cluster outline.
 */
@Composable
fun ExpressiveMenuSection(
    index: Int,
    count: Int,
    grouped: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!grouped) {
        Column(content = content)
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MenuDefaults.groupShape(index, count).shape)
            .background(MenuDefaults.groupStandardContainerColor),
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index, count),
            content = content,
        )
    }
}

@Composable
fun ExpressiveMenuGroupGap() {
    Spacer(modifier = Modifier.height(MenuDefaults.GroupSpacing))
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

@Composable
fun ExpressiveCheckableItem(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    text: String,
    icon: ImageVector,
    index: Int,
    count: Int,
) {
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
