package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                slots.forEach { slot ->
                    val isSelected = slot == selected
                    val label = navSlotLabel(slot)
                    Surface(
                        onClick = { onSelect(slot) },
                        shape = RoundedCornerShape(22.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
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
