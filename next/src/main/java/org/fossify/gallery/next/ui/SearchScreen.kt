package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Surface as M2Surface
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import org.fossify.gallery.next.browse.PresentedAlbum
import org.fossify.gallery.next.browse.filterAlbumsByName
import org.fossify.gallery.next.ui.AppIconButton

/** Folder-name search. A blank query lists nothing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    albums: List<PresentedAlbum>,
    indexReady: Boolean,
    scanning: Boolean,
    arranging: Boolean = false,
    onOpenFolder: (PresentedAlbum) -> Unit,
) {
    val shown = remember(albums, query) {
        if (query.isBlank()) emptyList() else filterAlbumsByName(albums, query)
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
        if (LocalThemeStyle.current == ThemeStyle.Material2) {
            // MD2 has no SearchBar component; this is a 56dp raised 4dp-corner white search
            // field on the neutral page surface, with 48dp leading/trailing icon targets and
            // 16sp body text.
            val m2 = M2MaterialTheme.colors
            M2Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(56.dp),
                shape = RoundedCornerShape(M2Tokens.Corner),
                color = m2.surface,
                elevation = M2Tokens.TopBarElevation,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.search_back),
                        )
                    }
                    BasicTextField(
                        state = textFieldState,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .focusRequester(focusRequester),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        onKeyboardAction = KeyboardActionHandler { _ -> keyboard?.hide() },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        cursorBrush = SolidColor(m2.secondary),
                        decorator = TextFieldDecorator { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (textFieldState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.album_search_hint),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = m2.onSurface.copy(alpha = M2Tokens.EmphasisMedium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    if (textFieldState.text.isNotEmpty()) {
                        AppIconButton(onClick = { textFieldState.clearText() }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.search_clear),
                            )
                        }
                    }
                }
            }
        } else {
            SearchBarDefaults.InputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                onSearch = { keyboard?.hide() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(focusRequester),
                placeholder = { Text(text = stringResource(R.string.album_search_hint)) },
                leadingIcon = {
                    AppIconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.search_back),
                        )
                    }
                },
                trailingIcon = {
                    if (textFieldState.text.isNotEmpty()) {
                        AppIconButton(onClick = { textFieldState.clearText() }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.search_clear),
                            )
                        }
                    }
                },
            )
        }
        LibraryScanBar(active = indexReady && (scanning || arranging))
        LibraryLoadGate(ready = indexReady) {
            when {
                query.isBlank() -> Text(
                    text = stringResource(R.string.search_folders_prompt),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(24.dp),
                )
                shown.isEmpty() -> Text(
                    text = stringResource(R.string.album_search_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(24.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
                ) {
                    items(shown, key = { it.path }) { album ->
                        AlbumListRow(
                            album = album,
                            selected = false,
                            selecting = false,
                            onClick = { onOpenFolder(album) },
                            onLongClick = {},
                        )
                    }
                }
            }
        }
    }
}
