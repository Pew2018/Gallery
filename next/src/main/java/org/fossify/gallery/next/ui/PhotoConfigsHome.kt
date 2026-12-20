package org.fossify.gallery.next.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.gallery.next.R
import org.fossify.gallery.next.browse.ResolvedPhotoConfig
import org.fossify.gallery.next.browse.SourceStatus
import org.fossify.gallery.next.index.Folder
import org.fossify.gallery.next.userdata.PhotoConfig
import org.fossify.gallery.next.userdata.photoConfigSourceLabels
import org.fossify.gallery.next.ui.AppIconButton
import androidx.compose.foundation.lazy.itemsIndexed
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.AppTopBar
import org.fossify.gallery.next.ui.settings.SettingsDivider
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.foundation.layout.heightIn

@Composable
fun PhotoConfigsHome(
    configs: List<PhotoConfig>,
    resolvedById: Map<String, ResolvedPhotoConfig>,
    folders: List<Folder>,
    arranging: Boolean = false,
    sourcesReady: Boolean = true,
    onOpen: (PhotoConfig) -> Unit,
    onEdit: (PhotoConfig?) -> Unit,
    onDelete: (String) -> Unit,
    onNavigateUp: (() -> Unit)? = null,
    /** Gear at the end of this header, before the create action, when this list is the leftmost root. */
    onOpenSettings: (() -> Unit)? = null,
) {
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    val navInset = floatingNavBottomInset()
    val style = LocalThemeStyle.current
    val material2 = style == ThemeStyle.Material2
    val fluent = style == ThemeStyle.Fluent
    val favoritesLabel = stringResource(R.string.photo_source_favorites)
    val folderNameByPath = remember(folders) { folders.associate { it.path to it.name } }
    Column(modifier = Modifier.fillMaxSize()) {
        if (material2 || fluent) {
            // M2: 56dp MD2 bar with 4dp elevation, h6 title. Fluent: Fluent AppBar.
            AppTopBar(
                windowInsets = WindowInsets(0),
                fluentTitle = stringResource(R.string.nav_photos),
                navigationIcon = onNavigateUp?.let { up ->
                    {
                        ToolIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            description = stringResource(R.string.search_back),
                            onClick = up,
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.nav_photos),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (onOpenSettings != null) {
                        ToolIconButton(
                            icon = Icons.Filled.Settings,
                            description = stringResource(R.string.settings_open),
                            onClick = onOpenSettings,
                        )
                    }
                    AppTextButton(onClick = { onEdit(null) }) {
                        Text(text = stringResource(R.string.photo_new))
                    }
                },
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onNavigateUp != null) {
                    AppIconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.search_back),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.nav_photos),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                if (onOpenSettings != null) {
                    ToolIconButton(
                        icon = Icons.Filled.Settings,
                        description = stringResource(R.string.settings_open),
                        onClick = onOpenSettings,
                    )
                }
                AppTextButton(onClick = { onEdit(null) }) {
                    Text(text = stringResource(R.string.photo_new))
                }
            }
        }
        LibraryScanBar(active = sourcesReady && arranging)
        LibraryLoadGate(ready = sourcesReady) {
            if (configs.isEmpty()) {
                Text(
                    text = stringResource(R.string.photo_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(
                        start = 24.dp,
                        top = 24.dp,
                        end = 24.dp,
                        bottom = 24.dp + navInset,
                    ),
                )
            } else if (fluent) {
                LazyColumn(
                    state = rememberEphemeralLazyListState(placeKey = "photo-configs"),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 8.dp,
                        end = 16.dp,
                        bottom = 8.dp + navInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(configs, key = { _, config -> config.id }) { _, config ->
                        FluentPhotoConfigCard(
                            config = config,
                            resolved = resolvedById[config.id],
                            folderNameByPath = folderNameByPath,
                            favoritesLabel = favoritesLabel,
                            onOpen = { onOpen(config) },
                            onEdit = { onEdit(config) },
                            onDelete = { pendingDelete = config.id },
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = rememberEphemeralLazyListState(placeKey = "photo-configs"),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = navInset),
                ) {
                    itemsIndexed(configs, key = { _, config -> config.id }) { index, config ->
                        val resolved = resolvedById[config.id]
                        if (material2 && index > 0) SettingsDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(config) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(text = config.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = photoConfigSummary(
                                    config = config,
                                    folderNameByPath = folderNameByPath,
                                    favoritesLabel = favoritesLabel,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val statuses = resolved?.sources.orEmpty()
                            if (statuses.any { it.status == SourceStatus.Unavailable }) {
                                Text(
                                    text = stringResource(R.string.source_unavailable),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (statuses.any { it.status == SourceStatus.Protected }) {
                                Text(
                                    text = stringResource(R.string.source_protected),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row {
                                AppTextButton(onClick = { onEdit(config) }) {
                                    Text(text = stringResource(R.string.photo_edit))
                                }
                                AppTextButton(onClick = { pendingDelete = config.id }) {
                                    Text(text = stringResource(R.string.photo_delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { id ->
        AppAlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(text = stringResource(R.string.photo_delete)) },
            text = { Text(text = stringResource(R.string.photo_delete_confirm)) },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        pendingDelete = null
                        onDelete(id)
                    },
                ) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                AppDialogButton(onClick = { pendingDelete = null }) {
                    Text(text = stringResource(R.string.album_cancel))
                }
            },
        )
    }
}

/** Fluent config card: 8dp bordered surface, tappable body and a quiet action row. */
@Composable
private fun FluentPhotoConfigCard(
    config: PhotoConfig,
    resolved: ResolvedPhotoConfig?,
    folderNameByPath: Map<String, String>,
    favoritesLabel: String,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val roles = LocalFluentRoles.current
    val scheme = MaterialTheme.colorScheme
    val statuses = resolved?.sources.orEmpty()
    FluentCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = config.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = roles.onTopBarSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = photoConfigSummary(
                        config = config,
                        folderNameByPath = folderNameByPath,
                        favoritesLabel = favoritesLabel,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (statuses.any { it.status == SourceStatus.Unavailable }) {
                    Text(
                        text = stringResource(R.string.source_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (statuses.any { it.status == SourceStatus.Protected }) {
                    Text(
                        text = stringResource(R.string.source_protected),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 12.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppTextButton(onClick = onEdit) {
                    Text(text = stringResource(R.string.photo_edit))
                }
                AppTextButton(onClick = onDelete, contentColor = scheme.error) {
                    Text(text = stringResource(R.string.photo_delete))
                }
            }
        }
    }
}

@Composable
private fun photoConfigSummary(
    config: PhotoConfig,
    folderNameByPath: Map<String, String>,
    favoritesLabel: String,
): String {
    val labels = photoConfigSourceLabels(config.sources, folderNameByPath, favoritesLabel)
    return when {
        labels.isEmpty() -> pluralStringResource(R.plurals.photo_source_count, config.sources.size, config.sources.size)
        labels.size <= 3 -> labels.joinToString("、")
        else -> stringResource(
            R.string.photo_source_names_more,
            labels.take(3).joinToString("、"),
            labels.size,
        )
    }
}
