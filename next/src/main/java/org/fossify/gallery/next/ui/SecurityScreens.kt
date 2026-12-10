package org.fossify.gallery.next.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import org.fossify.gallery.next.ui.settings.AppSettingsCard
import org.fossify.gallery.next.ui.settings.NavigationBarsSpacer
import org.fossify.gallery.next.ui.settings.PreferenceGroupHeader
import org.fossify.gallery.next.ui.settings.SettingsMenuItem
import org.fossify.gallery.next.ui.settings.SettingsSwitchItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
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
import org.fossify.gallery.next.security.UnlockAttempts
import org.fossify.gallery.next.security.unlockLocked
import org.fossify.gallery.next.security.unlockLockoutSecondsLeft
import kotlinx.coroutines.delay

typealias BiometricRequest = (
    onSuccess: () -> Unit,
    onNegative: () -> Unit,
    onError: (String) -> Unit,
) -> Unit

@Composable
fun LockPromptScreen(
    kind: LockKind,
    config: LockConfig,
    allowCancel: Boolean,
    onCancel: () -> Unit,
    onUnlocked: () -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    // App lock (!allowCancel) leaves system predictive finish; cancelable prompts scrub-dismiss.
    var error by remember { mutableStateOf<String?>(null) }
    var useBackup by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var reset by remember { mutableIntStateOf(0) }
    // Wrong guesses are rate limited: four in a row are free, then the wait
    // doubles from 30s up to five minutes. The counter is process-wide, so
    // dismissing and reopening the prompt does not hand out a fresh budget.
    var lockedUntil by remember { mutableLongStateOf(UnlockAttempts.lockedUntil()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockedUntil) {
        while (lockedUntil > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(250)
        }
        nowMs = System.currentTimeMillis()
    }
    val locked = unlockLocked(nowMs, lockedUntil)
    val lockSeconds = unlockLockoutSecondsLeft(nowMs, lockedUntil)
    fun registerFailure() {
        lockedUntil = UnlockAttempts.registerFailure(System.currentTimeMillis())
    }
    fun succeed() {
        UnlockAttempts.clear()
        onUnlocked()
    }
    val wrongPin = stringResource(R.string.security_pin_wrong)
    val wrongPattern = stringResource(R.string.security_pattern_wrong)

    DisposableEffect(Unit) {
        onDispose { onCancelBiometric() }
    }
    LaunchedEffect(config.method) {
        if (config.method == LockMethod.Off) succeed()
    }
    LaunchedEffect(attempt, useBackup, config.method) {
        if (config.method != LockMethod.Biometric || useBackup) {
            if (useBackup) onCancelBiometric()
            return@LaunchedEffect
        }
        onRequestBiometric(
            { succeed() },
            { useBackup = true },
            { message -> error = message },
        )
    }

    PredictiveBackDismissBox(
        enabled = allowCancel,
        onDismiss = onCancel,
        modifier = Modifier.shellEnter(),
        fadeButtonBack = true,
    ) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.security_unlock_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = lockKindLabel(kind), style = MaterialTheme.typography.titleLarge)
        Text(text = promptSubtitle(kind), style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.security_unlock_note),
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(modifier = Modifier.height(16.dp))
        error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (locked) {
            Text(
                text = pluralStringResource(R.plurals.security_unlock_locked, lockSeconds, lockSeconds),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        when {
            config.method == LockMethod.Biometric && !useBackup -> {
                Text(
                    text = stringResource(R.string.security_biometric_waiting),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { attempt += 1 },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.security_retry))
                }
                TextButton(
                    onClick = { useBackup = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.security_use_backup))
                }
            }
            config.method == LockMethod.Pin ||
                (config.method == LockMethod.Biometric &&
                    useBackup &&
                    config.biometricBackup == BackupMethod.Pin) -> {
                PinForm(resetKey = reset, confirm = false, enabled = !locked) { pin ->
                    if (config.acceptsPin(pin)) {
                        succeed()
                    } else {
                        reset += 1
                        error = wrongPin
                        registerFailure()
                    }
                }
            }
            config.method == LockMethod.Pattern ||
                (config.method == LockMethod.Biometric &&
                    useBackup &&
                    config.biometricBackup == BackupMethod.Pattern) -> {
                Text(
                    text = stringResource(R.string.security_pattern_hint),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.height(8.dp))
                PatternPad(resetKey = reset, enabled = !locked) { pattern ->
                    if (config.acceptsPattern(pattern)) {
                        succeed()
                    } else {
                        reset += 1
                        error = wrongPattern
                        registerFailure()
                    }
                }
            }
            else -> {
                Text(
                    text = stringResource(R.string.security_no_backup),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        if (allowCancel) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.security_cancel))
            }
        }
    }
    }
    }
}

@Composable
internal fun SecuritySettingsContent(
    modifier: Modifier = Modifier,
    credential: LockConfig,
    locks: Map<LockKind, LockConfig>,
    showMergedNote: Boolean,
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    settingsUnavailable: Boolean,
    onSetCredential: (LockConfig) -> Boolean,
    onClearCredential: () -> Unit,
    onSetEnabled: (LockKind, Boolean) -> Unit,
    onAcknowledgeMerged: () -> Unit,
    onRequestUnlock: (LockKind) -> Unit,
    onUnexclude: (String) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    // Turning every lock off deletes the only credential, so it costs a second tap.
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(text = stringResource(R.string.security_clear_confirm_title)) },
            text = { Text(text = stringResource(R.string.security_clear_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearCredential()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.security_clear_credential),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(text = stringResource(R.string.security_cancel))
                }
            },
        )
    }
    if (showMergedNote) {
        AlertDialog(
            onDismissRequest = onAcknowledgeMerged,
            title = { Text(text = stringResource(R.string.security_merged_title)) },
            text = { Text(text = stringResource(R.string.security_merged_body)) },
            confirmButton = {
                TextButton(onClick = onAcknowledgeMerged) {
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
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "security-credential") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.security_credential_section))
                if (!hasCredential) {
                    Button(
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
                            TextButton(onClick = { editing = true }) {
                                Text(text = stringResource(R.string.security_change_credential))
                            }
                            TextButton(onClick = { confirmClear = true }) {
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
                LockKind.entries.forEach { kind ->
                    SettingsSwitchItem(
                        title = lockKindLabel(kind),
                        summary = kindHint(kind),
                        checked = locks.lockOf(kind).isEngaged,
                        enabled = hasCredential,
                        onCheckedChange = { on -> onSetEnabled(kind, on) },
                    )
                }
                val hidden = locks.lockOf(LockKind.Hidden)
                if (hidden.isEngaged) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        if (LockKind.Hidden in unlockedKinds) {
                            Text(
                                text = stringResource(R.string.security_hidden_shown),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            Button(
                                onClick = { onRequestUnlock(LockKind.Hidden) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = stringResource(R.string.security_reveal_hidden))
                            }
                        }
                    }
                }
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
private fun ExcludedSection(
    locked: Boolean,
    prefixes: List<String>,
    onUnlock: () -> Unit,
    onUnexclude: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = stringResource(R.string.security_excluded_title),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (locked) {
            Text(
                text = stringResource(R.string.security_excluded_locked),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onUnlock, modifier = Modifier.fillMaxWidth()) {
                Text(text = stringResource(R.string.security_excluded_unlock))
            }
        } else {
            Text(
                text = stringResource(R.string.security_excluded_note),
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (prefixes.isEmpty()) {
                Text(
                    text = stringResource(R.string.security_excluded_empty),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                prefixes.forEach { prefix ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = prefix,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(onClick = { onUnexclude(prefix) }) {
                            Text(text = stringResource(R.string.security_excluded_remove))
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

    Column(
        modifier = modifier
            .then(if (patternStage) Modifier else Modifier.verticalScroll(scroll))
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        if (existing.isEngaged) {
            Text(
                text = stringResource(R.string.security_current, methodSummary(existing)),
                style = MaterialTheme.typography.bodyMedium,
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
                choices.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { method = option },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = method == option, onClick = { method = option })
                        Text(text = methodOptionLabel(option))
                    }
                }
                if (method == LockMethod.Biometric) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.security_backup_title),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = backup == BackupMethod.Pin,
                            onClick = { backup = BackupMethod.Pin },
                        )
                        Text(text = stringResource(R.string.security_backup_pin))
                        RadioButton(
                            selected = backup == BackupMethod.Pattern,
                            onClick = { backup = BackupMethod.Pattern },
                        )
                        Text(text = stringResource(R.string.security_backup_pattern))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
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
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.security_cancel))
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
                    PinForm(resetKey = reset, confirm = confirming) { pin ->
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
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.security_cancel))
                }
            }
            EditorStage.BiometricCheck -> {
                Text(
                    text = stringResource(R.string.security_backup_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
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
                            { message -> error = message },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.security_verify_biometric))
                }
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.security_cancel))
                }
            }
        }
    }
}

@Composable
private fun PinForm(
    resetKey: Int,
    confirm: Boolean,
    enabled: Boolean = true,
    onSubmit: (String) -> Unit,
) {
    var pin by remember(resetKey) { mutableStateOf("") }
    OutlinedTextField(
        value = pin,
        onValueChange = { next ->
            pin = next.filter { it in '0'..'9' }.take(MAX_PIN_LENGTH)
        },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        label = {
            Text(
                text = stringResource(
                    if (confirm) R.string.security_pin_confirm else R.string.security_pin_hint,
                ),
            )
        },
    )
    Spacer(modifier = Modifier.height(12.dp))
    Button(
        onClick = { onSubmit(pin) },
        enabled = enabled && isValidPin(pin),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = stringResource(R.string.security_continue))
    }
}

@Composable
private fun PatternPad(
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
