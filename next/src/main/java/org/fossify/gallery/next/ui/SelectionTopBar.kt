package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.SelectionActions
import org.fossify.gallery.next.browse.SelectionScope
import org.fossify.gallery.next.browse.SelectionSummary

/** No system insets: the bar sits inside the page, under the existing status-bar inset. */
private val GridBarInsets = WindowInsets(0, 0, 0, 0)

/**
 * The selection top bar (D056, D061).
 *
 * Right-to-left here is intentional: favourite is the reversible action and sits furthest
 * from the thumb's resting place in the corner, delete is confirmed and sits in the middle,
 * and overflow owns the corner because it opens downwards from there. The previous order put
 * delete in the corner, one slip away from the menu.
 *
 * The overflow itself is the anchored Material 3 Expressive menu, not a bottom sheet: it opens
 * from the button the user pressed, keeps the page visible behind it, and holds *every*
 * selection action in one place (D061 — no submenus, no second surface).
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
    TopAppBar(
        windowInsets = GridBarInsets,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    tint = if (allFavorite) MaterialTheme.colorScheme.tertiary else null,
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
                    !deleteEnabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    isRecycleBin -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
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
                    ExpressiveDropdownMenu(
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
 * One cluster of the overflow menu.
 *
 * [title] is accessibility-only: it is announced as a heading on the first row of the group
 * instead of being drawn, because a caption row is not a menu item in Material 3 Expressive
 * and broke the group silhouette (D064).
 */
data class SelectionMenuSection(
    val title: String? = null,
    val rows: List<SelectionMenuRow>,
    /** Destructive sections get their own gap and an error-coloured caption. */
    val danger: Boolean = false,
)

/**
 * The whole selection overflow: one popup, one cluster per kind of action.
 *
 * Fifteen flat rows were unreadable as a list, and five titled sections in a bottom sheet cost
 * a whole extra surface. Clusters keep both: the shape says where a section ends, the caption
 * says what it is, and the danger rows still stand apart in [MaterialTheme.colorScheme.error].
 *
 * The content scrolls, because [ExpressiveDropdownMenu] does not: the popup is capped at
 * `DropdownMenuPopup`'s height and nothing inside it scrolls on its own, so a long media menu
 * would simply be cut off at the bottom. The cap is a fraction of the screen so the menu never
 * reaches the navigation bar.
 */
@Composable
fun SelectionOverflowMenu(
    sections: List<SelectionMenuSection>,
    header: (@Composable () -> Unit)? = null,
) {
    val shown = sections.filter { it.rows.isNotEmpty() }
    // The menu hangs off the selection bar, so the height it may use is the screen minus the
    // status bar and that 64dp bar. The old 62% cut the last group in half on a 393x852
    // phone and left no sign that the list scrolled.
    val maxHeight = (LocalConfiguration.current.screenHeightDp - 88).dp.coerceAtLeast(240.dp)
    val scrollState = rememberScrollState()
    val containerColor = MenuDefaults.containerColor
    // One popup, clusters told apart by their own surface inside it (D064). The container is
    // what makes that read as one menu: the 2dp gaps between clusters used to be holes in the
    // surface, with a hairline floating in them and the page showing through (D072).
    Column(
        modifier = Modifier
            .widthIn(min = 240.dp)
            .heightIn(max = maxHeight)
            .drawWithContent {
                drawContent()
                val fade = 12.dp.toPx()
                if (scrollState.value > 0) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(containerColor, Color.Transparent),
                            endY = fade,
                        ),
                        size = Size(size.width, fade),
                    )
                }
                if (scrollState.value < scrollState.maxValue) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, containerColor),
                            startY = size.height - fade,
                            endY = size.height,
                        ),
                        topLeft = Offset(0f, size.height - fade),
                        size = Size(size.width, fade),
                    )
                }
            }
            .verticalScroll(scrollState)
            .padding(vertical = 8.dp),
    ) {
        if (header != null) {
            header()
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
        val grouped = shown.size > 1
        shown.forEachIndexed { sectionIndex, section ->
            if (sectionIndex > 0) {
                Spacer(modifier = Modifier.height(MenuDefaults.GroupSpacing))
                if (section.danger) {
                    // Extra air before the destructive group: the one place the user must not
                    // arrive by momentum.
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            ExpressiveMenuSection(
                index = sectionIndex,
                count = shown.size,
                grouped = grouped,
            ) {
                val rows = section.rows
                rows.forEachIndexed { index, row ->
                    ExpressiveActionItem(
                        onClick = row.onClick,
                        text = row.label,
                        icon = row.icon,
                        index = index,
                        count = rows.size,
                        enabled = row.enabled,
                        color = if (row.danger) MaterialTheme.colorScheme.error else null,
                    )
                }
            }
        }
    }
}

/**
 * The menu's first row: what this menu is acting on.
 *
 * The top bar shows a count, but once the popup covers the grid the user has nothing to
 * anchor on. Repeating "31 张图片 · 128 MB" inside the menu keeps the action list
 * self-explanatory without another surface.
 */
@Composable
fun SelectionMenuHeader(
    summary: SelectionSummary,
    count: Int,
    scope: SelectionScope = SelectionScope.Media,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
    ) {
        Text(
            text = when (scope) {
                SelectionScope.Media -> pluralStringResource(
                    R.plurals.selection_header_media,
                    count,
                    count,
                )
                SelectionScope.Folder -> pluralStringResource(
                    R.plurals.selection_header_folders,
                    count,
                    count,
                )
            },
            style = MaterialTheme.typography.titleSmall,
        )
        if (!summary.empty) {
            Text(
                text = summaryLine(summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
 * The danger cluster is last and its own shape on purpose: "delete" used to sit beside "copy"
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
            add(SelectionMenuSection(titles[4], dangerRowsOf(actions.danger), danger = true))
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
