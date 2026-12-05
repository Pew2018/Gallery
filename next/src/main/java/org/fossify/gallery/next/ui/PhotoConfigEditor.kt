package org.fossify.gallery.next.ui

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
import org.fossify.gallery.next.files.isUnderRecycle
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.PhotoConfigDraft
import org.fossify.gallery.next.userdata.PhotoSource
import org.fossify.gallery.next.userdata.PhotoSourceKind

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

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = if (existing == null) {
                stringResource(R.string.photo_new)
            } else {
                stringResource(R.string.photo_edit)
            },
            style = MaterialTheme.typography.headlineSmall,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(text = stringResource(R.string.photo_name)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            singleLine = true,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = includeFavorites,
                onCheckedChange = { includeFavorites = it },
            )
            Text(
                text = stringResource(R.string.photo_source_favorites),
                modifier = Modifier.weight(1f),
            )
            if (includeFavorites) {
                Checkbox(
                    checked = favoritesProtected,
                    onCheckedChange = { favoritesProtected = it },
                )
                Text(text = stringResource(R.string.photo_source_protect))
            }
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(visibleFolders, key = { it.path }) { folder ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Checkbox(
                        checked = folder.path in selectedFolders,
                        onCheckedChange = { checked ->
                            selectedFolders = if (checked) {
                                selectedFolders + folder.path
                            } else {
                                selectedFolders - folder.path
                            }
                        },
                    )
                    Text(
                        text = folder.name,
                        modifier = Modifier.weight(1f),
                    )
                    if (folder.path in selectedFolders) {
                        Checkbox(
                            checked = protectedByPath[folder.path] == true,
                            onCheckedChange = { on ->
                                protectedByPath = if (on) {
                                    protectedByPath + (folder.path to true)
                                } else {
                                    protectedByPath + (folder.path to false)
                                }
                            },
                        )
                        Text(text = stringResource(R.string.photo_source_protect))
                    }
                }
            }
        }
        Row {
            TextButton(onClick = onCancel) {
                Text(text = stringResource(R.string.album_cancel))
            }
            TextButton(
                onClick = {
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
