package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import org.fossify.gallery.next.browse.PresentedAlbum

/** Placeholder phase 12 replaces. External EDIT and CROP land here and do not modify the file. */
@Composable
fun EditNotAvailableScreen(onClose: () -> Unit) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.edit_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.edit_not_available),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.edit_not_available_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            TextButton(onClick = onClose) {
                Text(text = stringResource(R.string.system_close))
            }
        }
    }
}

@Composable
fun ExternalViewFailedScreen(onClose: () -> Unit) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.system_view_failed_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.system_view_failed_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            TextButton(onClick = onClose) {
                Text(text = stringResource(R.string.system_close))
            }
        }
    }
}

/** System Settings → app preferences. Does not read the media snapshot. */
@Composable
fun AppSettingsEntryScreen(
    settingsUnavailable: Boolean,
    onOpenSecurity: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onClose: () -> Unit,
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_entry_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.settings_entry_body),
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(onClick = onOpenSecurity) {
                Text(text = stringResource(R.string.settings_entry_security))
            }
            Button(onClick = onOpenSystemSettings) {
                Text(text = stringResource(R.string.settings_entry_permissions))
            }
            if (settingsUnavailable) {
                Text(
                    text = stringResource(R.string.access_app_settings_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            TextButton(onClick = onClose) {
                Text(text = stringResource(R.string.system_close))
            }
        }
    }
}

@Composable
fun WidgetConfigureScreen(
    albums: List<PresentedAlbum>,
    showName: Boolean,
    onShowNameChange: (Boolean) -> Unit,
    onPickFolder: (PresentedAlbum) -> Unit,
    onRequestAccess: (() -> Unit)?,
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.widget_configure_title),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = stringResource(R.string.widget_configure_note),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.widget_show_name),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = showName, onCheckedChange = onShowNameChange)
            }
            if (albums.isEmpty()) {
                Text(
                    text = stringResource(R.string.widget_no_folders),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (onRequestAccess != null) {
                    Button(onClick = onRequestAccess) {
                        Text(text = stringResource(R.string.access_request_media))
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(albums, key = { it.path }) { album ->
                        TextButton(
                            onClick = { onPickFolder(album) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${album.name}  ${album.count}",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
