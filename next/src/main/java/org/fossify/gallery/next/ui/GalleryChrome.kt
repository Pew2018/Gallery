package org.fossify.gallery.next.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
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
            NavPillRow(
                slots = slots,
                selected = selected,
                onSelect = onSelect,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        val searchContainer by animateColorAsState(
            targetValue = if (searchSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            animationSpec = shellTween(),
            label = "searchContainer",
        )
        val searchIcon by animateColorAsState(
            targetValue = if (searchSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            animationSpec = shellTween(),
            label = "searchIcon",
        )
        Surface(
            onClick = onSearch,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = searchContainer,
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.search_open),
                    tint = searchIcon,
                )
            }
        }
    }
}

@Composable
private fun NavPillRow(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    onSelect: (HomeNavSlot) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labels = slots.associateWith { navSlotLabel(it) }
    val labelWidths = remember(labels, labelStyle, textMeasurer) {
        labels.mapValues { (_, text) ->
            textMeasurer.measure(
                text = text,
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            ).size.width.toFloat()
        }
    }
    val anims = HashMap<HomeNavSlot, Animatable<Float, AnimationVector1D>>(slots.size)
    slots.forEach { slot ->
        key(slot) {
            anims[slot] = remember(slot) {
                Animatable(if (slot == selected) 1f else 0f)
            }
        }
    }
    LaunchedEffect(selected, slots) {
        coroutineScope {
            slots.forEach { slot ->
                val anim = anims.getValue(slot)
                launch {
                    anim.animateTo(
                        targetValue = if (slot == selected) 1f else 0f,
                        animationSpec = shellTween(),
                    )
                }
            }
        }
    }
    val labelGapPx = with(density) { 6.dp.toPx() }
    val pillColor = scheme.secondaryContainer
    val idleIcon = scheme.onSurface
    val activeIcon = scheme.onSecondaryContainer

    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 6.dp),
        content = {
            Box(
                modifier = Modifier.background(
                    color = pillColor,
                    shape = RoundedCornerShape(22.dp),
                ),
            )
            slots.forEach { slot ->
                val weight = anims.getValue(slot).value
                val label = labels.getValue(slot)
                // +2px so the measured label is not clipped by a 1px measurer mismatch.
                val extraPx = ((labelGapPx + labelWidths.getValue(slot) + 2f) * weight)
                    .roundToInt()
                    .coerceAtLeast(0)
                Surface(
                    onClick = { onSelect(slot) },
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = navSlotIcon(slot),
                            contentDescription = label,
                            modifier = Modifier.size(24.dp),
                            tint = lerp(idleIcon, activeIcon, weight.coerceIn(0f, 1f)),
                        )
                        if (extraPx > 0) {
                            Box(
                                modifier = Modifier
                                    .width(with(density) { extraPx.toDp() })
                                    .clipToBounds(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = labelStyle,
                                        color = activeIcon,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val slotPlaceables = measurables.drop(1).map { it.measure(loose) }
        val slotWidths = slotPlaceables.map { it.width }
        val height = slotPlaceables.maxOfOrNull { it.height } ?: 0
        val width = if (constraints.maxWidth == Constraints.Infinity) {
            slotWidths.sum()
        } else {
            constraints.maxWidth
        }
        val starts = spaceEvenlyStarts(slotWidths, width)
        val weights = slots.map { anims.getValue(it).value }
        val pill = navPillBounds(starts, slotWidths, weights)
        val pillWidth = pill?.second?.roundToInt()?.coerceIn(0, width) ?: 0
        val pillPlaceable = measurables.first().measure(
            Constraints.fixed(pillWidth, height.coerceAtLeast(0)),
        )
        layout(width, height) {
            if (pill != null && pillWidth > 0 && height > 0) {
                pillPlaceable.placeRelative(pill.first.roundToInt(), 0)
            }
            slotPlaceables.forEachIndexed { index, placeable ->
                val y = ((height - placeable.height) / 2).coerceAtLeast(0)
                placeable.placeRelative(starts[index], y)
            }
        }
    }
}
