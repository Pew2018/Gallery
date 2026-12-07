package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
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

/** Outlined at rest, filled when selected — closer to Photos' lighter glyphs. */
private fun navSlotIcon(slot: HomeNavSlot, selected: Boolean): ImageVector = when (slot) {
    HomeNavSlot.Albums -> if (selected) Icons.Filled.PhotoAlbum else Icons.Outlined.PhotoAlbum
    HomeNavSlot.All -> if (selected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
    HomeNavSlot.Favorites -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    HomeNavSlot.Photos -> if (selected) Icons.Filled.Photo else Icons.Outlined.Photo
}

/** Soft stadium behind the active tab (not the default circular tonal button). */
private val NavSelectedShape = RoundedCornerShape(16.dp)

/**
 * Home chrome: Material 3 Expressive [HorizontalFloatingToolbar] + search FAB.
 * Tuned toward Google Photos: shared frosted container color, outlined icons,
 * rounded selected chip, circular search control matching the pill.
 *
 * Do not put [Modifier.fillMaxWidth] on the toolbar itself: the FAB overload
 * remeasures the icon row with `maxWidth = contentIntrinsicWidth`, which throws
 * when `fillMaxWidth` has already forced `minWidth == maxWidth == screen`.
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
    // Keep the Expressive toolbar; only retint. True backdrop blur would mean
    // leaving this component for a custom draw path (skipped on purpose).
    val glass = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)
    val onGlass = MaterialTheme.colorScheme.onSurface
    val colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
        toolbarContainerColor = glass,
        toolbarContentColor = onGlass,
        fabContainerColor = glass,
        fabContentColor = onGlass,
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            floatingActionButton = {
                FloatingToolbarDefaults.StandardFloatingActionButton(
                    onClick = onSearch,
                    // D021: search control is circular; Expressive default is a rounded square.
                    shape = CircleShape,
                    containerColor = glass,
                    contentColor = onGlass,
                ) {
                    Icon(
                        imageVector = if (searchSelected) Icons.Filled.Search else Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.search_open),
                    )
                }
            },
            colors = colors,
        ) {
            slots.forEach { slot ->
                val label = navSlotLabel(slot)
                val active = slot == selected
                val icon = navSlotIcon(slot, selected = active)
                if (active) {
                    FilledTonalIconButton(
                        onClick = { onSelect(slot) },
                        shape = NavSelectedShape,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Icon(imageVector = icon, contentDescription = label)
                    }
                } else {
                    IconButton(onClick = { onSelect(slot) }) {
                        Icon(imageVector = icon, contentDescription = label)
                    }
                }
            }
        }
    }
}

@Composable
fun floatingNavBottomInset(): Dp = LocalFloatingNavBottomInset.current
