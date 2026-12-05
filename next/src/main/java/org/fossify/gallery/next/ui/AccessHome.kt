package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.ShellInfo
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.AccessSnapshot
import org.fossify.gallery.next.browse.AlbumLayout
import org.fossify.gallery.next.browse.AlbumSortMode
import org.fossify.gallery.next.browse.PresentedAlbum
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.userdata.AlbumHomePrefs

@Composable
fun AccessHome(
    access: AccessSnapshot,
    albums: List<PresentedAlbum>,
    folderItems: Map<String, List<MediaItem>>,
    prefs: AlbumHomePrefs,
    scanning: Boolean,
    sdkInt: Int,
    showDenial: Boolean,
    allFilesSettingsUnavailable: Boolean,
    appSettingsUnavailable: Boolean,
    onRequestMedia: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefresh: () -> Unit,
    onTogglePin: (PresentedAlbum) -> Unit,
    onSetCover: (PresentedAlbum, String?) -> Unit,
    onMoveCustom: (PresentedAlbum, Int) -> Unit,
    onSetLayout: (AlbumLayout) -> Unit,
    onSetSort: (AlbumSortMode) -> Unit,
    onReshuffleRandom: () -> Unit,
    onSetColumnsPortrait: (Int) -> Unit,
    onSetColumnsLandscape: (Int) -> Unit,
) {
    when (access.level) {
        AccessLevel.None, AccessLevel.Partial -> AccessExplanation(
            level = access.level,
            sdkInt = sdkInt,
            showDenial = showDenial,
            allFilesSettingsUnavailable = allFilesSettingsUnavailable,
            appSettingsUnavailable = appSettingsUnavailable,
            onRequestMedia = onRequestMedia,
            onOpenAllFilesSettings = onOpenAllFilesSettings,
            onOpenAppSettings = onOpenAppSettings,
        )
        AccessLevel.Media, AccessLevel.AllFiles -> FolderListHome(
            albums = albums,
            folderItems = folderItems,
            prefs = prefs,
            scanning = scanning,
            offerAllFiles = access.level == AccessLevel.Media && sdkInt >= 30,
            allFilesSettingsUnavailable = allFilesSettingsUnavailable,
            onRefresh = onRefresh,
            onOpenAllFilesSettings = onOpenAllFilesSettings,
            onTogglePin = onTogglePin,
            onSetCover = onSetCover,
            onMoveCustom = onMoveCustom,
            onSetLayout = onSetLayout,
            onSetSort = onSetSort,
            onReshuffleRandom = onReshuffleRandom,
            onSetColumnsPortrait = onSetColumnsPortrait,
            onSetColumnsLandscape = onSetColumnsLandscape,
        )
    }
}

@Composable
private fun AccessExplanation(
    level: AccessLevel,
    sdkInt: Int,
    showDenial: Boolean,
    allFilesSettingsUnavailable: Boolean,
    appSettingsUnavailable: Boolean,
    onRequestMedia: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = ShellInfo.NAME,
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.access_need_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.access_media_explainer),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.access_all_files_explainer),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (level == AccessLevel.Partial) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.access_partial),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (sdkInt <= 28) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.access_legacy_storage),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (sdkInt == 29) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.access_api29_limit),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRequestMedia,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(
                        if (level == AccessLevel.Partial) {
                            R.string.access_request_full
                        } else {
                            R.string.access_request_media
                        },
                    ),
                )
            }
            if (sdkInt >= 30) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenAllFilesSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.access_open_all_files))
                }
                if (allFilesSettingsUnavailable) {
                    Text(
                        text = stringResource(R.string.access_all_files_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            if (showDenial) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.access_denied),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.access_open_app_settings))
                }
                if (appSettingsUnavailable) {
                    Text(
                        text = stringResource(R.string.access_app_settings_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
