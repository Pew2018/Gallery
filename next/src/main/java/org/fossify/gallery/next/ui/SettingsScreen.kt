package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.fossify.gallery.next.R
import org.fossify.gallery.next.backup.TransferKind
import org.fossify.gallery.next.backup.TransferPreview
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.moveNavSlot
import org.fossify.gallery.next.browse.toggleNavSlot
import org.fossify.gallery.next.ui.settings.AppearanceSettingsPage
import org.fossify.gallery.next.ui.settings.AppSettingsCard
import org.fossify.gallery.next.ui.settings.AppTopBar
import org.fossify.gallery.next.ui.settings.NavigationBarsSpacer
import org.fossify.gallery.next.ui.settings.PreferenceGroupHeader
import org.fossify.gallery.next.ui.settings.SettingsMenuItem
import org.fossify.gallery.next.ui.settings.SettingsSwitchItem
import org.fossify.gallery.next.ui.settings.ThemeColorsPage
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.fossify.gallery.next.userdata.ViewerPrefs

enum class SettingsPage {
    Home,
    Appearance,
    ThemeColors,
    Browse,
    View,
    Security,
    Data,
}

/**
 * Activities to start, bottom to top, so system back walks back through them.
 * Theme colors sits on Appearance. Every other section sits on Home.
 * Opening security from an album lock still leaves Home underneath.
 */
internal fun settingsActivityStack(page: SettingsPage): List<SettingsPage> = when (page) {
    SettingsPage.Home -> listOf(SettingsPage.Home)
    SettingsPage.ThemeColors -> listOf(
        SettingsPage.Home,
        SettingsPage.Appearance,
        SettingsPage.ThemeColors,
    )
    SettingsPage.Appearance,
    SettingsPage.Browse,
    SettingsPage.View,
    SettingsPage.Security,
    SettingsPage.Data,
    -> listOf(SettingsPage.Home, page)
}

@Composable
fun SettingsScreen(
    language: AppLanguage,
    dateFormat: DateFormatStyle,
    viewerPrefs: ViewerPrefs,
    preview: TransferPreview?,
    message: String?,
    settingsUnavailable: Boolean,
    diagnosticsEnabled: Boolean,
    onExportAll: () -> Unit,
    onExportKind: (TransferKind) -> Unit,
    onImport: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onDateFormat: (DateFormatStyle) -> Unit,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onDiagnosticsEnabled: (Boolean) -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
    locks: Map<LockKind, LockConfig>,
    credential: LockConfig,
    showMergedNote: Boolean,
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    onSetCredential: (LockConfig) -> Boolean,
    onClearCredential: () -> Unit,
    onSetEnabled: (LockKind, Boolean) -> Unit,
    onAcknowledgeMerged: () -> Unit,
    onGrantLock: (LockKind) -> Unit,
    onUnexclude: (String) -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
    page: SettingsPage,
    onOpenPage: (SettingsPage) -> Unit,
    onClose: () -> Unit,
) {
    var unlockKind by remember { mutableStateOf<LockKind?>(null) }
    BackHandler(enabled = preview != null || unlockKind != null) {
        when {
            unlockKind != null -> unlockKind = null
            preview != null -> onCancelRestore()
        }
    }
    if (preview != null) {
        RestorePreviewDialog(
            preview = preview,
            onConfirm = onConfirmRestore,
            onDismiss = onCancelRestore,
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        SettingsPageSurface(page = page, onBack = onClose) { contentModifier ->
            when (page) {
                SettingsPage.Home -> SettingsHomePage(contentModifier, onOpenPage)
                SettingsPage.Appearance -> AppearanceSettingsPage(
                    language = language,
                    dateFormat = dateFormat,
                    onLanguage = onLanguage,
                    onDateFormat = onDateFormat,
                    onOpenColors = { onOpenPage(SettingsPage.ThemeColors) },
                    modifier = contentModifier,
                )
                SettingsPage.ThemeColors -> ThemeColorsPage(contentModifier)
                SettingsPage.Browse -> BrowseSettingsPage(contentModifier, navSlots, onNavSlots)
                SettingsPage.View -> ViewSettingsPage(contentModifier, viewerPrefs, onViewerPrefs)
                SettingsPage.Security -> SecuritySettingsContent(
                    modifier = contentModifier,
                    credential = credential,
                    locks = locks,
                    showMergedNote = showMergedNote,
                    excludedPrefixes = excludedPrefixes,
                    unlockedKinds = unlockedKinds,
                    settingsUnavailable = settingsUnavailable,
                    onSetCredential = onSetCredential,
                    onClearCredential = onClearCredential,
                    onSetEnabled = onSetEnabled,
                    onAcknowledgeMerged = onAcknowledgeMerged,
                    onRequestUnlock = { unlockKind = it },
                    onUnexclude = onUnexclude,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onRequestBiometric = onRequestBiometric,
                    onCancelBiometric = onCancelBiometric,
                )
                SettingsPage.Data -> DataSettingsPage(
                    contentModifier,
                    message,
                    diagnosticsEnabled,
                    onExportAll,
                    onExportKind,
                    onImport,
                    onDiagnosticsEnabled,
                    onClearThumbs,
                    onExportDiagnostics,
                )
            }
        }
        val prompting = unlockKind
        if (prompting != null) {
            LockPromptScreen(
                kind = prompting,
                config = locks.lockOf(prompting),
                allowCancel = true,
                onCancel = { unlockKind = null },
                onUnlocked = {
                    onGrantLock(prompting)
                    unlockKind = null
                },
                onRequestBiometric = onRequestBiometric,
                onCancelBiometric = onCancelBiometric,
            )
        }
    }
}

@Composable
private fun SettingsPageSurface(
    page: SettingsPage,
    onBack: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(
                title = settingsPageTitle(page),
                onBackClick = onBack,
            )
        },
    ) { padding ->
        content(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        )
    }
}

@Composable
private fun settingsPageTitle(page: SettingsPage): String = stringResource(
    when (page) {
        SettingsPage.Home -> R.string.settings_title
        SettingsPage.Appearance -> R.string.title_appearance_settings
        SettingsPage.ThemeColors -> R.string.title_theme_color_source
        SettingsPage.Browse -> R.string.title_browse_settings
        SettingsPage.View -> R.string.title_view_settings
        SettingsPage.Security -> R.string.title_security_settings
        SettingsPage.Data -> R.string.title_data_settings
    },
)

@Composable
private fun SettingsHomePage(
    modifier: Modifier = Modifier,
    onOpen: (SettingsPage) -> Unit,
) {
    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "settings-home-main") {
            AppSettingsCard {
                SettingsMenuItem(
                    title = stringResource(R.string.title_appearance_settings),
                    subtitle = stringResource(R.string.summary_appearance_settings),
                    icon = Icons.Filled.Palette,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Appearance) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_browse_settings),
                    subtitle = stringResource(R.string.summary_browse_settings),
                    icon = Icons.Filled.GridView,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Browse) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_view_settings),
                    subtitle = stringResource(R.string.summary_view_settings),
                    icon = Icons.Filled.Photo,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.View) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_security_settings),
                    subtitle = stringResource(R.string.summary_security_settings),
                    icon = Icons.Filled.Lock,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Security) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_data_settings),
                    subtitle = stringResource(R.string.summary_data_settings),
                    icon = Icons.Filled.Storage,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Data) },
                )
            }
        }
        item(key = "settings-spacer-home") {
            Spacer(modifier = Modifier.height(24.dp))
        }
        item(key = "settings-navigationbarsspacer-home") {
            NavigationBarsSpacer()
        }
    }
}

@Composable
private fun BrowseSettingsPage(
    modifier: Modifier,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
) {
    val scrollState = rememberLazyListState()
    val navOrder = navSlots + HomeNavSlot.entries.filter { it !in navSlots }
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "browse-slots") {
            AppSettingsCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    GalleryNavCapsuleRow(
                        slots = navSlots,
                        labels = navSlots.map { navSlotLabel(it) },
                        selected = navSlots.firstOrNull(),
                        onSelect = {},
                        interactive = false,
                    )
                }
                PreferenceGroupHeader(title = stringResource(R.string.nav_bar_section))
                Text(
                    text = stringResource(R.string.nav_bar_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                navOrder.forEach { slot ->
                    val checked = slot in navSlots
                    val slotIndex = navSlots.indexOf(slot)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { enabled ->
                                onNavSlots(toggleNavSlot(navSlots, slot, enabled))
                            },
                            enabled = if (checked) navSlots.size > 2 else navSlots.size < 4,
                        )
                        Text(
                            text = navSlotLabel(slot),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (checked) {
                            IconButton(
                                onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, -1)) },
                                enabled = slotIndex > 0,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowUpward,
                                    contentDescription = stringResource(R.string.nav_move_up),
                                )
                            }
                            IconButton(
                                onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, 1)) },
                                enabled = slotIndex < navSlots.lastIndex,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowDownward,
                                    contentDescription = stringResource(R.string.nav_move_down),
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "browse-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun ViewSettingsPage(
    modifier: Modifier,
    viewerPrefs: ViewerPrefs,
    onViewerPrefs: (ViewerPrefs) -> Unit,
) {
    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "view-gestures") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_viewer))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_zoom),
                    checked = viewerPrefs.allowZoom,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowZoom = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_double_tap),
                    checked = viewerPrefs.allowDoubleTap,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowDoubleTap = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_one_to_one),
                    checked = viewerPrefs.allowOneToOne,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowOneToOne = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_rotate),
                    checked = viewerPrefs.allowRotate,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowRotate = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_swipe_down),
                    checked = viewerPrefs.allowSwipeDownClose,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowSwipeDownClose = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_max_brightness),
                    checked = viewerPrefs.maxBrightness,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(maxBrightness = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_keep_screen_on),
                    checked = viewerPrefs.keepScreenOn,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(keepScreenOn = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_cutout),
                    checked = viewerPrefs.showInCutout,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(showInCutout = it)) },
                )
            }
        }
        item(key = "view-orientation") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_viewer_orientation))
                ViewerOrientationMode.entries.forEach { mode ->
                    SettingsRadioRow(
                        label = orientationLabel(mode),
                        selected = viewerPrefs.orientation == mode,
                        onClick = { onViewerPrefs(viewerPrefs.copy(orientation = mode)) },
                    )
                }
            }
        }
        item(key = "view-video") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_video))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_system_video),
                    checked = viewerPrefs.useSystemVideoPlayer,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(useSystemVideoPlayer = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_autostart),
                    checked = viewerPrefs.videoAutostart,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoAutostart = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_loop),
                    checked = viewerPrefs.videoLoop,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoLoop = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_muted),
                    checked = viewerPrefs.videoMuted,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoMuted = it)) },
                )
            }
        }
        item(key = "view-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun SettingsRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
        )
    }
}

@Composable
private fun orientationLabel(mode: ViewerOrientationMode): String = stringResource(
    when (mode) {
        ViewerOrientationMode.FollowSystem -> R.string.settings_viewer_orient_system
        ViewerOrientationMode.FollowDevice -> R.string.settings_viewer_orient_device
        ViewerOrientationMode.AspectRatio -> R.string.settings_viewer_orient_aspect
        ViewerOrientationMode.Portrait -> R.string.settings_viewer_orient_portrait
        ViewerOrientationMode.Landscape -> R.string.settings_viewer_orient_landscape
        ViewerOrientationMode.ReverseLandscape -> R.string.settings_viewer_orient_reverse_landscape
    },
)

@Composable
private fun DataSettingsPage(
    modifier: Modifier,
    message: String?,
    diagnosticsEnabled: Boolean,
    onExportAll: () -> Unit,
    onExportKind: (TransferKind) -> Unit,
    onImport: () -> Unit,
    onDiagnosticsEnabled: (Boolean) -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    var showExportKinds by remember { mutableStateOf(false) }
    val scrollState = rememberLazyListState()
    if (showExportKinds) {
        ExportKindDialog(
            onPick = {
                showExportKinds = false
                onExportKind(it)
            },
            onDismiss = { showExportKinds = false },
        )
    }
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "data-backup") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_backup))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Button(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.settings_export_all))
                    }
                    FilledTonalButton(
                        onClick = { showExportKinds = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.settings_export_pick))
                    }
                    OutlinedButton(
                        onClick = onImport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.settings_import))
                    }
                    if (message != null) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                        )
                    }
                }
            }
        }
        item(key = "data-cache") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_cache))
                OutlinedButton(
                    onClick = onClearThumbs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = stringResource(R.string.settings_clear_thumbs))
                }
            }
        }
        item(key = "data-diagnostics") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_diagnostics))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_diagnostics_enabled),
                    checked = diagnosticsEnabled,
                    onCheckedChange = onDiagnosticsEnabled,
                )
                TextButton(
                    onClick = onExportDiagnostics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = stringResource(R.string.settings_export_diagnostics))
                }
            }
        }
        item(key = "data-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun ExportKindDialog(
    onPick: (TransferKind) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_export_kind_title)) },
        text = {
            Column {
                TransferKind.entries.forEach { kind ->
                    TextButton(
                        onClick = { onPick(kind) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = transferKindLabel(kind))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun transferKindLabel(kind: TransferKind): String = stringResource(
    when (kind) {
        TransferKind.FavoriteMedia -> R.string.settings_export_favorite_media
        TransferKind.FavoriteFolders -> R.string.settings_export_favorite_folders
        TransferKind.Appearance -> R.string.settings_export_appearance
        TransferKind.Browse -> R.string.settings_export_browse
        TransferKind.ContentSort -> R.string.settings_export_content_sort
        TransferKind.Viewer -> R.string.settings_export_viewer
        TransferKind.Diagnostics -> R.string.settings_export_diagnostics_pref
    },
)

@Composable
private fun RestorePreviewDialog(
    preview: TransferPreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_restore_title)) },
        text = {
            Column {
                Text(text = stringResource(R.string.settings_restore_body))
                preview.favoriteMediaCount?.let {
                    Text(text = stringResource(R.string.settings_count_file_favorites, it))
                }
                preview.favoriteFolderCount?.let {
                    Text(text = stringResource(R.string.settings_count_folder_favorites, it))
                }
                if (preview.includesAppearance) {
                    Text(text = stringResource(R.string.settings_count_appearance))
                }
                if (preview.includesBrowse) {
                    Text(text = stringResource(R.string.settings_count_browse))
                }
                preview.contentSortLocations?.let {
                    Text(text = stringResource(R.string.settings_count_content_sort, it))
                }
                if (preview.includesViewer) {
                    Text(text = stringResource(R.string.settings_count_viewer))
                }
                if (preview.includesDiagnostics) {
                    Text(text = stringResource(R.string.settings_count_diagnostics))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.settings_restore_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.album_cancel))
            }
        },
    )
}
