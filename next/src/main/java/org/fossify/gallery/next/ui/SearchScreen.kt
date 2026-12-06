package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.SEARCH_CONTENT_KEY
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.userdata.ContentViewPrefs

@Composable
fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    browse: ContentBrowseResult,
    prefs: ContentViewPrefs,
    selectedIds: Set<String>,
    scanning: Boolean,
    onRefresh: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onEnterSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onOpenItem: (MediaItem) -> Unit,
    onShare: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onHide: (List<String>) -> Unit,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: (List<String>) -> Unit = {},
    contentLayoutReady: Boolean = true,
    contentActions: ContentGridActions,
) {
    val emptyMessage = if (query.isBlank()) {
        stringResource(R.string.search_empty_hint)
    } else {
        stringResource(R.string.search_empty_none)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                description = stringResource(R.string.search_back),
                onClick = {
                    if (selectedIds.isNotEmpty()) onClearSelection() else onClose()
                },
            )
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text(text = stringResource(R.string.search_hint)) },
            )
            ToolIconButton(
                icon = Icons.Filled.Close,
                description = stringResource(R.string.search_clear),
                onClick = { if (query.isNotEmpty()) onQueryChange("") },
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            ContentGridScreen(
                folderKey = SEARCH_CONTENT_KEY,
                title = stringResource(R.string.search_title),
                browse = browse,
                prefs = prefs,
                selectedIds = selectedIds,
                scanning = scanning,
                onRefresh = onRefresh,
                onToggleSelect = onToggleSelect,
                onEnterSelect = onEnterSelect,
                onClearSelection = onClearSelection,
                onSetSort = contentActions.onSetSort,
                onReshuffleRandom = contentActions.onReshuffleRandom,
                onSetGroup = contentActions.onSetGroup,
                onToggleReverseGroups = contentActions.onToggleReverseGroups,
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
                emptyMessage = emptyMessage,
                showTitleRow = false,
                layoutReady = contentLayoutReady,
            )
        }
    }
}
