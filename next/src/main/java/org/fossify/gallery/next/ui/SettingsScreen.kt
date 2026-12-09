package org.fossify.gallery.next.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.fossify.gallery.next.R
import org.fossify.gallery.next.backup.TransferKind
import org.fossify.gallery.next.backup.TransferPreview
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.moveNavSlot
import org.fossify.gallery.next.browse.toggleNavSlot
import org.fossify.gallery.next.ui.settings.AppearanceSettingsPage
import org.fossify.gallery.next.ui.settings.AppSettingsCard
import org.fossify.gallery.next.ui.settings.AppTopBar
import org.fossify.gallery.next.ui.settings.NavigationBarsSpacer
import org.fossify.gallery.next.ui.settings.PreferenceGroupHeader
import org.fossify.gallery.next.ui.settings.SettingsMenuItem
import org.fossify.gallery.next.ui.settings.SettingsSwitchItem
import org.fossify.gallery.next.ui.settings.ThemeColorsPage
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.fossify.gallery.next.userdata.ViewerPrefs

private enum class SettingsPage {
    Home,
    Appearance,
    ThemeColors,
    Browse,
    View,
    Security,
    Data,
}

/** Album lock opens on the security card. Home stays the page underneath. */
enum class SettingsLanding {
    Home,
    Security,
}

private fun initialSettingsStack(landing: SettingsLanding): List<SettingsPage> = when (landing) {
    SettingsLanding.Home -> listOf(SettingsPage.Home)
    SettingsLanding.Security -> listOf(SettingsPage.Home, SettingsPage.Security)
}

/** Home back for the in-app layer versus the system settings activity. */
internal enum class SettingsRootBackMode {
    PredictiveLayer,
    SystemCommit,
}

internal fun settingsRootBackMode(predictiveLayer: Boolean): SettingsRootBackMode =
    if (predictiveLayer) {
        SettingsRootBackMode.PredictiveLayer
    } else {
        SettingsRootBackMode.SystemCommit
    }

/**
 * The top settings page and the page directly under it.
 * Subpages use the activity-axis shift. Home is not a shifted layer.
 */
internal data class SettingsStackSplit<T>(
    val underlay: T?,
    val top: T,
    val topIsCard: Boolean,
    val dismissStyle: BackDismissStyle,
)

internal fun <T> splitSettingsStack(stack: List<T>): SettingsStackSplit<T> {
    require(stack.isNotEmpty()) { "settings stack" }
    val underlay = stack.getOrNull(stack.lastIndex - 1)
    val shifted = underlay != null
    return SettingsStackSplit(
        underlay = underlay,
        top = stack.last(),
        topIsCard = shifted,
        dismissStyle = if (shifted) BackDismissStyle.ActivityShift else BackDismissStyle.Card,
    )
}

@Composable
fun SettingsScreen(
    language: AppLanguage,
    dateFormat: DateFormatStyle,
    viewerPrefs: ViewerPrefs,
    preview: TransferPreview?,
    message: String?,
    settingsUnavailable: Boolean,
    diagnosticsEnabled: Boolean,
    onExportAll: () -> Unit,
    onExportKind: (TransferKind) -> Unit,
    onImport: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onDateFormat: (DateFormatStyle) -> Unit,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onDiagnosticsEnabled: (Boolean) -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
    locks: Map<LockKind, LockConfig>,
    credential: LockConfig,
    showMergedNote: Boolean,
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    onSetCredential: (LockConfig) -> Boolean,
    onClearCredential: () -> Unit,
    onSetEnabled: (LockKind, Boolean) -> Unit,
    onAcknowledgeMerged: () -> Unit,
    onGrantLock: (LockKind) -> Unit,
    onUnexclude: (String) -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
    landing: SettingsLanding = SettingsLanding.Home,
    onClose: () -> Unit,
    /** False when finishing the activity (system underlay / launcher should show). */
    predictiveLayer: Boolean = true,
) {
    val homeDismiss = remember { HierarchicalDismissController() }
    val stackState = remember(landing) { mutableStateOf(initialSettingsStack(landing)) }
    var unlockKind by remember { mutableStateOf<LockKind?>(null) }
    var stack by stackState
    val split = splitSettingsStack(stack)
    val back = {
        val current = stackState.value
        if (current.size <= 1) {
            onClose()
        } else {
            stackState.value = current.dropLast(1)
        }
    }
    val openPage = { next: SettingsPage ->
        val current = stackState.value
        if (next !in current) {
            stackState.value = current + next
        }
    }
    if (preview != null) {
        RestorePreviewDialog(
            preview = preview,
            onConfirm = onConfirmRestore,
            onDismiss = onCancelRestore,
        )
    }
    @Composable
    fun Layer() {
        SettingsHost(
            stack = stack,
            restoreVisible = preview != null,
            onBack = back,
            language = language,
            dateFormat = dateFormat,
            viewerPrefs = viewerPrefs,
            message = message,
            settingsUnavailable = settingsUnavailable,
            diagnosticsEnabled = diagnosticsEnabled,
            onExportAll = onExportAll,
            onExportKind = onExportKind,
            onImport = onImport,
            onLanguage = onLanguage,
            onDateFormat = onDateFormat,
            onViewerPrefs = onViewerPrefs,
            onDiagnosticsEnabled = onDiagnosticsEnabled,
            onClearThumbs = onClearThumbs,
            onExportDiagnostics = onExportDiagnostics,
            onOpenSystemSettings = onOpenSystemSettings,
            navSlots = navSlots,
            onNavSlots = onNavSlots,
            onOpenPage = openPage,
            locks = locks,
            credential = credential,
            showMergedNote = showMergedNote,
            excludedPrefixes = excludedPrefixes,
            unlockedKinds = unlockedKinds,
            onSetCredential = onSetCredential,
            onClearCredential = onClearCredential,
            onSetEnabled = onSetEnabled,
            onAcknowledgeMerged = onAcknowledgeMerged,
            onRequestUnlock = { unlockKind = it },
            onUnexclude = onUnexclude,
            onRequestBiometric = onRequestBiometric,
            onCancelBiometric = onCancelBiometric,
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        when (settingsRootBackMode(predictiveLayer)) {
            SettingsRootBackMode.PredictiveLayer -> {
                PredictiveBackDismissBox(
                    enabled = preview == null && !split.topIsCard,
                    onDismiss = onClose,
                    // Activity open: 4% and alpha 0.92. The system activity does this
                    // itself; this overlay has to draw it.
                    modifier = Modifier.activityAxisEnter(),
                    controller = homeDismiss,
                    // Toolbar back and a button press use the 4% pair. A finger
                    // seek switches to the centered surface inside the box.
                    style = BackDismissStyle.ActivityShift,
                    fadeButtonBack = false,
                ) {
                    CompositionLocalProvider(
                        LocalHierarchicalDismissController provides homeDismiss,
                    ) {
                        Layer()
                    }
                }
            }
            SettingsRootBackMode.SystemCommit -> {
                PredictiveBackCommit(
                    enabled = preview == null && !split.topIsCard,
                    onCommit = onClose,
                )
                // The real activity transition is the enter. A second fade would stack on it.
                Box(modifier = Modifier.fillMaxSize()) {
                    Layer()
                }
            }
        }
        val prompting = unlockKind
        if (prompting != null) {
            LockPromptScreen(
                kind = prompting,
                config = locks.lockOf(prompting),
                allowCancel = true,
                onCancel = { unlockKind = null },
                onUnlocked = {
                    onGrantLock(prompting)
                    unlockKind = null
                },
                onRequestBiometric = onRequestBiometric,
                onCancelBiometric = onCancelBiometric,
            )
        }
    }
}

@Composable
private fun SettingsHost(
    stack: List<SettingsPage>,
    restoreVisible: Boolean,
    onBack: () -> Unit,
    language: AppLanguage,
    dateFormat: DateFormatStyle,
    viewerPrefs: ViewerPrefs,
    message: String?,
    settingsUnavailable: Boolean,
    diagnosticsEnabled: Boolean,
    onExportAll: () -> Unit,
    onExportKind: (TransferKind) -> Unit,
    onImport: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onDateFormat: (DateFormatStyle) -> Unit,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onDiagnosticsEnabled: (Boolean) -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
    onOpenPage: (SettingsPage) -> Unit,
    locks: Map<LockKind, LockConfig>,
    credential: LockConfig,
    showMergedNote: Boolean,
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    onSetCredential: (LockConfig) -> Boolean,
    onClearCredential: () -> Unit,
    onSetEnabled: (LockKind, Boolean) -> Unit,
    onAcknowledgeMerged: () -> Unit,
    onRequestUnlock: (LockKind) -> Unit,
    onUnexclude: (String) -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
) {
    val split = splitSettingsStack(stack)
    val cardController = remember { HierarchicalDismissController() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val layoutSign = slideSignForLayout(1, rtl)
    var fromRightEdge by remember(split.top) { mutableStateOf(false) }
    var touchY by remember(split.top) { mutableFloatStateOf(Float.NaN) }
    var verticalLock by remember(split.top) { mutableFloatStateOf(Float.NaN) }
    val exitSign = activityMotionSign(layoutSign, fromRightEdge)
    var gestureSeek by remember(split.top) { mutableStateOf(false) }
    val gestureFade = remember(split.top) { Animatable(1f) }
    // SideEffect writes the size after this frame, so a push still sees the old depth.
    var previousSize by remember { mutableIntStateOf(0) }
    val openedForward = stack.size > previousSize
    SideEffect { previousSize = stack.size }
    val shift = remember(split.top) {
        Animatable(if (openedForward && split.topIsCard) 1f else 0f)
    }
    LaunchedEffect(split.top) {
        if (!split.topIsCard || shift.value <= 0f) return@LaunchedEffect
        // A back gesture's snapTo cancels this. The effect does not restart, so the
        // finger keeps the clock from here.
        shift.animateTo(
            0f,
            tween(durationMillis = ACTIVITY_ENTER_MS, easing = ActivityAxisEasing),
        )
    }
    val movables = rememberSettingsPageMovables(stack) { page, interactive ->
        SettingsPageSurface(
            page = page,
            onBack = if (interactive) onBack else ({}),
        ) { contentModifier ->
            when (page) {
                SettingsPage.Home -> SettingsHomePage(contentModifier, onOpenPage)
                SettingsPage.Appearance -> AppearanceSettingsPage(
                    language = language,
                    dateFormat = dateFormat,
                    onLanguage = onLanguage,
                    onDateFormat = onDateFormat,
                    onOpenColors = { onOpenPage(SettingsPage.ThemeColors) },
                    modifier = contentModifier,
                )
                SettingsPage.ThemeColors -> ThemeColorsPage(contentModifier)
                SettingsPage.Browse -> BrowseSettingsPage(contentModifier, navSlots, onNavSlots)
                SettingsPage.View -> ViewSettingsPage(contentModifier, viewerPrefs, onViewerPrefs)
                SettingsPage.Security -> SecuritySettingsContent(
                    modifier = contentModifier,
                    credential = credential,
                    locks = locks,
                    showMergedNote = showMergedNote,
                    excludedPrefixes = excludedPrefixes,
                    unlockedKinds = unlockedKinds,
                    settingsUnavailable = settingsUnavailable,
                    onSetCredential = onSetCredential,
                    onClearCredential = onClearCredential,
                    onSetEnabled = onSetEnabled,
                    onAcknowledgeMerged = onAcknowledgeMerged,
                    onRequestUnlock = onRequestUnlock,
                    onUnexclude = onUnexclude,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onRequestBiometric = onRequestBiometric,
                    onCancelBiometric = onCancelBiometric,
                )
                SettingsPage.Data -> DataSettingsPage(
                    contentModifier,
                    message,
                    diagnosticsEnabled,
                    onExportAll,
                    onExportKind,
                    onImport,
                    onDiagnosticsEnabled,
                    onClearThumbs,
                    onExportDiagnostics,
                )
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        // Every page under the top stays composed. Only the immediate parent
        // shifts with the activity-axis pair; deeper pages stay put behind it.
        val shiftParent = split.underlay
        stack.dropLast(1).forEach { page ->
            key(page) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(0f)
                        .then(
                            if (page == shiftParent) {
                                // Read the clock in draw. A composed Float only moves
                                // when the whole settings tree recomposes, which drops
                                // frames on this page.
                                Modifier.graphicsLayer {
                                    if (gestureSeek) return@graphicsLayer
                                    val p = shift.value
                                    translationX = activityUnderlayTranslationX(
                                        p,
                                        size.width,
                                        exitSign,
                                    )
                                    alpha = activityUnderlayAlpha(p)
                                }
                            } else {
                                Modifier
                            },
                        )
                        .clearAndSetSemantics { }
                        .blockSettingsUnderlayPointers(),
                ) {
                    movables.getValue(page)(false)
                }
            }
        }
        if (split.topIsCard) {
            PredictiveBackDismissBox(
                enabled = !restoreVisible,
                onDismiss = onBack,
                resetKey = split.top,
                controller = cardController,
                style = split.dismissStyle,
                layoutSign = layoutSign,
                onFromRightEdge = { fromRightEdge = it },
                onTouchY = { touchY = it },
                onVerticalLock = { verticalLock = it },
                sharedProgress = shift,
                sharedAlpha = gestureFade,
                onGestureSeek = { gestureSeek = it },
                // Open, toolbar back, and the finger seek share [shift]. This layer
                // draws them so the box does not apply the translation a second time.
                drawTransform = false,
                fadeButtonBack = false,
                modifier = Modifier
                    .zIndex(1f)
                    .graphicsLayer {
                        applyActivityShiftFrame(
                            progress = shift.value,
                            fade = gestureFade.value,
                            gestureSeek = gestureSeek,
                            fromRightEdge = fromRightEdge,
                            exitSign = exitSign,
                            touchY = touchY,
                            verticalLock = verticalLock,
                        )
                    },
            ) {
                CompositionLocalProvider(
                    LocalHierarchicalDismissController provides cardController,
                ) {
                    movables.getValue(split.top)(true)
                }
            }
        } else {
            movables.getValue(split.top)(true)
        }
    }
}

@Composable
private fun rememberSettingsPageMovables(
    pages: List<SettingsPage>,
    content: @Composable (SettingsPage, Boolean) -> Unit,
): Map<SettingsPage, @Composable (Boolean) -> Unit> {
    val latest = rememberUpdatedState(content)
    val movables = HashMap<SettingsPage, @Composable (Boolean) -> Unit>(pages.size)
    pages.distinct().forEach { page ->
        key(page) {
            movables[page] = remember(page) {
                movableContentOf { interactive: Boolean ->
                    latest.value(page, interactive)
                }
            }
        }
    }
    return movables
}

private fun Modifier.blockSettingsUnderlayPointers(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        }
    }
}

@Composable
private fun SettingsPageSurface(
    page: SettingsPage,
    onBack: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(
                title = settingsPageTitle(page),
                onBackClick = onBack,
            )
        },
    ) { padding ->
        content(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        )
    }
}

@Composable
private fun settingsPageTitle(page: SettingsPage): String = stringResource(
    when (page) {
        SettingsPage.Home -> R.string.settings_title
        SettingsPage.Appearance -> R.string.title_appearance_settings
        SettingsPage.ThemeColors -> R.string.title_theme_color_source
        SettingsPage.Browse -> R.string.title_browse_settings
        SettingsPage.View -> R.string.title_view_settings
        SettingsPage.Security -> R.string.title_security_settings
        SettingsPage.Data -> R.string.title_data_settings
    },
)

@Composable
private fun SettingsHomePage(
    modifier: Modifier = Modifier,
    onOpen: (SettingsPage) -> Unit,
) {
    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "settings-home-main") {
            AppSettingsCard {
                SettingsMenuItem(
                    title = stringResource(R.string.title_appearance_settings),
                    subtitle = stringResource(R.string.summary_appearance_settings),
                    icon = Icons.Filled.Palette,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Appearance) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_browse_settings),
                    subtitle = stringResource(R.string.summary_browse_settings),
                    icon = Icons.Filled.GridView,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Browse) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_view_settings),
                    subtitle = stringResource(R.string.summary_view_settings),
                    icon = Icons.Filled.Photo,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.View) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_security_settings),
                    subtitle = stringResource(R.string.summary_security_settings),
                    icon = Icons.Filled.Lock,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Security) },
                )
                SettingsMenuItem(
                    title = stringResource(R.string.title_data_settings),
                    subtitle = stringResource(R.string.summary_data_settings),
                    icon = Icons.Filled.Storage,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Data) },
                )
            }
        }
        item(key = "settings-spacer-home") {
            Spacer(modifier = Modifier.height(24.dp))
        }
        item(key = "settings-navigationbarsspacer-home") {
            NavigationBarsSpacer()
        }
    }
}

@Composable
private fun BrowseSettingsPage(
    modifier: Modifier,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
) {
    val scrollState = rememberLazyListState()
    val navOrder = navSlots + HomeNavSlot.entries.filter { it !in navSlots }
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "browse-slots") {
            AppSettingsCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    GalleryNavCapsuleRow(
                        slots = navSlots,
                        labels = navSlots.map { navSlotLabel(it) },
                        selected = navSlots.firstOrNull(),
                        onSelect = {},
                        interactive = false,
                    )
                }
                PreferenceGroupHeader(title = stringResource(R.string.nav_bar_section))
                Text(
                    text = stringResource(R.string.nav_bar_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                navOrder.forEach { slot ->
                    val checked = slot in navSlots
                    val slotIndex = navSlots.indexOf(slot)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { enabled ->
                                onNavSlots(toggleNavSlot(navSlots, slot, enabled))
                            },
                            enabled = if (checked) navSlots.size > 2 else navSlots.size < 4,
                        )
                        Text(
                            text = navSlotLabel(slot),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (checked) {
                            IconButton(
                                onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, -1)) },
                                enabled = slotIndex > 0,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowUpward,
                                    contentDescription = stringResource(R.string.nav_move_up),
                                )
                            }
                            IconButton(
                                onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, 1)) },
                                enabled = slotIndex < navSlots.lastIndex,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowDownward,
                                    contentDescription = stringResource(R.string.nav_move_down),
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "browse-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun ViewSettingsPage(
    modifier: Modifier,
    viewerPrefs: ViewerPrefs,
    onViewerPrefs: (ViewerPrefs) -> Unit,
) {
    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "view-gestures") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_viewer))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_zoom),
                    checked = viewerPrefs.allowZoom,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowZoom = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_double_tap),
                    checked = viewerPrefs.allowDoubleTap,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowDoubleTap = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_one_to_one),
                    checked = viewerPrefs.allowOneToOne,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowOneToOne = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_rotate),
                    checked = viewerPrefs.allowRotate,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowRotate = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_swipe_down),
                    checked = viewerPrefs.allowSwipeDownClose,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowSwipeDownClose = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_max_brightness),
                    checked = viewerPrefs.maxBrightness,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(maxBrightness = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_keep_screen_on),
                    checked = viewerPrefs.keepScreenOn,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(keepScreenOn = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_cutout),
                    checked = viewerPrefs.showInCutout,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(showInCutout = it)) },
                )
            }
        }
        item(key = "view-orientation") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_viewer_orientation))
                ViewerOrientationMode.entries.forEach { mode ->
                    SettingsRadioRow(
                        label = orientationLabel(mode),
                        selected = viewerPrefs.orientation == mode,
                        onClick = { onViewerPrefs(viewerPrefs.copy(orientation = mode)) },
                    )
                }
            }
        }
        item(key = "view-video") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_video))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_system_video),
                    checked = viewerPrefs.useSystemVideoPlayer,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(useSystemVideoPlayer = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_autostart),
                    checked = viewerPrefs.videoAutostart,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoAutostart = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_loop),
                    checked = viewerPrefs.videoLoop,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoLoop = it)) },
                )
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_muted),
                    checked = viewerPrefs.videoMuted,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoMuted = it)) },
                )
            }
        }
        item(key = "view-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun SettingsRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
        )
    }
}

@Composable
private fun orientationLabel(mode: ViewerOrientationMode): String = stringResource(
    when (mode) {
        ViewerOrientationMode.FollowSystem -> R.string.settings_viewer_orient_system
        ViewerOrientationMode.FollowDevice -> R.string.settings_viewer_orient_device
        ViewerOrientationMode.AspectRatio -> R.string.settings_viewer_orient_aspect
        ViewerOrientationMode.Portrait -> R.string.settings_viewer_orient_portrait
        ViewerOrientationMode.Landscape -> R.string.settings_viewer_orient_landscape
        ViewerOrientationMode.ReverseLandscape -> R.string.settings_viewer_orient_reverse_landscape
    },
)

@Composable
private fun DataSettingsPage(
    modifier: Modifier,
    message: String?,
    diagnosticsEnabled: Boolean,
    onExportAll: () -> Unit,
    onExportKind: (TransferKind) -> Unit,
    onImport: () -> Unit,
    onDiagnosticsEnabled: (Boolean) -> Unit,
    onClearThumbs: () -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    var showExportKinds by remember { mutableStateOf(false) }
    val scrollState = rememberLazyListState()
    if (showExportKinds) {
        ExportKindDialog(
            onPick = {
                showExportKinds = false
                onExportKind(it)
            },
            onDismiss = { showExportKinds = false },
        )
    }
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "data-backup") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_backup))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Button(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.settings_export_all))
                    }
                    FilledTonalButton(
                        onClick = { showExportKinds = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.settings_export_pick))
                    }
                    OutlinedButton(
                        onClick = onImport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.settings_import))
                    }
                    if (message != null) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                        )
                    }
                }
            }
        }
        item(key = "data-cache") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_cache))
                OutlinedButton(
                    onClick = onClearThumbs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = stringResource(R.string.settings_clear_thumbs))
                }
            }
        }
        item(key = "data-diagnostics") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_diagnostics))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_diagnostics_enabled),
                    checked = diagnosticsEnabled,
                    onCheckedChange = onDiagnosticsEnabled,
                )
                TextButton(
                    onClick = onExportDiagnostics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = stringResource(R.string.settings_export_diagnostics))
                }
            }
        }
        item(key = "data-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun ExportKindDialog(
    onPick: (TransferKind) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_export_kind_title)) },
        text = {
            Column {
                TransferKind.entries.forEach { kind ->
                    TextButton(
                        onClick = { onPick(kind) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = transferKindLabel(kind))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun transferKindLabel(kind: TransferKind): String = stringResource(
    when (kind) {
        TransferKind.FavoriteMedia -> R.string.settings_export_favorite_media
        TransferKind.FavoriteFolders -> R.string.settings_export_favorite_folders
        TransferKind.Appearance -> R.string.settings_export_appearance
        TransferKind.Browse -> R.string.settings_export_browse
        TransferKind.ContentSort -> R.string.settings_export_content_sort
        TransferKind.Viewer -> R.string.settings_export_viewer
        TransferKind.Diagnostics -> R.string.settings_export_diagnostics_pref
    },
)

@Composable
private fun RestorePreviewDialog(
    preview: TransferPreview,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_restore_title)) },
        text = {
            Column {
                Text(text = stringResource(R.string.settings_restore_body))
                preview.favoriteMediaCount?.let {
                    Text(text = stringResource(R.string.settings_count_file_favorites, it))
                }
                preview.favoriteFolderCount?.let {
                    Text(text = stringResource(R.string.settings_count_folder_favorites, it))
                }
                if (preview.includesAppearance) {
                    Text(text = stringResource(R.string.settings_count_appearance))
                }
                if (preview.includesBrowse) {
                    Text(text = stringResource(R.string.settings_count_browse))
                }
                preview.contentSortLocations?.let {
                    Text(text = stringResource(R.string.settings_count_content_sort, it))
                }
                if (preview.includesViewer) {
                    Text(text = stringResource(R.string.settings_count_viewer))
                }
                if (preview.includesDiagnostics) {
                    Text(text = stringResource(R.string.settings_count_diagnostics))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.settings_restore_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.album_cancel))
            }
        },
    )
}
