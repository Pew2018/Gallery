package org.fossify.gallery.next.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.backup.RestorePreview
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.moveNavSlot
import org.fossify.gallery.next.browse.toggleNavSlot
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.viewer.SlideshowAnimation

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
    // Dialog handles its own dismiss-on-back; only close settings when no restore dialog.
    if (preview != null) {
        AlertDialog(
            onDismissRequest = onCancelRestore,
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
                TextButton(onClick = onConfirmRestore) {
                    Text(text = stringResource(R.string.settings_restore_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestore) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
    if (predictiveLayer) {
        PredictiveBackDismissBox(
            enabled = preview == null,
            onDismiss = onClose,
            modifier = Modifier.shellEnter(),
            fadeButtonBack = true,
        ) {
            SettingsBody(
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
                onClose = onClose,
            )
        }
    } else {
        PredictiveBackCommit(enabled = preview == null, onCommit = onClose)
        Box(modifier = Modifier.fillMaxSize().shellEnter()) {
        SettingsBody(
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
            onClose = onClose,
        )
        }
    }
}

@Composable
private fun SettingsBody(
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
    onClose: () -> Unit,
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.settings_body),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
            SectionTitle(stringResource(R.string.settings_section_backup))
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
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            SectionTitle(stringResource(R.string.settings_section_language))
            ChoiceRow(
                label = stringResource(R.string.settings_language_system),
                selected = language == AppLanguage.FollowSystem,
                onClick = { onLanguage(AppLanguage.FollowSystem) },
            )
            ChoiceRow(
                label = stringResource(R.string.settings_language_zh),
                selected = language == AppLanguage.Zh,
                onClick = { onLanguage(AppLanguage.Zh) },
            )
            SectionTitle(stringResource(R.string.settings_section_date))
            ChoiceRow(
                label = stringResource(R.string.settings_date_system),
                selected = dateFormat == DateFormatStyle.System,
                onClick = { onDateFormat(DateFormatStyle.System) },
            )
            ChoiceRow(
                label = stringResource(R.string.settings_date_ymd),
                selected = dateFormat == DateFormatStyle.Ymd,
                onClick = { onDateFormat(DateFormatStyle.Ymd) },
            )
            ChoiceRow(
                label = stringResource(R.string.settings_date_dmy),
                selected = dateFormat == DateFormatStyle.Dmy,
                onClick = { onDateFormat(DateFormatStyle.Dmy) },
            )
            ChoiceRow(
                label = stringResource(R.string.settings_date_mdy),
                selected = dateFormat == DateFormatStyle.Mdy,
                onClick = { onDateFormat(DateFormatStyle.Mdy) },
            )
            SectionTitle(stringResource(R.string.settings_section_load))
            Text(
                text = stringResource(R.string.settings_load_phase2),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.settings_load_phase2_note),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            SectionTitle(stringResource(R.string.settings_section_viewer))
            SwitchRow(
                label = stringResource(R.string.settings_viewer_zoom),
                checked = viewerPrefs.allowZoom,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowZoom = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_double_tap),
                checked = viewerPrefs.allowDoubleTap,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowDoubleTap = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_one_to_one),
                checked = viewerPrefs.allowOneToOne,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowOneToOne = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_rotate),
                checked = viewerPrefs.allowRotate,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowRotate = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_swipe_down),
                checked = viewerPrefs.allowSwipeDownClose,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowSwipeDownClose = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_max_brightness),
                checked = viewerPrefs.maxBrightness,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(maxBrightness = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_keep_screen_on),
                checked = viewerPrefs.keepScreenOn,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(keepScreenOn = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_cutout),
                checked = viewerPrefs.showInCutout,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(showInCutout = it)) },
            )
            Text(
                text = stringResource(R.string.settings_viewer_orientation),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            org.fossify.gallery.next.userdata.ViewerOrientationMode.entries.forEach { mode ->
                ChoiceRow(
                    label = orientationLabel(mode),
                    selected = viewerPrefs.orientation == mode,
                    onClick = { onViewerPrefs(viewerPrefs.copy(orientation = mode)) },
                )
            }
            SwitchRow(
                label = stringResource(R.string.settings_viewer_system_video),
                checked = viewerPrefs.useSystemVideoPlayer,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(useSystemVideoPlayer = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_video_autostart),
                checked = viewerPrefs.videoAutostart,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoAutostart = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_video_loop),
                checked = viewerPrefs.videoLoop,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoLoop = it)) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_viewer_video_muted),
                checked = viewerPrefs.videoMuted,
                onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoMuted = it)) },
            )
            SectionTitle(stringResource(R.string.settings_section_slideshow))
            Text(
                text = stringResource(R.string.settings_slideshow_interval),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            listOf(2_000L, 3_000L, 5_000L, 10_000L).forEach { ms ->
                ChoiceRow(
                    label = stringResource(R.string.settings_slideshow_interval_sec, (ms / 1000).toInt()),
                    selected = viewerPrefs.slideshow.intervalMs == ms,
                    onClick = {
                        onViewerPrefs(
                            viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(intervalMs = ms)),
                        )
                    },
                )
            }
            SwitchRow(
                label = stringResource(R.string.settings_slideshow_include_video),
                checked = viewerPrefs.slideshow.includeVideo,
                onCheckedChange = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(includeVideo = it)),
                    )
                },
            )
            SwitchRow(
                label = stringResource(R.string.settings_slideshow_include_gif),
                checked = viewerPrefs.slideshow.includeGif,
                onCheckedChange = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(includeGif = it)),
                    )
                },
            )
            SwitchRow(
                label = stringResource(R.string.settings_slideshow_random),
                checked = viewerPrefs.slideshow.random,
                onCheckedChange = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(random = it)),
                    )
                },
            )
            SwitchRow(
                label = stringResource(R.string.settings_slideshow_reverse),
                checked = viewerPrefs.slideshow.reverse,
                onCheckedChange = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(reverse = it)),
                    )
                },
            )
            SwitchRow(
                label = stringResource(R.string.settings_slideshow_loop),
                checked = viewerPrefs.slideshow.loop,
                onCheckedChange = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(loop = it)),
                    )
                },
            )
            Text(
                text = stringResource(R.string.settings_slideshow_animation),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            ChoiceRow(
                label = stringResource(R.string.settings_slideshow_anim_none),
                selected = viewerPrefs.slideshow.animation == SlideshowAnimation.None,
                onClick = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(animation = SlideshowAnimation.None)),
                    )
                },
            )
            ChoiceRow(
                label = stringResource(R.string.settings_slideshow_anim_slide),
                selected = viewerPrefs.slideshow.animation == SlideshowAnimation.Slide,
                onClick = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(animation = SlideshowAnimation.Slide)),
                    )
                },
            )
            ChoiceRow(
                label = stringResource(R.string.settings_slideshow_anim_fade),
                selected = viewerPrefs.slideshow.animation == SlideshowAnimation.Fade,
                onClick = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(animation = SlideshowAnimation.Fade)),
                    )
                },
            )
            ChoiceRow(
                label = stringResource(R.string.settings_slideshow_anim_ken_burns),
                selected = viewerPrefs.slideshow.animation == SlideshowAnimation.KenBurns,
                onClick = {
                    onViewerPrefs(
                        viewerPrefs.copy(slideshow = viewerPrefs.slideshow.copy(animation = SlideshowAnimation.KenBurns)),
                    )
                },
            )
            SectionTitle(stringResource(R.string.settings_section_cache))
            Button(onClick = onClearThumbs, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.settings_clear_thumbs))
            }
            SectionTitle(stringResource(R.string.settings_section_diagnostics))
            Button(onClick = onExportDiagnostics, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.settings_export_diagnostics))
            }
            SectionTitle(stringResource(R.string.nav_bar_section))
            Text(
                text = stringResource(R.string.nav_bar_hint),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            val navOrder = navSlots + HomeNavSlot.entries.filter { it !in navSlots }
            navOrder.forEach { slot ->
                val checked = slot in navSlots
                val slotIndex = navSlots.indexOf(slot)
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
            SectionTitle(stringResource(R.string.settings_section_other))
            Button(onClick = onOpenSecurity, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.settings_entry_security))
            }
            Button(
                onClick = onOpenSystemSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text(text = stringResource(R.string.settings_entry_permissions))
            }
            if (settingsUnavailable) {
                Text(
                    text = stringResource(R.string.access_app_settings_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            TextButton(onClick = onClose, modifier = Modifier.padding(top = 8.dp)) {
                Text(text = stringResource(R.string.system_close))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun orientationLabel(mode: org.fossify.gallery.next.userdata.ViewerOrientationMode): String =
    stringResource(
        when (mode) {
            org.fossify.gallery.next.userdata.ViewerOrientationMode.FollowSystem ->
                R.string.settings_viewer_orient_system
            org.fossify.gallery.next.userdata.ViewerOrientationMode.FollowDevice ->
                R.string.settings_viewer_orient_device
            org.fossify.gallery.next.userdata.ViewerOrientationMode.AspectRatio ->
                R.string.settings_viewer_orient_aspect
            org.fossify.gallery.next.userdata.ViewerOrientationMode.Portrait ->
                R.string.settings_viewer_orient_portrait
            org.fossify.gallery.next.userdata.ViewerOrientationMode.Landscape ->
                R.string.settings_viewer_orient_landscape
            org.fossify.gallery.next.userdata.ViewerOrientationMode.ReverseLandscape ->
                R.string.settings_viewer_orient_reverse_landscape
        },
    )

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
