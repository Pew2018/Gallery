package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoAlbum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.HomeNavSlot

/** Measured floating-nav overlay height; grids add this to contentPadding.bottom. */
val LocalFloatingNavBottomInset = compositionLocalOf { 0.dp }

@Composable
fun ToolIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tooltip: String? = null,
    tint: Color? = null,
) {
    val button: @Composable () -> Unit = {
        IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = tint ?: LocalContentColor.current,
            )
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

/**
 * One step above the page. A 3dp shadow disappears on a dark surface, so the
 * capsule also uses the highest surface tone.
 */
private val NavBarElevation = 6.dp

/**
 * Real laid-out width of an icon-only [ShortNavigationBarItem] (material3 1.5.0).
 * [NavigationBarVerticalItemTokens.ActiveIndicatorWidth] is 56dp: icon 24 plus
 * 16dp of indicator padding on each side. The toolbar sizes itself from
 * maxIntrinsicWidth, and that pass ignores the indicator's fixed constraints,
 * so each item reports 48dp and the last slot is clipped. Pinning the width
 * makes the intrinsic match the layout.
 */
internal val NavSlotWidth = 56.dp
private val NavIndicatorWidth = NavSlotWidth
private val NavIndicatorHeight = 32.dp
private val NavIconSize = 24.dp

/** Horizontal padding inside [HorizontalFloatingToolbar], each side. */
internal val NavToolbarHorizontalPadding = 8.dp

/** Capsule width for [slotCount] slots, including the toolbar's horizontal padding. */
internal fun galleryNavToolbarWidth(slotCount: Int): Dp {
    require(slotCount >= 0) { "slotCount" }
    return NavSlotWidth * slotCount + NavToolbarHorizontalPadding * 2
}

/** Outlined at rest, filled when selected. The indicator animation is separate. */
private fun navSlotIcon(slot: HomeNavSlot, selected: Boolean): ImageVector = when (slot) {
    HomeNavSlot.Albums -> if (selected) Icons.Filled.PhotoAlbum else Icons.Outlined.PhotoAlbum
    HomeNavSlot.All -> if (selected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
    HomeNavSlot.Favorites -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    HomeNavSlot.Photos -> if (selected) Icons.Filled.Photo else Icons.Outlined.Photo
}

/**
 * Home chrome: Material 3 Expressive [HorizontalFloatingToolbar] plus a separate
 * search circle. Slots are icon-only [ShortNavigationBarItem]s, so the selection
 * pill and its motion belong to that control.
 *
 * Do not put [Modifier.fillMaxWidth] on the toolbar itself: the FAB overload
 * remeasures the icon row with `maxWidth = contentIntrinsicWidth`, which throws
 * when `fillMaxWidth` has already forced `minWidth == maxWidth == screen`.
 * Each slot is [NavSlotWidth] so the intrinsic width matches the 56dp indicator.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GalleryBottomBar(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
    onSelect: (HomeNavSlot) -> Unit,
    onSearch: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val barColor = scheme.surfaceContainerHighest
    val iconColor = scheme.onSurface
    val searchContainer = if (searchSelected) scheme.secondaryContainer else barColor
    val searchContent = if (searchSelected) scheme.onSecondaryContainer else iconColor
    val itemColors = ShortNavigationBarItemDefaults.colors(
        selectedIconColor = scheme.onSecondaryContainer,
        selectedTextColorTopIconPosition = scheme.onSecondaryContainer,
        selectedTextColorStartIconPosition = scheme.onSecondaryContainer,
        selectedIndicatorColor = scheme.secondaryContainer,
        unselectedIconColor = iconColor,
        unselectedTextColor = iconColor,
        disabledIconColor = iconColor.copy(alpha = 0.38f),
        disabledTextColor = iconColor.copy(alpha = 0.38f),
    )
    val colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
        toolbarContainerColor = barColor,
        toolbarContentColor = iconColor,
        fabContainerColor = searchContainer,
        fabContentColor = searchContent,
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            expandedShadowElevation = NavBarElevation,
            contentPadding = PaddingValues(horizontal = NavToolbarHorizontalPadding, vertical = 0.dp),
            floatingActionButton = {
                FloatingToolbarDefaults.StandardFloatingActionButton(
                    onClick = onSearch,
                    shape = CircleShape,
                    containerColor = searchContainer,
                    contentColor = searchContent,
                ) {
                    Icon(
                        imageVector = if (searchSelected) Icons.Filled.Search else Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.search_open),
                    )
                }
            },
            colors = colors,
        ) {
            Row(
                modifier = Modifier
                    .width(NavSlotWidth * slots.size)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                slots.forEach { slot ->
                    key(slot) {
                        val active = slot == selected
                        ShortNavigationBarItem(
                            selected = active,
                            onClick = { onSelect(slot) },
                            modifier = Modifier.width(NavSlotWidth),
                            colors = itemColors,
                            icon = {
                                Icon(
                                    imageVector = navSlotIcon(slot, selected = active),
                                    contentDescription = navSlotLabel(slot),
                                    modifier = Modifier.size(NavIconSize),
                                )
                            },
                            label = null,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Icon row for the browse-settings preview. Same glyphs and indicator colors as
 * the live bar, painted in place. [ShortNavigationBarItem] always animates, so
 * the preview does not use it: reordering the leftmost slot must not play one.
 *
 * [labels] lines up with [slots] by index and is spoken, not shown.
 */
@Composable
fun GalleryNavCapsuleRow(
    slots: List<HomeNavSlot>,
    labels: List<String>,
    selected: HomeNavSlot?,
    onSelect: (HomeNavSlot) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        slots.zip(labels).forEach { (slot, label) ->
            key(slot) {
                NavPreviewSlot(
                    slot = slot,
                    label = label,
                    selected = slot == selected,
                    interactive = interactive,
                    onClick = { onSelect(slot) },
                )
            }
        }
    }
}

@Composable
private fun NavPreviewSlot(
    slot: HomeNavSlot,
    label: String,
    selected: Boolean,
    interactive: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val selection = if (interactive) {
        Modifier.selectable(
            selected = selected,
            role = Role.Tab,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .size(NavIndicatorWidth, NavIndicatorHeight)
            .clip(CircleShape)
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .then(selection),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = navSlotIcon(slot, selected = selected),
            contentDescription = label,
            modifier = Modifier.size(NavIconSize),
            tint = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
        )
    }
}

@Composable
fun floatingNavBottomInset(): Dp = LocalFloatingNavBottomInset.current

/** First load of a library page. Later refreshes keep the previous rows and use a bar. */
@Composable
internal fun LibraryLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
