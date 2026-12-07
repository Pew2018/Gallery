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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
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
    tooltip: String? = null,
) {
    val button: @Composable () -> Unit = {
        IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
            Icon(imageVector = icon, contentDescription = description)
        }
    }
    // 不传 tooltip 时行为与之前完全一致（零回归）
    if (tooltip != null) {
        PhotosTooltip(text = tooltip) { button() }
    } else {
        button()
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
    val labels = slots.associateWith { navSlotLabel(it) }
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
    val pillColor = scheme.secondaryContainer
    val idleIcon = scheme.onSurface
    val activeIcon = scheme.onSecondaryContainer

    // 三档降级（文档 §10）：每个槽产出三个变体（a=icon+text, b=text, c=icon），
    // measure 阶段分别量三档总宽，选第一档能放下的。切换是瞬时重排，无 animator。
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
                val weight = anims.getValue(slot).value.coerceIn(0f, 1f)
                val label = labels.getValue(slot)
                // a: icon + text
                NavSlotVariant(
                    slot = slot,
                    label = label,
                    weight = weight,
                    mode = TabBarMode.IconAndText,
                    labelStyle = labelStyle,
                    idleIcon = idleIcon,
                    activeIcon = activeIcon,
                    onSelect = onSelect,
                )
                // b: text only
                NavSlotVariant(
                    slot = slot,
                    label = label,
                    weight = weight,
                    mode = TabBarMode.TextOnly,
                    labelStyle = labelStyle,
                    idleIcon = idleIcon,
                    activeIcon = activeIcon,
                    onSelect = onSelect,
                )
                // c: icon only
                NavSlotVariant(
                    slot = slot,
                    label = label,
                    weight = weight,
                    mode = TabBarMode.IconOnly,
                    labelStyle = labelStyle,
                    idleIcon = idleIcon,
                    activeIcon = activeIcon,
                    onSelect = onSelect,
                )
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val pillMeasurable = measurables.first()
        // 剩余 measurable 按 slot 顺序，每个 slot 连续三个变体 [a, b, c]
        val slotCount = slots.size
        val variantPlaceables = measurables.drop(1).map { it.measure(loose) }
        val height = variantPlaceables.maxOfOrNull { it.height } ?: 0
        val width = constraints.maxWidth
        val availableWidth = if (width == Constraints.Infinity) Int.MAX_VALUE else width

        fun modeWidth(modeIndex: Int): Int {
            // 该档下所有槽的宽度之和
            var sum = 0
            for (i in 0 until slotCount) {
                sum += variantPlaceables[i * 3 + modeIndex].width
            }
            return sum
        }

        val mode = tabBarMode(
            iconAndTextWidth = modeWidth(0),
            textOnlyWidth = modeWidth(1),
            iconOnlyWidth = modeWidth(2),
            availableWidthPx = availableWidth,
        )
        val modeIndex = mode.ordinal

        val slotPlaceables = (0 until slotCount).map { i -> variantPlaceables[i * 3 + modeIndex] }
        val slotWidths = slotPlaceables.map { it.width }
        val starts = spaceEvenlyStarts(slotWidths, availableWidth)
        val weights = slots.map { anims.getValue(it).value }
        val pill = navPillBounds(starts, slotWidths, weights)
        val pillWidth = pill?.second?.roundToInt()?.coerceIn(0, availableWidth) ?: 0
        val pillPlaceable = pillMeasurable.measure(
            Constraints.fixed(pillWidth, height.coerceAtLeast(0)),
        )
        layout(availableWidth, height) {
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

@Composable
private fun NavSlotVariant(
    slot: HomeNavSlot,
    label: String,
    weight: Float,
    mode: TabBarMode,
    labelStyle: androidx.compose.ui.text.TextStyle,
    idleIcon: Color,
    activeIcon: Color,
    onSelect: (HomeNavSlot) -> Unit,
) {
    val showIcon = mode != TabBarMode.TextOnly
    val showText = mode != TabBarMode.IconOnly
    val horizontalPadding = when (mode) {
        TabBarMode.IconAndText -> 8.dp
        TabBarMode.TextOnly -> 8.dp
        TabBarMode.IconOnly -> 12.dp
    }
    Surface(
        onClick = { onSelect(slot) },
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showIcon) {
                Icon(
                    imageVector = navSlotIcon(slot),
                    // c 模式文字挪进 contentDescription（文档 §10）
                    contentDescription = if (showText) null else label,
                    modifier = Modifier.size(24.dp),
                    tint = lerp(idleIcon, activeIcon, weight),
                )
            }
            if (showIcon && showText) {
                Spacer(modifier = Modifier.width(6.dp))
            }
            if (showText) {
                Text(
                    text = label,
                    style = labelStyle,
                    color = activeIcon,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer { alpha = weight },
                )
            }
        }
    }
}
