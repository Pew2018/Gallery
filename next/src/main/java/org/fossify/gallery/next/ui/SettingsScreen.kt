package org.fossify.gallery.next.ui

import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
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
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import org.fossify.gallery.next.R
import org.fossify.gallery.next.backup.TransferKind
import org.fossify.gallery.next.backup.TransferPickCategory
import org.fossify.gallery.next.backup.TransferPreview
import org.fossify.gallery.next.security.LockConfig
import org.fossify.gallery.next.security.LockKind
import org.fossify.gallery.next.security.lockOf
import org.fossify.gallery.next.browse.HomeNavSlot
import org.fossify.gallery.next.browse.moveNavSlot
import org.fossify.gallery.next.browse.toggleNavSlot
import org.fossify.gallery.next.ui.settings.AppearanceSettingsPage
import org.fossify.gallery.next.ui.settings.AppSettingsCard
import org.fossify.gallery.next.ui.settings.AppSettingsSection
import org.fossify.gallery.next.ui.settings.AppTopBar
import org.fossify.gallery.next.ui.settings.NavigationBarsSpacer
import org.fossify.gallery.next.ui.settings.PreferenceGroupHeader
import org.fossify.gallery.next.ui.settings.SettingsDivider
import org.fossify.gallery.next.ui.settings.SettingsListItem
import org.fossify.gallery.next.ui.settings.SettingsMenuItem
import org.fossify.gallery.next.ui.settings.SelectListDialog
import org.fossify.gallery.next.ui.settings.SettingsSwitchItem
import org.fossify.gallery.next.ui.settings.ThemeColorsPage
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.MediaBackgroundMode
import org.fossify.gallery.next.userdata.ViewerOrientationMode
import org.fossify.gallery.next.userdata.ViewerPrefs
import org.fossify.gallery.next.viewer.FrameExportLocation
import org.fossify.gallery.next.ui.FluentDialogListRow
import org.fossify.gallery.next.ui.FluentRadioRow
import org.fossify.gallery.next.ui.FluentTokens
import org.fossify.gallery.next.ui.LocalFluentRoles
import org.fossify.gallery.next.ui.settings.LocalThemeStyle
import org.fossify.gallery.next.ui.settings.ThemeStyle

enum class SettingsPage {
    Home,
    Appearance,
    ThemeColors,
    Browse,
    View,
    Security,
    Data,
}

/**
 * Activities to start, bottom to top, so system back walks back through them.
 * Theme colors sits on Appearance. Every other section sits on Home.
 * Opening security from an album lock still leaves Home underneath.
 */
internal fun settingsActivityStack(page: SettingsPage): List<SettingsPage> = when (page) {
    SettingsPage.Home -> listOf(SettingsPage.Home)
    SettingsPage.ThemeColors -> listOf(
        SettingsPage.Home,
        SettingsPage.Appearance,
        SettingsPage.ThemeColors,
    )
    SettingsPage.Appearance,
    SettingsPage.Browse,
    SettingsPage.View,
    SettingsPage.Security,
    SettingsPage.Data,
    -> listOf(SettingsPage.Home, page)
}

@Composable
fun SettingsScreen(
    language: AppLanguage,
    dateFormat: DateFormatStyle,
    mediaBackground: MediaBackgroundMode,
    showScanBar: Boolean,
    floatingBottomBar: Boolean,
    fluentFloatingBottomBar: Boolean,
    viewerPrefs: ViewerPrefs,
    preview: TransferPreview?,
    message: String?,
    cacheMessage: String?,
    settingsUnavailable: Boolean,
    diagnosticsEnabled: Boolean,
    videoThumbnailCacheLimitMb: Int,
    onExportAll: () -> Unit,
    onExportCategory: (TransferPickCategory) -> Unit,
    onImport: () -> Unit,
    onImportCategory: (TransferPickCategory) -> Unit,
    onConfirmRestore: (Set<TransferKind>) -> Unit,
    onCancelRestore: () -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onDateFormat: (DateFormatStyle) -> Unit,
    onMediaBackground: (MediaBackgroundMode) -> Unit,
    onShowScanBar: (Boolean) -> Unit,
    onFloatingBottomBar: (Boolean) -> Unit,
    onFluentFloatingBottomBar: (Boolean) -> Unit,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onPickFrameExportFolder: () -> Unit,
    onDiagnosticsEnabled: (Boolean) -> Unit,
    onClearThumbs: () -> Unit,
    onVideoThumbnailCacheLimitMb: (Int) -> Unit,
    onExportDiagnostics: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    navSlots: List<HomeNavSlot>,
    onNavSlots: (List<HomeNavSlot>) -> Unit,
    locks: Map<LockKind, LockConfig>,
    credential: LockConfig,
    showMergedNote: Boolean,
    hiddenFolders: List<String>,
    excludedPrefixes: List<String>,
    unlockedKinds: Set<LockKind>,
    onSetCredential: (LockConfig) -> Boolean,
    onClearCredential: () -> Unit,
    onSetEnabled: (LockKind, Boolean) -> Unit,
    onAcknowledgeMerged: () -> Unit,
    onGrantLock: (LockKind) -> Unit,
    onUnhide: (String) -> Unit,
    onUnexclude: (String) -> Unit,
    onRequestBiometric: BiometricRequest,
    onCancelBiometric: () -> Unit,
    page: SettingsPage,
    onOpenPage: (SettingsPage) -> Unit,
    onClose: () -> Unit,
) {
    var unlockKind by remember { mutableStateOf<LockKind?>(null) }
    BackHandler(enabled = preview != null || unlockKind != null) {
        when {
            unlockKind != null -> unlockKind = null
            preview != null -> onCancelRestore()
        }
    }
    if (preview != null) {
        RestorePreviewDialog(
            preview = preview,
            onConfirm = onConfirmRestore,
            onDismiss = onCancelRestore,
        )
    }
    Box(modifier = Modifier.fillMaxSize()) {
        SettingsPageSurface(page = page, onBack = onClose) { contentModifier ->
            when (page) {
                SettingsPage.Home -> SettingsHomePage(contentModifier, onOpenPage)
                SettingsPage.Appearance -> AppearanceSettingsPage(
                    language = language,
                    dateFormat = dateFormat,
                    mediaBackground = mediaBackground,
                    showScanBar = showScanBar,
                    floatingBottomBar = floatingBottomBar,
                    fluentFloatingBottomBar = fluentFloatingBottomBar,
                    onLanguage = onLanguage,
                    onDateFormat = onDateFormat,
                    onMediaBackground = onMediaBackground,
                    onShowScanBar = onShowScanBar,
                    onFloatingBottomBar = onFloatingBottomBar,
                    onFluentFloatingBottomBar = onFluentFloatingBottomBar,
                    onOpenColors = { onOpenPage(SettingsPage.ThemeColors) },
                    modifier = contentModifier,
                )
                SettingsPage.ThemeColors -> ThemeColorsPage(contentModifier)
                SettingsPage.Browse -> BrowseSettingsPage(contentModifier, navSlots, onNavSlots)
                SettingsPage.View -> ViewSettingsPage(
                    contentModifier,
                    viewerPrefs,
                    onViewerPrefs,
                    onPickFrameExportFolder,
                )
                SettingsPage.Security -> SecuritySettingsContent(
                    modifier = contentModifier,
                    credential = credential,
                    locks = locks,
                    showMergedNote = showMergedNote,
                    hiddenFolders = hiddenFolders,
                    excludedPrefixes = excludedPrefixes,
                    unlockedKinds = unlockedKinds,
                    settingsUnavailable = settingsUnavailable,
                    onSetCredential = onSetCredential,
                    onClearCredential = onClearCredential,
                    onSetEnabled = onSetEnabled,
                    onAcknowledgeMerged = onAcknowledgeMerged,
                    onRequestUnlock = { unlockKind = it },
                    onUnhide = onUnhide,
                    onUnexclude = onUnexclude,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onRequestBiometric = onRequestBiometric,
                    onCancelBiometric = onCancelBiometric,
                )
                SettingsPage.Data -> DataSettingsPage(
                    contentModifier,
                    message,
                    cacheMessage,
                    diagnosticsEnabled,
                    onExportAll,
                    onExportCategory,
                    onImport,
                    onImportCategory,
                    onDiagnosticsEnabled,
                    onClearThumbs,
                    videoThumbnailCacheLimitMb,
                    onVideoThumbnailCacheLimitMb,
                    onExportDiagnostics,
                )
            }
        }
        val prompting = unlockKind
        if (prompting != null) {
            UnlockDialog(
                kind = prompting,
                config = locks.lockOf(prompting),
                danger = false,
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
private fun SettingsPageSurface(
    page: SettingsPage,
    onBack: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val fluentPage = if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        LocalFluentRoles.current.settingsPage
    } else {
        MaterialTheme.colorScheme.background
    }
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(fluentPage),
        containerColor = fluentPage,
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
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    LazyColumn(modifier = modifier, state = scrollState) {
        if (material2) {
            // TiebaLite PrefsScreen starts the flat list with a 12dp top spacer.
            item(key = "settings-home-top-spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
        if (fluent) {
            // Fluent home: no section header; one raised card per category with a Body1Strong
            // title, Caption1 summary, neutral trailing chevron and steady hairlines.
            item(key = "settings-home-main") {
                AppSettingsCard(modifier = Modifier.padding(top = 4.dp)) {
                    SettingsMenuItem(
                        title = stringResource(R.string.title_appearance_settings),
                        subtitle = stringResource(R.string.summary_appearance_settings),
                        icon = Icons.Filled.Palette,
                        iconWell = true,
                        showChevron = true,
                        emphasized = true,
                        onClick = { onOpen(SettingsPage.Appearance) },
                    )
                    SettingsDivider()
                    SettingsMenuItem(
                        title = stringResource(R.string.title_browse_settings),
                        subtitle = stringResource(R.string.summary_browse_settings),
                        icon = Icons.Filled.GridView,
                        iconWell = true,
                        showChevron = true,
                        emphasized = true,
                        onClick = { onOpen(SettingsPage.Browse) },
                    )
                    SettingsDivider()
                    SettingsMenuItem(
                        title = stringResource(R.string.title_view_settings),
                        subtitle = stringResource(R.string.summary_view_settings),
                        icon = Icons.Filled.Photo,
                        iconWell = true,
                        showChevron = true,
                        emphasized = true,
                        onClick = { onOpen(SettingsPage.View) },
                    )
                    SettingsDivider()
                    SettingsMenuItem(
                        title = stringResource(R.string.title_security_settings),
                        subtitle = stringResource(R.string.summary_security_settings),
                        icon = Icons.Filled.Lock,
                        iconWell = true,
                        showChevron = true,
                        emphasized = true,
                        onClick = { onOpen(SettingsPage.Security) },
                    )
                    SettingsDivider()
                    SettingsMenuItem(
                        title = stringResource(R.string.title_data_settings),
                        subtitle = stringResource(R.string.summary_data_settings),
                        icon = Icons.Filled.Storage,
                        iconWell = true,
                        showChevron = true,
                        emphasized = true,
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
            return@LazyColumn
        }
        item(key = "settings-home-main") {
            AppSettingsCard {
                SettingsMenuItem(
                    title = stringResource(R.string.title_appearance_settings),
                    subtitle = stringResource(R.string.summary_appearance_settings),
                    icon = Icons.Filled.Palette,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Appearance) },
                )
                SettingsDivider(startInset = 64.dp)
                SettingsMenuItem(
                    title = stringResource(R.string.title_browse_settings),
                    subtitle = stringResource(R.string.summary_browse_settings),
                    icon = Icons.Filled.GridView,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Browse) },
                )
                SettingsDivider(startInset = 64.dp)
                SettingsMenuItem(
                    title = stringResource(R.string.title_view_settings),
                    subtitle = stringResource(R.string.summary_view_settings),
                    icon = Icons.Filled.Photo,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.View) },
                )
                SettingsDivider(startInset = 64.dp)
                SettingsMenuItem(
                    title = stringResource(R.string.title_security_settings),
                    subtitle = stringResource(R.string.summary_security_settings),
                    icon = Icons.Filled.Lock,
                    iconWell = true,
                    onClick = { onOpen(SettingsPage.Security) },
                )
                SettingsDivider(startInset = 64.dp)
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
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    LazyColumn(modifier = modifier, state = scrollState) {
        if (fluent) {
            // Fluent: two Windows-style sections — a live bottom-bar preview, then the four
            // slots as 56dp checkbox rows with trailing reorder arrows (checkbox on the right
            // so the reorder glyphs sit on the 16dp keyline beside it).
            item(key = "browse-slots") {
                AppSettingsSection(title = stringResource(R.string.nav_bar_section)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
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
                    SettingsDivider()
                    Text(
                        text = stringResource(R.string.nav_bar_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalFluentRoles.current.textSecondary,
                        modifier = Modifier.padding(
                            horizontal = 16.dp,
                            vertical = FluentTokens.SettingsRowPaddingVertical,
                        ),
                    )
                }
            }
            item(key = "browse-fluent-order") {
                AppSettingsSection(title = stringResource(R.string.settings_title)) {
                    navOrder.forEachIndexed { index, slot ->
                        if (index > 0) SettingsDivider()
                        val checked = slot in navSlots
                        val slotIndex = navSlots.indexOf(slot)
                        val checkboxEnabled = if (checked) navSlots.size > 2 else navSlots.size < 4
                        val roles = LocalFluentRoles.current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = FluentTokens.SettingsRowMinHeight)
                                .toggleable(
                                    value = checked,
                                    enabled = checkboxEnabled,
                                    role = Role.Checkbox,
                                    onValueChange = { enabled ->
                                        onNavSlots(toggleNavSlot(navSlots, slot, enabled))
                                    },
                                )
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = navSlotLabel(slot),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (checkboxEnabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    roles.textDisabled
                                },
                            )
                            if (checked) {
                                AppIconButton(
                                    onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, -1)) },
                                    enabled = slotIndex > 0,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = stringResource(R.string.nav_move_up),
                                        tint = if (slotIndex > 0) roles.textSecondary else roles.textDisabled,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                AppIconButton(
                                    onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, 1)) },
                                    enabled = slotIndex < navSlots.lastIndex,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDownward,
                                        contentDescription = stringResource(R.string.nav_move_down),
                                        tint = if (slotIndex < navSlots.lastIndex) {
                                            roles.textSecondary
                                        } else {
                                            roles.textDisabled
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            AppCheckbox(
                                checked = checked,
                                onCheckedChange = null,
                                enabled = checkboxEnabled,
                            )
                        }
                    }
                }
            }
            item(key = "browse-spacer") {
                Spacer(modifier = Modifier.height(24.dp))
                NavigationBarsSpacer()
            }
            return@LazyColumn
        }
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
                    if (slot != navOrder.first()) SettingsDivider()
                    val checkboxEnabled = if (checked) navSlots.size > 2 else navSlots.size < 4
                    if (material2) {
                        // TiebaLite CheckBoxPref: title at the 16dp keyline, checkbox trailing.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = navSlotLabel(slot),
                                modifier = Modifier.weight(1f),
                                style = M2MaterialTheme.typography.subtitle1,
                                color = if (checkboxEnabled) {
                                    M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
                                } else {
                                    M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
                                },
                            )
                            if (checked) {
                                AppIconButton(
                                    onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, -1)) },
                                    enabled = slotIndex > 0,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = stringResource(R.string.nav_move_up),
                                    )
                                }
                                AppIconButton(
                                    onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, 1)) },
                                    enabled = slotIndex < navSlots.lastIndex,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDownward,
                                        contentDescription = stringResource(R.string.nav_move_down),
                                    )
                                }
                            }
                            AppCheckbox(
                                checked = checked,
                                onCheckedChange = { enabled ->
                                    onNavSlots(toggleNavSlot(navSlots, slot, enabled))
                                },
                                enabled = checkboxEnabled,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppCheckbox(
                                checked = checked,
                                onCheckedChange = { enabled ->
                                    onNavSlots(toggleNavSlot(navSlots, slot, enabled))
                                },
                                enabled = checkboxEnabled,
                            )
                            Text(
                                text = navSlotLabel(slot),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            if (checked) {
                                AppIconButton(
                                    onClick = { onNavSlots(moveNavSlot(navSlots, slotIndex, -1)) },
                                    enabled = slotIndex > 0,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = stringResource(R.string.nav_move_up),
                                    )
                                }
                                AppIconButton(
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
        }
        item(key = "browse-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun ViewSettingsPage(
    modifier: Modifier,
    viewerPrefs: ViewerPrefs,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onPickFrameExportFolder: () -> Unit,
) {
    val scrollState = rememberLazyListState()
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent: Windows 11 settings rhythm — section titles outside the cards on the Canvas
        // backdrop, steady hairlines, and the frame-export destination as one navigation row
        // (choosing the chosen-folder mode opens the folder picker from the dialog).
        LazyColumn(modifier = modifier, state = scrollState) {
            item(key = "view-gestures") {
                AppSettingsSection(title = stringResource(R.string.settings_section_viewer)) {
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_zoom),
                        checked = viewerPrefs.allowZoom,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowZoom = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_double_tap),
                        checked = viewerPrefs.allowDoubleTap,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowDoubleTap = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_one_to_one),
                        checked = viewerPrefs.allowOneToOne,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowOneToOne = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_rotate),
                        checked = viewerPrefs.allowRotate,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowRotate = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_swipe_down),
                        checked = viewerPrefs.allowSwipeDownClose,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowSwipeDownClose = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_max_brightness),
                        checked = viewerPrefs.maxBrightness,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(maxBrightness = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_keep_screen_on),
                        checked = viewerPrefs.keepScreenOn,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(keepScreenOn = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_cutout),
                        checked = viewerPrefs.showInCutout,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(showInCutout = it)) },
                    )
                }
            }
            item(key = "view-orientation") {
                AppSettingsSection(title = stringResource(R.string.settings_viewer_orientation)) {
                    OrientationPicker(
                        mode = viewerPrefs.orientation,
                        onMode = { onViewerPrefs(viewerPrefs.copy(orientation = it)) },
                    )
                }
            }
            item(key = "view-video") {
                AppSettingsSection(title = stringResource(R.string.settings_section_video)) {
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_system_video),
                        checked = viewerPrefs.useSystemVideoPlayer,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(useSystemVideoPlayer = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_video_autostart),
                        checked = viewerPrefs.videoAutostart,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoAutostart = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_video_loop),
                        checked = viewerPrefs.videoLoop,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoLoop = it)) },
                    )
                    SettingsDivider()
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_viewer_video_muted),
                        checked = viewerPrefs.videoMuted,
                        onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoMuted = it)) },
                    )
                    SettingsDivider()
                    FrameExportLocationRow(
                        prefs = viewerPrefs,
                        onViewerPrefs = onViewerPrefs,
                        onPickFolder = onPickFrameExportFolder,
                    )
                }
            }
            item(key = "view-spacer") {
                Spacer(modifier = Modifier.height(24.dp))
                NavigationBarsSpacer()
            }
        }
        return
    }
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "view-gestures") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_viewer))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_zoom),
                    checked = viewerPrefs.allowZoom,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowZoom = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_double_tap),
                    checked = viewerPrefs.allowDoubleTap,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowDoubleTap = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_one_to_one),
                    checked = viewerPrefs.allowOneToOne,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowOneToOne = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_rotate),
                    checked = viewerPrefs.allowRotate,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowRotate = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_swipe_down),
                    checked = viewerPrefs.allowSwipeDownClose,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(allowSwipeDownClose = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_max_brightness),
                    checked = viewerPrefs.maxBrightness,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(maxBrightness = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_keep_screen_on),
                    checked = viewerPrefs.keepScreenOn,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(keepScreenOn = it)) },
                )
                SettingsDivider()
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
                OrientationPicker(
                    mode = viewerPrefs.orientation,
                    onMode = { onViewerPrefs(viewerPrefs.copy(orientation = it)) },
                )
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
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_autostart),
                    checked = viewerPrefs.videoAutostart,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoAutostart = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_loop),
                    checked = viewerPrefs.videoLoop,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoLoop = it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_viewer_video_muted),
                    checked = viewerPrefs.videoMuted,
                    onCheckedChange = { onViewerPrefs(viewerPrefs.copy(videoMuted = it)) },
                )
                SettingsDivider()
                FrameExportLocationRow(
                    prefs = viewerPrefs,
                    onViewerPrefs = onViewerPrefs,
                    onPickFolder = onPickFrameExportFolder,
                )
            }
        }
        item(key = "view-spacer") { NavigationBarsSpacer() }
    }
}

@Composable
private fun FrameExportLocationRow(
    prefs: ViewerPrefs,
    onViewerPrefs: (ViewerPrefs) -> Unit,
    onPickFolder: () -> Unit,
) {
    var dialogOpen by remember { mutableStateOf(false) }
    val currentLabel = stringResource(R.string.settings_frame_export_current)
    val chosenLabel = stringResource(R.string.settings_frame_export_chosen)
    val summary = when {
        !prefs.frameExportConfigured -> stringResource(R.string.settings_frame_export_unset)
        prefs.frameExportLocation == FrameExportLocation.ChosenFolder ->
            prefs.frameExportFolder.ifBlank { stringResource(R.string.settings_frame_export_unset) }
        else -> currentLabel
    }
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    if (fluent) {
        // Fluent: destination is a single navigation row with a trailing chevron. Choosing the
        // chosen-folder mode always opens the folder picker, so a separate 68dp pick row only
        // repeats the path — the dialog's "chosen folder" option calls onPickFolder directly.
        SettingsMenuItem(
            title = stringResource(R.string.settings_frame_export_location),
            subtitle = summary,
            showChevron = true,
            onClick = { dialogOpen = true },
        )
    } else {
    SettingsMenuItem(
        title = stringResource(R.string.settings_frame_export_location),
        subtitle = summary,
        onClick = { dialogOpen = true },
    )
    val folderChosen = prefs.frameExportLocation == FrameExportLocation.ChosenFolder &&
        prefs.frameExportFolder.isNotBlank()
    if (folderChosen) {
        SettingsMenuItem(
            title = stringResource(R.string.settings_frame_export_pick),
            subtitle = prefs.frameExportFolder,
            onClick = onPickFolder,
        )
    }
    }
    if (dialogOpen) {
        val options = listOf(FrameExportLocation.CurrentFolder, FrameExportLocation.ChosenFolder)
        SelectListDialog(
            title = stringResource(R.string.settings_frame_export_location),
            options = options,
            optionText = { location ->
                if (location == FrameExportLocation.CurrentFolder) currentLabel else chosenLabel
            },
            selectedOption = if (prefs.frameExportConfigured) prefs.frameExportLocation else null,
            showRadio = true,
            onSelected = { location ->
                dialogOpen = false
                when (location) {
                    FrameExportLocation.CurrentFolder -> onViewerPrefs(
                        prefs.copy(
                            frameExportConfigured = true,
                            frameExportLocation = FrameExportLocation.CurrentFolder,
                        ),
                    )
                    FrameExportLocation.ChosenFolder -> onPickFolder()
                }
            },
            onDismiss = { dialogOpen = false },
        )
    }
}

@Composable
private fun OrientationPicker(
    mode: ViewerOrientationMode,
    onMode: (ViewerOrientationMode) -> Unit,
) {
    val fixedModes = listOf(
        ViewerOrientationMode.Portrait,
        ViewerOrientationMode.Landscape,
        ViewerOrientationMode.ReverseLandscape,
    )
    val fixedSelected = mode in fixedModes
    val primaryOptions = listOf(
        ViewerOrientationMode.FollowSystem to stringResource(R.string.settings_viewer_orient_system),
        ViewerOrientationMode.FollowDevice to stringResource(R.string.settings_viewer_orient_device),
        ViewerOrientationMode.AspectRatio to stringResource(R.string.settings_viewer_orient_aspect),
    )
    val fixedLabel = stringResource(R.string.settings_viewer_orient_fixed)
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // MD2 single-choice list: 48dp radio rows with primary radios, no filled toggle blocks.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .selectableGroup(),
        ) {
            primaryOptions.forEach { (option, label) ->
                M2RadioRow(
                    label = label,
                    selected = mode == option,
                    onClick = { onMode(option) },
                )
            }
            M2RadioRow(
                label = fixedLabel,
                selected = fixedSelected,
                onClick = {
                    onMode(if (fixedSelected) mode else ViewerOrientationMode.Portrait)
                },
            )
            if (fixedSelected) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    fixedModes.forEach { option ->
                        M2RadioRow(
                            label = orientationLabel(option),
                            selected = mode == option,
                            onClick = { onMode(option) },
                        )
                    }
                }
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent: the same single-choice model as the M2 list (three views, then fixed
        // orientation with nested sub-choices) rendered as 56dp radio rows inside the card.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            primaryOptions.forEach { (option, label) ->
                FluentRadioRow(
                    label = label,
                    selected = mode == option,
                    onClick = { onMode(option) },
                )
                SettingsDivider()
            }
            FluentRadioRow(
                label = fixedLabel,
                selected = fixedSelected,
                onClick = {
                    onMode(if (fixedSelected) mode else ViewerOrientationMode.Portrait)
                },
            )
            if (fixedSelected) {
                SettingsDivider()
                fixedModes.forEachIndexed { index, option ->
                    if (index > 0) SettingsDivider()
                    FluentRadioRow(
                        label = orientationLabel(option),
                        selected = mode == option,
                        onClick = { onMode(option) },
                        indent = 24.dp,
                    )
                }
            }
        }
        return
    }
    // The selected state carries a check mark, so it does not rest on colour alone (D052).
    @Composable
    fun OptionLabel(label: String, checked: Boolean) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(appConnectedButtonSpacing()),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(appConnectedButtonSpacing()),
        ) {
            primaryOptions.take(2).forEachIndexed { index, (option, label) ->
                val checked = mode == option
                AppToggleButton(
                    checked = checked,
                    onCheckedChange = { if (it) onMode(option) },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { role = Role.RadioButton },
                    position = if (index == 0) {
                        ConnectedButtonPosition.Leading
                    } else {
                        ConnectedButtonPosition.Trailing
                    },
                ) {
                    OptionLabel(label = label, checked = checked)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(appConnectedButtonSpacing()),
        ) {
            val aspect = primaryOptions[2]
            AppToggleButton(
                checked = mode == aspect.first,
                onCheckedChange = { if (it) onMode(aspect.first) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                position = ConnectedButtonPosition.Leading,
            ) {
                OptionLabel(label = aspect.second, checked = mode == aspect.first)
            }
            AppToggleButton(
                checked = fixedSelected,
                onCheckedChange = {
                    if (it) {
                        onMode(
                            if (fixedSelected) mode else ViewerOrientationMode.Portrait,
                        )
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                position = ConnectedButtonPosition.Trailing,
            ) {
                OptionLabel(label = fixedLabel, checked = fixedSelected)
            }
        }
        if (fixedSelected) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                fixedModes.forEach { option ->
                    SettingsRadioRow(
                        label = orientationLabel(option),
                        selected = mode == option,
                        onClick = { onMode(option) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val rowShape = MaterialTheme.shapes.large
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(rowShape)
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
        AppRadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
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

/** Preset budgets; a stored non-preset value from a backup is added to the list. */
private val VIDEO_THUMBNAIL_CACHE_LIMIT_CHOICES = listOf(50, 100, 200, 300, 500, 1024, 2048, 3072)

private fun thumbnailCacheLimitLabel(mb: Int): String =
    if (mb >= 1024 && mb % 1024 == 0) "${mb / 1024} GB" else "$mb MB"

@Composable
private fun DataSettingsPage(
    modifier: Modifier,
    message: String?,
    cacheMessage: String?,
    diagnosticsEnabled: Boolean,
    onExportAll: () -> Unit,
    onExportCategory: (TransferPickCategory) -> Unit,
    onImport: () -> Unit,
    onImportCategory: (TransferPickCategory) -> Unit,
    onDiagnosticsEnabled: (Boolean) -> Unit,
    onClearThumbs: () -> Unit,
    videoThumbnailCacheLimitMb: Int,
    onVideoThumbnailCacheLimitMb: (Int) -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    var showExportKinds by remember { mutableStateOf(false) }
    var showImportKinds by remember { mutableStateOf(false) }
    val scrollState = rememberLazyListState()
    if (showExportKinds) {
        TransferCategoryDialog(
            title = stringResource(R.string.settings_export_kind_title),
            onPick = {
                showExportKinds = false
                onExportCategory(it)
            },
            onDismiss = { showExportKinds = false },
        )
    }
    if (showImportKinds) {
        TransferCategoryDialog(
            title = stringResource(R.string.settings_import_kind_title),
            onPick = {
                showImportKinds = false
                onImportCategory(it)
            },
            onDismiss = { showImportKinds = false },
        )
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent data page: each group is a section on the Canvas backdrop. Backup gives the
        // brand Filled button to the one primary action (export everything) and keeps the
        // export/import pickers as identical Standard buttons; the cache clear and the
        // diagnostics export are navigation/action rows instead of full-width buttons.
        LazyColumn(modifier = modifier, state = scrollState) {
            item(key = "data-backup") {
                AppSettingsSection(title = stringResource(R.string.settings_section_backup)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppButton(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) {
                            Text(text = stringResource(R.string.settings_export_all))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppOutlinedButton(
                                onClick = { showExportKinds = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_export_pick),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            AppOutlinedButton(
                                onClick = { showImportKinds = true },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_import_pick),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        AppOutlinedButton(
                            onClick = onImport,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(text = stringResource(R.string.settings_import))
                        }
                        if (message != null) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalFluentRoles.current.textSecondary,
                            )
                        }
                    }
                }
            }
            item(key = "data-cache") {
                AppSettingsSection(title = stringResource(R.string.settings_section_cache)) {
                    val limitMb = clampVideoThumbnailCacheLimitMb(videoThumbnailCacheLimitMb)
                    val choices = remember(limitMb) {
                        (VIDEO_THUMBNAIL_CACHE_LIMIT_CHOICES + limitMb).distinct().sorted()
                    }
                    SettingsListItem(
                        title = stringResource(R.string.settings_video_thumb_cache_limit),
                        entries = choices.map { thumbnailCacheLimitLabel(it) },
                        values = choices.map { it.toString() },
                        selectedValue = limitMb.toString(),
                        onSelected = { value ->
                            value.toIntOrNull()?.let(onVideoThumbnailCacheLimitMb)
                        },
                        summary = stringResource(
                            R.string.settings_video_thumb_cache_limit_desc,
                            thumbnailCacheLimitLabel(limitMb),
                        ),
                        showNavigationChevron = true,
                    )
                    SettingsDivider()
                    SettingsMenuItem(
                        title = stringResource(R.string.settings_clear_thumbs),
                        danger = true,
                        onClick = onClearThumbs,
                    )
                    if (cacheMessage != null) {
                        SettingsDivider()
                        Text(
                            text = cacheMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = LocalFluentRoles.current.textSecondary,
                            modifier = Modifier.padding(
                                horizontal = 16.dp,
                                vertical = FluentTokens.SettingsRowPaddingVertical,
                            ),
                        )
                    }
                }
            }
            item(key = "data-diagnostics") {
                AppSettingsSection(title = stringResource(R.string.settings_section_diagnostics)) {
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_diagnostics_enabled),
                        checked = diagnosticsEnabled,
                        onCheckedChange = onDiagnosticsEnabled,
                    )
                    SettingsDivider()
                    SettingsMenuItem(
                        title = stringResource(R.string.settings_export_diagnostics),
                        showChevron = true,
                        onClick = onExportDiagnostics,
                    )
                }
            }
            item(key = "data-spacer") {
                Spacer(modifier = Modifier.height(24.dp))
                NavigationBarsSpacer()
            }
        }
        return
    }
    LazyColumn(modifier = modifier, state = scrollState) {
        item(key = "data-backup") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.settings_section_backup))
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    AppButton(onClick = onExportAll, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(R.string.settings_export_all))
                    }
                    AppFilledTonalButton(
                        onClick = { showExportKinds = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.settings_export_pick))
                    }
                    AppFilledTonalButton(
                        onClick = { showImportKinds = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    ) {
                        Text(text = stringResource(R.string.settings_import_pick))
                    }
                    AppOutlinedButton(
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
                val limitMb = clampVideoThumbnailCacheLimitMb(videoThumbnailCacheLimitMb)
                val choices = remember(limitMb) {
                    (VIDEO_THUMBNAIL_CACHE_LIMIT_CHOICES + limitMb).distinct().sorted()
                }
                SettingsListItem(
                    title = stringResource(R.string.settings_video_thumb_cache_limit),
                    entries = choices.map { thumbnailCacheLimitLabel(it) },
                    values = choices.map { it.toString() },
                    selectedValue = limitMb.toString(),
                    onSelected = { value ->
                        value.toIntOrNull()?.let(onVideoThumbnailCacheLimitMb)
                    },
                    summary = stringResource(
                        R.string.settings_video_thumb_cache_limit_desc,
                        thumbnailCacheLimitLabel(limitMb),
                    ),
                    showNavigationChevron = true,
                )
                SettingsDivider()
                AppOutlinedButton(
                    onClick = onClearThumbs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = stringResource(R.string.settings_clear_thumbs))
                }
                if (cacheMessage != null) {
                    Text(
                        text = cacheMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    )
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
                SettingsDivider()
                AppTextButton(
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
private fun TransferCategoryDialog(
    title: String,
    onPick: (TransferPickCategory) -> Unit,
    onDismiss: () -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent action list: one 52dp chevron row per category instead of five centred
        // text buttons stacked in the dialog body.
        AppAlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(text = title) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TransferPickCategory.entries.forEach { category ->
                        FluentDialogListRow(
                            label = transferCategoryLabel(category),
                            showChevron = true,
                            onClick = { onPick(category) },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                AppDialogButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
        return
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column {
                TransferPickCategory.entries.forEach { category ->
                    AppDialogButton(
                        onClick = { onPick(category) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = transferCategoryLabel(category))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AppDialogButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun transferCategoryLabel(category: TransferPickCategory): String = stringResource(
    when (category) {
        TransferPickCategory.FavoriteMedia -> R.string.settings_export_favorite_media
        TransferPickCategory.FavoriteFolders -> R.string.settings_export_favorite_folders
        TransferPickCategory.FolderState -> R.string.settings_transfer_folder_state
        TransferPickCategory.PhotoConfigs -> R.string.settings_transfer_photo_configs
        TransferPickCategory.Settings -> R.string.settings_export_settings
    },
)

@Composable
private fun RestorePreviewDialog(
    preview: TransferPreview,
    onConfirm: (Set<TransferKind>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(preview) { mutableStateOf(preview.kinds) }
    val rows = TransferKind.entries.filter { it in preview.kinds || it in preview.unreadable }
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.settings_restore_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(text = stringResource(R.string.settings_restore_body))
                if (fluent) Spacer(modifier = Modifier.height(8.dp))
                rows.forEachIndexed { index, kind ->
                    val readable = kind !in preview.unreadable
                    val checked = kind in selected && readable
                    val toggle = {
                        selected = if (kind in selected) selected - kind else selected + kind
                    }
                    if (material2) {
                        // TiebaLite CheckBoxPref: two-line summary row with trailing checkbox.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(enabled = readable, role = Role.Checkbox) { toggle() },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = transferKindLabel(kind),
                                    style = M2MaterialTheme.typography.subtitle1,
                                    color = if (readable) {
                                        M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisHigh)
                                    } else {
                                        M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
                                    },
                                )
                                Text(
                                    text = transferKindSummary(kind, preview),
                                    style = M2MaterialTheme.typography.body2,
                                    color = if (readable) {
                                        M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
                                    } else {
                                        M2MaterialTheme.colors.onSurface.copy(alpha = M2Tokens.EmphasisDisabled)
                                    },
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            AppCheckbox(
                                checked = kind in selected && readable,
                                onCheckedChange = null,
                                enabled = readable,
                            )
                        }
                    } else if (fluent) {
                        // Fluent checklist row: Body1 label over Caption1 summary on the left,
                        // 40dp checkbox slot on the right, 12dp vertical air and steady dividers.
                        val roles = LocalFluentRoles.current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = FluentTokens.SettingsRowDualMinHeight)
                                .toggleable(
                                    value = checked,
                                    enabled = readable,
                                    role = Role.Checkbox,
                                    onValueChange = { toggle() },
                                )
                                .padding(vertical = FluentTokens.SettingsRowPaddingVertical),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = transferKindLabel(kind),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (readable) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        roles.textDisabled
                                    },
                                )
                                Text(
                                    text = transferKindSummary(kind, preview),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (readable) {
                                        roles.textSecondary
                                    } else {
                                        roles.textDisabled
                                    },
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            AppCheckbox(
                                checked = checked,
                                onCheckedChange = null,
                                enabled = readable,
                            )
                        }
                        if (index < rows.lastIndex) SettingsDivider(startInset = 0.dp)
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .clickable(enabled = readable, role = Role.Checkbox) { toggle() },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppCheckbox(
                                checked = kind in selected && readable,
                                onCheckedChange = null,
                                enabled = readable,
                            )
                            Column(modifier = Modifier.padding(start = 8.dp)) {
                                Text(text = transferKindLabel(kind))
                                Text(
                                    text = transferKindSummary(kind, preview),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppDialogButton(
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty(),
            ) {
                Text(text = stringResource(R.string.settings_restore_confirm))
            }
        },
        dismissButton = {
            AppDialogButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.album_cancel))
            }
        },
    )
}

@Composable
private fun transferKindLabel(kind: TransferKind): String = stringResource(
    when (kind) {
        TransferKind.FavoriteMedia -> R.string.settings_export_favorite_media
        TransferKind.FavoriteFolders -> R.string.settings_export_favorite_folders
        TransferKind.Appearance -> R.string.settings_transfer_appearance
        TransferKind.Browse -> R.string.settings_transfer_album_home
        TransferKind.ContentSort -> R.string.settings_transfer_content_view
        TransferKind.Viewer -> R.string.settings_transfer_viewer
        TransferKind.Diagnostics -> R.string.settings_transfer_diagnostics
        TransferKind.FavoriteFolderView -> R.string.settings_transfer_favorite_folder_view
        TransferKind.FolderState -> R.string.settings_transfer_folder_state
        TransferKind.PhotoConfigs -> R.string.settings_transfer_photo_configs
    },
)

@Composable
private fun transferKindSummary(kind: TransferKind, preview: TransferPreview): String {
    if (kind in preview.unreadable) return stringResource(R.string.settings_restore_unreadable)
    return when (kind) {
        TransferKind.FavoriteMedia ->
            stringResource(R.string.settings_summary_files, preview.favoriteMediaCount ?: 0)
        TransferKind.FavoriteFolders ->
            stringResource(R.string.settings_summary_folders, preview.favoriteFolderCount ?: 0)
        TransferKind.Appearance -> stringResource(R.string.settings_summary_appearance)
        TransferKind.Browse -> stringResource(R.string.settings_summary_album_home)
        TransferKind.ContentSort ->
            stringResource(R.string.settings_summary_content_view, preview.contentSortLocations ?: 0)
        TransferKind.Viewer -> stringResource(R.string.settings_summary_viewer)
        TransferKind.Diagnostics -> stringResource(
            if (preview.diagnosticsEnabled == true) {
                R.string.settings_summary_diagnostics_on
            } else {
                R.string.settings_summary_diagnostics_off
            },
        )
        TransferKind.FavoriteFolderView -> stringResource(R.string.settings_summary_favorite_folder_view)
        TransferKind.FolderState -> stringResource(
            R.string.settings_summary_folder_state,
            preview.folderPinned ?: 0,
            preview.folderHidden ?: 0,
            preview.folderExcluded ?: 0,
        )
        TransferKind.PhotoConfigs ->
            stringResource(R.string.settings_summary_photo_configs, preview.photoConfigCount ?: 0)
    }
}
