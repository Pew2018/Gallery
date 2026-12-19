package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.ChipDefaults as M2ChipDefaults
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.FilterChip as M2FilterChip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.RadioButton as M2RadioButton
import androidx.compose.material.RadioButtonDefaults as M2RadioButtonDefaults
import androidx.compose.material.Text as M2Text
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

// Material 2-only list / navigation controls used by the M2 branches. None of these have an
// M3E branch: M3E keeps its original expressive components at the call sites.

/** One tab label and optional leading icon. */
data class M2TabItem(
    val label: String,
    val icon: (@Composable () -> Unit)? = null,
)

/**
 * Material 2 fixed tabs: 48dp high, 14sp Medium labels, 2dp primary indicator under the active
 * tab and a 1dp 12% divider along the bottom. Call-site icons are drawn through the M3 content
 * color local so they pick up the tab color.
 */
@Composable
fun M2FixedTabRow(
    tabs: List<M2TabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = M2MaterialTheme.colors
    // The 1dp divider is drawn over the bottom edge of the 48dp row so the control keeps the
    // editor panel's exact row height.
    Box(modifier = modifier.fillMaxWidth().height(M2Tokens.TabHeight)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(M2Tokens.TabHeight)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val contentColor = when {
                    !enabled -> colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
                    selected -> colors.secondary
                    else -> colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(M2Tokens.TabHeight)
                        .selectable(
                            selected = selected,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (tab.icon != null) {
                            CompositionLocalProvider(LocalContentColor provides contentColor) {
                                tab.icon()
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = tab.label,
                            style = M2TabTextStyle,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) colors.secondary else Color.Transparent),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.onSurface.copy(alpha = 0.12f)),
        )
    }
}

/**
 * Material 2 choice chip built on the official open-source Compose Material 2 [M2FilterChip]:
 * 32dp high (or taller with large fonts), capsule shape, 1dp 12% outline when unselected,
 * primary fill with a 16dp check when selected, 13sp labels (MD2 chip spec).
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun M2ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = M2MaterialTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    val background = if (selected) colors.primary else colors.surface
    val contentColor = when {
        !enabled -> colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
        selected -> colors.onPrimary
        else -> colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
    }
    val borderColor = if (enabled) {
        colors.onSurface.copy(alpha = 0.12f)
    } else {
        colors.onSurface.copy(alpha = 0.06f)
    }
    M2FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        border = if (selected) null else BorderStroke(1.dp, borderColor),
        colors = M2ChipDefaults.filterChipColors(
            backgroundColor = background,
            contentColor = colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
            disabledBackgroundColor = colors.surface,
            disabledContentColor = colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled),
            selectedBackgroundColor = colors.primary,
            selectedContentColor = colors.onPrimary,
        ),
        selectedIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            null
        },
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One Material 2 single-choice row: 48dp row, primary radio, 16sp high-emphasis label. */
@Composable
fun M2RadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = M2MaterialTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = M2Tokens.TouchTarget)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = M2Tokens.MenuHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        M2RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = M2RadioButtonDefaults.colors(
                selectedColor = colors.secondary,
                unselectedColor = colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium),
                disabledColor = colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled),
            ),
        )
        Spacer(modifier = Modifier.width(12.dp))
        M2Text(
            text = label,
            color = if (enabled) {
                colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
            } else {
                colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
            },
            style = M2MaterialTheme.typography.subtitle1,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Bottom-sheet title for M2 panel sheets whose content column already carries the 16dp padding:
 * a 56dp title row in M2 (16sp Medium 87%), or the untouched M3 titleLarge Text in M3E.
 */
@Composable
fun AppSheetTitle(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        val colors = M2MaterialTheme.colors
        Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = M2Tokens.SheetHeaderHeight),
            contentAlignment = Alignment.CenterStart,
        ) {
            M2Text(
                text = text,
                style = M2SheetTitleStyle,
                color = colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }
    Text(
        text = text,
        modifier = modifier,
        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
        maxLines = maxLines,
    )
}

/** Material 2 bottom-sheet header: 56dp tall, 16dp inset, 16sp Medium 87%, 1dp divider. */
@Composable
fun M2SheetHeader(title: String) {
    val colors = M2MaterialTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = M2Tokens.SheetHeaderHeight)
                .padding(horizontal = M2Tokens.SheetPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            M2Text(
                text = title,
                style = M2SheetTitleStyle,
                color = colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.onSurface.copy(alpha = 0.12f)),
        )
    }
}

/** 1dp 12% divider used inside M2 sheets. */
@Composable
fun M2SheetDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(vertical = 8.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(M2MaterialTheme.colors.onSurface.copy(alpha = 0.12f)),
    )
}

/** One choice row fed to [M2SingleChoiceSheet]. */
data class M2SheetChoice(
    val label: String,
    val selected: Boolean,
    val onSelect: () -> Unit,
)

/**
 * List-style Material 2 bottom sheet with single-choice radio rows, used for long option lists
 * such as sorting. Selecting a row applies it and dismisses the sheet. The row list scrolls
 * internally when it would exceed ~80% of the screen height.
 */
@Composable
fun M2SingleChoiceSheet(
    title: String,
    sections: List<List<M2SheetChoice>>,
    onDismissRequest: () -> Unit,
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.8f).dp
    AppModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = appSheetShape(),
        containerColor = appSheetContainerColor(M2MaterialTheme.colors.surface),
        dragHandle = appSheetDragHandle(),
    ) {
        M2LayerLocals {
            Column(modifier = Modifier.fillMaxWidth()) {
                M2SheetHeader(title)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                ) {
                    val shown = sections.filter { it.isNotEmpty() }
                    shown.forEachIndexed { index, rows ->
                        if (index > 0) M2SheetDivider()
                        rows.forEach { row ->
                            M2RadioRow(
                                label = row.label,
                                selected = row.selected,
                                onClick = {
                                    row.onSelect()
                                    onDismissRequest()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
