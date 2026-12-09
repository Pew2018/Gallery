package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.SEARCH_CONTENT_KEY
import org.fossify.gallery.next.browse.ContentBrowseResult
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.userdata.ContentViewPrefs

@OptIn(ExperimentalMaterial3Api::class)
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
    onDeletePermanent: (List<String>) -> Unit = {},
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
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val textFieldState = rememberTextFieldState(initialText = query)
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(query) {
        val current = textFieldState.text.toString()
        if (current != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
            if (typed != query) onQueryChange(typed)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            onSearch = { keyboard?.hide() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .focusRequester(focusRequester),
            placeholder = { Text(text = stringResource(R.string.search_hint)) },
            leadingIcon = {
                IconButton(
                    onClick = {
                        if (selectedIds.isNotEmpty()) onClearSelection() else onClose()
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.search_back),
                    )
                }
            },
            trailingIcon = {
                if (textFieldState.text.isNotEmpty()) {
                    IconButton(onClick = { textFieldState.clearText() }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.search_clear),
                        )
                    }
                }
            },
        )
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
                emptyMessage = emptyMessage,
                showTitleRow = false,
                layoutReady = contentLayoutReady,
            )
        }
    }
}
