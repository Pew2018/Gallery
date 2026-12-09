package org.fossify.gallery.next.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True only when this activity instance was recreated in the same process.
 * Scroll state is then seeded from [LibrarySession]. A fresh launch leaves this
 * false so a cold start still opens at the top.
 */
internal val LocalRestoreLibraryPlaces = staticCompositionLocalOf { false }

/**
 * Like [androidx.compose.foundation.lazy.rememberLazyListState], but **not**
 * [androidx.compose.runtime.saveable.rememberSaveable].
 *
 * Saved state would reopen a killed process mid-grid. The position is kept in
 * the process instead, and read back only while [LocalRestoreLibraryPlaces] is
 * set. A warm resume still keeps scroll because the remembered object survives.
 *
 * Positions are written only after the list has items, so an empty first layout
 * cannot replace a saved index with 0.
 */
@Composable
fun rememberEphemeralLazyListState(
    placeKey: String? = null,
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
): LazyListState {
    val restore = LocalRestoreLibraryPlaces.current
    val state = remember(placeKey, restore) {
        val saved = if (restore && placeKey != null) LibrarySession.listPlace(placeKey) else null
        LazyListState(
            saved?.first ?: initialFirstVisibleItemIndex,
            saved?.second ?: initialFirstVisibleItemScrollOffset,
        )
    }
    if (placeKey != null) TrackListPlace(placeKey, state)
    return state
}

/** Same as [rememberEphemeralLazyListState] for grids. */
@Composable
fun rememberEphemeralLazyGridState(
    placeKey: String? = null,
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
): LazyGridState {
    val restore = LocalRestoreLibraryPlaces.current
    val state = remember(placeKey, restore) {
        val saved = if (restore && placeKey != null) LibrarySession.gridPlace(placeKey) else null
        LazyGridState(
            saved?.first ?: initialFirstVisibleItemIndex,
            saved?.second ?: initialFirstVisibleItemScrollOffset,
        )
    }
    if (placeKey != null) TrackGridPlace(placeKey, state)
    return state
}

@Composable
private fun TrackListPlace(placeKey: String, state: LazyListState) {
    LaunchedEffect(state, placeKey) {
        snapshotFlow {
            val count = state.layoutInfo.totalItemsCount
            if (count == 0) null else state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
        }.collect { place ->
            if (place != null) LibrarySession.saveListPlace(placeKey, place.first, place.second)
        }
    }
    DisposableEffect(state, placeKey) {
        onDispose {
            if (state.layoutInfo.totalItemsCount > 0) {
                LibrarySession.saveListPlace(
                    placeKey,
                    state.firstVisibleItemIndex,
                    state.firstVisibleItemScrollOffset,
                )
            }
        }
    }
}

@Composable
private fun TrackGridPlace(placeKey: String, state: LazyGridState) {
    LaunchedEffect(state, placeKey) {
        snapshotFlow {
            val count = state.layoutInfo.totalItemsCount
            if (count == 0) null else state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
        }.collect { place ->
            if (place != null) LibrarySession.saveGridPlace(placeKey, place.first, place.second)
        }
    }
    DisposableEffect(state, placeKey) {
        onDispose {
            if (state.layoutInfo.totalItemsCount > 0) {
                LibrarySession.saveGridPlace(
                    placeKey,
                    state.firstVisibleItemIndex,
                    state.firstVisibleItemScrollOffset,
                )
            }
        }
    }
}
