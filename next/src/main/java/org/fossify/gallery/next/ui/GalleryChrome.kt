package org.fossify.gallery.next.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.HomeNavSlot

@Composable
fun ToolIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(imageVector = icon, contentDescription = description)
    }
}

fun GalleryDestination.homeNavSlot(): HomeNavSlot? = when (this) {
    GalleryDestination.Albums, is GalleryDestination.Folder -> HomeNavSlot.Albums
    GalleryDestination.AllContent -> HomeNavSlot.All
    GalleryDestination.Favorites -> HomeNavSlot.Favorites
    GalleryDestination.Photos,
    is GalleryDestination.PhotoConfigView,
    is GalleryDestination.PhotoConfigEdit,
    -> HomeNavSlot.Photos
    GalleryDestination.Search -> null
}

@Composable
fun navSlotLabel(slot: HomeNavSlot): String = stringResource(
    when (slot) {
        HomeNavSlot.Albums -> R.string.nav_albums
        HomeNavSlot.All -> R.string.nav_all
        HomeNavSlot.Favorites -> R.string.nav_favorites
        HomeNavSlot.Photos -> R.string.nav_photos
    },
)

private fun navSlotIcon(slot: HomeNavSlot): ImageVector = when (slot) {
    HomeNavSlot.Albums -> Icons.Filled.PhotoAlbum
    HomeNavSlot.All -> Icons.Filled.PhotoLibrary
    HomeNavSlot.Favorites -> Icons.Filled.Favorite
    HomeNavSlot.Photos -> Icons.Filled.Photo
}

private data class NavSlotBounds(val x: Float, val width: Float)

private val NavHighlightSpec = tween<Float>(durationMillis = 280, easing = FastOutSlowInEasing)

@Composable
fun GalleryBottomBar(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
    onSelect: (HomeNavSlot) -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 6.dp,
        ) {
            val density = LocalDensity.current
            val highlightOffset = remember { Animatable(0f) }
            val highlightWidth = remember { Animatable(0f) }
            var slotBounds by remember { mutableStateOf<Map<HomeNavSlot, NavSlotBounds>>(emptyMap()) }
            var highlightReady by remember { mutableStateOf(false) }
            val targetBounds = selected?.let { slotBounds[it] }

            LaunchedEffect(selected, targetBounds) {
                if (targetBounds == null) {
                    if (highlightReady) {
                        highlightWidth.animateTo(0f, NavHighlightSpec)
                    }
                    return@LaunchedEffect
                }
                if (!highlightReady) {
                    highlightOffset.snapTo(targetBounds.x)
                    highlightWidth.snapTo(targetBounds.width)
                    highlightReady = true
                    return@LaunchedEffect
                }
                coroutineScope {
                    launch { highlightOffset.animateTo(targetBounds.x, NavHighlightSpec) }
                    launch { highlightWidth.animateTo(targetBounds.width, NavHighlightSpec) }
                }
            }

            Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                Box(modifier = Modifier.matchParentSize()) {
                    if (highlightWidth.value > 0f) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxHeight()
                                .offset { IntOffset(highlightOffset.value.roundToInt(), 0) }
                                .width(with(density) { highlightWidth.value.toDp() })
                                .background(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(22.dp),
                                ),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    slots.forEach { slot ->
                        val isSelected = slot == selected
                        val label = navSlotLabel(slot)
                        Surface(
                            onClick = { onSelect(slot) },
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Transparent,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val next = NavSlotBounds(
                                    x = coords.positionInParent().x,
                                    width = coords.size.width.toFloat(),
                                )
                                val current = slotBounds[slot]
                                if (
                                    current == null ||
                                    abs(current.x - next.x) > 0.5f ||
                                    abs(current.width - next.width) > 0.5f
                                ) {
                                    slotBounds = slotBounds + (slot to next)
                                }
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = navSlotIcon(slot),
                                    contentDescription = label,
                                )
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Surface(
            onClick = onSearch,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = if (searchSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.search_open),
                )
            }
        }
    }
}
