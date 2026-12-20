package org.fossify.gallery.next.ui

import android.animation.ValueAnimator
import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.fossify.gallery.next.R
import org.fossify.gallery.next.security.BiometricStop
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.LockMethod
import org.fossify.gallery.next.security.UnlockAttempts
import org.fossify.gallery.next.security.acceptsPattern
import org.fossify.gallery.next.security.acceptsPin
import org.fossify.gallery.next.security.isEngaged
import org.fossify.gallery.next.security.isValidPin
import org.fossify.gallery.next.security.unlockLockoutSecondsLeft
import org.fossify.gallery.next.security.unlockLocked

internal data class DeleteUnlockHost(
    val config: LockConfig,
    val onGrant: () -> Unit,
    val onRequestBiometric: BiometricRequest,
    val onCancelBiometric: () -> Unit,
)

/** Set while a delete still needs the delete lock. Null once it is open. */
internal val LocalDeleteUnlock = staticCompositionLocalOf<DeleteUnlockHost?> { null }

@Stable
internal class UnlockSession(
    val config: LockConfig,
    private val onUnlocked: () -> Unit,
    private val requestBiometric: BiometricRequest,
    private val cancelBiometric: () -> Unit,
    private val wrongPin: String,
    private val wrongPattern: String,
    private val shortPattern: String,
    private val unavailable: String,
    private val unlockLabel: String,
    private val retryLabel: String,
    private val waitingLabel: String,
    private val commitPatternImmediately: Boolean,
) {
    var model by mutableStateOf(initialUnlock(config))
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var pin by mutableStateOf("")
    var patternReset by mutableIntStateOf(0)
        private set
    var lockSeconds by mutableIntStateOf(0)
        private set
    private var patternOk = false
    private var pending: (() -> Unit)? = null
    private var suppressDismiss = false
    private var lockedUntilMs = UnlockAttempts.lockedUntil()

    val showPin: Boolean get() = model.phase == UnlockPhase.Pin
    val showPattern: Boolean get() = model.phase == UnlockPhase.Pattern
    val showFallback: Boolean get() = config.method == LockMethod.Biometric && !model.backup
    val waiting: Boolean get() = model.phase == UnlockPhase.Waiting
    val failed: Boolean get() = model.failed
    val buttonLabel: String
        get() = when {
            waiting -> waitingLabel
            model.failed && model.phase == UnlockPhase.Landing -> retryLabel
            else -> unlockLabel
        }
    val buttonEnabled: Boolean
        get() = !isLocked() && !waiting && (model.phase != UnlockPhase.Pin || isValidPin(pin))

    fun isLocked(now: Long = System.currentTimeMillis()): Boolean = unlockLocked(now, lockedUntilMs)

    fun refreshLock(now: Long) {
        lockSeconds = unlockLockoutSecondsLeft(now, lockedUntilMs)
    }

    /** Page button, or a delete confirm that should run [after] once the credential passes. */
    fun primary(after: (() -> Unit)? = null) {
        if (isLocked()) return
        pending = after
        when (model.phase) {
            UnlockPhase.Pin -> submitPin()
            UnlockPhase.Pattern -> {
                if (patternOk) finish() else {
                    error = shortPattern
                    model = model.copy(failed = true)
                }
            }
            UnlockPhase.Waiting -> Unit
            UnlockPhase.Landing -> startBiometric()
        }
    }

    fun useFallback() {
        suppressDismiss = true
        cancelBiometric()
        openBackup()
    }

    fun onPattern(pattern: List<Int>) {
        if (isLocked()) return
        if (!config.acceptsPattern(pattern)) {
            patternOk = false
            patternReset += 1
            error = if (pattern.size < 4) shortPattern else wrongPattern
            model = model.copy(failed = true)
            if (pattern.size >= 4) registerFailure()
            return
        }
        patternOk = true
        error = null
        model = model.copy(failed = false)
        if (commitPatternImmediately || pending != null) finish()
    }

    fun onPinChange(next: String) {
        pin = next.filter { it in '0'..'9' }.take(8)
    }

    private fun startBiometric() {
        if (config.method != LockMethod.Biometric || model.backup) {
            model = model.begin(config)
            return
        }
        model = model.begin(config)
        requestBiometric(
            { finish() },
            { openBackup() },
            {
                if (suppressDismiss) {
                    suppressDismiss = false
                } else {
                    pending = null
                    model = model.afterBiometric(BiometricStop.Dismiss, config)
                }
            },
            { message ->
                error = message
                model = if (message == unavailable) {
                    model.fallback(config).copy(failed = true)
                } else {
                    model.afterBiometric(BiometricStop.Failure, config)
                }
            },
        )
    }

    private fun openBackup() {
        model = model.fallback(config)
        error = null
        pin = ""
        patternOk = false
    }

    private fun submitPin() {
        if (config.acceptsPin(pin)) {
            finish()
        } else {
            pin = ""
            error = wrongPin
            model = model.copy(failed = true)
            registerFailure()
        }
    }

    private fun finish() {
        val extra = pending
        pending = null
        UnlockAttempts.clear()
        onUnlocked()
        extra?.invoke()
    }

    private fun registerFailure() {
        lockedUntilMs = UnlockAttempts.registerFailure(System.currentTimeMillis())
        refreshLock(System.currentTimeMillis())
    }
}

@Composable
internal fun rememberUnlockSession(
    config: LockConfig,
    onUnlocked: () -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
    commitPatternImmediately: Boolean = true,
    slot: Any = config,
): UnlockSession {
    val wrongPin = stringResource(R.string.security_pin_wrong)
    val wrongPattern = stringResource(R.string.security_pattern_wrong)
    val shortPattern = stringResource(R.string.security_pattern_short)
    val unavailable = stringResource(R.string.security_biometric_unavailable)
    val unlockLabel = stringResource(R.string.security_unlock_title)
    val retryLabel = stringResource(R.string.security_retry)
    val waitingLabel = stringResource(R.string.security_biometric_waiting)
    val session = remember(slot, config, wrongPin, unlockLabel) {
        UnlockSession(
            config = config,
            onUnlocked = onUnlocked,
            requestBiometric = onRequestBiometric,
            cancelBiometric = onCancelBiometric,
            wrongPin = wrongPin,
            wrongPattern = wrongPattern,
            shortPattern = shortPattern,
            unavailable = unavailable,
            unlockLabel = unlockLabel,
            retryLabel = retryLabel,
            waitingLabel = waitingLabel,
            commitPatternImmediately = commitPatternImmediately,
        )
    }
    DisposableEffect(session) {
        onDispose { onCancelBiometric() }
    }
    LaunchedEffect(config.method) {
        if (!config.isEngaged) onUnlocked()
    }
    LaunchedEffect(session.lockSeconds, session.model) {
        session.refreshLock(System.currentTimeMillis())
        while (session.isLocked()) {
            session.refreshLock(System.currentTimeMillis())
            delay(250)
        }
        session.refreshLock(System.currentTimeMillis())
    }
    return session
}

@Composable
internal fun deleteUnlockSession(): UnlockSession? {
    val host = LocalDeleteUnlock.current ?: return null
    return rememberUnlockSession(
        config = host.config,
        onUnlocked = host.onGrant,
        onRequestBiometric = host.onRequestBiometric,
        onCancelBiometric = host.onCancelBiometric,
        commitPatternImmediately = false,
    )
}

internal enum class UnlockChrome { App, Library }

@Composable
internal fun AppUnlockPage(
    config: LockConfig,
    allowCancel: Boolean,
    onCancel: () -> Unit,
    onUnlocked: () -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    val session = rememberUnlockSession(config, onUnlocked, onRequestBiometric, onCancelBiometric)
    UnlockPage(
        kind = LockKind.App,
        chrome = UnlockChrome.App,
        session = session,
        allowCancel = allowCancel,
        onCancel = onCancel,
    )
}

@Composable
internal fun LibraryUnlockPage(
    kind: LockKind,
    config: LockConfig,
    onUnlocked: () -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
    allowCancel: Boolean = false,
    onCancel: () -> Unit = {},
) {
    val session = rememberUnlockSession(
        config,
        onUnlocked,
        onRequestBiometric,
        onCancelBiometric,
        slot = kind,
    )
    val nav = floatingNavBottomInset()
    UnlockPage(
        kind = kind,
        chrome = UnlockChrome.Library,
        session = session,
        allowCancel = allowCancel,
        onCancel = onCancel,
        modifier = Modifier.padding(bottom = nav),
    )
}

@Composable
internal fun UnlockDialog(
    kind: LockKind,
    config: LockConfig,
    danger: Boolean,
    onCancel: () -> Unit,
    onUnlocked: () -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    val session = rememberUnlockSession(
        config,
        onUnlocked,
        onRequestBiometric,
        onCancelBiometric,
        slot = kind,
    )
    val scroll = rememberScrollState()
    AppAlertDialog(
        onDismissRequest = {
            onCancelBiometric()
            onCancel()
        },
        icon = {
            UnlockMedallion(
                kind = kind,
                chrome = UnlockChrome.Library,
                failed = session.failed,
                shackle = false,
                size = 40.dp,
                iconSize = 22.dp,
                danger = danger,
            )
        },
        title = { Text(text = unlockTitle(kind)) },
        text = {
            Column(modifier = Modifier.verticalScroll(scroll)) {
                Text(text = unlockBody(kind))
                Spacer(modifier = Modifier.height(12.dp))
                UnlockCredential(session)
            }
        },
        confirmButton = {
            if (!session.showPattern) {
                UnlockTextButton(session = session, danger = danger, onClick = { session.primary() })
            }
        },
        dismissButton = {
            AppDialogButton(onClick = {
                onCancelBiometric()
                onCancel()
            }) {
                Text(text = stringResource(R.string.security_cancel))
            }
        },
    )
}

@Composable
private fun UnlockPage(
    kind: LockKind,
    chrome: UnlockChrome,
    session: UnlockSession,
    allowCancel: Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .then(
                if (chrome == UnlockChrome.App) {
                    Modifier.statusBarsPadding().navigationBarsPadding()
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp)
                .padding(bottom = 120.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UnlockMedallion(
                kind = kind,
                chrome = chrome,
                failed = session.failed,
                shackle = chrome == UnlockChrome.App,
                size = if (chrome == UnlockChrome.App) 96.dp else 80.dp,
                iconSize = if (chrome == UnlockChrome.App) 40.dp else 36.dp,
                danger = false,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = unlockTitle(kind),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = unlockBody(kind),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (session.showPin || session.showPattern || session.error != null || session.isLocked()) {
                Spacer(modifier = Modifier.height(16.dp))
                UnlockCredential(session)
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!session.showPattern) {
                UnlockPrimaryButton(session = session, onClick = { session.primary() })
            }
            if (session.showFallback) {
                AppTextButton(onClick = session::useFallback, enabled = !session.isLocked()) {
                    Text(text = stringResource(R.string.security_use_backup))
                }
            }
            if (allowCancel) {
                AppTextButton(onClick = onCancel) {
                    Text(text = stringResource(R.string.security_cancel))
                }
            }
        }
    }
}

@Composable
internal fun UnlockCredential(session: UnlockSession) {
    val reveal = rememberUnlockReveal()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (session.isLocked()) {
            Text(
                text = pluralStringResource(
                    R.plurals.security_unlock_locked,
                    session.lockSeconds,
                    session.lockSeconds,
                ),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        session.error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = reveal },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (session.showPin) {
            AppOutlinedTextField(
                value = session.pin,
                onValueChange = session::onPinChange,
                enabled = !session.isLocked(),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = reveal },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                label = { Text(text = stringResource(R.string.security_pin_hint)) },
                fluentLabel = stringResource(R.string.security_pin_hint),
            )
        }
        if (session.showPattern) {
            Text(
                text = stringResource(R.string.security_pattern_hint),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = reveal },
            )
            Spacer(modifier = Modifier.height(8.dp))
            PatternPad(
                resetKey = session.patternReset,
                enabled = !session.isLocked(),
                onComplete = session::onPattern,
            )
        }
    }
}

@Composable
private fun UnlockPrimaryButton(session: UnlockSession, onClick: () -> Unit) {
    AppButton(
        onClick = onClick,
        enabled = session.buttonEnabled,
        modifier = Modifier.heightIn(min = 56.dp),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
    ) {
        Crossfade(
            targetState = session.buttonLabel,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "unlock-label",
        ) { label ->
            Text(text = label)
        }
    }
}

@Composable
private fun UnlockTextButton(session: UnlockSession, danger: Boolean, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    AppTextButton(onClick = onClick, enabled = session.buttonEnabled) {
        Crossfade(
            targetState = session.buttonLabel,
            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
            label = "unlock-dialog-label",
        ) { label ->
            Text(text = label, color = color)
        }
    }
}

@Composable
private fun UnlockMedallion(
    kind: LockKind,
    chrome: UnlockChrome,
    failed: Boolean,
    shackle: Boolean,
    size: Dp,
    iconSize: Dp,
    danger: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val rest = when {
        danger -> scheme.errorContainer
        kind == LockKind.Favorites -> scheme.tertiaryContainer
        else -> scheme.secondaryContainer
    }
    val onRest = when {
        danger -> scheme.onErrorContainer
        kind == LockKind.Favorites -> scheme.onTertiaryContainer
        else -> scheme.onSecondaryContainer
    }
    val container by animateColorAsState(
        targetValue = if (failed) scheme.errorContainer else rest,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "unlock-medallion",
    )
    val content by animateColorAsState(
        targetValue = if (failed) scheme.onErrorContainer else onRest,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "unlock-medallion-icon",
    )
    val snap = animationsSnap()
    val scale = remember { Animatable(if (snap) 1f else 0.92f) }
    val alpha = remember { Animatable(if (snap) 1f else 0f) }
    val motion = MaterialTheme.motionScheme
    LaunchedEffect(Unit) {
        if (snap) return@LaunchedEffect
        launch { scale.animateTo(1f, motion.defaultSpatialSpec()) }
        launch { alpha.animateTo(1f, motion.fastEffectsSpec()) }
    }
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            }
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        if (shackle) {
            DrawnLock(color = content, modifier = Modifier.size(iconSize))
        } else {
            Icon(
                imageVector = unlockIcon(kind),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun DrawnLock(color: Color, modifier: Modifier = Modifier) {
    val snap = animationsSnap()
    val sweep = remember { Animatable(if (snap) 180f else 0f) }
    LaunchedEffect(Unit) {
        if (!snap) sweep.animateTo(180f, tween(200))
    }
    Canvas(modifier = modifier) {
        val bodyTop = this.size.height * 0.46f
        drawRoundRect(
            color = color,
            topLeft = Offset(this.size.width * 0.18f, bodyTop),
            size = Size(this.size.width * 0.64f, this.size.height * 0.40f),
            cornerRadius = CornerRadius(this.size.width * 0.1f, this.size.width * 0.1f),
        )
        val stroke = 2.dp.toPx()
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = sweep.value,
            useCenter = false,
            topLeft = Offset(this.size.width * 0.26f, this.size.height * 0.12f),
            size = Size(this.size.width * 0.48f, this.size.height * 0.42f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun rememberUnlockReveal(): Float {
    val snap = animationsSnap()
    val alpha = remember { Animatable(if (snap) 1f else 0f) }
    val fade = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    LaunchedEffect(Unit) {
        if (!snap) alpha.animateTo(1f, fade)
    }
    return alpha.value
}

@Composable
private fun animationsSnap(): Boolean {
    val context = LocalContext.current
    return remember {
        !ValueAnimator.areAnimatorsEnabled() ||
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
    }
}

@Composable
private fun unlockTitle(kind: LockKind): String = stringResource(
    when (kind) {
        LockKind.App -> R.string.security_unlock_app
        LockKind.Hidden -> R.string.security_reveal_hidden
        LockKind.ExcludedVisible -> R.string.security_unlock_excluded
        LockKind.Delete -> R.string.security_unlock_delete
        LockKind.Favorites -> R.string.security_unlock_favorites
        LockKind.PhotoConfigs -> R.string.security_unlock_photos
    },
)

@Composable
private fun unlockBody(kind: LockKind): String = stringResource(
    when (kind) {
        LockKind.App -> R.string.security_unlock_note
        LockKind.Hidden -> R.string.security_hint_hidden
        LockKind.ExcludedVisible -> R.string.security_hint_excluded
        LockKind.Delete -> R.string.security_hint_delete
        LockKind.Favorites -> R.string.security_hint_favorites
        LockKind.PhotoConfigs -> R.string.security_hint_photos
    },
)

private fun unlockIcon(kind: LockKind): ImageVector = when (kind) {
    LockKind.Favorites -> Icons.Filled.Favorite
    LockKind.PhotoConfigs -> Icons.Filled.Photo
    LockKind.Hidden -> Icons.Filled.Visibility
    LockKind.ExcludedVisible -> Icons.Filled.FolderOff
    LockKind.Delete -> Icons.Filled.Delete
    LockKind.App -> Icons.Filled.Favorite
}
