package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.SelectionActions
import org.fossify.gallery.next.browse.SelectionScope
import org.fossify.gallery.next.browse.SelectionSummary
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/** No system insets: the bar sits inside the page, under the existing status-bar inset. */
private val GridBarInsets = WindowInsets(0, 0, 0, 0)

/**
 * Fluent AppBar fixes a one-line 56dp title band; at the Large font tier a second summary line
 * would clip, so the Fluent bar shows the count only while M3E/M2 keep their two-line bar.
 */
internal fun fluentSelectionSubtitle(tier: FontTier, subtitle: String?): String? =
    if (tier.stacksText) null else subtitle?.takeIf { it.isNotEmpty() }

/**
 * The selection top bar (D056, D061).
 *
 * Right-to-left here is intentional: favourite is the reversible action and sits furthest
 * from the thumb's resting place in the corner, delete is confirmed and sits in the middle,
 * and overflow owns the corner because it opens downwards from there. The previous order put
 * delete in the corner, one slip away from the menu.
 *
 * The overflow itself is one Material 3 Expressive vertical menu: a [DropdownMenuPopup] whose
 * only child is a single [DropdownMenuGroup]. Sections stay in that one surface and are split
 * with [HorizontalDivider], so the menu does not break into separate groups.
 */
@Composable
fun SelectionTopBar(
    scope: SelectionScope,
    count: Int,
    summary: SelectionSummary,
    allFavorite: Boolean,
    onExit: () -> Unit,
    onToggleFavorite: () -> Unit,
    menuExpanded: Boolean,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onDelete: () -> Unit,
    deleteEnabled: Boolean,
    /** Recycle bin: restore and permanent delete live on the bar. No favourite, no overflow. */
    isRecycleBin: Boolean = false,
    onRestore: () -> Unit = {},
    menu: @Composable ColumnScope.() -> Unit,
) {
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val m2TopBar = LocalM2Roles.current.onTopBar
    val fluentTitle = when (scope) {
        SelectionScope.Media -> stringResource(R.string.selection_scope_media, count)
        SelectionScope.Folder -> stringResource(R.string.selection_scope_folder, count)
    }
    val fluentSubtitle = fluentSelectionSubtitle(
        tier = rememberFontTier(),
        subtitle = if (!summary.empty) summaryLine(summary) else null,
    )
    AppTopBar(
        windowInsets = GridBarInsets,
        containerColor = MaterialTheme.colorScheme.surface,
        fluentTitle = fluentTitle,
        fluentSubtitle = fluentSubtitle,
        navigationIcon = {
            ToolIconButton(
                icon = Icons.Filled.Close,
                description = stringResource(R.string.selection_clear),
                onClick = onExit,
            )
        },
        title = {
            Column {
                Text(
                    text = when (scope) {
                        SelectionScope.Media -> stringResource(R.string.selection_scope_media, count)
                        SelectionScope.Folder -> stringResource(R.string.selection_scope_folder, count)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                if (!summary.empty) {
                    Text(
                        text = summaryLine(summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (material2) {
                            LocalM2Roles.current.onTopBarSecondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        },
        actions = {
            if (isRecycleBin) {
                ToolIconButton(
                    icon = Icons.Filled.Restore,
                    description = stringResource(R.string.action_restore),
                    tooltip = stringResource(R.string.action_restore),
                    onClick = onRestore,
                )
            } else {
                ToolIconButton(
                    icon = if (allFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    description = stringResource(
                        if (allFavorite) R.string.action_unfavorite else R.string.selection_toggle_favorite,
                    ),
                    onClick = onToggleFavorite,
                    tint = if (allFavorite) {
                        if (material2) {
                            LocalM2Roles.current.accentText
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    } else {
                        null
                    },
                )
            }
            ToolIconButton(
                icon = Icons.Filled.Delete,
                description = stringResource(
                    if (isRecycleBin) R.string.action_delete_permanent_action else R.string.action_delete,
                ),
                tooltip = if (isRecycleBin) {
                    stringResource(R.string.action_delete_permanent_action)
                } else {
                    null
                },
                onClick = onDelete,
                tint = when {
                    !deleteEnabled -> if (material2) {
                        M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    }
                    isRecycleBin -> MaterialTheme.colorScheme.error
                    else -> if (material2) m2TopBar else MaterialTheme.colorScheme.onSurface
                },
            )
            // The menu is anchored here, so it opens against the bar's trailing edge.
            // The recycle bin has nothing left to put in it: restore and permanent delete
            // are the two icons, and the confirm dialog carries the words.
            if (!isRecycleBin) {
                Box {
                    ToolIconButton(
                        icon = Icons.Filled.MoreVert,
                        description = stringResource(R.string.selection_more),
                        onClick = { if (!menuExpanded) onMenuOpen() },
                    )
                    AppDropdownMenuPopup(
                        expanded = menuExpanded,
                        onDismissRequest = onMenuDismiss,
                        content = menu,
                    )
                }
            }
        },
    )
}

/** "3 张图片 · 1 个视频" or the folder variant; single-line so the bar never grows. */
@Composable
fun summaryLine(summary: SelectionSummary): String = when {
    summary.folders > 0 && (summary.images + summary.videos) == 0 ->
        stringResource(R.string.selection_scope_folder, summary.folders)
    summary.folders > 0 ->
        stringResource(R.string.picker_summary_both, summary.folders, summary.images + summary.videos)
    summary.videos > 0 && summary.images > 0 ->
        stringResource(R.string.selection_summary_mixed, summary.images, summary.videos)
    summary.videos > 0 -> stringResource(R.string.kind_video) + " × " + summary.videos
    else -> stringResource(R.string.kind_image) + " × " + summary.images
}

/** One row of the selection overflow menu. */
data class SelectionMenuRow(
    val label: String,
    val icon: ImageVector?,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * One run of rows inside the single overflow group. [title] is not drawn: the selection
 * bar already shows the count, and a caption is not a menu item.
 */
data class SelectionMenuSection(
    val title: String? = null,
    val rows: List<SelectionMenuRow>,
)

/**
 * The selection overflow as one Material 3 Expressive group.
 *
 * [DropdownMenuPopup] draws no surface. The single [DropdownMenuGroup] is that surface
 * (`groupShape(0, 1)` is the standalone group, CornerLarge). Sections are not further groups:
 * a [HorizontalDivider] with [MenuDefaults.HorizontalDividerPadding] sits between them, so the
 * container stays one piece.
 *
 * The group does not scroll on its own, and a long media menu would be clipped at the popup's
 * height. The group column scrolls, capped to the screen minus the status bar and the
 * selection bar.
 */
@Composable
fun SelectionOverflowMenu(
    sections: List<SelectionMenuSection>,
) {
    val shown = sections.filter { it.rows.isNotEmpty() }
    val rowCount = shown.sumOf { it.rows.size }
    val maxHeight = (LocalConfiguration.current.screenHeightDp - 88).dp.coerceAtLeast(240.dp)
    val scrollState = rememberScrollState()
    val content: @Composable ColumnScope.() -> Unit = {
        var index = 0
        shown.forEachIndexed { sectionIndex, section ->
            if (sectionIndex > 0) {
                ExpressiveMenuSectionDivider()
            }
            section.rows.forEach { row ->
                ExpressiveActionItem(
                    onClick = row.onClick,
                    text = row.label,
                    icon = row.icon,
                    index = index,
                    count = rowCount,
                    enabled = row.enabled,
                    color = if (row.danger) MaterialTheme.colorScheme.error else null,
                )
                index++
            }
        }
    }
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        Column(
            modifier = Modifier
                .heightIn(max = maxHeight)
                .verticalScroll(scrollState),
            content = content,
        )
    } else {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = 1),
            modifier = Modifier
                .heightIn(max = maxHeight)
                .verticalScroll(scrollState),
            content = content,
        )
    }
}

/** Group titles used by [selectionMenuSections]. Kept here so the split is testable by eye. */
@Composable
fun selectionGroupTitles(): List<String> = listOf(
    stringResource(R.string.selection_group_select),
    stringResource(R.string.selection_group_transfer),
    stringResource(R.string.selection_group_edit),
    stringResource(R.string.selection_group_info),
    stringResource(R.string.selection_group_danger),
)

/** Localised labels for [actions], keyed by the action so the menu only formats once. */
@Composable
fun selectionActionLabels(
    allFavorite: Boolean,
    isRecycleBin: Boolean = false,
): Map<ContentShortcutAction, String> {
    return buildMap {
        for (action in ContentShortcutAction.entries) {
            put(
                action,
                when (action) {
                    ContentShortcutAction.Favorite -> stringResource(
                        if (allFavorite) R.string.action_unfavorite else R.string.selection_toggle_favorite,
                    )
                    ContentShortcutAction.Share -> stringResource(R.string.action_share)
                    ContentShortcutAction.Delete -> stringResource(
                        if (isRecycleBin) {
                            R.string.action_delete_permanent_action
                        } else {
                            R.string.action_delete
                        },
                    )
                    ContentShortcutAction.Restore -> stringResource(R.string.action_restore)
                    ContentShortcutAction.OpenWith -> stringResource(R.string.action_open_with)
                    ContentShortcutAction.SetAs -> stringResource(R.string.action_set_as)
                    ContentShortcutAction.CopyClipboard -> stringResource(R.string.action_copy_clipboard)
                    ContentShortcutAction.Copy -> stringResource(R.string.action_copy)
                    ContentShortcutAction.Move -> stringResource(R.string.action_move)
                    ContentShortcutAction.Rename -> stringResource(R.string.action_rename)
                    ContentShortcutAction.Print -> stringResource(R.string.action_print)
                    ContentShortcutAction.Shortcut -> stringResource(R.string.action_shortcut)
                    ContentShortcutAction.Rotate -> stringResource(R.string.action_rotate)
                    ContentShortcutAction.Resize -> stringResource(R.string.action_resize)
                    ContentShortcutAction.FixTakenAt -> stringResource(R.string.action_fix_taken)
                },
            )
        }
    }
}

/**
 * Turns a [SelectionActions] split plus a label map into the menu's clusters.
 *
 * The danger rows stay last and use the error color: "delete" used to sit beside "copy"
 * in a row of five identical icons, which is how a selection gets wiped by a mis-tap.
 *
 * Favourite and delete are dropped from the menu because the bar already owns them; the one
 * exception is the recycle bin, where delete means permanent and must be reachable from the
 * menu that explains it.
 */
@Composable
fun selectionMenuSections(
    actions: SelectionActions,
    labels: Map<ContentShortcutAction, String>,
    titles: List<String>,
    isRecycleBin: Boolean = false,
    note: String? = null,
    onAction: (ContentShortcutAction) -> Unit,
): List<SelectionMenuSection> {
    val icons = selectionActionIconLookup()
    fun rowsOf(list: List<ContentShortcutAction>): List<SelectionMenuRow> =
        list.filter { action ->
            isRecycleBin || (action != ContentShortcutAction.Favorite &&
                action != ContentShortcutAction.Delete)
        }.map { action ->
            SelectionMenuRow(
                label = labels[action] ?: action.name,
                icon = icons[action],
                onClick = { onAction(action) },
            )
        }
    fun dangerRowsOf(list: List<ContentShortcutAction>): List<SelectionMenuRow> =
        list.map { action ->
            SelectionMenuRow(
                label = labels[action] ?: action.name,
                icon = icons[action],
                danger = true,
                onClick = { onAction(action) },
            )
        }
    return buildList {
        // Select-all and the other whole-page entries stay untitled: they are one cluster
        // that reads as "this page", not a named category.
        add(SelectionMenuSection(titles[0], rowsOf(actions.select)))
        add(SelectionMenuSection(titles[1], rowsOf(actions.transfer)))
        val editRows = rowsOf(actions.edit).toMutableList()
        if (note != null) {
            // Why the photo actions are missing, said in the cluster where they would have
            // been. The bottom sheet used to carry this line under all seventeen rows.
            editRows += SelectionMenuRow(label = note, icon = null, enabled = false, onClick = {})
        }
        add(SelectionMenuSection(titles[2], editRows))
        add(SelectionMenuSection(titles[3], rowsOf(actions.info)))
        // The bar already owns delete. Repeating it at the bottom of the menu put the
        // most destructive row where a thumb coasting to a stop lands. The recycle bin
        // does not open this menu: restore and permanent delete are the two bar icons.
        if (isRecycleBin) {
            add(SelectionMenuSection(titles[4], dangerRowsOf(actions.danger)))
        }
    }
}

/** Icon per action, shared with the browsing toolbar so the two never disagree. */
fun selectionActionIconLookup(): Map<ContentShortcutAction, ImageVector> = mapOf(
    ContentShortcutAction.Share to Icons.Filled.Share,
    ContentShortcutAction.Delete to Icons.Filled.Delete,
    ContentShortcutAction.Restore to Icons.Filled.Restore,
    ContentShortcutAction.OpenWith to Icons.Filled.OpenInNew,
    ContentShortcutAction.SetAs to Icons.Filled.Wallpaper,
    ContentShortcutAction.CopyClipboard to Icons.Filled.ContentCopy,
    ContentShortcutAction.Copy to Icons.Filled.FileCopy,
    ContentShortcutAction.Move to Icons.Filled.DriveFileMove,
    ContentShortcutAction.Rename to Icons.Filled.DriveFileRenameOutline,
    ContentShortcutAction.Print to Icons.Filled.Print,
    ContentShortcutAction.Shortcut to Icons.Filled.AddToHomeScreen,
    ContentShortcutAction.Rotate to Icons.AutoMirrored.Filled.RotateRight,
    ContentShortcutAction.Resize to Icons.Filled.PhotoSizeSelectLarge,
    ContentShortcutAction.FixTakenAt to Icons.Filled.AccessTime,
    ContentShortcutAction.Favorite to Icons.Filled.Favorite,
)
