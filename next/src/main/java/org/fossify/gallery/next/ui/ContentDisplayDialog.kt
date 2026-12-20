@file:OptIn(ExperimentalLayoutApi::class)

package org.fossify.gallery.next.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentGroupGranularity
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/**
 * The grid toolbar's overflow panel. Filter, grouping and view options sit in the same
 * order they had on the bar, each in its own labelled section, so choosing "no grouping"
 * or "show file names" never hides which control family it belongs to.
 *
 * The shell is [AppAlertDialog]: M3E gets the stock Material 3 dialog and the M2 skin gets
 * the app's existing MD2 dialog surface. Every value is read from the active theme; the
 * only skin branch is the label/dividers colour and the chip wrapper, so light and dark
 * dialogs stay legible in both skins.
 */
@Composable
fun ContentDisplayDialog(
    layout: AlbumLayout,
    onSetLayout: (AlbumLayout) -> Unit,
    groupGranularity: ContentGroupGranularity? = null,
    onSetGroup: ((ContentGroupGranularity) -> Unit)? = null,
    showCount: Boolean = false,
    onToggleShowCount: (() -> Unit)? = null,
    showFileName: Boolean? = null,
    onToggleShowFileName: (() -> Unit)? = null,
    filterKinds: Set<MediaKind>? = null,
    onToggleFilter: ((MediaKind) -> Unit)? = null,
    onConfigureShortcuts: (() -> Unit)? = null,
    onDismissRequest: () -> Unit,
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val maxBodyHeight = (screenHeight * 0.52f).coerceIn(140.dp, 420.dp)
    val activeFilter = filterKinds
    val toggleFilter = onToggleFilter
    val activeGroup = groupGranularity
    val setGroup = onSetGroup
    val showFilterSection = activeFilter != null && toggleFilter != null
    val showGroupSection = activeGroup != null && setGroup != null

    AppAlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(text = stringResource(R.string.content_display_options))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showFilterSection) {
                    DialogSection(title = stringResource(R.string.content_filter)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val kinds = activeFilter
                            MediaKind.entries.forEach { kind ->
                                AppChoiceChip(
                                    label = mediaKindLabel(kind),
                                    selected = kinds.isEmpty() || kind in kinds,
                                    onClick = { toggleFilter(kind) },
                                )
                            }
                        }
                    }
                    if (showGroupSection) DialogDivider()
                }
                if (showGroupSection) {
                    DialogSection(title = stringResource(R.string.content_group)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val selectedGroup = activeGroup
                            ContentGroupGranularity.entries.forEach { mode ->
                                AppChoiceChip(
                                    label = groupLabel(mode),
                                    selected = selectedGroup == mode,
                                    onClick = { setGroup(mode) },
                                )
                            }
                        }
                        if (onToggleShowCount != null) {
                            DialogToggleRow(
                                label = stringResource(R.string.content_group_show_count),
                                checked = showCount,
                                onToggle = onToggleShowCount,
                            )
                        }
                    }
                    DialogDivider()
                }
                DialogSection(title = stringResource(R.string.album_view)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AlbumLayout.entries.forEach { option ->
                            AppChoiceChip(
                                label = layoutLabel(option),
                                selected = layout == option,
                                onClick = { onSetLayout(option) },
                            )
                        }
                    }
                    val fileName = showFileName
                    val toggleFileName = onToggleShowFileName
                    if (fileName != null && toggleFileName != null) {
                        DialogToggleRow(
                            label = stringResource(R.string.content_show_filename),
                            checked = fileName,
                            onToggle = toggleFileName,
                        )
                    }
                    if (onConfigureShortcuts != null) {
                        DialogActionRow(
                            label = stringResource(R.string.content_shortcuts_config),
                            onClick = onConfigureShortcuts,
                        )
                    }
                }
            }
        },
        confirmButton = {
            AppDialogButton(onClick = onDismissRequest) {
                Text(text = stringResource(R.string.action_confirm))
            }
        },
    )
}

@Composable
private fun dialogAccentColor(): Color = if (LocalThemeStyle.current == ThemeStyle.Material2) {
    LocalM2Roles.current.accentText
} else {
    MaterialTheme.colorScheme.primary
}

@Composable
private fun dialogDividerColor(): Color = if (LocalThemeStyle.current == ThemeStyle.Material2) {
    LocalM2Roles.current.divider
} else {
    MaterialTheme.colorScheme.outlineVariant
}

@Composable
private fun DialogSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = dialogAccentColor(),
            modifier = Modifier.padding(bottom = 2.dp),
        )
        content()
    }
}

@Composable
private fun DialogDivider() {
    HorizontalDivider(color = dialogDividerColor())
}

@Composable
private fun DialogToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppCheckbox(
            checked = checked,
            onCheckedChange = null,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DialogActionRow(
    label: String,
    onClick: () -> Unit,
) {
    val color = dialogAccentColor()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = color,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (rtl) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun mediaKindLabel(kind: MediaKind): String = stringResource(
    when (kind) {
        MediaKind.Image -> R.string.kind_image
        MediaKind.Video -> R.string.kind_video
        MediaKind.Gif -> R.string.kind_gif
        MediaKind.Raw -> R.string.kind_raw
        MediaKind.Svg -> R.string.kind_svg
        MediaKind.Portrait -> R.string.kind_portrait
    },
)

@Composable
private fun groupLabel(mode: ContentGroupGranularity): String = stringResource(
    when (mode) {
        ContentGroupGranularity.None -> R.string.content_group_none
        ContentGroupGranularity.Day -> R.string.content_group_day
        ContentGroupGranularity.Month -> R.string.content_group_month
        ContentGroupGranularity.Year -> R.string.content_group_year
    },
)

@Composable
private fun layoutLabel(layout: AlbumLayout): String = stringResource(
    when (layout) {
        AlbumLayout.Grid -> R.string.album_layout_grid
        AlbumLayout.List -> R.string.album_layout_list
    },
)
