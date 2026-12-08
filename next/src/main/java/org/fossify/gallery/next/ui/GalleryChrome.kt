package org.fossify.gallery.next.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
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

/** Outlined at rest, filled when selected — closer to Photos' lighter glyphs. */
private fun navSlotIcon(slot: HomeNavSlot, selected: Boolean): ImageVector = when (slot) {
    HomeNavSlot.Albums -> if (selected) Icons.Filled.PhotoAlbum else Icons.Outlined.PhotoAlbum
    HomeNavSlot.All -> if (selected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
    HomeNavSlot.Favorites -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    HomeNavSlot.Photos -> if (selected) Icons.Filled.Photo else Icons.Outlined.Photo
}

/**
 * Home chrome: Material 3 Expressive [HorizontalFloatingToolbar] plus a separate
 * search button. The bar keeps a frosted surfaceContainer, and the search
 * control stays a circle on that same neutral color — not primary.
 *
 * Slots are [GalleryNavCapsuleRow]: the selected slot is a stadium capsule
 * (filled icon and label), and the others are text until the pane is narrow
 * or the font is large, when they fall back to icons.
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
    // Pane width, before the side inset, so a 360dp phone still counts as wide
    // enough for labels. Measured outside the toolbar: its FAB overload
    // remeasures content with a tighter max, which would flip this decision.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        val paneWidth = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                floatingActionButton = {
                    FloatingToolbarDefaults.StandardFloatingActionButton(
                        onClick = onSearch,
                        // Neutral surfaceContainer circle, not a primary rounded square.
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
                GalleryNavCapsuleRow(
                    slots = slots,
                    labels = slots.map { navSlotLabel(it) },
                    selected = selected,
                    onSelect = onSelect,
                    availableWidth = paneWidth,
                )
            }
        }
    }
}

/**
 * The slot capsules without the search button, so a browse-settings preview
 * can place the same row. [labels] lines up with [slots] by index. The row
 * hugs its slots; do not stretch it with [Modifier.fillMaxWidth].
 *
 * [availableWidth] is the pane width used by [showNavSlotLabel]. Leave it
 * unspecified and the row reads the incoming max constraint instead.
 * [interactive] is false for that preview: same capsule, no tab clicks.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GalleryNavCapsuleRow(
    slots: List<HomeNavSlot>,
    labels: List<String>,
    selected: HomeNavSlot?,
    onSelect: (HomeNavSlot) -> Unit,
    modifier: Modifier = Modifier,
    availableWidth: Dp = Dp.Unspecified,
    interactive: Boolean = true,
) {
    if (availableWidth == Dp.Unspecified) {
        BoxWithConstraints(modifier = modifier) {
            NavCapsuleSlots(
                slots = slots,
                labels = labels,
                selected = selected,
                onSelect = onSelect,
                availableWidth = maxWidth,
                interactive = interactive,
            )
        }
    } else {
        NavCapsuleSlots(
            slots = slots,
            labels = labels,
            selected = selected,
            onSelect = onSelect,
            availableWidth = availableWidth,
            interactive = interactive,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavCapsuleSlots(
    slots: List<HomeNavSlot>,
    labels: List<String>,
    selected: HomeNavSlot?,
    onSelect: (HomeNavSlot) -> Unit,
    availableWidth: Dp,
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        slots.zip(labels).forEach { (slot, label) ->
            key(slot) {
                val active = slot == selected
                NavCapsuleSlot(
                    slot = slot,
                    label = label,
                    selected = active,
                    showLabel = showNavSlotLabel(
                        selected = active,
                        availableWidthDp = availableWidth.value,
                        fontScale = fontScale,
                    ),
                    interactive = interactive,
                    onClick = { onSelect(slot) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NavCapsuleSlot(
    slot: HomeNavSlot,
    label: String,
    selected: Boolean,
    showLabel: Boolean,
    interactive: Boolean,
    onClick: () -> Unit,
) {
    val showIcon = selected || !showLabel
    // Keep the filled glyph while the icon shrinks away, so the exit does not
    // flash the outlined form.
    var filledIcon by remember { mutableStateOf(selected) }
    if (showIcon) filledIcon = selected

    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val background by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else Color.Transparent,
        animationSpec = motion.fastEffectsSpec(),
        label = "navCapsuleBackground",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
        animationSpec = motion.fastEffectsSpec(),
        label = "navCapsuleForeground",
    )
    val horizontalPadding by animateDpAsState(
        targetValue = if (selected) 16.dp else 12.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "navCapsulePadding",
    )
    val expand = motion.fastSpatialSpec<IntSize>()
    val fade = motion.fastEffectsSpec<Float>()

    val selection = if (interactive) {
        Modifier.selectable(
            selected = selected,
            role = Role.Tab,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(background)
            .then(selection)
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = showIcon,
            enter = fadeIn(fade) + expandHorizontally(expand, expandFrom = Alignment.End),
            exit = fadeOut(fade) + shrinkHorizontally(expand, shrinkTowards = Alignment.End),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = navSlotIcon(slot, selected = filledIcon),
                    contentDescription = if (showLabel) null else label,
                    modifier = Modifier.size(24.dp),
                    tint = foreground,
                )
                if (showLabel) Spacer(Modifier.width(8.dp))
            }
        }
        AnimatedVisibility(
            visible = showLabel,
            enter = fadeIn(fade) + expandHorizontally(expand, expandFrom = Alignment.Start),
            exit = fadeOut(fade) + shrinkHorizontally(expand, shrinkTowards = Alignment.Start),
        ) {
            Text(
                text = label,
                color = foreground,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun floatingNavBottomInset(): Dp = LocalFloatingNavBottomInset.current
