package org.fossify.gallery.next.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import org.fossify.gallery.next.files.ConflictPolicy
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

/**
 * One decision for every conflicting name in this operation (D058).
 *
 * The requirement is "ask every time", and it is read as every *operation*: a batch of forty
 * files with twelve collisions must not become twelve dialogs. The "apply to all" switch is on
 * by default; turning it off walks the conflicts one at a time through the same sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConflictSheet(
    count: Int,
    onDismiss: () -> Unit,
    onDecide: (ConflictPolicy, Boolean) -> Unit,
) {
    var policy by remember { mutableStateOf(ConflictPolicy.Rename) }
    var applyAll by remember { mutableStateOf(true) }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        skipPartiallyExpanded = true,
        shape = appSheetShape(),
        containerColor = appSheetContainerColor(MaterialTheme.colorScheme.surfaceContainerLow),
        dragHandle = appSheetDragHandle(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = if (LocalThemeStyle.current == ThemeStyle.Material2) 16.dp else 24.dp)
                .padding(bottom = 16.dp),
        ) {
            AppSheetTitle(
                text = stringResource(R.string.conflict_title, count),
                maxLines = 2,
            )
            Text(
                text = stringResource(R.string.conflict_choose_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            PolicyRow(
                selected = policy == ConflictPolicy.Rename,
                title = stringResource(R.string.conflict_rename),
                hint = stringResource(R.string.conflict_rename_hint),
                onSelect = { policy = ConflictPolicy.Rename },
            )
            PolicyRow(
                selected = policy == ConflictPolicy.Skip,
                title = stringResource(R.string.conflict_skip),
                hint = stringResource(R.string.conflict_skip_hint),
                onSelect = { policy = ConflictPolicy.Skip },
            )
            PolicyRow(
                selected = policy == ConflictPolicy.Replace,
                title = stringResource(R.string.conflict_replace),
                // "Replace" is the only destructive choice, so it says so in red instead of
                // relying on the word alone.
                hint = stringResource(R.string.conflict_replace_hint),
                destructive = true,
                onSelect = { policy = ConflictPolicy.Replace },
            )
            if (count > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppCheckbox(checked = applyAll, onCheckedChange = { applyAll = it })
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.conflict_apply_all, count),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.weight(1f))
                AppTextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.album_cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                AppButton(onClick = { onDecide(policy, applyAll) }) {
                    Text(text = stringResource(R.string.conflict_continue))
                }
            }
        }
    }
}

@Composable
private fun PolicyRow(
    selected: Boolean,
    title: String,
    hint: String,
    destructive: Boolean = false,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        AppRadioButton(selected = selected, onClick = onSelect)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (destructive && selected) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = if (destructive) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * Turns a list of incoming names into the ones that will collide. Only the direct children are
 * read, which is exactly what the executor will touch.
 */
fun collisionNames(incoming: List<String>, destination: java.io.File): List<String> =
    incoming.mapNotNull { path ->
        val name = path.substringAfterLast('/')
        if (java.io.File(destination, name).exists()) name else null
    }

/** Source paths whose file name already exists in [destination], in incoming order. */
fun collisionPaths(incoming: List<String>, destination: java.io.File): List<String> =
    incoming.filter { path ->
        val name = path.substringAfterLast('/')
        name.isNotEmpty() && java.io.File(destination, name).exists()
    }

/**
 * Which paths to write this round, and which collisions are still to ask about.
 *
 * [applyAll] keeps today's one-decision batch. Otherwise only the first colliding
 * path is included with the files that do not collide; [resolveTarget] treats a
 * missing file the same under every policy, so those can share this round's policy.
 */
fun conflictBatch(
    paths: List<String>,
    colliding: List<String>,
    applyAll: Boolean,
): Pair<List<String>, List<String>> {
    if (applyAll || colliding.isEmpty()) return paths to emptyList()
    val collidingSet = colliding.toSet()
    val first = colliding.first()
    val batch = paths.filter { it == first || it !in collidingSet }
    return batch to colliding.drop(1)
}
