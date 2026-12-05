package org.fossify.gallery.next.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.ViewerPrefs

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
    onClose: () -> Unit,
) {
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
            SectionTitle(stringResource(R.string.settings_section_cache))
            Button(onClick = onClearThumbs, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.settings_clear_thumbs))
            }
            SectionTitle(stringResource(R.string.settings_section_diagnostics))
            Button(onClick = onExportDiagnostics, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.settings_export_diagnostics))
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
