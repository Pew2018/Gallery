package org.fossify.gallery.next.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Like [androidx.compose.foundation.lazy.rememberLazyListState], but **not**
 * [androidx.compose.runtime.saveable.rememberSaveable].
 *
 * Default Lazy*State savers restore firstVisibleItem after process death, so a
 * cold start can reopen mid-grid. Warm resume (activity still alive) still keeps
 * scroll because the remembered object survives.
 */
@Composable
fun rememberEphemeralLazyListState(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
): LazyListState = remember {
    LazyListState(initialFirstVisibleItemIndex, initialFirstVisibleItemScrollOffset)
}

/** Same as [rememberEphemeralLazyListState] for grids. */
@Composable
fun rememberEphemeralLazyGridState(
    initialFirstVisibleItemIndex: Int = 0,
    initialFirstVisibleItemScrollOffset: Int = 0,
): LazyGridState = remember {
    LazyGridState(initialFirstVisibleItemIndex, initialFirstVisibleItemScrollOffset)
}
