package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.files.isUnderRecycle
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle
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
    val nameError = PhotoConfigSaveError.NameEmpty in saveErrors
    val nameLabel = stringResource(R.string.photo_name)
    val save: () -> Unit = {
        submitAttempted = true
        if (photoConfigSaveErrors(name, sourceCount).isEmpty()) {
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
        }
    }

    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        val roles = LocalFluentRoles.current
        val scheme = MaterialTheme.colorScheme
        val title = if (existing == null) {
            stringResource(R.string.photo_new)
        } else {
            stringResource(R.string.photo_edit)
        }
        val protectLabel = stringResource(R.string.photo_source_protect)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(roles.topBar)
                .imePadding(),
        ) {
            AppTopBar(
                fluentTitle = title,
                navigationIcon = {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        description = stringResource(R.string.search_back),
                        onClick = onCancel,
                    )
                },
                title = { Text(text = title) },
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "photo-config-name") {
                    FluentCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            AppOutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(text = nameLabel) },
                                fluentLabel = nameLabel,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                isError = nameError,
                                fluentErrorText = if (nameError) {
                                    stringResource(R.string.photo_name_required)
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
                item(key = "photo-config-favorites") {
                    FluentCard {
                        FluentPhotoSourceRow(
                            icon = if (includeFavorites) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Outlined.FavoriteBorder
                            },
                            title = stringResource(R.string.photo_source_favorites),
                            checked = includeFavorites,
                            onToggle = { includeFavorites = !includeFavorites },
                            protectLabel = protectLabel,
                            protected = favoritesProtected,
                            onProtectedChange = { favoritesProtected = it },
                        )
                    }
                }
                if (visibleFolders.isNotEmpty()) {
                    item(key = "photo-config-folders-heading") {
                        Text(
                            text = stringResource(R.string.nav_albums),
                            style = MaterialTheme.typography.titleSmall,
                            color = roles.onTopBarSecondary,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                        )
                    }
                    item(key = "photo-config-folders") {
                        FluentCard {
                            visibleFolders.forEachIndexed { index, folder ->
                                if (index > 0) FluentSectionDivider(startInset = 48.dp)
                                val selected = folder.path in selectedFolders
                                FluentPhotoSourceRow(
                                    icon = Icons.Filled.Folder,
                                    title = folder.name,
                                    subtitle = if (folder.name in duplicateNames) {
                                        folderParentPath(folder.path)
                                    } else {
                                        null
                                    },
                                    checked = selected,
                                    onToggle = {
                                        selectedFolders = if (selected) {
                                            selectedFolders - folder.path
                                        } else {
                                            selectedFolders + folder.path
                                        }
                                    },
                                    protectLabel = protectLabel,
                                    protected = protectedByPath[folder.path] == true,
                                    onProtectedChange = { on ->
                                        protectedByPath = protectedByPath + (folder.path to on)
                                    },
                                )
                            }
                        }
                    }
                }
                if (PhotoConfigSaveError.NoSources in saveErrors) {
                    item(key = "photo-config-sources-error") {
                        Text(
                            text = stringResource(R.string.photo_sources_required),
                            color = scheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(roles.topBar)
                    .navigationBarsPadding(),
            ) {
                FluentSectionDivider(startInset = 0.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTextButton(onClick = onCancel) {
                        Text(text = stringResource(R.string.album_cancel))
                    }
                    AppButton(onClick = save) {
                        Text(text = stringResource(R.string.photo_save))
                    }
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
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
            AppTextButton(onClick = save) {
                Text(text = stringResource(R.string.photo_save))
            }
        }
    }
}

/**
 * Fluent source row: icon, label (plus parent path for duplicate folder names) and a trailing
 * checkbox; selecting the row reveals the compact Protect switch underneath instead of putting
 * a second checkbox column next to every folder.
 */
@Composable
private fun FluentPhotoSourceRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onToggle: () -> Unit,
    protectLabel: String,
    protected: Boolean,
    onProtectedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    val roles = LocalFluentRoles.current
    val scheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FluentTokens.SettingsRowMinHeight)
                .toggleable(
                    value = checked,
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                )
                .padding(
                    start = 16.dp,
                    end = 8.dp,
                    top = 8.dp,
                    bottom = if (checked) 0.dp else 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) roles.accentText else roles.onTopBarSecondary,
                modifier = Modifier.size(FluentTokens.SettingsIconSize),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            AppCheckbox(
                checked = checked,
                onCheckedChange = null,
            )
        }
        if (checked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = FluentTokens.ChoiceSlot)
                    .toggleable(
                        value = protected,
                        role = Role.Switch,
                        onValueChange = { onProtectedChange(it) },
                    )
                    .padding(start = 48.dp, end = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = protectLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                // The whole protect row toggles; the switch draws the Fluent state visually.
                AppSwitch(
                    checked = protected,
                    onCheckedChange = null,
                )
            }
        }
    }
}
