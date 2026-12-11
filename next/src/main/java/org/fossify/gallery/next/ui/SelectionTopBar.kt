package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoSizeSelectLarge
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.ContentShortcutAction
import org.fossify.gallery.next.browse.SelectionScope
import org.fossify.gallery.next.browse.SelectionActions
import org.fossify.gallery.next.browse.SelectionSummary

/** No system insets: the bar sits inside the page, under the existing status-bar inset. */
private val GridBarInsets = WindowInsets(0, 0, 0, 0)

/**
 * The selection top bar (D056). It is deliberately fixed and does not read the browsing
 * shortcuts: sharing, copying and moving left the bar because five unlabelled icons put
 * "delete" one tap away from "copy", and because which actions a *selection* offers is a
 * different question from which shortcuts a *browser* wants.
 *
 * Primary actions stay: favourite (reversible), more (everything else), delete (frequent,
 * confirmed). Copy/Move/Share live in the "more" sheet under transfer.
 */
@Composable
fun SelectionTopBar(
    scope: SelectionScope,
    count: Int,
    summary: SelectionSummary,
    allFavorite: Boolean,
    onExit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMore: () -> Unit,
    onDelete: () -> Unit,
    deleteEnabled: Boolean,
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
            ToolIconButton(
                icon = if (allFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                description = stringResource(
                    if (allFavorite) R.string.action_unfavorite else R.string.selection_toggle_favorite,
                ),
                onClick = onToggleFavorite,
                tint = if (allFavorite) MaterialTheme.colorScheme.tertiary else null,
            )
            ToolIconButton(
                icon = Icons.Filled.MoreVert,
                description = stringResource(R.string.selection_more),
                onClick = onMore,
            )
            ToolIconButton(
                icon = Icons.Filled.Delete,
                description = stringResource(R.string.action_delete),
                onClick = onDelete,
                tint = if (deleteEnabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                },
            )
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

/** One entry in the selection action sheet. */
data class SelectionMenuEntry(
    val action: ContentShortcutAction,
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val danger: Boolean = false,
)

/** One titled block of the sheet. Empty groups are dropped by the caller. */
data class SelectionMenuGroup(
    val title: String,
    val entries: List<SelectionMenuEntry>,
)

/**
 * The "more" sheet. Groups keep the seventeen flat rows of the old dropdown readable, and
 * unavailable actions are omitted rather than greyed, with one line saying why (a video in
 * the selection hides the photo-only edits).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionActionSheet(
    groups: List<SelectionMenuGroup>,
    note: String?,
    onDismiss: () -> Unit,
    onAction: (ContentShortcutAction) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            groups.forEachIndexed { index, group ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 4.dp, top = 8.dp, bottom = 4.dp)
                        .semantics { heading() },
                )
                group.entries.forEach { entry ->
                    SelectionRow(
                        entry = entry,
                        onClick = {
                            onAction(entry.action)
                        },
                    )
                }
            }
            if (note != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionRow(entry: SelectionMenuEntry, onClick: () -> Unit) {
    val contentColor = when {
        !entry.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        entry.danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onClick,
            enabled = entry.enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = entry.label,
                    color = contentColor,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (entry.danger) FontWeight.Medium else FontWeight.Normal,
                )
            }
        }
    }
}

/** Group titles used by [selectionGroups]. Kept here so the split is testable by eye. */
@Composable
fun selectionGroupTitles(): List<String> = listOf(
    stringResource(R.string.selection_group_select),
    stringResource(R.string.selection_group_transfer),
    stringResource(R.string.selection_group_edit),
    stringResource(R.string.selection_group_info),
    stringResource(R.string.selection_group_danger),
)


/** Localised labels for [actions], keyed by the action so the sheet only formats once. */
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
                    ContentShortcutAction.Delete -> stringResource(R.string.action_delete)
                    // Mixed selections restore and delete; a full delete reads as
                    // "delete permanently" there, which is what it does.
                    ContentShortcutAction.Restore -> stringResource(
                        if (isRecycleBin) R.string.action_delete_permanent else R.string.action_restore,
                    )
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
 * Turns a [SelectionActions] split plus a label map into the sheet's groups.
 *
 * The danger group is last and separated on purpose: "delete" used to sit beside "copy" in a
 * row of five identical icons, which is how a selection gets wiped by a mis-tap.
 */
@Composable
fun selectionMenuGroups(
    actions: SelectionActions,
    labels: Map<ContentShortcutAction, String>,
    titles: List<String>,
): List<SelectionMenuGroup> {
    val icons = selectionActionIconLookup()
    fun entry(action: ContentShortcutAction, danger: Boolean = false) = SelectionMenuEntry(
        action = action,
        label = labels[action] ?: action.name,
        icon = icons.getValue(action),
        danger = danger,
    )
    return buildList {
        if (actions.select.isNotEmpty()) {
            add(SelectionMenuGroup(titles[0], actions.select.map { entry(it) }))
        }
        if (actions.transfer.isNotEmpty()) {
            add(SelectionMenuGroup(titles[1], actions.transfer.map { entry(it) }))
        }
        if (actions.edit.isNotEmpty()) {
            add(SelectionMenuGroup(titles[2], actions.edit.map { entry(it) }))
        }
        if (actions.info.isNotEmpty()) {
            add(SelectionMenuGroup(titles[3], actions.info.map { entry(it) }))
        }
        if (actions.danger.isNotEmpty()) {
            add(SelectionMenuGroup(titles[4], actions.danger.map { entry(it, danger = true) }))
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
