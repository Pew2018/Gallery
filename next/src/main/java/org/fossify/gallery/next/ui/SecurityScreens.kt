package org.fossify.gallery.next.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import org.fossify.gallery.next.ui.settings.AppSettingsCard
import org.fossify.gallery.next.ui.settings.AppSettingsSection
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.NavigationBarsSpacer
import org.fossify.gallery.next.ui.settings.PreferenceGroupHeader
import org.fossify.gallery.next.ui.settings.SettingsDivider
import org.fossify.gallery.next.ui.settings.SettingsMenuItem
import org.fossify.gallery.next.ui.settings.SettingsSwitchItem
import org.fossify.gallery.next.ui.settings.ThemeStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import org.fossify.gallery.next.R
import org.fossify.gallery.next.security.BackupMethod
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.LockMethod
import org.fossify.gallery.next.security.MAX_PIN_LENGTH
import org.fossify.gallery.next.security.PATTERN_DOT_COUNT
import org.fossify.gallery.next.security.acceptsPattern
import org.fossify.gallery.next.security.acceptsPin
import org.fossify.gallery.next.security.isEngaged
import org.fossify.gallery.next.security.isValidPattern
import org.fossify.gallery.next.security.isValidPin
import org.fossify.gallery.next.security.lockOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
typealias BiometricRequest = (
    onSuccess: () -> Unit,
    onNegative: () -> Unit,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
) -> Unit


@Composable
internal fun SecuritySettingsContent(
    modifier: Modifier = Modifier,
    credential: LockConfig,
    locks: Map<LockKind, LockConfig>,
    showMergedNote: Boolean,
    hiddenFolders: List<String> = emptyList(),
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    settingsUnavailable: Boolean,
    onSetCredential: (LockConfig) -> Boolean,
    onClearCredential: () -> Unit,
    onSetEnabled: (LockKind, Boolean) -> Unit,
    onAcknowledgeMerged: () -> Unit,
    onRequestUnlock: (LockKind) -> Unit,
    onUnhide: (String) -> Unit = {},
    onUnexclude: (String) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    // Turning every lock off deletes the only credential, so it costs a second tap.
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        AppAlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(text = stringResource(R.string.security_clear_confirm_title)) },
            text = { Text(text = stringResource(R.string.security_clear_confirm_body)) },
            confirmButton = {
                AppDialogButton(
                    onClick = {
                        confirmClear = false
                        onClearCredential()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.security_clear_credential),
                        color = if (LocalThemeStyle.current == ThemeStyle.Fluent) {
                            LocalFluentRoles.current.dangerText
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
            },
            dismissButton = {
                AppDialogButton(onClick = { confirmClear = false }) {
                    Text(text = stringResource(R.string.security_cancel))
                }
            },
        )
    }
    if (showMergedNote) {
        AppAlertDialog(
            onDismissRequest = onAcknowledgeMerged,
            title = { Text(text = stringResource(R.string.security_merged_title)) },
            text = { Text(text = stringResource(R.string.security_merged_body)) },
            confirmButton = {
                AppDialogButton(onClick = onAcknowledgeMerged) {
                    Text(text = stringResource(R.string.security_merged_ack))
                }
            },
        )
    }
    if (editing) {
        CredentialSetup(
            modifier = modifier,
            existing = credential,
            onCancel = { editing = false },
            onSave = onSetCredential,
            onRequestBiometric = onRequestBiometric,
            onCancelBiometric = onCancelBiometric,
        )
        return
    }
    val scrollState = rememberLazyListState()
    val hasCredential = credential.isEngaged
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent security page: section titles outside the cards on the Canvas backdrop,
        // steady hairlines, 68dp path rows with neutral remove actions and a danger action
        // for clearing the credential.
        val roles = LocalFluentRoles.current
        LazyColumn(modifier = modifier, state = scrollState) {
            item(key = "security-credential") {
                AppSettingsSection(title = stringResource(R.string.security_credential_section)) {
                    if (!hasCredential) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            AppButton(
                                onClick = { editing = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = stringResource(R.string.security_set_credential))
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = methodSummary(credential),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        SettingsDivider()
                        SettingsMenuItem(
                            title = stringResource(R.string.security_change_credential),
                            onClick = { editing = true },
                        )
                        SettingsDivider()
                        SettingsMenuItem(
                            title = stringResource(R.string.security_clear_credential),
                            danger = true,
                            onClick = { confirmClear = true },
                        )
                    }
                }
            }
            item(key = "security-switches") {
                AppSettingsSection(title = stringResource(R.string.security_switches_section)) {
                    LockKind.entries.forEachIndexed { index, kind ->
                        if (index > 0) SettingsDivider()
                        SettingsSwitchItem(
                            title = lockKindLabel(kind),
                            summary = kindHint(kind),
                            checked = locks.lockOf(kind).isEngaged,
                            enabled = hasCredential,
                            onCheckedChange = { on -> onSetEnabled(kind, on) },
                        )
                    }
                    val hidden = locks.lockOf(LockKind.Hidden)
                    if (hidden.isEngaged && LockKind.Hidden in unlockedKinds) {
                        SettingsDivider()
                        Text(
                            text = stringResource(R.string.security_hidden_shown),
                            style = MaterialTheme.typography.bodySmall,
                            color = roles.textSecondary,
                            modifier = Modifier.padding(
                                horizontal = 16.dp,
                                vertical = FluentTokens.SettingsRowPaddingVertical,
                            ),
                        )
                    }
                }
            }
            item(key = "security-hidden") {
                AppSettingsSection(title = stringResource(R.string.security_hidden_folders_title)) {
                    HiddenFoldersSection(
                        locked = locks.lockOf(LockKind.Hidden).isEngaged &&
                            LockKind.Hidden !in unlockedKinds,
                        paths = hiddenFolders,
                        onUnlock = { onRequestUnlock(LockKind.Hidden) },
                        onUnhide = onUnhide,
                    )
                }
            }
            item(key = "security-excluded") {
                AppSettingsSection(title = stringResource(R.string.security_excluded_title)) {
                    ExcludedSection(
                        locked = locks.lockOf(LockKind.ExcludedVisible).isEngaged &&
                            LockKind.ExcludedVisible !in unlockedKinds,
                        prefixes = excludedPrefixes,
                        onUnlock = { onRequestUnlock(LockKind.ExcludedVisible) },
                        onUnexclude = onUnexclude,
                    )
                }
            }
            item(key = "security-permissions") {
                // The system-permissions shortcut is a standalone card without a section title.
                FluentCard(modifier = Modifier.padding(top = 20.dp)) {
                    SettingsMenuItem(
                        title = stringResource(R.string.settings_entry_permissions),
                        icon = Icons.Filled.Settings,
                        showChevron = true,
                        onClick = onOpenSystemSettings,
                    )
                }
                if (settingsUnavailable) {
                    Text(
                        text = stringResource(R.string.access_app_settings_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = roles.textSecondary,
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                    )
                }
            }
            item(key = "security-spacer") {
                Spacer(modifier = Modifier.height(24.dp))
                NavigationBarsSpacer()
            }
        }
        return
    }
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "security-credential") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.security_credential_section))
                if (!hasCredential) {
                    AppButton(
                        onClick = { editing = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.security_set_credential))
                    }
                } else {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = methodSummary(credential),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppTextButton(onClick = { editing = true }) {
                                Text(text = stringResource(R.string.security_change_credential))
                            }
                            AppTextButton(onClick = { confirmClear = true }) {
                                Text(text = stringResource(R.string.security_clear_credential))
                            }
                        }
                    }
                }
            }
        }
        item(key = "security-switches") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.security_switches_section))
                LockKind.entries.forEachIndexed { index, kind ->
                    if (index > 0) SettingsDivider()
                    SettingsSwitchItem(
                        title = lockKindLabel(kind),
                        summary = kindHint(kind),
                        checked = locks.lockOf(kind).isEngaged,
                        enabled = hasCredential,
                        onCheckedChange = { on -> onSetEnabled(kind, on) },
                    )
                }
                val hidden = locks.lockOf(LockKind.Hidden)
                if (hidden.isEngaged && LockKind.Hidden in unlockedKinds) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = stringResource(R.string.security_hidden_shown),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        item(key = "security-hidden") {
            AppSettingsCard {
                HiddenFoldersSection(
                    locked = locks.lockOf(LockKind.Hidden).isEngaged &&
                        LockKind.Hidden !in unlockedKinds,
                    paths = hiddenFolders,
                    onUnlock = { onRequestUnlock(LockKind.Hidden) },
                    onUnhide = onUnhide,
                )
            }
        }
        item(key = "security-excluded") {
            AppSettingsCard {
                ExcludedSection(
                    locked = locks.lockOf(LockKind.ExcludedVisible).isEngaged &&
                        LockKind.ExcludedVisible !in unlockedKinds,
                    prefixes = excludedPrefixes,
                    onUnlock = { onRequestUnlock(LockKind.ExcludedVisible) },
                    onUnexclude = onUnexclude,
                )
            }
        }
        item(key = "security-permissions") {
            AppSettingsCard {
                SettingsMenuItem(
                    title = stringResource(R.string.settings_entry_permissions),
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSystemSettings,
                )
            }
            if (settingsUnavailable) {
                Text(
                    text = stringResource(R.string.access_app_settings_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                )
            }
        }
        item(key = "security-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun HiddenFoldersSection(
    locked: Boolean,
    paths: List<String>,
    onUnlock: () -> Unit,
    onUnhide: (String) -> Unit,
) {
    SecurityPathListSection(
        title = stringResource(R.string.security_hidden_folders_title),
        lockedText = stringResource(R.string.security_hidden_folders_locked),
        note = stringResource(R.string.security_hidden_folders_note),
        emptyText = stringResource(R.string.security_hidden_folders_empty),
        actionLabel = stringResource(R.string.action_unhide),
        unlockLabel = stringResource(R.string.security_hidden_folders_unlock),
        locked = locked,
        paths = paths,
        onUnlock = onUnlock,
        onAction = onUnhide,
    )
}

@Composable
private fun ExcludedSection(
    locked: Boolean,
    prefixes: List<String>,
    onUnlock: () -> Unit,
    onUnexclude: (String) -> Unit,
) {
    SecurityPathListSection(
        title = stringResource(R.string.security_excluded_title),
        lockedText = stringResource(R.string.security_excluded_locked),
        note = stringResource(R.string.security_excluded_note),
        emptyText = stringResource(R.string.security_excluded_empty),
        actionLabel = stringResource(R.string.security_excluded_remove),
        unlockLabel = stringResource(R.string.security_excluded_unlock),
        locked = locked,
        paths = prefixes,
        onUnlock = onUnlock,
        onAction = onUnexclude,
    )
}

/** Shared card body for the hidden-folder and excluded-prefix lists. */
@Composable
private fun SecurityPathListSection(
    title: String,
    lockedText: String,
    note: String,
    emptyText: String,
    actionLabel: String,
    unlockLabel: String,
    locked: Boolean,
    paths: List<String>,
    onUnlock: () -> Unit,
    onAction: (String) -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent: the section title is already outside the card, so the card body starts
        // directly with the note (or the locked explanation) and 68dp path rows separated
        // by steady hairlines with neutral remove actions.
        val roles = LocalFluentRoles.current
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (locked) lockedText else note,
                style = MaterialTheme.typography.bodySmall,
                color = roles.textSecondary,
                modifier = Modifier.padding(
                    horizontal = 16.dp,
                    vertical = FluentTokens.SettingsRowPaddingVertical,
                ),
            )
            SettingsDivider()
            if (locked) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    AppButton(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) {
                        Text(text = unlockLabel)
                    }
                }
            } else if (paths.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = roles.textSecondary,
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = FluentTokens.SettingsRowPaddingVertical,
                    ),
                )
            } else {
                paths.forEachIndexed { index, path ->
                    if (index > 0) SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = FluentTokens.SettingsRowMinHeight)
                            .padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = path,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppTextButton(onClick = { onAction(path) }) {
                            Text(text = actionLabel)
                        }
                    }
                }
            }
        }
        return
    }
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (locked) {
            Text(
                text = lockedText,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            AppButton(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) {
                Text(text = unlockLabel)
            }
        } else {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (paths.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                paths.forEach { path ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = path,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        AppTextButton(onClick = { onAction(path) }) {
                            Text(text = actionLabel)
                        }
                    }
                }
            }
        }
    }
}

private enum class EditorStage { Choose, Enter, Confirm, BiometricCheck }

@Composable
private fun CredentialSetup(
    modifier: Modifier,
    existing: LockConfig,
    onCancel: () -> Unit,
    onSave: (LockConfig) -> Boolean,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    DisposableEffect(Unit) {
        onDispose { onCancelBiometric() }
    }
    var method by remember {
        mutableStateOf(if (existing.isEngaged) existing.method else LockMethod.Pin)
    }
    var backup by remember {
        mutableStateOf(existing.biometricBackup ?: BackupMethod.Pin)
    }
    var stage by remember { mutableStateOf(EditorStage.Choose) }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var firstPattern by remember { mutableStateOf<List<Int>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reset by remember { mutableIntStateOf(0) }
    val pinEntry = method == LockMethod.Pin ||
        (method == LockMethod.Biometric && backup == BackupMethod.Pin)
    val mismatchPin = stringResource(R.string.security_pin_mismatch)
    val invalidPin = stringResource(R.string.security_pin_invalid)
    val mismatchPattern = stringResource(R.string.security_pattern_mismatch)
    val shortPattern = stringResource(R.string.security_pattern_short)
    val cancelled = stringResource(R.string.security_biometric_cancelled)
    val choices = listOf(LockMethod.Pin, LockMethod.Pattern, LockMethod.Biometric)
    val patternStage = (stage == EditorStage.Enter || stage == EditorStage.Confirm) && !pinEntry
    val scroll = rememberScrollState()

    fun commit(config: LockConfig) {
        if (onSave(config)) onCancel()
    }

    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    Column(
        modifier = modifier
            .then(if (patternStage) Modifier else Modifier.verticalScroll(scroll))
            .padding(
                start = if (fluent) 16.dp else 24.dp,
                end = if (fluent) 16.dp else 24.dp,
                top = 16.dp,
                bottom = 16.dp,
            ),
    ) {
        if (existing.isEngaged) {
            Text(
                text = stringResource(R.string.security_current, methodSummary(existing)),
                style = if (fluent) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                color = if (fluent) {
                    LocalFluentRoles.current.textSecondary
                } else {
                    Color.Unspecified
                },
                modifier = if (fluent) Modifier.padding(horizontal = 4.dp) else Modifier,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        when (stage) {
            EditorStage.Choose -> {
                if (fluent) {
                    // Fluent: the method choices are one FluentCard of 56dp radio rows and the
                    // backup choices a second card, echoing the settings pages above.
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FluentCard {
                            choices.forEachIndexed { index, option ->
                                if (index > 0) SettingsDivider()
                                FluentRadioRow(
                                    label = methodOptionLabel(option),
                                    selected = method == option,
                                    onClick = { method = option },
                                )
                            }
                        }
                        if (method == LockMethod.Biometric) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.security_backup_title),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                            )
                            FluentCard {
                                listOf(
                                    BackupMethod.Pin to R.string.security_backup_pin,
                                    BackupMethod.Pattern to R.string.security_backup_pattern,
                                ).forEachIndexed { index, (option, labelRes) ->
                                    if (index > 0) SettingsDivider()
                                    FluentRadioRow(
                                        label = stringResource(labelRes),
                                        selected = backup == option,
                                        onClick = { backup = option },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppOutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.security_cancel))
                        }
                        AppButton(
                            onClick = {
                                error = null
                                firstPin = null
                                firstPattern = null
                                reset += 1
                                stage = EditorStage.Enter
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.security_continue))
                        }
                    }
                } else {
                choices.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = method == option,
                                role = Role.RadioButton,
                                onClick = { method = option },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppRadioButton(selected = method == option, onClick = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = methodOptionLabel(option),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                if (method == LockMethod.Biometric) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.security_backup_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    listOf(
                        BackupMethod.Pin to R.string.security_backup_pin,
                        BackupMethod.Pattern to R.string.security_backup_pattern,
                    ).forEach { (option, labelRes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = backup == option,
                                    role = Role.RadioButton,
                                    onClick = { backup = option },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppRadioButton(selected = backup == option, onClick = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                AppButton(
                    onClick = {
                        error = null
                        firstPin = null
                        firstPattern = null
                        reset += 1
                        stage = EditorStage.Enter
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.security_continue))
                }
                AppTextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.security_cancel))
                }
                }
            }
            EditorStage.Enter, EditorStage.Confirm -> {
                val confirming = stage == EditorStage.Confirm
                if (pinEntry) {
                    Text(
                        text = stringResource(
                            if (confirming) R.string.security_pin_confirm else R.string.security_pin_hint,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PinForm(resetKey = reset) { pin ->
                        if (!isValidPin(pin)) {
                            error = invalidPin
                            return@PinForm
                        }
                        if (!confirming) {
                            firstPin = pin
                            error = null
                            reset += 1
                            stage = EditorStage.Confirm
                        } else if (pin != firstPin) {
                            error = mismatchPin
                            reset += 1
                        } else if (method == LockMethod.Biometric) {
                            error = null
                            stage = EditorStage.BiometricCheck
                        } else {
                            commit(LockConfig(method = LockMethod.Pin, pin = pin))
                        }
                    }
                } else {
                    Text(
                        text = stringResource(
                            if (confirming) {
                                R.string.security_pattern_confirm
                            } else {
                                R.string.security_pattern_hint
                            },
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PatternPad(resetKey = reset) { pattern ->
                        if (!isValidPattern(pattern)) {
                            error = shortPattern
                            reset += 1
                            return@PatternPad
                        }
                        if (!confirming) {
                            firstPattern = pattern
                            error = null
                            reset += 1
                            stage = EditorStage.Confirm
                        } else if (pattern != firstPattern) {
                            error = mismatchPattern
                            reset += 1
                        } else if (method == LockMethod.Biometric) {
                            error = null
                            stage = EditorStage.BiometricCheck
                        } else {
                            commit(LockConfig(method = LockMethod.Pattern, pattern = pattern))
                        }
                    }
                }
                AppTextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.security_cancel))
                }
            }
            EditorStage.BiometricCheck -> {
                Text(
                    text = stringResource(R.string.security_backup_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                AppButton(
                    onClick = {
                        onRequestBiometric(
                            {
                                val config = if (backup == BackupMethod.Pin) {
                                    LockConfig(
                                        method = LockMethod.Biometric,
                                        pin = firstPin,
                                        biometricBackup = BackupMethod.Pin,
                                    )
                                } else {
                                    LockConfig(
                                        method = LockMethod.Biometric,
                                        pattern = firstPattern,
                                        biometricBackup = BackupMethod.Pattern,
                                    )
                                }
                                commit(config)
                            },
                            { error = cancelled },
                            { error = cancelled },
                            { message -> error = message },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.security_verify_biometric))
                }
                AppTextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.security_cancel))
                }
            }
        }
    }
}

@Composable
private fun PinForm(
    resetKey: Int,
    enabled: Boolean = true,
    onSubmit: (String) -> Unit,
) {
    var pin by remember(resetKey) { mutableStateOf("") }
    AppOutlinedTextField(
        value = pin,
        onValueChange = { next ->
            pin = next.filter { it in '0'..'9' }.take(MAX_PIN_LENGTH)
        },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    )
    Spacer(modifier = Modifier.height(12.dp))
    AppButton(
        onClick = { onSubmit(pin) },
        enabled = enabled && isValidPin(pin),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = stringResource(R.string.security_continue))
    }
}

@Composable
internal fun PatternPad(
    resetKey: Int,
    enabled: Boolean = true,
    onComplete: (List<Int>) -> Unit,
) {
    var selected by remember(resetKey) { mutableStateOf<List<Int>>(emptyList()) }
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val side = if (maxWidth < 360.dp) maxWidth else 360.dp
        Box(
            modifier = Modifier
                .size(side)
                .align(Alignment.Center)
                .then(
                    if (enabled) {
                        Modifier.pointerInput(resetKey) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val hit = patternDotIndex(
                                        offset.x,
                                        offset.y,
                                        size.width.toFloat(),
                                        size.height.toFloat(),
                                    )
                                    selected = if (hit == null) emptyList() else listOf(hit)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val hit = patternDotIndex(
                                        change.position.x,
                                        change.position.y,
                                        size.width.toFloat(),
                                        size.height.toFloat(),
                                    )
                                    if (hit != null && hit !in selected) {
                                        selected = selected + hit
                                    }
                                },
                                onDragEnd = {
                                    if (selected.isNotEmpty()) onComplete(selected)
                                },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / 3f
                val cellH = size.height / 3f
                val radius = minOf(cellW, cellH) * 0.12f
                fun center(index: Int): Offset {
                    val col = index % 3
                    val row = index / 3
                    return Offset((col + 0.5f) * cellW, (row + 0.5f) * cellH)
                }
                if (selected.size >= 2) {
                    for (index in 0 until selected.lastIndex) {
                        drawLine(
                            color = primary,
                            start = center(selected[index]),
                            end = center(selected[index + 1]),
                            strokeWidth = radius,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                for (index in 0 until PATTERN_DOT_COUNT) {
                    val on = index in selected
                    drawCircle(
                        color = if (on) primary else outline,
                        radius = if (on) radius * 1.6f else radius,
                        center = center(index),
                    )
                }
            }
        }
    }
}

private fun patternDotIndex(x: Float, y: Float, width: Float, height: Float): Int? {
    if (width <= 0f || height <= 0f) return null
    val cellW = width / 3f
    val cellH = height / 3f
    val col = (x / cellW).toInt()
    val row = (y / cellH).toInt()
    if (col !in 0..2 || row !in 0..2) return null
    val cx = (col + 0.5f) * cellW
    val cy = (row + 0.5f) * cellH
    val dx = x - cx
    val dy = y - cy
    val radius = minOf(cellW, cellH) * 0.42f
    if (dx * dx + dy * dy > radius * radius) return null
    return row * 3 + col
}

@Composable
private fun lockKindLabel(kind: LockKind): String = stringResource(
    when (kind) {
        LockKind.App -> R.string.security_lock_app
        LockKind.Hidden -> R.string.security_lock_hidden
        LockKind.ExcludedVisible -> R.string.security_lock_excluded
        LockKind.Delete -> R.string.security_lock_delete
        LockKind.Favorites -> R.string.security_lock_favorites
        LockKind.PhotoConfigs -> R.string.security_lock_photos
    },
)

@Composable
private fun kindHint(kind: LockKind): String = stringResource(
    when (kind) {
        LockKind.App -> R.string.security_hint_app
        LockKind.Hidden -> R.string.security_hint_hidden
        LockKind.ExcludedVisible -> R.string.security_hint_excluded
        LockKind.Delete -> R.string.security_hint_delete
        LockKind.Favorites -> R.string.security_hint_favorites
        LockKind.PhotoConfigs -> R.string.security_hint_photos
    },
)

@Composable
private fun promptSubtitle(kind: LockKind): String = stringResource(
    when (kind) {
        LockKind.App -> R.string.security_unlock_app
        LockKind.Hidden -> R.string.security_unlock_hidden
        LockKind.ExcludedVisible -> R.string.security_unlock_excluded
        LockKind.Delete -> R.string.security_unlock_delete
        LockKind.Favorites -> R.string.security_unlock_favorites
        LockKind.PhotoConfigs -> R.string.security_unlock_photos
    },
)

@Composable
private fun methodSummary(config: LockConfig): String = when (config.method) {
    LockMethod.Off -> stringResource(R.string.security_method_off)
    LockMethod.Pin -> stringResource(R.string.security_method_pin)
    LockMethod.Pattern -> stringResource(R.string.security_method_pattern)
    LockMethod.Biometric -> stringResource(
        if (config.biometricBackup == BackupMethod.Pattern) {
            R.string.security_method_biometric_pattern
        } else {
            R.string.security_method_biometric_pin
        },
    )
}

@Composable
private fun methodOptionLabel(method: LockMethod): String = when (method) {
    LockMethod.Off -> stringResource(R.string.security_method_off)
    LockMethod.Pin -> stringResource(R.string.security_method_pin)
    LockMethod.Pattern -> stringResource(R.string.security_method_pattern)
    LockMethod.Biometric -> stringResource(R.string.security_method_biometric)
}
