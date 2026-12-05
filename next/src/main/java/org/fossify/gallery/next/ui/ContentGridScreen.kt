package org.fossify.gallery.next.ui

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ContentGroupMode
import org.fossify.gallery.next.browse.ContentSortMode
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.userdata.ContentViewPrefs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ContentGridScreen(
    folderKey: String,
    title: String,
    browse: ContentBrowseResult,
    prefs: ContentViewPrefs,
    selectedIds: Set<String>,
    scanning: Boolean,
    isRecycleBin: Boolean = false,
    onRefresh: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSetSort: (ContentSortMode) -> Unit,
    onReshuffleRandom: () -> Unit,
    onSetGroup: (ContentGroupMode) -> Unit,
    onToggleReverseGroups: () -> Unit = {},
    onToggleShowCount: () -> Unit = {},
    onToggleShowFileName: () -> Unit,
    onSetLayout: (AlbumLayout) -> Unit,
    onToggleFilter: (MediaKind) -> Unit,
    onSetColumnsPortrait: (Int) -> Unit,
    onSetColumnsLandscape: (Int) -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onShare: (List<String>) -> Unit = {},
    onOpenWith: (String) -> Unit = {},
    onSetAs: (String) -> Unit = {},
    onCopyClipboard: (String) -> Unit = {},
    onPrint: (String) -> Unit = {},
    onShortcut: () -> Unit = {},
    onDelete: (List<String>) -> Unit = {},
    onRestore: (List<String>) -> Unit = {},
    onEmptyRecycle: () -> Unit = {},
    onCopyTo: (List<String>, String) -> Unit = { _, _ -> },
    onMoveTo: (List<String>, String) -> Unit = { _, _ -> },
    onRename: (String, String) -> Unit = { _, _ -> },
    onRotate: (List<String>) -> Unit = {},
    onResize: (List<String>, Int) -> Unit = { _, _ -> },
    onFixTakenAt: (List<String>) -> Unit = {},
    onHide: (List<String>) -> Unit = {},
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (List<String>) -> Unit = {},
    onOpenSearch: (() -> Unit)? = null,
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) prefs.columnsLandscape else prefs.columnsPortrait
    var sortOpen by remember { mutableStateOf(false) }
    var groupOpen by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var viewOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var destAction by remember { mutableStateOf<String?>(null) } // copy | move
    var destPath by remember { mutableStateOf("") }
    var resizeOpen by remember { mutableStateOf(false) }
    var resizeText by remember { mutableStateOf("1920") }
    val selecting = selectedIds.isNotEmpty()
    val selectedList = selectedIds.toList()

    Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val openSearch = onOpenSearch
                if (openSearch != null) {
                    TextButton(onClick = openSearch) {
                        Text(text = stringResource(R.string.search_open))
                    }
                }
                Box {
                    TextButton(onClick = { filterOpen = true }) {
                        Text(text = stringResource(R.string.content_filter))
                    }
                    DropdownMenu(expanded = filterOpen, onDismissRequest = { filterOpen = false }) {
                        MediaKind.entries.forEach { kind ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = prefs.filterKinds.isEmpty() || kind in prefs.filterKinds,
                                            onCheckedChange = null,
                                        )
                                        Text(text = kindLabel(kind))
                                    }
                                },
                                onClick = { onToggleFilter(kind) },
                            )
                        }
                    }
                }
                Box {
                    TextButton(onClick = { sortOpen = true }) {
                        Text(text = stringResource(R.string.album_sort))
                    }
                    DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                        ContentSortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(text = contentSortLabel(mode)) },
                                onClick = {
                                    sortOpen = false
                                    if (mode == ContentSortMode.Random && prefs.sort == ContentSortMode.Random) {
                                        onReshuffleRandom()
                                    } else {
                                        onSetSort(mode)
                                    }
                                },
                            )
                        }
                    }
                }
                Box {
                    TextButton(onClick = { groupOpen = true }) {
                        Text(text = stringResource(R.string.content_group))
                    }
                    DropdownMenu(expanded = groupOpen, onDismissRequest = { groupOpen = false }) {
                        ContentGroupMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(text = groupLabel(mode)) },
                                onClick = {
                                    groupOpen = false
                                    onSetGroup(mode)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = prefs.reverseGroups,
                                        onCheckedChange = null,
                                    )
                                    Text(text = stringResource(R.string.content_group_reverse))
                                }
                            },
                            onClick = { onToggleReverseGroups() },
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = prefs.showCount,
                                        onCheckedChange = null,
                                    )
                                    Text(text = stringResource(R.string.content_group_show_count))
                                }
                            },
                            onClick = { onToggleShowCount() },
                        )
                    }
                }
                Box {
                    TextButton(onClick = { viewOpen = true }) {
                        Text(text = stringResource(R.string.album_view))
                    }
                    DropdownMenu(expanded = viewOpen, onDismissRequest = { viewOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.album_layout_grid)) },
                            onClick = {
                                viewOpen = false
                                onSetLayout(AlbumLayout.Grid)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(text = stringResource(R.string.album_layout_list)) },
                            onClick = {
                                viewOpen = false
                                onSetLayout(AlbumLayout.List)
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (prefs.showFileName) {
                                            R.string.content_hide_filename
                                        } else {
                                            R.string.content_show_filename
                                        },
                                    ),
                                )
                            },
                            onClick = {
                                viewOpen = false
                                onToggleShowFileName()
                            },
                        )
                        val colRange = 2..6
                        if (isLandscape) {
                            colRange.forEach { n ->
                                DropdownMenuItem(
                                    text = {
                                        Text(text = stringResource(R.string.album_columns_landscape, n))
                                    },
                                    onClick = {
                                        viewOpen = false
                                        onSetColumnsLandscape(n)
                                    },
                                )
                            }
                        } else {
                            colRange.forEach { n ->
                                DropdownMenuItem(
                                    text = {
                                        Text(text = stringResource(R.string.album_columns_portrait, n))
                                    },
                                    onClick = {
                                        viewOpen = false
                                        onSetColumnsPortrait(n)
                                    },
                                )
                            }
                        }
                    }
                }
                if (selecting) {
                    TextButton(onClick = onClearSelection) {
                        Text(text = stringResource(R.string.content_clear_selection, selectedIds.size))
                    }
                }
                if (isRecycleBin && !selecting) {
                    TextButton(onClick = { confirmEmpty = true }) {
                        Text(text = stringResource(R.string.action_empty_recycle))
                    }
                }
            }
            if (selecting) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isRecycleBin) {
                        TextButton(onClick = { onRestore(selectedList); onClearSelection() }) {
                            Text(text = stringResource(R.string.action_restore))
                        }
                        TextButton(onClick = { confirmDelete = true }) {
                            Text(text = stringResource(R.string.action_delete))
                        }
                    } else {
                        TextButton(onClick = { onShare(selectedList) }) {
                            Text(text = stringResource(R.string.action_share))
                        }
                        TextButton(onClick = { confirmDelete = true }) {
                            Text(text = stringResource(R.string.action_delete))
                        }
                        Box {
                            TextButton(onClick = { moreOpen = true }) {
                                Text(text = stringResource(R.string.action_more))
                            }
                            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_open_with)) },
                                    onClick = {
                                        moreOpen = false
                                        selectedList.firstOrNull()?.let(onOpenWith)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_set_as)) },
                                    onClick = {
                                        moreOpen = false
                                        selectedList.firstOrNull()?.let(onSetAs)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_copy_clipboard)) },
                                    onClick = {
                                        moreOpen = false
                                        selectedList.firstOrNull()?.let(onCopyClipboard)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_copy)) },
                                    onClick = {
                                        moreOpen = false
                                        destAction = "copy"
                                        destPath = ""
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_move)) },
                                    onClick = {
                                        moreOpen = false
                                        destAction = "move"
                                        destPath = ""
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_rename)) },
                                    onClick = {
                                        moreOpen = false
                                        val first = selectedList.singleOrNull() ?: return@DropdownMenuItem
                                        renameTarget = first
                                        renameText = first.substringAfterLast('/')
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_print)) },
                                    onClick = {
                                        moreOpen = false
                                        selectedList.firstOrNull()?.let(onPrint)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_shortcut)) },
                                    onClick = {
                                        moreOpen = false
                                        onShortcut()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_rotate)) },
                                    onClick = {
                                        moreOpen = false
                                        onRotate(selectedList)
                                        onClearSelection()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_resize)) },
                                    onClick = {
                                        moreOpen = false
                                        resizeOpen = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_fix_taken)) },
                                    onClick = {
                                        moreOpen = false
                                        onFixTakenAt(selectedList)
                                        onClearSelection()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        val allFavorite = selectedList.all { it in favoriteIds }
                                        Text(
                                            text = stringResource(
                                                if (allFavorite) {
                                                    R.string.action_unfavorite
                                                } else {
                                                    R.string.action_favorite
                                                },
                                            ),
                                        )
                                    },
                                    onClick = {
                                        moreOpen = false
                                        onToggleFavorite(selectedList)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(R.string.action_hide)) },
                                    onClick = {
                                        moreOpen = false
                                        onHide(selectedList)
                                        onClearSelection()
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (scanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            PullToRefreshBox(
                isRefreshing = scanning,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (browse.flatItems.isEmpty()) {
                    Text(
                        text = stringResource(R.string.content_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(24.dp),
                    )
                } else if (prefs.layout == AlbumLayout.List) {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        browse.groups.forEach { group ->
                            if (prefs.groupMode != ContentGroupMode.None && group.key.isNotEmpty()) {
                                item(key = "h-${group.key}") {
                                    GroupHeader(group.key, group.items.size, prefs.showCount)
                                }
                            }
                            items(group.items, key = { it.id }) { item ->
                                MediaListRow(
                                    item = item,
                                    selected = item.id in selectedIds,
                                    showFileName = prefs.showFileName,
                                    selecting = selecting,
                                    onClick = {
                                        if (selecting) onToggleSelect(item.id) else onOpenItem(item)
                                    },
                                    onLongClick = { onEnterSelect(item.id) },
                                )
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        browse.groups.forEach { group ->
                            if (prefs.groupMode != ContentGroupMode.None && group.key.isNotEmpty()) {
                                item(
                                    key = "h-${group.key}",
                                    span = { GridItemSpan(columns) },
                                ) {
                                    GroupHeader(group.key, group.items.size, prefs.showCount)
                                }
                            }
                            items(group.items, key = { it.id }) { item ->
                                MediaGridCell(
                                    item = item,
                                    selected = item.id in selectedIds,
                                    showFileName = prefs.showFileName,
                                    selecting = selecting,
                                    onClick = {
                                        if (selecting) onToggleSelect(item.id) else onOpenItem(item)
                                    },
                                    onLongClick = { onEnterSelect(item.id) },
                                )
                            }
                        }
                    }
                }
            }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text = stringResource(R.string.action_delete_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        if (isRecycleBin) {
                            R.string.action_delete_permanent_message
                        } else {
                            R.string.action_delete_confirm_message
                        },
                        selectedIds.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(selectedList)
                        onClearSelection()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text(text = stringResource(R.string.action_empty_recycle)) },
            text = { Text(text = stringResource(R.string.action_empty_recycle_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEmpty = false
                        onEmptyRecycle()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(text = stringResource(R.string.action_rename)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text(text = stringResource(R.string.action_rename_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        renameTarget = null
                        onRename(target, renameText)
                        onClearSelection()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    destAction?.let { action ->
        AlertDialog(
            onDismissRequest = { destAction = null },
            title = {
                Text(
                    text = stringResource(
                        if (action == "copy") R.string.action_copy else R.string.action_move,
                    ),
                )
            },
            text = {
                OutlinedTextField(
                    value = destPath,
                    onValueChange = { destPath = it },
                    label = { Text(text = stringResource(R.string.action_dest_folder_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val path = destPath.trim()
                        destAction = null
                        if (path.isNotEmpty()) {
                            if (action == "copy") onCopyTo(selectedList, path) else onMoveTo(selectedList, path)
                            onClearSelection()
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { destAction = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    if (resizeOpen) {
        AlertDialog(
            onDismissRequest = { resizeOpen = false },
            title = { Text(text = stringResource(R.string.action_resize)) },
            text = {
                OutlinedTextField(
                    value = resizeText,
                    onValueChange = { resizeText = it },
                    label = { Text(text = stringResource(R.string.action_resize_label)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        resizeOpen = false
                        val size = resizeText.toIntOrNull() ?: return@TextButton
                        onResize(selectedList, size)
                        onClearSelection()
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { resizeOpen = false }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
}

@Composable
private fun GroupHeader(key: String, count: Int, showCount: Boolean) {
    val label = when (key) {
        "" -> ""
        "unknown" -> stringResource(R.string.content_group_unknown)
        else -> formatGroupLabel(key)
    }
    Text(
        text = if (showCount && label.isNotEmpty()) "$label ($count)" else label,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 4.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridCell(
    item: MediaItem,
    selected: Boolean,
    showFileName: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .then(
                    if (selected) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                    } else {
                        Modifier
                    },
                ),
        ) {
            CoverThumbnail(
                path = item.id,
                modifier = Modifier.fillMaxSize(),
            )
            MediaBadges(item = item, modifier = Modifier.align(Alignment.BottomStart))
            if (selecting) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
        if (showFileName) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaListRow(
    item: MediaItem,
    selected: Boolean,
    showFileName: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            CoverThumbnail(path = item.id, modifier = Modifier.fillMaxSize())
            MediaBadges(item = item, modifier = Modifier.align(Alignment.BottomStart))
        }
        Spacer(modifier = Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (showFileName) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.folderPath,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selecting) {
            Checkbox(checked = selected, onCheckedChange = null)
        }
    }
}

@Composable
private fun MediaBadges(item: MediaItem, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val type = when (item.kind) {
            MediaKind.Gif -> "GIF"
            MediaKind.Raw -> "RAW"
            MediaKind.Svg -> "SVG"
            MediaKind.Portrait -> "P"
            MediaKind.Video -> "VID"
            MediaKind.Image -> null
        }
        if (type != null) {
            BadgeChip(type)
        }
        val duration = item.durationMs
        if (item.kind == MediaKind.Video && duration != null && duration > 0) {
            BadgeChip(formatDuration(duration))
        }
    }
}

@Composable
private fun BadgeChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val m = totalSec / 60
    val s = totalSec % 60
    return "%d:%02d".format(m, s)
}

@Composable
private fun kindLabel(kind: MediaKind): String = stringResource(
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
private fun contentSortLabel(mode: ContentSortMode): String = stringResource(
    when (mode) {
        ContentSortMode.Name -> R.string.album_sort_name
        ContentSortMode.NameNumeric -> R.string.album_sort_name_numeric
        ContentSortMode.Path -> R.string.album_sort_path
        ContentSortMode.PathNumeric -> R.string.album_sort_path_numeric
        ContentSortMode.Size -> R.string.album_sort_size
        ContentSortMode.DateModified -> R.string.album_sort_modified
        ContentSortMode.DateTaken -> R.string.album_sort_taken
        ContentSortMode.Random -> R.string.album_sort_random
    },
)

@Composable
private fun groupLabel(mode: ContentGroupMode): String = stringResource(
    when (mode) {
        ContentGroupMode.None -> R.string.content_group_none
        ContentGroupMode.ModifiedDay -> R.string.content_group_modified_day
        ContentGroupMode.ModifiedMonth -> R.string.content_group_modified_month
        ContentGroupMode.TakenDay -> R.string.content_group_taken_day
        ContentGroupMode.TakenMonth -> R.string.content_group_taken_month
        ContentGroupMode.Type -> R.string.content_group_type
        ContentGroupMode.Extension -> R.string.content_group_extension
        ContentGroupMode.Folder -> R.string.content_group_folder
        ContentGroupMode.DirectSubfolder -> R.string.content_group_direct_subfolder
    },
)
