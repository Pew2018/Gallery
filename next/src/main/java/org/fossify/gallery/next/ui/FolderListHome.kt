package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.ShellInfo
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.IndexSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderListHome(
    index: IndexSnapshot,
    scanning: Boolean,
    offerAllFiles: Boolean,
    allFilesSettingsUnavailable: Boolean,
    onRefresh: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Text(
                text = ShellInfo.NAME,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
            if (scanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            PullToRefreshBox(
                isRefreshing = scanning,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    index.folders.isEmpty() && !scanning -> {
                        EmptyFolders(
                            offerAllFiles = offerAllFiles,
                            allFilesSettingsUnavailable = allFilesSettingsUnavailable,
                            onOpenAllFilesSettings = onOpenAllFilesSettings,
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(index.folders, key = { it.path }) { folder ->
                                FolderRow(folder)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(folder: Folder) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = folder.name,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.folders_count, folder.count),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun EmptyFolders(
    offerAllFiles: Boolean,
    allFilesSettingsUnavailable: Boolean,
    onOpenAllFilesSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.TopStart,
    ) {
        Column {
            Text(
                text = stringResource(R.string.folders_empty),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (offerAllFiles) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.folders_empty_need_all_files),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onOpenAllFilesSettings) {
                    Text(text = stringResource(R.string.access_open_all_files))
                }
                if (allFilesSettingsUnavailable) {
                    Text(
                        text = stringResource(R.string.access_all_files_unavailable),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
