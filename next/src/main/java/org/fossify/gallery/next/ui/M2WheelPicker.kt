package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Text as M2Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/**
 * Material 2 wheel picker column ported from TiebaLite's WheelPicker/TimePicker:
 * a snapping LazyColumn with the selected row centered between two 1dp dividers.
 * Selected text is high-emphasis h6; neighbours use medium-emphasis subtitle1.
 */
@Composable
fun M2WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 36.dp,
    visibleRows: Int = 5,
) {
    require(visibleRows % 2 == 1) { "visibleRows must be odd" }
    if (items.isEmpty()) return
    val half = visibleRows / 2
    val state = rememberLazyListState(
        initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, items.lastIndex),
    )
    val itemHeightPx = with(LocalDensity.current) { itemHeight.toPx() }
    val currentOnSelected by rememberUpdatedState(onSelected)
    val currentSelected by rememberUpdatedState(selectedIndex)

    LaunchedEffect(state) {
        // After the user's drag/fling stops, snap the nearest row to the centre and report it.
        snapshotFlow { state.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                if (scrolling) return@collect
                val offset = state.firstVisibleItemScrollOffset
                val extra = if (offset > itemHeightPx / 2f) 1 else 0
                val center = (state.firstVisibleItemIndex + extra).coerceIn(0, items.lastIndex)
                if (state.firstVisibleItemIndex != center || offset != 0) {
                    state.animateScrollToItem(center)
                }
                if (center != currentSelected) currentOnSelected(center)
            }
    }
    LaunchedEffect(selectedIndex) {
        val target = selectedIndex.coerceIn(0, items.lastIndex)
        if (!state.isScrollInProgress && state.firstVisibleItemIndex != target) {
            state.animateScrollToItem(target)
        }
    }

    val colors = M2MaterialTheme.colors
    val dividerColor = LocalM2Roles.current.divider
    Box(
        modifier = modifier.height(itemHeight * visibleRows),
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = itemHeight * half),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(items.size) { index ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    M2Text(
                        text = items[index],
                        color = if (selected) {
                            colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
                        } else {
                            colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
                        },
                        fontSize = if (selected) 20.sp else 16.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        // Two hairlines framing the centred row, like TiebaLite's NumberPickerDivider.
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemHeight),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(dividerColor),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(dividerColor),
            )
        }
    }
}
