package org.fossify.gallery.next

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.MaterialTheme as M3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.gallery.next.files.CreateFolderResult
import org.fossify.gallery.next.files.DestinationCheck
import org.fossify.gallery.next.files.createFolder
import org.fossify.gallery.next.index.MediaKind
import org.fossify.gallery.next.index.normalizeAbsolutePath
import org.fossify.gallery.next.backup.wrapAppLanguage
import org.fossify.gallery.next.ui.NextTheme
import org.fossify.gallery.next.userdata.peekAppSettings
import org.fossify.gallery.next.ui.PickerEntry
import org.fossify.gallery.next.ui.pickerRowHeightFor
import org.fossify.gallery.next.ui.rememberFontTier
import org.fossify.gallery.next.ui.PickerError
import org.fossify.gallery.next.ui.PickerMode
import org.fossify.gallery.next.ui.PickerState
import org.fossify.gallery.next.ui.confirmState
import org.fossify.gallery.next.ui.crumbsOf
import org.fossify.gallery.next.ui.parentWithin
import org.fossify.gallery.next.ui.toggleFile
import org.fossify.gallery.next.ui.toggleFolder
import org.fossify.gallery.next.access.AccessLevel
import org.fossify.gallery.next.access.readAccessSnapshot
import org.fossify.gallery.next.files.recycleRoot
import org.fossify.gallery.next.files.storageRoots
import org.fossify.gallery.next.index.MediaItem
import org.fossify.gallery.next.media.extensionOf
import org.fossify.gallery.next.ui.floatingNavBottomInset
import java.io.File
import org.fossify.gallery.next.ui.AppButton
import org.fossify.gallery.next.ui.AppCheckbox
import org.fossify.gallery.next.ui.AppTextButton
import org.fossify.gallery.next.ui.AppOutlinedTextField
import org.fossify.gallery.next.ui.AppTopBar
import org.fossify.gallery.next.ui.AppLinearProgressIndicator
import org.fossify.gallery.next.ui.AppIconButton
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/**
 * Full-screen folder/file picker (D057).
 *
 * It is an Activity rather than a bottom sheet for two reasons: a list that scrolls inside a
 * sheet fights the sheet's own drag, and the back stack is already handled per Activity in this
 * app (search, folder, editor), so "back = up one folder" needs no special casing.
 */
class FolderPickerActivity : ComponentActivity() {

    // Same reason as the library windows: the language is read before the first frame instead
    // of letting the base context resolve it every time a view asks for a resource.
    override fun attachBaseContext(newBase: Context) {
        val settings = peekAppSettings(File(newBase.filesDir, "userdata"))
        super.attachBaseContext(newBase.wrapAppLanguage(settings))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        galleryEdgeToEdge()
        val mode = runCatching {
            PickerMode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: PickerMode.Destination.name)
        }.getOrDefault(PickerMode.Destination)
        val root = storageRoots(this).firstOrNull()?.absolutePath
            ?: normalizeAbsolutePath(android.os.Environment.getExternalStorageDirectory().absolutePath)
        val start = intent.getStringExtra(EXTRA_START)?.takeIf { it.isNotBlank() && File(it).isDirectory } ?: root
        val allowFiles = intent.getBooleanExtra(EXTRA_ALLOW_FILES, false)
        val sources = intent.getStringArrayListExtra(EXTRA_SOURCES).orEmpty()
        val move = intent.getBooleanExtra(EXTRA_MOVE, false)
        val recycle = intent.getStringExtra(EXTRA_RECYCLE)
        val title = intent.getStringExtra(EXTRA_TITLE)
        val allFiles = readAccessSnapshot().level == AccessLevel.AllFiles

        setContent {
            NextTheme {
                PickerScreen(
                    initial = PickerState(
                        mode = mode,
                        cursor = normalizeAbsolutePath(start),
                        allowFiles = allowFiles,
                    ),
                    root = normalizeAbsolutePath(root),
                    title = title,
                    allFiles = allFiles,
                    move = move,
                    sources = sources,
                    recycleRoot = recycle,
                    onCancel = { finish() },
                    onConfirm = { state ->
                        setResult(
                            Activity.RESULT_OK,
                            Intent().apply {
                                putStringArrayListExtra(EXTRA_RESULT_FOLDERS, ArrayList(state.chosenFolders))
                                putStringArrayListExtra(EXTRA_RESULT_FILES, ArrayList(state.chosenFiles))
                            },
                        )
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "picker_mode"
        const val EXTRA_START = "picker_start"
        const val EXTRA_ALLOW_FILES = "picker_allow_files"
        const val EXTRA_TITLE = "picker_title"
        const val EXTRA_SOURCES = "picker_sources"
        const val EXTRA_MOVE = "picker_move"
        const val EXTRA_RECYCLE = "picker_recycle"
        const val EXTRA_RESULT_FOLDERS = "picker_result_folders"
        const val EXTRA_RESULT_FILES = "picker_result_files"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerScreen(
    initial: PickerState,
    root: String,
    title: String?,
    allFiles: Boolean,
    move: Boolean,
    sources: List<String>,
    recycleRoot: String?,
    onCancel: () -> Unit,
    onConfirm: (PickerState) -> Unit,
) {
    var state by remember { mutableStateOf(initial) }
    var entries by remember { mutableStateOf<List<PickerEntry>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var pathInputOpen by remember { mutableStateOf(false) }
    var pathText by remember { mutableStateOf("") }
    var newFolderOpen by remember { mutableStateOf(false) }
    var newFolderText by remember { mutableStateOf("") }
    var newFolderError by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val confirm = state.confirmState(recycleRoot = recycleRoot, move = move, sources = sources)
    val resolvedPickerTitle = title ?: when (state.mode) {
        PickerMode.Destination -> stringResource(R.string.picker_title_move)
        PickerMode.Sources -> stringResource(R.string.picker_title_files)
    }

    LaunchedEffect(state.cursor) {
        loading = true
        entries = withContext(Dispatchers.IO) { readEntries(state.cursor) }
        loading = false
    }

    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (material2) Modifier else Modifier.statusBarsPadding()),
        ) {
            AppTopBar(
                containerColor = MaterialTheme.colorScheme.surface,
                fluentTitle = resolvedPickerTitle,
                navigationIcon = {
                    AppIconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.album_cancel),
                        )
                    }
                },
                title = {
                    Text(
                        text = resolvedPickerTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
            BreadcrumbBar(
                moveLabel = resolvedPickerTitle,
                crumbs = crumbsOf(state.cursor, root),
                root = root,
                onGo = { path -> state = state.copy(cursor = path, error = null) },
                onUp = {
                    val parent = parentWithin(state.cursor, root)
                    if (parent != state.cursor) state = state.copy(cursor = parent, error = null)
                },
                onInputPath = {
                    pathText = state.cursor
                    pathInputOpen = true
                },
            )
            if (pathInputOpen) {
                AppOutlinedTextField(
                    value = pathText,
                    onValueChange = { pathText = it },
                    label = { Text(text = stringResource(R.string.picker_path_input)) },
                    fluentLabel = stringResource(R.string.picker_path_input),
                    singleLine = true,
                    isError = state.error == PickerError.Missing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    AppTextButton(onClick = { pathInputOpen = false }) {
                        Text(text = stringResource(R.string.album_cancel))
                    }
                    AppTextButton(
                        onClick = {
                            val typed = runCatching { normalizeAbsolutePath(pathText.trim()) }.getOrNull()
                            if (typed == null || !File(typed).isDirectory) {
                                // Never create the typed path: a typo used to become a real
                                // folder the user could not find again.
                                state = state.copy(error = PickerError.Missing)
                            } else {
                                pathInputOpen = false
                                state = state.copy(cursor = typed, error = null)
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.picker_go))
                    }
                }
            }
            if (state.selecting) {
                Text(
                    text = pickerSummary(state),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                AppTextButton(
                    onClick = { state = state.copy(chosenFolders = emptyList(), chosenFiles = emptyList(), error = null) },
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Text(text = stringResource(R.string.picker_clear_selection))
                }
            }
            if (!allFiles && state.allowFiles) {
                Text(
                    text = stringResource(R.string.picker_need_all_files),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (loading) {
                AppLinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                val list = entries.orEmpty()
                if (!loading && list.isEmpty()) {
                    Text(
                        text = stringResource(R.string.picker_folder_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(list, key = { it.path }) { entry ->
                        PickerRow(
                            entry = entry,
                            checked = if (entry.isFolder) {
                                state.isChosenFolder(entry.path)
                            } else {
                                state.isChosenFile(entry.path)
                            },
                            enabled = entry.isFolder || state.allowFiles,
                            onToggle = {
                                state = when {
                                    entry.isFolder -> state.toggleFolder(entry.path)
                                    else -> state.toggleFile(entry.path)
                                }
                            },
                            onOpen = {
                                if (entry.isFolder) {
                                    state = state.copy(cursor = entry.path, error = null)
                                }
                            },
                        )
                    }
                    item {
                        if (newFolderOpen) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppOutlinedTextField(
                                    value = newFolderText,
                                    onValueChange = {
                                        newFolderText = it
                                        newFolderError = null
                                    },
                                    label = { Text(text = stringResource(R.string.picker_new_folder_name)) },
                                    fluentLabel = stringResource(R.string.picker_new_folder_name),
                                    fluentSupportingText = newFolderError?.let { res -> stringResource(res) },
                                    singleLine = true,
                                    isError = newFolderError != null,
                                    supportingText = newFolderError?.let { res ->
                                        { Text(text = stringResource(res)) }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AppTextButton(
                                    onClick = {
                                        when (val result = createFolder(state.cursor, newFolderText)) {
                                            is CreateFolderResult.Created -> {
                                                newFolderOpen = false
                                                newFolderText = ""
                                                state = state
                                                    .copy(cursor = result.path, error = null)
                                                    .toggleFolder(result.path)
                                            }
                                            CreateFolderResult.EmptyName -> Unit
                                            CreateFolderResult.AlreadyExists ->
                                                newFolderError = R.string.picker_name_exists
                                            CreateFolderResult.InvalidName ->
                                                newFolderError = R.string.picker_name_invalid
                                            CreateFolderResult.Failed -> Unit
                                        }
                                    },
                                    enabled = newFolderText.isNotBlank(),
                                ) {
                                    Text(text = stringResource(R.string.picker_new_folder))
                                }
                            }
                        }
                    }
                }
            }
            PickerActionBar(
                state = state,
                confirm = confirm,
                onNewFolder = {
                    newFolderText = ""
                    newFolderError = null
                    newFolderOpen = true
                },
                onConfirm = { onConfirm(state) },
            )
        }
    }
}

@Composable
private fun BreadcrumbBar(
    moveLabel: String,
    crumbs: List<String>,
    root: String,
    onGo: (String) -> Unit,
    onUp: () -> Unit,
    onInputPath: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(onClick = onUp, enabled = crumbs.size > 1) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.picker_parent),
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            crumbs.forEachIndexed { index, path ->
                if (index > 0) {
                    Text(
                        text = " / ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppTextButton(onClick = { onGo(path) }) {
                    Text(
                        text = if (path == root) path.substringAfterLast('/').ifEmpty { path } else path.substringAfterLast('/'),
                        maxLines = 1,
                    )
                }
            }
        }
        AppTextButton(onClick = onInputPath) {
            Text(text = stringResource(R.string.picker_path_input))
        }
    }
}

@Composable
private fun PickerRow(
    entry: PickerEntry,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val openLabel = stringResource(R.string.picker_open_item)
    val tier = rememberFontTier()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = pickerRowHeightFor(tier))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Two independent targets, side by side: the body ticks, the chevron opens. A row
        // that both ticks and enters makes "I only wanted to select this folder" impossible,
        // and a bare Checkbox cannot tell the two apart either.
        Row(
            modifier = Modifier
                .weight(1f)
                .selectable(selected = checked, enabled = enabled, role = Role.Checkbox, onClick = onToggle)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        AppCheckbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(modifier = Modifier.width(12.dp))
        Icon(
            imageVector = if (entry.isFolder) Icons.Filled.Folder else Icons.Filled.InsertDriveFile,
            contentDescription = null,
            tint = M3.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.isFolder) {
                Text(
                    text = pluralStringResource(
                        R.plurals.album_media_count,
                        entry.childCount,
                        entry.childCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = formatBytes(entry.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        }
        if (entry.isFolder) {
            AppIconButton(
                onClick = onOpen,
                modifier = Modifier.semantics { contentDescription = openLabel },
            ) {
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PickerActionBar(
    state: PickerState,
    confirm: org.fossify.gallery.next.ui.PickerConfirm,
    onNewFolder: () -> Unit,
    onConfirm: () -> Unit,
) {
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    Surface(
        color = if (material2) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shadowElevation = if (material2) 8.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            val errorRes = confirm.error ?: state.error
            if (errorRes != null) {
                Text(
                    text = pickerErrorText(
                        errorRes,
                        if (errorRes == PickerError.LowSpace) confirm.check else null,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(onClick = onNewFolder) {
                    Icon(
                        imageVector = Icons.Filled.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.picker_new_folder))
                }
                Spacer(modifier = Modifier.weight(1f))
                AppButton(
                    onClick = onConfirm,
                    enabled = confirm.enabled,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(text = confirmLabel(state, confirm.enabled))
                }
            }
        }
    }
}

@Composable
private fun confirmLabel(state: PickerState, enabled: Boolean): String {
    if (state.mode == PickerMode.Sources) return stringResource(R.string.picker_confirm_choose)
    if (!enabled) return stringResource(R.string.conflict_continue)
    if (state.folderCount > 1) return stringResource(R.string.picker_summary_folders, state.folderCount)
    val target = state.chosenFolders.firstOrNull() ?: state.cursor
    // The label carries the destination, so confirming is never blind.
    return "${stringResource(R.string.conflict_continue)} · ${target.substringAfterLast('/')}"
}

@Composable
private fun pickerSummary(state: PickerState): String = when {
    state.folderCount > 0 && state.fileCount > 0 ->
        stringResource(R.string.picker_summary_both, state.folderCount, state.fileCount)
    state.fileCount > 0 -> stringResource(R.string.picker_summary_files, state.fileCount)
    else -> stringResource(R.string.picker_summary_folders, state.folderCount)
}

/**
 * One line why the confirm button is off. The free-space case carries two numbers, so it is
 * formatted from the check rather than looked up from a plain string.
 */
@Composable
private fun pickerErrorText(error: PickerError, check: DestinationCheck? = null): String {
    if (error == PickerError.LowSpace && check != null) {
        return stringResource(
            R.string.picker_low_space_args,
            formatBytes(check.freeBytes.coerceAtLeast(0L)),
            formatBytes(check.neededBytes.coerceAtLeast(0L)),
        )
    }
    return stringResource(
        when (error) {
            PickerError.Missing -> R.string.picker_dest_missing
            PickerError.NotDirectory -> R.string.picker_dest_missing
            PickerError.NotWritable -> R.string.picker_dest_not_writable
            PickerError.Descendant -> R.string.picker_dest_descendant
            PickerError.SameParent -> R.string.picker_dest_same_parent
            PickerError.InRecycle -> R.string.picker_dest_in_recycle
            PickerError.LowSpace -> R.string.picker_dest_low_space
            PickerError.NoSelection -> R.string.picker_folder_empty
            PickerError.NotAllowed -> R.string.picker_keep_hierarchy
        },
    )
}

private fun readEntries(folderPath: String): List<PickerEntry> {
    val dir = File(folderPath)
    val children = dir.listFiles() ?: return emptyList()
    val folders = ArrayList<PickerEntry>()
    val files = ArrayList<PickerEntry>()
    for (child in children) {
        if (child.name.startsWith(".")) continue
        if (child.name == "Android") continue
        if (child.isDirectory) {
            val count = child.listFiles()?.count { it.isFile } ?: 0
            folders.add(
                PickerEntry(
                    path = child.absolutePath,
                    name = child.name,
                    isFolder = true,
                    childCount = count,
                    sizeBytes = 0L,
                ),
            )
        } else {
            // Same rule the index uses, so the picker never lists a file the app cannot show.
            if (!isKnownMedia(child.name)) continue
            files.add(
                PickerEntry(
                    path = child.absolutePath,
                    name = child.name,
                    isFolder = false,
                    sizeBytes = child.length(),
                ),
            )
        }
    }
    folders.sortBy { it.name.lowercase() }
    files.sortBy { it.name.lowercase() }
    return folders + files
}

private fun isKnownMedia(name: String): Boolean {
    val ext = extensionOf(name).lowercase()
    return ext in MEDIA_EXTENSIONS
}

private val MEDIA_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "svg", "dng", "tif", "tiff",
    "mp4", "mkv", "webm", "mov", "3gp", "m4v", "avi", "flv",
)

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(java.util.Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(java.util.Locale.US, "%.1f MB", mb)
    return String.format(java.util.Locale.US, "%.1f GB", mb / 1024.0)
}
