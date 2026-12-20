package org.fossify.gallery.next.ui

import android.os.SystemClock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.microsoft.fluentui.tokenized.navigation.TabBar as FluentTabBar
import com.microsoft.fluentui.tokenized.navigation.TabData as FluentTabData
import kotlinx.coroutines.delay
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.material.BottomNavigation as M2BottomNavigation
import androidx.compose.material.BottomNavigationItem as M2BottomNavigationItem
import androidx.compose.material.Icon as M2Icon
import androidx.compose.material.IconButton as M2IconButton
import androidx.compose.material.MaterialTheme as M2MaterialTheme

/** Measured overlay height when the bar floats over content; zero while it is docked. */
val LocalFloatingNavBottomInset = compositionLocalOf { 0.dp }

/** M3E only: true keeps the floating pill toolbar, false docks the official NavigationBar. */
val LocalFloatingBottomBar = compositionLocalOf { true }

/** How the bottom bar relates to pages: floating over them, or owning its own bottom strip. */
internal enum class BottomBarPlacement { Overlay, InFlow }

/**
 * M2 ignores the floating setting and always pins a bottom navigation; M3E and Fluent float
 * by default and dock when the user turns the floating bar off. Both the bar and the
 * destination shell read this one decision so pages never have to ask which skin is active.
 */
internal fun galleryBottomBarPlacement(
    style: ThemeStyle,
    floatingBottomBar: Boolean,
): BottomBarPlacement = when (style) {
    ThemeStyle.Material2 -> BottomBarPlacement.InFlow
    ThemeStyle.Material3Expressive, ThemeStyle.Fluent ->
        if (floatingBottomBar) BottomBarPlacement.Overlay else BottomBarPlacement.InFlow
}

@Composable
fun ToolIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tooltip: String? = null,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    val button: @Composable () -> Unit = {
        if (LocalThemeStyle.current == ThemeStyle.Material2) {
            // MD2 app bar actions are 48dp touch targets with high-emphasis icons; inside an
            // M2 top bar they switch to the top-bar foreground role instead of surface ink.
            val colors = M2MaterialTheme.colors
            val topBarColor = LocalM2TopBarContentColor.current
            val enabledColor = tint ?: topBarColor ?: colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
            val iconColor = if (enabled) enabledColor else (topBarColor?.copy(
                alpha = M2Tokens.EmphasisDisabled,
            ) ?: colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled))
            M2IconButton(
                onClick = onClick,
                modifier = Modifier.size(M2Tokens.TouchTarget),
                enabled = enabled,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    tint = iconColor,
                )
            }
        } else if (LocalThemeStyle.current == ThemeStyle.Fluent) {
            val topBarColor = LocalFluentTopBarContentColor.current
            val baseColor = tint ?: topBarColor ?: LocalContentColor.current
            CompositionLocalProvider(LocalContentColor provides baseColor) {
                FluentIconAction(
                    onClick = onClick,
                    enabled = enabled,
                    size = if (topBarColor != null) {
                        FluentTokens.IconActionCompact
                    } else {
                        FluentTokens.TouchTarget
                    },
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = description,
                        tint = LocalContentColor.current,
                    )
                }
            }
        } else {
            IconButton(onClick = onClick, modifier = Modifier.size(40.dp), enabled = enabled) {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    tint = tint ?: LocalContentColor.current,
                )
            }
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
@Composable
fun GalleryBottomBar(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
    onSelect: (HomeNavSlot) -> Unit,
    onSearch: () -> Unit,
) {
    val style = LocalThemeStyle.current
    when (galleryBottomBarPlacement(style, LocalFloatingBottomBar.current)) {
        BottomBarPlacement.InFlow -> {
            when (style) {
                ThemeStyle.Material2 ->
                    GalleryBottomBarM2(slots, selected, searchSelected, onSelect, onSearch)
                ThemeStyle.Fluent ->
                    GalleryBottomBarFluentDocked(slots, selected, searchSelected, onSelect, onSearch)
                ThemeStyle.Material3Expressive ->
                    GalleryBottomBarM3Docked(slots, selected, searchSelected, onSelect, onSearch)
            }
            return
        }
        BottomBarPlacement.Overlay -> Unit
    }
    if (style == ThemeStyle.Fluent) {
        GalleryBottomBarFluentFloating(slots, selected, searchSelected, onSelect, onSearch)
        return
    }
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

/** One tab in the Fluent navigation bars: a saved slot or the trailing search entry. */
internal data class FluentNavTab(
    val slot: HomeNavSlot?,
    val title: String,
    val selected: Boolean,
    val isSearch: Boolean,
)

/**
 * Tab list for the Fluent bottom bars: every saved slot in order plus search last. Docked
 * Fluent bars always show every label (the M3E wide-pane label rule does not apply).
 */
internal fun fluentNavTabs(
    slots: List<HomeNavSlot>,
    labels: List<String>,
    searchLabel: String,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
): List<FluentNavTab> {
    require(labels.size == slots.size) { "labels" }
    return slots.zip(labels).map { (slot, label) ->
        FluentNavTab(slot = slot, title = label, selected = slot == selected, isSearch = false)
    } + FluentNavTab(
        slot = null,
        title = searchLabel,
        selected = searchSelected,
        isSearch = true,
    )
}

/** Selected tab index for Fluent TabBar; -1 when neither a slot nor search is active. */
internal fun fluentBottomBarSelectedIndex(tabs: List<FluentNavTab>): Int =
    tabs.indexOfFirst { it.selected }

/**
 * Fluent docked bottom bar: Fluent's own [FluentTabBar] across the full width with a top
 * hairline and labels for every slot plus search, above the navigation-bar inset.
 */
@Composable
private fun GalleryBottomBarFluentDocked(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
    onSelect: (HomeNavSlot) -> Unit,
    onSearch: () -> Unit,
) {
    val roles = LocalFluentRoles.current
    val tabs = fluentNavTabs(
        slots = slots,
        labels = slots.map { navSlotLabel(it) },
        searchLabel = stringResource(R.string.search_open),
        selected = selected,
        searchSelected = searchSelected,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(roles.bottomBar)
            .navigationBarsPadding(),
    ) {
        FluentTabBar(
            tabDataList = tabs.map { tab ->
                val unselectedIcon = if (tab.isSearch) {
                    Icons.Outlined.Search
                } else {
                    navSlotIcon(tab.slot!!, selected = false)
                }
                val selectedIcon = if (tab.isSearch) {
                    Icons.Filled.Search
                } else {
                    navSlotIcon(tab.slot!!, selected = true)
                }
                FluentTabData(
                    title = tab.title,
                    icon = unselectedIcon,
                    selectedIcon = selectedIcon,
                    onClick = {
                        if (tab.isSearch) onSearch() else onSelect(tab.slot!!)
                    },
                    accessibilityDescription = tab.title,
                )
            },
            selectedIndex = fluentBottomBarSelectedIndex(tabs),
        )
    }
}

/**
 * Fluent floating bottom bar: a token-drawn capsule over content (selected brand pill, neutral
 * card surface, hairline border) with the same slot/search actions as the docked TabBar.
 */
@Composable
private fun GalleryBottomBarFluentFloating(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
    onSelect: (HomeNavSlot) -> Unit,
    onSearch: () -> Unit,
) {
    val roles = LocalFluentRoles.current
    val scheme = MaterialTheme.colorScheme
    val tabs = fluentNavTabs(
        slots = slots,
        labels = slots.map { navSlotLabel(it) },
        searchLabel = stringResource(R.string.search_open),
        selected = selected,
        searchSelected = searchSelected,
    )
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier = Modifier
                .shadow(FluentTokens.FloatingBarElevation, shape, clip = false)
                .clip(shape)
                .background(roles.bottomBar)
                .border(1.dp, roles.divider, shape)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                key(tab.isSearch, tab.slot) {
                    val active = tab.selected
                    Box(
                        modifier = Modifier
                            .size(FluentTokens.TouchTarget)
                            .clip(CircleShape)
                            .background(if (active) roles.accentFill else Color.Transparent)
                            .selectable(
                                selected = active,
                                role = Role.Tab,
                                onClick = { if (tab.isSearch) onSearch() else onSelect(tab.slot!!) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (tab.isSearch) {
                                if (active) Icons.Filled.Search else Icons.Outlined.Search
                            } else {
                                navSlotIcon(tab.slot!!, selected = active)
                            },
                            contentDescription = tab.title,
                            tint = if (active) roles.onAccentFill else scheme.onSurfaceVariant,
                            modifier = Modifier.size(NavIconSize),
                        )
                    }
                }
            }
        }
    }
}

/**
 * M3E docked bottom bar: the official Material 3 [NavigationBar] with [NavigationBarItem]s
 * for every saved slot plus search, edge to edge with its default tonal surface and labels.
 * Selected slot keeps the same outlined/filled icon pair as the floating toolbar.
 */
@Composable
private fun GalleryBottomBarM3Docked(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
    onSelect: (HomeNavSlot) -> Unit,
    onSearch: () -> Unit,
) {
    val searchLabel = stringResource(R.string.search_open)
    NavigationBar(modifier = Modifier.fillMaxWidth()) {
        slots.forEach { slot ->
            key(slot) {
                val active = slot == selected
                val label = navSlotLabel(slot)
                NavigationBarItem(
                    selected = active,
                    onClick = { onSelect(slot) },
                    icon = {
                        Icon(
                            imageVector = navSlotIcon(slot, selected = active),
                            contentDescription = label,
                            modifier = Modifier.size(NavIconSize),
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
        NavigationBarItem(
            selected = searchSelected,
            onClick = onSearch,
            icon = {
                Icon(
                    imageVector = if (searchSelected) Icons.Filled.Search else Icons.Outlined.Search,
                    contentDescription = searchLabel,
                    modifier = Modifier.size(NavIconSize),
                )
            },
            label = {
                Text(
                    text = searchLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

/**
 * Material 2 skin bottom bar: a real M2 [M2BottomNavigation], pinned edge to edge, with the
 * same slots, selection, search action and measured height contract as the M3E capsule.
 * It still lives inside the single outer box measured by `PredictiveBackDismiss`, so the
 * reserved page strip follows the taller/shorter bar without any other screen knowing the skin.
 */
@Composable
private fun GalleryBottomBarM2(
    slots: List<HomeNavSlot>,
    selected: HomeNavSlot?,
    searchSelected: Boolean,
    onSelect: (HomeNavSlot) -> Unit,
    onSearch: () -> Unit,
) {
    val roles = LocalM2Roles.current
    val selectedColor = roles.selected
    val unselectedColor = roles.unselected
    M2BottomNavigation(
        windowInsets = WindowInsets.navigationBars,
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = roles.bottomBarSurface,
        contentColor = roles.onBottomBarSurface,
        elevation = 8.dp,
    ) {
        slots.forEach { slot ->
            key(slot) {
                val active = slot == selected
                M2BottomNavigationItem(
                    selected = active,
                    onClick = { onSelect(slot) },
                    icon = {
                        M2Icon(
                            imageVector = navSlotIcon(slot, selected = active),
                            contentDescription = navSlotLabel(slot),
                            modifier = Modifier.size(NavIconSize),
                        )
                    },
                    label = null,
                    alwaysShowLabel = false,
                    selectedContentColor = selectedColor,
                    unselectedContentColor = unselectedColor,
                )
            }
        }
        M2BottomNavigationItem(
            selected = searchSelected,
            onClick = onSearch,
            icon = {
                M2Icon(
                    imageVector = if (searchSelected) Icons.Filled.Search else Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.search_open),
                    modifier = Modifier.size(NavIconSize),
                )
            },
            label = null,
            alwaysShowLabel = false,
            selectedContentColor = selectedColor,
            unselectedContentColor = unselectedColor,
        )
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
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    val fluentShape = RoundedCornerShape(50)
    val trackModifier = if (fluent) {
        val scheme = MaterialTheme.colorScheme
        modifier
            .clip(fluentShape)
            .background(scheme.surfaceContainerHighest)
            .padding(horizontal = 8.dp)
    } else {
        modifier
    }
    Row(
        modifier = trackModifier,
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
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    val fluentRoles = LocalFluentRoles.current
    val pill = when {
        material2 -> Color.Transparent
        fluent -> if (selected) fluentRoles.accentFill else Color.Transparent
        selected -> scheme.secondaryContainer
        else -> Color.Transparent
    }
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
            .background(pill)
            .then(selection),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = navSlotIcon(slot, selected = selected),
            contentDescription = label,
            modifier = Modifier.size(NavIconSize),
            tint = when {
                material2 && selected -> scheme.primary
                material2 -> scheme.onSurface.copy(alpha = 0.6f)
                fluent && selected -> fluentRoles.onAccentFill
                fluent -> scheme.onSurfaceVariant
                selected -> scheme.onSecondaryContainer
                else -> scheme.onSurface
            },
        )
    }
}

@Composable
fun floatingNavBottomInset(): Dp = LocalFloatingNavBottomInset.current

/**
 * Pull-to-refresh host: M3E/M2 keep the untouched Material 3 [PullToRefreshBox]; Fluent keeps
 * the same host but paints its indicator with Fluent Background2 container and brand fill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    if (LocalThemeStyle.current != ThemeStyle.Fluent) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            content = content,
        )
        return
    }
    val state = rememberPullToRefreshState()
    val roles = LocalFluentRoles.current
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = roles.card,
                color = roles.accentFill,
            )
        },
        content = content,
    )
}

/** Delay before the first-load indicator appears, so a fast hydrate never flashes. */
private const val LoadIndicatorDelayMs = 120L

/** Shortest time the indicator stays once it has appeared. */
private const val LoadIndicatorMinVisibleMs = 240L

/**
 * First load of a library page. Later refreshes keep the previous rows and use a bar.
 *
 * The contained indicator (48dp container, 38dp morphing shape) reads as a state
 * instead of a floating glyph. It waits [LoadIndicatorDelayMs] before appearing:
 * a snapshot that resolves from cache in a few frames would otherwise show half
 * a morph and a hard cut, which reads as a glitch.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryLoading(modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LoadIndicatorDelayMs)
        visible = true
    }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (visible) {
            AppContainedLoadingIndicator()
        }
    }
}

/**
 * First-load gate for a library page: the indicator fades through to the content
 * on one clock, so the grid does not pop in over an empty surface.
 *
 * The gate also owns the minimum visible time. [LibraryLoading] can only delay its
 * own appearance; holding the indicator after the snapshot is ready has to happen
 * here, or the composable would be removed mid-morph.
 *
 * A snapshot that is ready inside [LoadIndicatorDelayMs] never shows the indicator
 * at all: the content simply fades in.
 *
 * [slowAfterMs] > 0 turns a wait that never resolves into a visible state: after that
 * delay the spinner becomes "still reading" with a retry. A first scan can be slow on a
 * large library, and a page that only ever shows an indeterminate spinner looks like a
 * frozen app — which is exactly how the cold-start stall was reported.
 */
@Composable
internal fun LibraryLoadGate(
    ready: Boolean,
    modifier: Modifier = Modifier,
    /** Zero disables the slow state: the page only ever waits. */
    slowAfterMs: Long = 0L,
    onRetry: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var showContent by remember { mutableStateOf(ready) }
    var slow by remember { mutableStateOf(false) }
    val startedAt = remember { SystemClock.uptimeMillis() }
    LaunchedEffect(ready) {
        if (ready) {
            val indicatorAt = startedAt + LoadIndicatorDelayMs
            val minEnd = indicatorAt + LoadIndicatorMinVisibleMs
            val now = SystemClock.uptimeMillis()
            if (now in indicatorAt until minEnd) delay(minEnd - now)
            slow = false
            showContent = true
        } else {
            showContent = false
        }
    }
    LaunchedEffect(ready, slowAfterMs) {
        // Ready cancels this effect, so a wait that resolves keeps the spinner's state.
        if (ready || slowAfterMs <= 0L) return@LaunchedEffect
        delay(slowAfterMs)
        slow = true
    }
    val motion = MaterialTheme.motionScheme
    val state = when {
        showContent -> LoadGateState.Ready
        slow -> LoadGateState.Slow
        else -> LoadGateState.Loading
    }
    AnimatedContent(
        targetState = state,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val enterFade = motion.defaultEffectsSpec<Float>()
            val exitFade = motion.fastEffectsSpec<Float>()
            if (targetState == LoadGateState.Ready) {
                // Fade-through: the indicator leaves while the grid arrives from 92%.
                val scale = motion.defaultSpatialSpec<Float>()
                (fadeIn(enterFade) + scaleIn(initialScale = 0.92f, animationSpec = scale)) togetherWith
                    (fadeOut(exitFade) + scaleOut(targetScale = 0.96f, animationSpec = scale))
            } else {
                fadeIn(exitFade) togetherWith fadeOut(exitFade)
            }
        },
        label = "library-load-gate",
    ) { current ->
        when (current) {
            LoadGateState.Ready -> content()
            LoadGateState.Slow -> LibraryLoadSlow(onRetry = onRetry)
            LoadGateState.Loading -> LibraryLoading()
        }
    }
}

private enum class LoadGateState { Loading, Slow, Ready }

/** Delay before a page admits the first scan is taking unusually long. */
internal const val IndexLoadSlowAfterMs = 8_000L

/**
 * The waiting state after [IndexLoadSlowAfterMs]. It says what is happening and offers the
 * one action that can help; without it a slow scan is indistinguishable from a hang.
 */
@Composable
private fun LibraryLoadSlow(onRetry: (() -> Unit)?) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.library_load_slow),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.library_load_slow_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (onRetry != null) {
                AppButton(
                    onClick = onRetry,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Text(text = stringResource(R.string.action_retry))
                }
            }
        }
    }
}

/** Longest the scan bar holds after a short refresh, so cached scans cannot blink. */
private const val ScanBarMinVisibleMs = 300L

/** How long the pull indicator stays and spins after the finger lets go. */
internal const val PullRefreshVisibleMs = 1_000L

/**
 * One pull, one spin.
 *
 * [onRefresh] runs immediately. The indicator is raised in that same call, holds for
 * [PullRefreshVisibleMs], then drops so the circle retracts. A second pull restarts
 * the second. The lambda is stable: the pull box restarts its settle whenever the
 * callback identity changes, which would cut the spin short.
 */
@Composable
internal fun rememberPullRefresh(onRefresh: () -> Unit): PullRefresh {
    val beat = remember { mutableIntStateOf(0) }
    val showing = remember { mutableStateOf(false) }
    val current = rememberUpdatedState(onRefresh)
    val action = remember<() -> Unit> {
        {
            beat.intValue += 1
            showing.value = true
            current.value()
        }
    }
    LaunchedEffect(beat.intValue) {
        if (beat.intValue == 0) return@LaunchedEffect
        delay(PullRefreshVisibleMs)
        showing.value = false
    }
    return PullRefresh(showing = showing.value, onRefresh = action)
}

/** [showing] is the pull circle; [onRefresh] is the stable callback for the pull box. */
internal class PullRefresh(
    val showing: Boolean,
    val onRefresh: () -> Unit,
)

/**
 * Reserved height of the bar slot, matching the indicator so it never clips.
 *
 * A wavy indicator was tried here and rejected: the crests need a 10dp slot and
 * read as decoration on a progress bar that exists to say "a scan is running".
 * The flat bar stays. D041.
 */
private val ScanBarSlotHeight = 4.dp

/**
 * Whether [LibraryScanBar] is drawn. Default on, so a caller that never
 * provides it keeps the bar. Off removes the bar and its slot; the scan itself
 * is unchanged.
 */
internal val LocalShowScanBar = staticCompositionLocalOf { true }

/**
 * "A scan is running" bar for a library page.
 *
 * A pull keeps its own circle up for [PullRefreshVisibleMs]. Pass [yield] while
 * that circle is showing: the bar drops at once, without the short hold below,
 * so the circle and the bar never show together. A scan the user did not pull
 * still uses the bar. Call it with a `ready` gate — `layoutReady && (scanning ||
 * arranging)` — so the first load keeps the centred [LibraryLoading] spinner
 * instead of stacking two loading states.
 *
 * The bar holds for [ScanBarMinVisibleMs] after [active] drops, because a refresh
 * that resolves from cache can finish in a frame or two, and a four-frame flash of
 * indeterminate progress reads as a glitch.
 *
 * The fade is an opacity change, so it takes the fast effects spring rather than a
 * duration-and-curve pair: effects springs never overshoot, and the token keeps the
 * fade in step with the rest of the product's motion. D040.
 */
@Composable
internal fun LibraryScanBar(
    active: Boolean,
    modifier: Modifier = Modifier,
    yield: Boolean = false,
) {
    if (!LocalShowScanBar.current) return
    var hold by remember { mutableStateOf(false) }
    var shownAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(active, yield) {
        if (yield) {
            hold = false
            return@LaunchedEffect
        }
        if (active) {
            hold = true
            shownAt = SystemClock.uptimeMillis()
        } else if (hold) {
            val elapsed = SystemClock.uptimeMillis() - shownAt
            if (elapsed < ScanBarMinVisibleMs) delay(ScanBarMinVisibleMs - elapsed)
            hold = false
        }
    }
    val fade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(active, hold, yield) {
        alpha.animateTo(if (!yield && (active || hold)) 1f else 0f, fade)
    }
    // Composed only while it can be seen: an indeterminate indicator keeps an
    // infinite transition running, which is wasted frames on an idle page.
    // The slot keeps its height either way, so a scan starting or ending never
    // nudges the grid underneath by four pixels.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ScanBarSlotHeight),
    ) {
        if (alpha.value > 0.001f) {
            AppLinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .alpha(alpha.value),
            )
        }
    }
}
