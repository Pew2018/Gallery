package org.fossify.gallery.next.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
import org.fossify.gallery.next.files.isUnderRecycle
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoConfigDraft
import org.fossify.gallery.next.userdata.PhotoConfigSaveError
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind
import org.fossify.gallery.next.userdata.folderParentPath
import org.fossify.gallery.next.userdata.photoConfigSaveErrors

@Composable
fun PhotoConfigEditor(
    existing: PhotoConfig?,
    folders: List<Folder>,
    recycleRoot: String?,
    onSave: (PhotoConfigDraft) -> Unit,
    onCancel: () -> Unit,
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    val initialFolders = remember(existing?.id) {
        existing?.sources
            ?.filter { it.kind == PhotoSourceKind.Folder }
            ?.mapNotNull { it.path?.let(::normalizeAbsolutePath) }
            ?.toSet()
            .orEmpty()
    }
    var protectedByPath by remember(existing?.id) {
        mutableStateOf(
            existing?.sources
                ?.filter { it.kind == PhotoSourceKind.Folder }
                ?.mapNotNull { src -> src.path?.let { normalizeAbsolutePath(it) to src.protected } }
                ?.toMap()
                .orEmpty(),
        )
    }
    var selectedFolders by remember(existing?.id) { mutableStateOf(initialFolders) }
    var includeFavorites by remember(existing?.id) {
        mutableStateOf(existing?.sources?.any { it.kind == PhotoSourceKind.FavoritedFiles } == true)
    }
    var favoritesProtected by remember(existing?.id) {
        mutableStateOf(
            existing?.sources
                ?.firstOrNull { it.kind == PhotoSourceKind.FavoritedFiles }
                ?.protected == true,
        )
    }
    val visibleFolders = folders.filter { folder ->
        recycleRoot == null || !isUnderRecycle(folder.path, recycleRoot)
    }
    val duplicateNames = visibleFolders
        .groupingBy { it.name }
        .eachCount()
        .filterValues { it > 1 }
        .keys
    var submitAttempted by remember(existing?.id) { mutableStateOf(false) }
    val sourceCount = (if (includeFavorites) 1 else 0) +
        visibleFolders.count { it.path in selectedFolders }
    val saveErrors = if (submitAttempted) {
        photoConfigSaveErrors(name, sourceCount)
    } else {
        emptySet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text(
            text = if (existing == null) {
                stringResource(R.string.photo_new)
            } else {
                stringResource(R.string.photo_edit)
            },
            style = MaterialTheme.typography.headlineSmall,
        )
        val nameError = PhotoConfigSaveError.NameEmpty in saveErrors
        val nameLabel = stringResource(R.string.photo_name)
        AppOutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(text = nameLabel) },
            fluentLabel = nameLabel,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            singleLine = true,
            isError = nameError,
            fluentErrorText = if (nameError) stringResource(R.string.photo_name_required) else null,
        )
        if (nameError && LocalThemeStyle.current != ThemeStyle.Fluent) {
            Text(
                text = stringResource(R.string.photo_name_required),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { includeFavorites = !includeFavorites },
        ) {
            AppCheckbox(
                checked = includeFavorites,
                onCheckedChange = { includeFavorites = it },
            )
            Text(
                text = stringResource(R.string.photo_source_favorites),
                modifier = Modifier.weight(1f),
            )
            if (includeFavorites) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { favoritesProtected = !favoritesProtected },
                ) {
                    AppCheckbox(
                        checked = favoritesProtected,
                        onCheckedChange = { favoritesProtected = it },
                    )
                    Text(text = stringResource(R.string.photo_source_protect))
                }
            }
        }
        if (PhotoConfigSaveError.NoSources in saveErrors) {
            Text(
                text = stringResource(R.string.photo_sources_required),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(visibleFolders, key = { it.path }) { folder ->
                val selected = folder.path in selectedFolders
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedFolders = if (selected) {
                                selectedFolders - folder.path
                            } else {
                                selectedFolders + folder.path
                            }
                        },
                ) {
                    AppCheckbox(
                        checked = selected,
                        onCheckedChange = { checked ->
                            selectedFolders = if (checked) {
                                selectedFolders + folder.path
                            } else {
                                selectedFolders - folder.path
                            }
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = folder.name)
                        if (folder.name in duplicateNames) {
                            Text(
                                text = folderParentPath(folder.path),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (selected) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable {
                                val on = protectedByPath[folder.path] == true
                                protectedByPath = protectedByPath + (folder.path to !on)
                            },
                        ) {
                            AppCheckbox(
                                checked = protectedByPath[folder.path] == true,
                                onCheckedChange = { on ->
                                    protectedByPath = protectedByPath + (folder.path to on)
                                },
                            )
                            Text(text = stringResource(R.string.photo_source_protect))
                        }
                    }
                }
            }
        }
        Row {
            AppTextButton(onClick = onCancel) {
                Text(text = stringResource(R.string.album_cancel))
            }
            AppTextButton(
                onClick = {
                    submitAttempted = true
                    if (photoConfigSaveErrors(name, sourceCount).isNotEmpty()) return@AppTextButton
                    val sources = ArrayList<PhotoSource>()
                    if (includeFavorites) {
                        sources.add(
                            PhotoSource(
                                kind = PhotoSourceKind.FavoritedFiles,
                                protected = favoritesProtected,
                            ),
                        )
                    }
                    for (folder in visibleFolders) {
                        if (folder.path in selectedFolders) {
                            sources.add(
                                PhotoSource(
                                    kind = PhotoSourceKind.Folder,
                                    path = folder.path,
                                    protected = protectedByPath[folder.path] == true,
                                ),
                            )
                        }
                    }
                    onSave(
                        PhotoConfigDraft(
                            id = existing?.id,
                            name = name,
                            sources = sources,
                        ),
                    )
                },
            ) {
                Text(text = stringResource(R.string.photo_save))
            }
        }
    }
}
