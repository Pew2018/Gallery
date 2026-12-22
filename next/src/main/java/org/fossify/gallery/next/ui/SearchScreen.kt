@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.abs
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.AlbumHit
import org.fossify.gallery.next.browse.FileHit
import org.fossify.gallery.next.browse.GlobalSearchResults
import org.fossify.gallery.next.browse.HighlightSpan
import org.fossify.gallery.next.browse.PresentedAlbum
import org.fossify.gallery.next.browse.SearchCorpus
import org.fossify.gallery.next.browse.SEARCH_CONTENT_KEY
import org.fossify.gallery.next.browse.SearchDateField
import org.fossify.gallery.next.browse.SearchDateRange
import org.fossify.gallery.next.browse.SearchFilters
import org.fossify.gallery.next.browse.SearchScope
import org.fossify.gallery.next.browse.SearchSort
import org.fossify.gallery.next.browse.SearchUiState
import org.fossify.gallery.next.browse.centeringShiftPx
import org.fossify.gallery.next.browse.searchLibrary
import org.fossify.gallery.next.browse.verticalVisibleFraction
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.fossify.gallery.next.viewer.ViewerRect
import org.fossify.gallery.next.viewer.shouldKeepGridScroll
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Surface as M2Surface

internal val SearchUiStateSaver: Saver<SearchUiState, Any> = listSaver(
    save = { state ->
        val date = state.filters.dateRange
        listOf(
            state.query,
            state.scope.name,
            state.sort.name,
            state.filters.kinds.joinToString(",") { it.name },
            state.filters.albumPaths.joinToString("\u001f"),
            state.filters.favoritesOnly,
            date?.field?.name.orEmpty(),
            date?.fromMs ?: Long.MIN_VALUE,
            date?.toMs ?: Long.MIN_VALUE,
        )
    },
    restore = { values ->
        val kinds = (values[3] as String).split(',').filter { it.isNotEmpty() }
            .mapNotNull { runCatching { MediaKind.valueOf(it) }.getOrNull() }.toSet()
        val paths = (values[4] as String).split('\u001f').filter { it.isNotEmpty() }.toSet()
        val field = values[6] as String
        val from = values[7] as Long
        val to = values[8] as Long
        val range = if (field.isEmpty()) {
            null
        } else {
            SearchDateRange(
                field = SearchDateField.valueOf(field),
                fromMs = from.takeIf { it != Long.MIN_VALUE },
                toMs = to.takeIf { it != Long.MIN_VALUE },
            )
        }
        SearchUiState(
            query = values[0] as String,
            scope = SearchScope.valueOf(values[1] as String),
            sort = SearchSort.valueOf(values[2] as String),
            filters = SearchFilters(
                kinds = kinds,
                albumPaths = paths,
                favoritesOnly = values[5] as Boolean,
                dateRange = range,
            ),
        )
    },
)

/** Global search over albums and files. Blank query shows recent searches. */
@Composable
fun SearchScreen(
    state: SearchUiState,
    onStateChange: (SearchUiState) -> Unit,
    corpus: SearchCorpus,
    recentQueries: List<String>,
    onRecordSearch: (String) -> Unit,
    onClearRecent: () -> Unit,
    onClose: () -> Unit,
    indexReady: Boolean,
    scanning: Boolean,
    arranging: Boolean = false,
    onOpenFolder: (PresentedAlbum) -> Unit,
    onOpenItem: (MediaItem, List<MediaItem>) -> Unit,
    cellBounds: CellBoundsStore? = null,
    hiddenItemId: String? = null,
    closingItemId: String? = null,
) {
    var results by remember { mutableStateOf(GlobalSearchResults()) }
    var filterOpen by remember { mutableStateOf(false) }
    val latestState by rememberUpdatedState(state)
    val latestResults by rememberUpdatedState(results)
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val landing = LocalViewerLanding.current
    val windowBounds = LocalWindowBounds.current
    var contentOriginY by remember { mutableFloatStateOf(0f) }
    var deferredRevealId by remember { mutableStateOf<String?>(null) }
    val revealSettle = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    fun allPreviewFiles(source: GlobalSearchResults): List<FileHit> =
        source.files.take(AllFilePreview)

    fun fileSlotInAll(source: GlobalSearchResults, targetId: String): Int? {
        val preview = allPreviewFiles(source)
        val fileIndex = preview.indexOfFirst { it.item.id == targetId }
        if (fileIndex < 0) return null
        var slot = 0
        if (source.albums.isNotEmpty()) {
            slot += 1 + source.albums.take(AllAlbumPreview).size
        }
        if (source.files.isNotEmpty()) {
            slot += 1 + fileIndex
        }
        return slot
    }

    fun inCurrentResultView(
        scope: SearchScope,
        source: GlobalSearchResults,
        targetId: String,
    ): Boolean = when (scope) {
        SearchScope.Files -> source.files.any { it.item.id == targetId }
        SearchScope.All -> fileSlotInAll(source, targetId) != null
        SearchScope.Albums -> false
    }

    suspend fun revealCell(
        scope: SearchScope,
        source: GlobalSearchResults,
        targetId: String,
        animateSettle: Boolean,
        isWanted: () -> Boolean = { true },
    ): ViewerRect? {
        val store = cellBounds ?: return null
        val window = windowBounds ?: return null
        val inGrid = scope == SearchScope.Files
        val index = if (inGrid) {
            source.files.indexOfFirst { it.item.id == targetId }
        } else {
            fileSlotInAll(source, targetId) ?: return null
        }
        if (index < 0) return null

        fun geometryOf(slot: Int): SearchRevealGeometry? =
            if (inGrid) {
                gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == slot }
                    ?.let { SearchRevealGeometry(it.offset.y.toFloat(), it.size.height.toFloat()) }
            } else {
                listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == slot }
                    ?.let { SearchRevealGeometry(it.offset.toFloat(), it.size.toFloat()) }
            }
        fun viewportStart(): Float =
            if (inGrid) gridState.layoutInfo.viewportStartOffset.toFloat()
            else listState.layoutInfo.viewportStartOffset.toFloat()
        fun viewportEnd(): Float =
            if (inGrid) gridState.layoutInfo.viewportEndOffset.toFloat()
            else listState.layoutInfo.viewportEndOffset.toFloat()

        suspend fun scrollToIndex(slot: Int) {
            if (inGrid) gridState.scrollToItem(slot) else listState.scrollToItem(slot)
        }
        suspend fun scrollByPx(delta: Float) {
            if (inGrid) gridState.scrollBy(delta) else listState.scrollBy(delta)
        }
        suspend fun animateByPx(delta: Float) {
            if (inGrid) gridState.animateScrollBy(delta, revealSettle)
            else listState.animateScrollBy(delta, revealSettle)
        }

        val targetCentre = (window.centerY - contentOriginY) - viewportStart()
        fun shiftFor(geometry: SearchRevealGeometry): Float =
            centeringShiftPx(geometry.top + geometry.height / 2f, targetCentre)

        suspend fun settle(shift: Float) {
            if (!isWanted()) return
            if (animateSettle && abs(shift) <= window.height) animateByPx(shift) else scrollByPx(shift)
        }

        suspend fun settledRect(previous: ViewerRect?): ViewerRect? {
            repeat(2) { if (store.get(targetId) == previous) withFrameNanos { } }
            return store.get(targetId) ?: previous
        }

        val visible = geometryOf(index)
        if (visible != null) {
            val previous = store.get(targetId)
            val onScreen = verticalVisibleFraction(
                itemStart = visible.top,
                itemSize = visible.height,
                viewportStart = viewportStart(),
                viewportEnd = viewportEnd(),
            )
            if (shouldKeepGridScroll(onScreen)) return previous ?: settledRect(null)
            val shift = shiftFor(visible)
            if (shift == 0f) return previous ?: settledRect(null)
            settle(shift)
            return settledRect(previous)
        }

        if (!isWanted()) return null
        scrollToIndex(index)
        var placed = geometryOf(index)
        if (placed == null) {
            repeat(2) {
                withFrameNanos { }
                placed = geometryOf(index) ?: placed
            }
        }
        val geometry = placed ?: return null
        val previous = store.get(targetId)
        val shift = shiftFor(geometry)
        if (shift != 0f) settle(shift)
        return settledRect(previous)
    }

    // Landing requests are consumed inside effects, never read into composition: a page
    // settle used to invalidate the whole search screen (search field, chips and result
    // grid) while the viewer was paging, which made horizontal swipes drop frames.
    LaunchedEffect(landing) {
        val bridge = landing ?: return@LaunchedEffect
        snapshotFlow { bridge.pending }
            .collectLatest { request ->
                if (request == null || request.folderKey != SEARCH_CONTENT_KEY) {
                    return@collectLatest
                }
                val targetId = request.targetId
                if (!request.awaited) {
                    // Page-settle pre-positioning: wait out a quick swipe series before
                    // touching the list behind the opaque viewer. Scrolling and decoding
                    // covers there competes with the pager's own image decodes.
                    delay(SearchPrePositionDelayMs)
                    if (!bridge.isPending(request.token)) return@collectLatest
                    val stateSnapshot = latestState
                    val resultsSnapshot = latestResults
                    if (!inCurrentResultView(stateSnapshot.scope, resultsSnapshot, targetId)) {
                        bridge.complete(request.token, null)
                        return@collectLatest
                    }
                    var rect: ViewerRect? = null
                    try {
                        rect = revealCell(
                            scope = stateSnapshot.scope,
                            source = resultsSnapshot,
                            targetId = targetId,
                            animateSettle = false,
                            isWanted = { bridge.isPending(request.token) },
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        rect = null
                    } finally {
                        bridge.complete(request.token, rect)
                    }
                    return@collectLatest
                }
                if (!request.scrollNow) {
                    // A committed swipe shows the grid behind the shrinking photo: the
                    // scroll has to wait until the overlay is gone.
                    deferredRevealId = targetId
                    bridge.complete(request.token, null)
                    return@collectLatest
                }
                var stateSnapshot = latestState
                var resultsSnapshot = latestResults
                if (!inCurrentResultView(stateSnapshot.scope, resultsSnapshot, targetId)) {
                    if (
                        resultsSnapshot.files.any { it.item.id == targetId } &&
                        stateSnapshot.scope != SearchScope.Files
                    ) {
                        // The viewer paged to a file the All preview does not list. Bring
                        // up the full file grid before the close flight starts.
                        onStateChange(stateSnapshot.copy(scope = SearchScope.Files))
                        snapshotFlow { latestState.scope }.first { it == SearchScope.Files }
                        stateSnapshot = latestState
                        resultsSnapshot = latestResults
                    } else {
                        bridge.complete(request.token, null)
                        return@collectLatest
                    }
                }
                var rect: ViewerRect? = null
                try {
                    rect = revealCell(
                        scope = stateSnapshot.scope,
                        source = resultsSnapshot,
                        targetId = targetId,
                        animateSettle = false,
                        isWanted = { bridge.isPending(request.token) },
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    rect = null
                } finally {
                    bridge.complete(request.token, rect)
                }
            }
    }

    LaunchedEffect(landing) {
        val bridge = landing ?: return@LaunchedEffect
        snapshotFlow { bridge.viewerOpen to deferredRevealId }
            .collect { (viewerOpen, id) ->
                if (viewerOpen || id == null) return@collect
                var stateSnapshot = latestState
                var resultsSnapshot = latestResults
                if (!inCurrentResultView(stateSnapshot.scope, resultsSnapshot, id)) {
                    if (
                        resultsSnapshot.files.any { it.item.id == id } &&
                        stateSnapshot.scope != SearchScope.Files
                    ) {
                        onStateChange(stateSnapshot.copy(scope = SearchScope.Files))
                        snapshotFlow { latestState.scope }.first { it == SearchScope.Files }
                        stateSnapshot = latestState
                        resultsSnapshot = latestResults
                    } else {
                        deferredRevealId = null
                        return@collect
                    }
                }
                try {
                    revealCell(
                        scope = stateSnapshot.scope,
                        source = resultsSnapshot,
                        targetId = id,
                        animateSettle = true,
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                } finally {
                    deferredRevealId = null
                }
            }
    }
    LaunchedEffect(state, corpus) {
        if (state.query.isBlank()) {
            results = GlobalSearchResults()
            return@LaunchedEffect
        }
        delay(120)
        val snapshotState = state
        val snapshotCorpus = corpus
        results = withContext(Dispatchers.Default) {
            searchLibrary(snapshotCorpus, snapshotState)
        }
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissIme = rememberImeDismisser()
    val textFieldState = rememberTextFieldState(initialText = state.query)
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(state.query) {
        val current = textFieldState.text.toString()
        if (current != state.query) {
            textFieldState.setTextAndPlaceCursorAtEnd(state.query)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
            val current = latestState
            if (typed != current.query) onStateChange(current.copy(query = typed))
        }
    }

    fun recordCurrent() {
        val query = state.query.trim()
        if (query.isNotEmpty()) onRecordSearch(query)
    }

    fun openAlbum(album: PresentedAlbum) {
        recordCurrent()
        // Also drops focus: a still-focused search field would raise the IME again
        // on top of the folder or viewer that just opened.
        dismissIme()
        onOpenFolder(album)
    }

    fun openFile(item: MediaItem, list: List<MediaItem>) {
        recordCurrent()
        dismissIme()
        onOpenItem(item, list)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        if (LocalThemeStyle.current == ThemeStyle.Fluent) {
            AppSearchField(
                textFieldState = textFieldState,
                hint = stringResource(R.string.search_global_hint),
                onBack = onClose,
                onSearch = {
                    recordCurrent()
                    keyboard?.hide()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 40.dp),
                focusRequester = focusRequester,
            )
        } else if (LocalThemeStyle.current == ThemeStyle.Material2) {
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
                        onKeyboardAction = KeyboardActionHandler { _ ->
                            recordCurrent()
                            keyboard?.hide()
                        },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        cursorBrush = SolidColor(m2.secondary),
                        decorator = TextFieldDecorator { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (textFieldState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_global_hint),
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
                onSearch = {
                    recordCurrent()
                    keyboard?.hide()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(focusRequester),
                placeholder = { Text(text = stringResource(R.string.search_global_hint)) },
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchScope.entries.forEach { scope ->
                AppChoiceChip(
                    label = scopeLabel(scope),
                    selected = state.scope == scope,
                    onClick = { onStateChange(state.copy(scope = scope)) },
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            AppTextButton(onClick = { filterOpen = true }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = sortLabel(state.sort))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTextButton(onClick = { filterOpen = true }) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = filterLabel(state.filters.activeCount))
            }
            if (!state.filters.isEmpty) {
                AppTextButton(
                    onClick = { onStateChange(state.copy(filters = SearchFilters())) },
                ) {
                    Text(text = stringResource(R.string.search_filter_clear))
                }
            }
        }
        if (!state.filters.isEmpty) {
            ActiveFilterChips(
                filters = state.filters,
                onFiltersChange = { onStateChange(state.copy(filters = it)) },
            )
        }
        LibraryScanBar(active = indexReady && (scanning || arranging))
        LibraryLoadGate(ready = indexReady) {
            when {
                state.query.isBlank() -> SearchIdleContent(
                    recentQueries = recentQueries,
                    onSelectRecent = { onStateChange(state.copy(query = it)) },
                    onClearRecent = onClearRecent,
                )
                results.isEmpty -> SearchEmptyContent(
                    hasFilters = !state.filters.isEmpty,
                    onClearFilters = { onStateChange(state.copy(filters = SearchFilters())) },
                )
                state.scope == SearchScope.Albums -> AlbumsResultList(
                    hits = results.albums,
                    onOpenAlbum = ::openAlbum,
                )
                state.scope == SearchScope.Files -> FilesResultGrid(
                    hits = results.files,
                    state = gridState,
                    onContentOriginY = { contentOriginY = it },
                    cellBounds = cellBounds,
                    hiddenItemId = hiddenItemId,
                    closingItemId = closingItemId,
                    onOpenFile = ::openFile,
                )
                else -> AllResultsList(
                    results = results,
                    state = listState,
                    onContentOriginY = { contentOriginY = it },
                    cellBounds = cellBounds,
                    hiddenItemId = hiddenItemId,
                    closingItemId = closingItemId,
                    onOpenAlbum = ::openAlbum,
                    onOpenFile = ::openFile,
                    onSeeAllAlbums = { onStateChange(state.copy(scope = SearchScope.Albums)) },
                    onSeeAllFiles = { onStateChange(state.copy(scope = SearchScope.Files)) },
                )
            }
        }
    }

    if (filterOpen) {
        SearchFilterDialog(
            filters = state.filters,
            sort = state.sort,
            albums = corpus.albums,
            onFiltersChange = { onStateChange(state.copy(filters = it)) },
            onSortChange = { onStateChange(state.copy(sort = it)) },
            onDismissRequest = { filterOpen = false },
        )
    }
}

@Composable
private fun ActiveFilterChips(
    filters: SearchFilters,
    onFiltersChange: (SearchFilters) -> Unit,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        filters.kinds.forEach { kind ->
            AppChoiceChip(
                label = searchKindLabel(kind),
                selected = true,
                onClick = { onFiltersChange(filters.copy(kinds = filters.kinds - kind)) },
            )
        }
        if (filters.albumPaths.isNotEmpty()) {
            AppChoiceChip(
                label = "${stringResource(R.string.nav_albums)} ${filters.albumPaths.size}",
                selected = true,
                onClick = { onFiltersChange(filters.copy(albumPaths = emptySet())) },
            )
        }
        if (filters.favoritesOnly) {
            AppChoiceChip(
                label = stringResource(R.string.search_filter_favorites),
                selected = true,
                onClick = { onFiltersChange(filters.copy(favoritesOnly = false)) },
            )
        }
        val date = filters.dateRange
        if (date != null && (date.fromMs != null || date.toMs != null)) {
            val label = stringResource(
                if (date.field == SearchDateField.Taken) R.string.album_sort_taken else R.string.album_sort_modified,
            )
            AppChoiceChip(
                label = label,
                selected = true,
                onClick = { onFiltersChange(filters.copy(dateRange = null)) },
            )
        }
    }
}

@Composable
private fun SearchIdleContent(
    recentQueries: List<String>,
    onSelectRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.search_global_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (recentQueries.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.search_recent),
                    style = MaterialTheme.typography.titleSmall,
                    color = searchAccentColor(),
                    modifier = Modifier.weight(1f),
                )
                AppTextButton(onClick = onClearRecent) {
                    Text(text = stringResource(R.string.search_recent_clear))
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recentQueries.forEach { query ->
                    AppChoiceChip(
                        label = query,
                        selected = false,
                        onClick = { onSelectRecent(query) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyContent(
    hasFilters: Boolean,
    onClearFilters: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.search_no_results),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.search_no_results_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hasFilters) {
            AppTextButton(onClick = onClearFilters) {
                Text(text = stringResource(R.string.search_filter_clear))
            }
        }
    }
}

@Composable
private fun AllResultsList(
    results: GlobalSearchResults,
    state: LazyListState,
    onContentOriginY: (Float) -> Unit,
    cellBounds: CellBoundsStore?,
    hiddenItemId: String?,
    closingItemId: String?,
    onOpenAlbum: (PresentedAlbum) -> Unit,
    onOpenFile: (MediaItem, List<MediaItem>) -> Unit,
    onSeeAllAlbums: () -> Unit,
    onSeeAllFiles: () -> Unit,
) {
    val allFileItems = remember(results.files) { results.files.map { it.item } }
    val navInset = floatingNavBottomInset()
    LazyColumn(
        state = state,
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                onContentOriginY(coordinates.positionInRoot().y)
            },
        contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp + navInset),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (results.albums.isNotEmpty()) {
            item(key = "albums-header") {
                SearchSectionHeader(
                    title = stringResource(R.string.nav_albums),
                    count = results.albums.size,
                    onSeeAll = if (results.albums.size > AllAlbumPreview) onSeeAllAlbums else null,
                )
            }
            items(results.albums.take(AllAlbumPreview), key = { "album-${it.album.path}" }) { hit ->
                SearchAlbumRow(hit = hit, onClick = { onOpenAlbum(hit.album) })
            }
        }
        if (results.files.isNotEmpty()) {
            item(key = "files-header") {
                SearchSectionHeader(
                    title = stringResource(R.string.search_scope_files),
                    count = results.files.size,
                    onSeeAll = if (results.files.size > AllFilePreview) onSeeAllFiles else null,
                )
            }
            items(results.files.take(AllFilePreview), key = { "file-${it.item.id}" }) { hit ->
                DisposableEffect(hit.item.id) {
                    onDispose { cellBounds?.remove(hit.item.id) }
                }
                SearchFileRow(
                    hit = hit,
                    thumbHidden = hit.item.id == hiddenItemId || hit.item.id == closingItemId,
                    closing = hit.item.id == closingItemId,
                    onThumbPositioned = { coordinates -> cellBounds?.update(hit.item.id, coordinates) },
                    onClick = { onOpenFile(hit.item, allFileItems) },
                )
            }
        }
    }
}

@Composable
private fun AlbumsResultList(
    hits: List<AlbumHit>,
    onOpenAlbum: (PresentedAlbum) -> Unit,
) {
    val navInset = floatingNavBottomInset()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp + navInset),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(hits, key = { it.album.path }) { hit ->
            SearchAlbumRow(hit = hit, onClick = { onOpenAlbum(hit.album) })
        }
    }
}

@Composable
private fun FilesResultGrid(
    hits: List<FileHit>,
    state: LazyGridState,
    onContentOriginY: (Float) -> Unit,
    cellBounds: CellBoundsStore?,
    hiddenItemId: String?,
    closingItemId: String?,
    onOpenFile: (MediaItem, List<MediaItem>) -> Unit,
) {
    val allItems = remember(hits) { hits.map { it.item } }
    val navInset = floatingNavBottomInset()
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = state,
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                onContentOriginY(coordinates.positionInRoot().y)
            },
        contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 16.dp + navInset),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(hits, key = { it.item.id }) { hit ->
            DisposableEffect(hit.item.id) {
                onDispose { cellBounds?.remove(hit.item.id) }
            }
            SearchFileTile(
                hit = hit,
                thumbHidden = hit.item.id == hiddenItemId || hit.item.id == closingItemId,
                closing = hit.item.id == closingItemId,
                onThumbPositioned = { coordinates -> cellBounds?.update(hit.item.id, coordinates) },
                onClick = { onOpenFile(hit.item, allItems) },
            )
        }
    }
}

private const val AllAlbumPreview = 3
private const val AllFilePreview = 5

internal const val SEARCH_THUMB_CORNER_DP = 10f

/** Lets a quick series of pager swipes pass before pre-positioning the list behind it. */
private const val SearchPrePositionDelayMs = 220L

private data class SearchRevealGeometry(val top: Float, val height: Float)

@Composable
private fun SearchSectionHeader(
    title: String,
    count: Int,
    onSeeAll: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$title · $count",
            style = MaterialTheme.typography.titleSmall,
            color = searchAccentColor(),
            modifier = Modifier.weight(1f),
        )
        if (onSeeAll != null) {
            AppTextButton(onClick = onSeeAll) {
                Text(text = stringResource(R.string.search_section_see_all))
            }
        }
    }
}

@Composable
private fun SearchAlbumRow(
    hit: AlbumHit,
    onClick: () -> Unit,
) {
    val album = hit.album
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            CoverThumbnail(
                path = album.coverPath,
                mediaStoreId = album.coverMediaStoreId,
                video = album.coverIsVideo,
                modifiedAt = album.modifiedAt,
                cornerRadius = 10.dp,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlighted(album.name, hit.spans),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = album.path + " · " +
                    pluralStringResource(R.plurals.album_media_count, album.count, album.count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchFileRow(
    hit: FileHit,
    thumbHidden: Boolean,
    closing: Boolean,
    onThumbPositioned: (LayoutCoordinates) -> Unit,
    onClick: () -> Unit,
) {
    val item = hit.item
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchFileThumb(
            item = item,
            hidden = thumbHidden,
            closing = closing,
            modifier = Modifier.size(58.dp),
            onPositioned = onThumbPositioned,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlighted(item.displayName, hit.spans),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.folderPath,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchFileTile(
    hit: FileHit,
    thumbHidden: Boolean,
    closing: Boolean,
    onThumbPositioned: (LayoutCoordinates) -> Unit,
    onClick: () -> Unit,
) {
    val item = hit.item
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SEARCH_THUMB_CORNER_DP.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 2.dp),
    ) {
        SearchFileThumb(
            item = item,
            hidden = thumbHidden,
            closing = closing,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            onPositioned = onThumbPositioned,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = highlighted(item.displayName, hit.spans),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun SearchFileThumb(
    item: MediaItem,
    hidden: Boolean,
    closing: Boolean,
    modifier: Modifier = Modifier,
    onPositioned: ((LayoutCoordinates) -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(SEARCH_THUMB_CORNER_DP.dp))
            .background(
                if (closing) {
                    imagePlaceholderColor(item.id)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            )
            .onGloballyPositioned { coordinates -> onPositioned?.invoke(coordinates) },
    ) {
        CoverThumbnail(
            path = item.id,
            mediaStoreId = item.mediaStoreId,
            video = item.kind == MediaKind.Video,
            modifiedAt = item.modifiedAt,
            cornerRadius = SEARCH_THUMB_CORNER_DP.dp,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (hidden) Modifier.graphicsLayer { alpha = 0f } else Modifier,
                ),
        )
    }
}

@Composable
private fun searchAccentColor(): Color = if (LocalThemeStyle.current == ThemeStyle.Material2) {
    LocalM2Roles.current.accentText
} else {
    MaterialTheme.colorScheme.primary
}

@Composable
private fun highlighted(text: String, spans: List<HighlightSpan>): AnnotatedString {
    if (spans.isEmpty()) return AnnotatedString(text)
    val accent = searchAccentColor()
    return remember(text, spans, accent) {
        buildAnnotatedString {
            var cursor = 0
            for (span in spans) {
                val start = span.start.coerceIn(0, text.length)
                val end = span.end.coerceIn(start, text.length)
                if (start > cursor) append(text.substring(cursor, start))
                if (end > start) {
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) {
                        append(text.substring(start, end))
                    }
                }
                cursor = end
            }
            if (cursor < text.length) append(text.substring(cursor))
        }
    }
}

@Composable
private fun scopeLabel(scope: SearchScope): String = stringResource(
    when (scope) {
        SearchScope.All -> R.string.nav_all
        SearchScope.Albums -> R.string.nav_albums
        SearchScope.Files -> R.string.search_scope_files
    },
)

@Composable
private fun sortLabel(sort: SearchSort): String = stringResource(
    when (sort) {
        SearchSort.Relevance -> R.string.search_sort_relevance
        SearchSort.Name -> R.string.album_sort_name
        SearchSort.DateModified -> R.string.album_sort_modified
        SearchSort.DateTaken -> R.string.album_sort_taken
        SearchSort.Size -> R.string.album_sort_size
    },
)

@Composable
private fun filterLabel(activeCount: Int): String =
    if (activeCount > 0) {
        "${stringResource(R.string.content_filter)} $activeCount"
    } else {
        stringResource(R.string.content_filter)
    }

@Composable
private fun searchKindLabel(kind: MediaKind): String = stringResource(
    when (kind) {
        MediaKind.Image -> R.string.kind_image
        MediaKind.Video -> R.string.kind_video
        MediaKind.Gif -> R.string.kind_gif
        MediaKind.Raw -> R.string.kind_raw
        MediaKind.Svg -> R.string.kind_svg
        MediaKind.Portrait -> R.string.kind_portrait
    },
)
