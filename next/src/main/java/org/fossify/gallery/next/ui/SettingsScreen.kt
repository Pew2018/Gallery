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
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.backup.RestorePreview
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

private enum class SettingsPage {
    Home,
    Appearance,
    ThemeColors,
    Browse,
    View,
    Security,
    Data,
}

@Composable
fun SettingsScreen(
    language: AppLanguage,
    dateFormat: DateFormatStyle,
    viewerPrefs: ViewerPrefs,
    preview: RestorePreview?,
    message: String?,
    settingsUnavailable: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onDateFormat: (DateFormatStyle) -> Unit,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
    onClose: () -> Unit,
    /** False when finishing the activity (system underlay / launcher should show). */
    predictiveLayer: Boolean = true,
) {
    val stackState = remember { mutableStateOf(listOf(SettingsPage.Home)) }
    var stack by stackState
    val page = stack.last()
    val atRoot = stack.size == 1
    val back = {
        val current = stackState.value
        if (current.size <= 1) {
            onClose()
        } else {
            stackState.value = current.dropLast(1)
        }
    }
    val openPage = { next: SettingsPage ->
        val current = stackState.value
        if (current.lastOrNull() != next) {
            stackState.value = current + next
        }
    }
    if (preview != null) {
        RestorePreviewDialog(
            preview = preview,
            onConfirm = onConfirmRestore,
            onDismiss = onCancelRestore,
        )
    }
    if (predictiveLayer) {
        PredictiveBackDismissBox(
            enabled = preview == null && atRoot,
            onDismiss = onClose,
            modifier = Modifier.shellEnter(),
            fadeButtonBack = true,
        ) {
            SettingsHost(
                page = page,
                atRoot = atRoot,
                restoreVisible = preview != null,
                onBack = back,
                language = language,
                dateFormat = dateFormat,
                viewerPrefs = viewerPrefs,
                message = message,
                settingsUnavailable = settingsUnavailable,
                onExport = onExport,
                onImport = onImport,
                onLanguage = onLanguage,
                onDateFormat = onDateFormat,
                onViewerPrefs = onViewerPrefs,
                onClearThumbs = onClearThumbs,
                onExportDiagnostics = onExportDiagnostics,
                onOpenSecurity = onOpenSecurity,
                onOpenSystemSettings = onOpenSystemSettings,
                navSlots = navSlots,
                onNavSlots = onNavSlots,
                onOpenPage = openPage,
            )
        }
    } else {
        PredictiveBackCommit(enabled = preview == null && atRoot, onCommit = onClose)
        Box(modifier = Modifier.fillMaxSize().shellEnter()) {
            SettingsHost(
                page = page,
                atRoot = atRoot,
                restoreVisible = preview != null,
                onBack = back,
                language = language,
                dateFormat = dateFormat,
                viewerPrefs = viewerPrefs,
                message = message,
                settingsUnavailable = settingsUnavailable,
                onExport = onExport,
                onImport = onImport,
                onLanguage = onLanguage,
                onDateFormat = onDateFormat,
                onViewerPrefs = onViewerPrefs,
                onClearThumbs = onClearThumbs,
                onExportDiagnostics = onExportDiagnostics,
                onOpenSecurity = onOpenSecurity,
                onOpenSystemSettings = onOpenSystemSettings,
                navSlots = navSlots,
                onNavSlots = onNavSlots,
                onOpenPage = openPage,
            )
        }
    }
}

@Composable
private fun SettingsHost(
    page: SettingsPage,
    atRoot: Boolean,
    restoreVisible: Boolean,
    onBack: () -> Unit,
    language: AppLanguage,
    dateFormat: DateFormatStyle,
    viewerPrefs: ViewerPrefs,
    message: String?,
    settingsUnavailable: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onDateFormat: (DateFormatStyle) -> Unit,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
    onOpenPage: (SettingsPage) -> Unit,
) {
    if (!atRoot) {
        PredictiveBackCommit(enabled = !restoreVisible, onCommit = onBack)
    }
    SettingsPageSurface(page = page, onBack = onBack) { contentModifier ->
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
            SettingsPage.Security -> SecuritySettingsPage(
                contentModifier,
                settingsUnavailable,
                onOpenSecurity,
                onOpenSystemSettings,
            )
            SettingsPage.Data -> DataSettingsPage(
                contentModifier,
                message,
                onExport,
                onImport,
                onClearThumbs,
                onExportDiagnostics,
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
                    onClick = { onOpen(SettingsPage.Appearance) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_browse_settings),
                    subtitle = stringResource(R.string.summary_browse_settings),
                    icon = Icons.Filled.GridView,
                    onClick = { onOpen(SettingsPage.Browse) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_view_settings),
                    subtitle = stringResource(R.string.summary_view_settings),
                    icon = Icons.Filled.Photo,
                    onClick = { onOpen(SettingsPage.View) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_security_settings),
                    subtitle = stringResource(R.string.summary_security_settings),
                    icon = Icons.Filled.Lock,
                    onClick = { onOpen(SettingsPage.Security) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_data_settings),
                    subtitle = stringResource(R.string.summary_data_settings),
                    icon = Icons.Filled.Storage,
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
                            TextButton(
                                onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, -1)) },
                                enabled = slotIndex > 0,
                            ) {
                                Text(text = stringResource(R.string.nav_move_up))
                            }
                            TextButton(
                                onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, 1)) },
                                enabled = slotIndex < navSlots.lastIndex,
                            ) {
                                Text(text = stringResource(R.string.nav_move_down))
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
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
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
private fun SecuritySettingsPage(
    modifier: Modifier,
    settingsUnavailable: Boolean,
    onOpenSecurity: () -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "security-rows") {
            AppSettingsCard {
                SettingsMenuItem(
                    title = stringResource(R.string.settings_entry_security),
                    icon = Icons.Filled.Lock,
                    onClick = onOpenSecurity,
                )
                SettingsMenuItem(
                    title = stringResource(R.string.settings_entry_permissions),
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSystemSettings,
                )
            }
            if (settingsUnavailable) {
                Text(
                    text = stringResource(R.string.access_app_settings_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                )
            }
        }
        item(key = "security-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun DataSettingsPage(
    modifier: Modifier,
    message: String?,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "data-backup") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_backup))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.settings_export))
                    }
                    Button(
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
                Button(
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
                Button(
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
private fun RestorePreviewDialog(
    preview: RestorePreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_restore_title)) },
        text = {
            Column {
                Text(text = stringResource(R.string.settings_restore_body))
                preview.folderCount?.let {
                    Text(text = stringResource(R.string.settings_count_folders, it))
                }
                preview.fileFavoriteCount?.let {
                    Text(text = stringResource(R.string.settings_count_file_favorites, it))
                }
                preview.folderFavoriteCount?.let {
                    Text(text = stringResource(R.string.settings_count_folder_favorites, it))
                }
                preview.photoConfigCount?.let {
                    Text(text = stringResource(R.string.settings_count_photos, it))
                }
                preview.albumHomeKeys?.let {
                    Text(text = stringResource(R.string.settings_count_album_home, it))
                }
                preview.contentViewKeys?.let {
                    Text(text = stringResource(R.string.settings_count_content, it))
                }
                preview.viewerKeys?.let {
                    Text(text = stringResource(R.string.settings_count_viewer, it))
                }
                if (preview.includesLocks) {
                    Text(text = stringResource(R.string.settings_count_locks))
                }
                if (preview.includesAppSettings) {
                    Text(text = stringResource(R.string.settings_count_app_settings))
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
