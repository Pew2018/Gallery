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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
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
    val wrongPin = stringResource(R.string.security_pin_wrong)
    val wrongPattern = stringResource(R.string.security_pattern_wrong)

    DisposableEffect(Unit) {
        onDispose { onCancelBiometric() }
    }
    LaunchedEffect(config.method) {
        if (config.method == LockMethod.Off) onUnlocked()
    }
    LaunchedEffect(attempt, useBackup, config.method) {
        if (config.method != LockMethod.Biometric || useBackup) {
            if (useBackup) onCancelBiometric()
            return@LaunchedEffect
        }
        onRequestBiometric(
            { onUnlocked() },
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
                PinForm(resetKey = reset, confirm = false) { pin ->
                    if (config.acceptsPin(pin)) {
                        onUnlocked()
                    } else {
                        reset += 1
                        error = wrongPin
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
                PatternPad(resetKey = reset) { pattern ->
                    if (config.acceptsPattern(pattern)) {
                        onUnlocked()
                    } else {
                        reset += 1
                        error = wrongPattern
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

private enum class PromptPurpose { Edit, Disable, RevealHidden, ManageExcluded }

private data class PendingPrompt(val kind: LockKind, val purpose: PromptPurpose)

@Composable
fun SecurityRoute(
    locks: Map<LockKind, LockConfig>,
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    onBack: () -> Unit,
    onSave: (LockKind, LockConfig) -> Boolean,
    onGrant: (LockKind) -> Unit,
    onUnexclude: (String) -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    var editor by remember { mutableStateOf<LockKind?>(null) }
    var prompt by remember { mutableStateOf<PendingPrompt?>(null) }
    val pending = prompt
    when {
        pending != null -> {
            LockPromptScreen(
                kind = pending.kind,
                config = locks.lockOf(pending.kind),
                allowCancel = true,
                onCancel = { prompt = null },
                onUnlocked = {
                    onGrant(pending.kind)
                    prompt = null
                    when (pending.purpose) {
                        PromptPurpose.Edit -> editor = pending.kind
                        PromptPurpose.Disable -> onSave(pending.kind, LockConfig())
                        PromptPurpose.RevealHidden, PromptPurpose.ManageExcluded -> Unit
                    }
                },
                onRequestBiometric = onRequestBiometric,
                onCancelBiometric = onCancelBiometric,
            )
        }
        editor != null -> {
            val kind = editor ?: return
            PredictiveBackDismissBox(
                onDismiss = { editor = null },
                modifier = Modifier.shellEnter(),
                fadeButtonBack = true,
            ) {
                LockEditor(
                    kind = kind,
                    existing = locks.lockOf(kind),
                    onBack = { editor = null },
                    onSave = { config -> onSave(kind, config) },
                    onRequestBiometric = onRequestBiometric,
                    onCancelBiometric = onCancelBiometric,
                )
            }
        }
        else -> PredictiveBackDismissBox(
            onDismiss = onBack,
            modifier = Modifier.shellEnter(),
            fadeButtonBack = true,
        ) {
            SecurityList(
                locks = locks,
                excludedPrefixes = excludedPrefixes,
                unlockedKinds = unlockedKinds,
                onBack = onBack,
                onEdit = { kind ->
                    if (locks.lockOf(kind).isEngaged && kind !in unlockedKinds) {
                        prompt = PendingPrompt(kind, PromptPurpose.Edit)
                    } else {
                        editor = kind
                    }
                },
                onDisable = { kind ->
                    if (locks.lockOf(kind).isEngaged && kind !in unlockedKinds) {
                        prompt = PendingPrompt(kind, PromptPurpose.Disable)
                    } else {
                        onSave(kind, LockConfig())
                    }
                },
                onRevealHidden = { prompt = PendingPrompt(LockKind.Hidden, PromptPurpose.RevealHidden) },
                onUnlockExcluded = {
                    prompt = PendingPrompt(LockKind.ExcludedVisible, PromptPurpose.ManageExcluded)
                },
                onUnexclude = onUnexclude,
            )
        }
    }
}

@Composable
private fun SecurityList(
    locks: Map<LockKind, LockConfig>,
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    onBack: () -> Unit,
    onEdit: (LockKind) -> Unit,
    onDisable: (LockKind) -> Unit,
    onRevealHidden: () -> Unit,
    onUnlockExcluded: () -> Unit,
    onUnexclude: (String) -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.security_title)) },
                navigationIcon = {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        description = stringResource(R.string.security_back),
                        onClick = onBack,
                    )
                },
            )
        },
    ) { padding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState()),
    ) {
        LockKind.entries.forEach { kind ->
            val config = locks.lockOf(kind)
            val engaged = config.isEngaged
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEdit(kind) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = lockKindLabel(kind), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = methodSummary(config),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(text = kindHint(kind), style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = engaged,
                    onCheckedChange = { checked ->
                        if (checked) onEdit(kind) else onDisable(kind)
                    },
                )
            }
            HorizontalDivider()
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            val hidden = locks.lockOf(LockKind.Hidden)
            when {
                !hidden.isEngaged -> {
                    Text(
                        text = stringResource(R.string.security_hidden_off),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                LockKind.Hidden in unlockedKinds -> {
                    Text(
                        text = stringResource(R.string.security_hidden_shown),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                else -> {
                    Button(onClick = onRevealHidden, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.security_reveal_hidden))
                    }
                }
            }
        }
        HorizontalDivider()
        ExcludedSection(
            locked = locks.lockOf(LockKind.ExcludedVisible).isEngaged &&
                LockKind.ExcludedVisible !in unlockedKinds,
            prefixes = excludedPrefixes,
            onUnlock = onUnlockExcluded,
            onUnexclude = onUnexclude,
        )
    }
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
private fun LockEditor(
    kind: LockKind,
    existing: LockConfig,
    onBack: () -> Unit,
    onSave: (LockConfig) -> Boolean,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    DisposableEffect(Unit) {
        onDispose { onCancelBiometric() }
    }
    var method by remember { mutableStateOf(existing.method) }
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

    fun commit(config: LockConfig) {
        if (onSave(config)) onBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text(text = lockKindLabel(kind)) },
                navigationIcon = {
                    ToolIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        description = stringResource(R.string.security_back),
                        onClick = onBack,
                    )
                },
            )
        },
    ) { padding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Text(
            text = stringResource(R.string.security_current, methodSummary(existing)),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))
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
                LockMethod.entries.forEach { option ->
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
                        when (method) {
                            LockMethod.Off -> commit(LockConfig())
                            LockMethod.Pin, LockMethod.Pattern, LockMethod.Biometric -> {
                                firstPin = null
                                firstPattern = null
                                reset += 1
                                stage = EditorStage.Enter
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.security_continue))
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
            }
        }
    }
    }
}

@Composable
private fun PinForm(
    resetKey: Int,
    confirm: Boolean,
    onSubmit: (String) -> Unit,
) {
    var pin by remember(resetKey) { mutableStateOf("") }
    OutlinedTextField(
        value = pin,
        onValueChange = { next ->
            pin = next.filter { it in '0'..'9' }.take(MAX_PIN_LENGTH)
        },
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
        enabled = isValidPin(pin),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text = stringResource(R.string.security_continue))
    }
}

@Composable
private fun PatternPad(
    resetKey: Int,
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
                .pointerInput(resetKey) {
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
                },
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
