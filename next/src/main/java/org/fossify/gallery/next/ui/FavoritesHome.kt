package org.fossify.gallery.next.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.browse.ResolvedFavorites
import org.fossify.gallery.next.browse.SelectionState
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.userdata.ContentViewPrefs

@Composable
fun FavoritesHome(
    pageActive: Boolean = true,
    resolved: ResolvedFavorites,
    browse: ContentBrowseResult,
    prefs: ContentViewPrefs,
    selection: SelectionState,
    onApplyPaint: (added: Set<String>, removed: Set<String>) -> Unit = { _, _ -> },
    scanning: Boolean,
    onRefresh: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onOpenFolder: (Folder) -> Unit,
    onShare: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onDeletePermanent: (List<String>) -> Unit = {},
    onHide: (List<String>) -> Unit,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (List<String>) -> Unit = {},
    contentLayoutReady: Boolean = true,
    arranging: Boolean = false,
    /** True while favorite folders are re-resolved over the current list. */
    foldersArranging: Boolean = false,
    sourcesReady: Boolean = true,
    nameQuery: String = "",
    onNameQueryChange: (String) -> Unit = {},
    cellBounds: CellBoundsStore? = null,
    hiddenItemId: String? = null,
    closingItemId: String? = null,
    contentActions: ContentGridActions,
    /** Non-null when favorites is the leftmost slot. The gear leads the tab row. */
    onOpenSettings: (() -> Unit)? = null,
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onOpenSettings != null) {
                ToolIconButton(
                    icon = Icons.Filled.Settings,
                    description = stringResource(R.string.settings_open),
                    onClick = onOpenSettings,
                )
            }
            SecondaryTabRow(
                selectedTabIndex = tab,
                modifier = if (onOpenSettings != null) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text(text = stringResource(R.string.favorites_files)) },
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text(text = stringResource(R.string.favorites_folders)) },
            )
            }
        }
        when (tab) {
            0 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (resolved.unavailableFiles.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.source_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        resolved.unavailableFiles.forEach { path ->
                            Text(
                                text = path,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    ContentGridScreen(
                        folderKey = "__favorites__",
                        title = stringResource(R.string.nav_favorites),
                        browse = browse,
                        prefs = prefs,
                        selection = selection,
                        scanning = scanning,
                        onRefresh = onRefresh,
                        onToggleSelect = onToggleSelect,
                        onEnterSelect = onEnterSelect,
                        onClearSelection = onClearSelection,
                        onApplyPaint = onApplyPaint,
                        onSetSort = contentActions.onSetSort,
                        onReshuffleRandom = contentActions.onReshuffleRandom,
                        onSetGroup = contentActions.onSetGroup,
                        onToggleShowCount = contentActions.onToggleShowCount,
                        onSetShortcuts = contentActions.onSetShortcuts,
                        onResetShortcuts = contentActions.onResetShortcuts,
                        onToggleShowFileName = contentActions.onToggleShowFileName,
                        onSetLayout = contentActions.onSetLayout,
                        onToggleFilter = contentActions.onToggleFilter,
                        onSetColumnsPortrait = contentActions.onSetColumnsPortrait,
                        onSetColumnsLandscape = contentActions.onSetColumnsLandscape,
                        onOpenItem = onOpenItem,
                        onShare = onShare,
                        onDelete = onDelete,
                        onDeletePermanent = onDeletePermanent,
                        onHide = onHide,
                        onOpenWith = contentActions.onOpenWith,
                        onSetAs = contentActions.onSetAs,
                        onCopyClipboard = contentActions.onCopyClipboard,
                        onPrint = contentActions.onPrint,
                        onShortcut = contentActions.onShortcut,
                        onRestore = contentActions.onRestore,
                        onEmptyRecycle = contentActions.onEmptyRecycle,
                        onCopyTo = contentActions.onCopyTo,
                        onMoveTo = contentActions.onMoveTo,
                        onRename = contentActions.onRename,
                        onRotate = contentActions.onRotate,
                        onResize = contentActions.onResize,
                        onFixTakenAt = contentActions.onFixTakenAt,
                        favoriteIds = favoriteIds,
                        onToggleFavorite = onToggleFavorite,
                        localSearch = true,
                        nameQuery = nameQuery,
                        onNameQueryChange = onNameQueryChange,
                        localSearchHint = stringResource(R.string.favorites_search_hint),
                        pageActive = pageActive,
                        layoutReady = contentLayoutReady,
                        arranging = arranging,
                        cellBounds = cellBounds,
                        hiddenItemId = hiddenItemId,
                        closingItemId = closingItemId,
                        onOpenSettings = onOpenSettings,
                        settingsInMenu = onOpenSettings != null,
                    )
                }
            }
            else -> {
                val navInset = floatingNavBottomInset()
                Column(modifier = Modifier.fillMaxSize()) {
                    LibraryScanBar(active = sourcesReady && foldersArranging)
                    LibraryLoadGate(ready = sourcesReady) {
                    LazyColumn(
                        state = rememberEphemeralLazyListState(placeKey = "favorites#folders"),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = navInset),
                    ) {
                        if (resolved.folders.isEmpty() && resolved.unavailableFolders.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.favorites_empty_folders),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(24.dp),
                                )
                            }
                        }
                        items(resolved.folders, key = { it.path }) { folder ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFolder(folder) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Text(text = folder.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = pluralStringResource(R.plurals.folders_count, folder.count, folder.count),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (resolved.unavailableFolders.isNotEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.source_unavailable),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                            items(resolved.unavailableFolders) { path ->
                                Text(
                                    text = path,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

data class ContentGridActions(
    val onSetSort: (org.fossify.gallery.next.browse.ContentSortMode, Boolean) -> Unit = { _, _ -> },
    val onReshuffleRandom: () -> Unit = {},
    val onSetGroup: (org.fossify.gallery.next.browse.ContentGroupGranularity) -> Unit = {},
    val onToggleShowCount: () -> Unit = {},
    val onToggleShowFileName: () -> Unit = {},
    val onSetLayout: (org.fossify.gallery.next.browse.AlbumLayout) -> Unit = {},
    val onToggleFilter: (org.fossify.gallery.next.index.MediaKind) -> Unit = {},
    val onSetColumnsPortrait: (Int) -> Unit = {},
    val onSetColumnsLandscape: (Int) -> Unit = {},
    val onSetShortcuts: (List<org.fossify.gallery.next.browse.ContentShortcutAction>) -> Unit = {},
    val onResetShortcuts: () -> Unit = {},
    val onOpenWith: (String) -> Unit = {},
    val onSetAs: (String) -> Unit = {},
    val onCopyClipboard: (String) -> Unit = {},
    val onPrint: (String) -> Unit = {},
    val onShortcut: (String) -> Unit = {},
    val onRestore: (List<String>) -> Unit = {},
    val onEmptyRecycle: () -> Unit = {},
    /** Opens the picker; the destination comes back through the host, not from this screen. */
    val onCopyTo: (List<String>) -> Unit = {},
    val onMoveTo: (List<String>) -> Unit = {},
    val onRename: (String, String) -> Unit = { _, _ -> },
    val onRotate: (List<String>) -> Unit = {},
    val onResize: (List<String>, Int, Int) -> Unit = { _, _, _ -> },
    val onFixTakenAt: (List<String>, Long, Boolean) -> Unit = { _, _, _ -> },
)
