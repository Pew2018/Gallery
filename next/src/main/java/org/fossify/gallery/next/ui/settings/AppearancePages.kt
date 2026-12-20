package org.fossify.gallery.next.ui.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.materialkolor.PaletteStyle
import org.fossify.gallery.next.R
import org.fossify.gallery.next.userdata.AppLanguage
import org.fossify.gallery.next.userdata.DATE_FORMAT_DMY
import org.fossify.gallery.next.userdata.DATE_FORMAT_MDY
import org.fossify.gallery.next.userdata.DATE_FORMAT_SYSTEM
import org.fossify.gallery.next.userdata.DATE_FORMAT_YMD
import org.fossify.gallery.next.userdata.DateFormatStyle
import org.fossify.gallery.next.userdata.MediaBackgroundMode
import org.fossify.gallery.next.userdata.THEME_STYLE_FLUENT
import org.fossify.gallery.next.userdata.THEME_STYLE_M2
import org.fossify.gallery.next.userdata.THEME_STYLE_M3E
import org.fossify.gallery.next.userdata.mediaBackgroundModeOf
import org.fossify.gallery.next.ui.FluentCard
import org.fossify.gallery.next.ui.FluentTokens
import org.fossify.gallery.next.ui.LocalFluentRoles
import org.fossify.gallery.next.ui.rememberFluentPreviewPalette
import org.fossify.gallery.next.ui.rememberM2PreviewPalette
import androidx.compose.material.MaterialTheme as M2MaterialTheme
import androidx.compose.material.Surface as M2Surface
import androidx.compose.material.Text as M2Text
import org.fossify.gallery.next.ui.AppRadioButton
import org.fossify.gallery.next.ui.LocalM2Roles
import org.fossify.gallery.next.ui.M2RadioRow
import org.fossify.gallery.next.ui.M2Tokens

@Composable
fun AppearanceSettingsPage(
    language: AppLanguage,
    dateFormat: DateFormatStyle,
    mediaBackground: MediaBackgroundMode,
    showScanBar: Boolean,
    floatingBottomBar: Boolean,
    fluentFloatingBottomBar: Boolean,
    onLanguage: (AppLanguage) -> Unit,
    onDateFormat: (DateFormatStyle) -> Unit,
    onMediaBackground: (MediaBackgroundMode) -> Unit,
    onShowScanBar: (Boolean) -> Unit,
    onFloatingBottomBar: (Boolean) -> Unit,
    onFluentFloatingBottomBar: (Boolean) -> Unit,
    onOpenColors: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeColorSource by ThemeManager.colorSource.collectAsStateWithLifecycle()
    val m2ColorSource by ThemeManager.m2ColorSource.collectAsStateWithLifecycle()
    val fluentColorSource by ThemeManager.fluentColorSource.collectAsStateWithLifecycle()
    val paletteStyleId by ThemeManager.paletteStyleId.collectAsStateWithLifecycle()
    val uiModeNight by ThemeManager.themeMode.collectAsStateWithLifecycle()
    val themeStyle by ThemeManager.themeStyle.collectAsStateWithLifecycle()

    val languageValues = stringArrayResource(R.array.language_select_value).toList()
    val followSystemLabel = stringResource(R.string.settings_language_system)
    val languageEntries = stringArrayResource(R.array.language_select).toList()
        .mapIndexed { index, label ->
            if (languageValues.getOrNull(index) == "auto") followSystemLabel else label
        }
    val uiModeNightEntries = stringArrayResource(R.array.ui_mode_night).toList()
    val uiModeNightValues = stringArrayResource(R.array.ui_mode_night_value).toList()
    val dateEntries = listOf(
        stringResource(R.string.settings_date_system),
        stringResource(R.string.settings_date_ymd),
        stringResource(R.string.settings_date_dmy),
        stringResource(R.string.settings_date_mdy),
    )
    val dateValues = listOf(DATE_FORMAT_SYSTEM, DATE_FORMAT_YMD, DATE_FORMAT_DMY, DATE_FORMAT_MDY)
    val mediaBackgroundEntries = listOf(
        stringResource(R.string.settings_media_background_theme),
        stringResource(R.string.settings_media_background_dark),
        stringResource(R.string.settings_media_background_black),
    )
    val mediaBackgroundValues = MediaBackgroundMode.entries.map { it.name }

    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        // Skin switch sits first so M3E / M2 is the first choice on the appearance page.
        item(key = "appearance-group-skin") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.theme_skin_heading))
                ThemeModeGrid(
                    entries = listOf(
                        stringResource(R.string.theme_skin_m3e),
                        stringResource(R.string.theme_skin_m2),
                        stringResource(R.string.theme_skin_fluent),
                    ),
                    values = listOf(THEME_STYLE_M3E, THEME_STYLE_M2, THEME_STYLE_FLUENT),
                    selectedValue = themeStyle,
                    onSelect = ThemeManager::setThemeStyle,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        item(key = "appearance-group-theme") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.appearance_group_theme))
                ThemeCurrentPreview(
                    source = when (themeStyle) {
                        THEME_STYLE_M2 -> m2ColorSource
                        THEME_STYLE_FLUENT -> fluentColorSource
                        else -> themeColorSource
                    },
                    onOpenColors = onOpenColors,
                )
            }
        }
        // M2 has its own MD2 palette system and Fluent has its own brand ramp; the M3 tonal
        // palette styles only apply to the M3E skin.
        if (themeStyle == THEME_STYLE_M3E) {
            item(key = "appearance-group-style") {
                AppSettingsCard {
                    PreferenceGroupHeader(title = stringResource(R.string.theme_style_heading))
                    ThemeStyleGrid(
                        selectedId = paletteStyleId,
                        enabled = themeColorSource != ThemeManager.COLOR_SOURCE_MONET,
                        onSelect = ThemeManager::setPaletteStyle,
                    )
                    if (themeColorSource == ThemeManager.COLOR_SOURCE_MONET) {
                        Text(
                            text = stringResource(R.string.theme_style_monet_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        item(key = "appearance-group-dark-mode") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.title_pref_ui_mode_night))
                ThemeModeGrid(
                    entries = uiModeNightEntries,
                    values = uiModeNightValues,
                    selectedValue = uiModeNight,
                    onSelect = ThemeManager::setThemeMode,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        item(key = "appearance-group-display") {
            AppSettingsCard {
                PreferenceGroupHeader(title = stringResource(R.string.appearance_group_display))
                SettingsListItem(
                    title = stringResource(R.string.title_language),
                    entries = languageEntries,
                    values = languageValues,
                    selectedValue = language.code,
                    showNavigationChevron = true,
                    onSelected = { onLanguage(AppLanguage.fromCode(it)) },
                )
                SettingsDivider()
                SettingsListItem(
                    title = stringResource(R.string.settings_section_date),
                    entries = dateEntries,
                    values = dateValues,
                    selectedValue = dateFormatCode(dateFormat),
                    showNavigationChevron = true,
                    onSelected = { onDateFormat(dateFormatStyle(it)) },
                )
                SettingsDivider()
                SettingsListItem(
                    title = stringResource(R.string.settings_media_background),
                    entries = mediaBackgroundEntries,
                    values = mediaBackgroundValues,
                    selectedValue = mediaBackground.name,
                    showNavigationChevron = true,
                    onSelected = { onMediaBackground(mediaBackgroundModeOf(it)) },
                )
                SettingsDivider()
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_scan_bar),
                    summary = stringResource(R.string.settings_scan_bar_summary),
                    checked = showScanBar,
                    onCheckedChange = onShowScanBar,
                )
                // Floating capsule vs docked bar applies to M3E and Fluent independently; M2
                // always pins its bar.
                if (themeStyle != THEME_STYLE_M2) {
                    SettingsDivider()
                    if (themeStyle == THEME_STYLE_FLUENT) {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_floating_bottom_bar),
                            summary = stringResource(R.string.settings_floating_bottom_bar_summary),
                            checked = fluentFloatingBottomBar,
                            onCheckedChange = onFluentFloatingBottomBar,
                        )
                    } else {
                        SettingsSwitchItem(
                            title = stringResource(R.string.settings_floating_bottom_bar),
                            summary = stringResource(R.string.settings_floating_bottom_bar_summary),
                            checked = floatingBottomBar,
                            onCheckedChange = onFloatingBottomBar,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        item(key = "appearance-navigationbarsspacer") {
            NavigationBarsSpacer()
        }
    }
}

/**
 * Actual active scheme preview; this updates immediately when the user changes
 * seed, algorithm, wallpaper, or light/dark mode.
 */
@Composable
private fun ThemeCurrentPreview(source: String, onOpenColors: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val openLabel = stringResource(R.string.theme_choose_colors_action)
    val localStyle = LocalThemeStyle.current
    val material2 = localStyle == ThemeStyle.Material2
    val fluent = localStyle == ThemeStyle.Fluent
    val label = when {
        fluent -> when (source) {
            ThemeManager.COLOR_SOURCE_CUSTOM -> stringResource(R.string.theme_color_custom)
            else -> {
                val preset = FluentThemeColorUtils.preset(source)
                    ?: FluentThemeColorUtils.defaultPreset()
                stringResource(preset.nameRes)
            }
        }
        source == ThemeManager.COLOR_SOURCE_MONET -> stringResource(R.string.theme_color_monet)
        source == ThemeManager.COLOR_SOURCE_CUSTOM -> stringResource(R.string.theme_color_custom)
        else -> (if (material2) {
            M2ThemeColorUtils.preset(source)?.let { stringResource(it.nameRes) }
        } else {
            ThemeColorUtils.preset(source)?.let { stringResource(it.nameRes) }
        }) ?: stringResource(R.string.theme_color_monet)
    }
    if (fluent) {
        // Fluent entry row: a flat settings row (no nested card inside the settings card) with
        // an accent action line, brand/neutral swatch tiles and a 20dp chevron.
        val roles = LocalFluentRoles.current
        val shape = RoundedCornerShape(FluentTokens.Corner)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("theme-library-entry")
                .clip(shape)
                .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpenColors)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = openLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = roles.accentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.clearAndSetSemantics { },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(roles.accentFill, roles.selectedBg, roles.chip).forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 24.dp)
                            .clip(shape)
                            .background(color),
                    )
                }
            }
            Icon(
                imageVector = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                    Icons.Filled.ChevronLeft
                } else {
                    Icons.Filled.ChevronRight
                },
                contentDescription = null,
                tint = roles.onTopBarSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        return
    }
    if (material2) {
        // TiebaLite-style entry row: flat, 72dp tall, accent action line and two color chips.
        val m2 = M2MaterialTheme.colors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .testTag("theme-library-entry")
                .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpenColors)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                M2Text(
                    text = label,
                    color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                    style = M2MaterialTheme.typography.subtitle1,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                M2Text(
                    text = openLabel,
                    color = m2.secondary,
                    style = M2MaterialTheme.typography.body2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(16.dp))
            Row(
                modifier = Modifier.clearAndSetSemantics { },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(scheme.primary, scheme.secondaryContainer).forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("theme-library-entry")
            .clip(MaterialTheme.shapes.extraLarge)
            .background(scheme.surfaceContainerHigh)
            .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpenColors)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = openLabel,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            val swatches = if (material2) {
                listOf(scheme.primary, scheme.secondaryContainer)
            } else {
                listOf(scheme.primary, scheme.secondaryContainer, scheme.tertiaryContainer)
            }
            swatches.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(width = 20.dp, height = 28.dp)
                        .clip(RoundedCornerShape(if (material2) 4.dp else 8.dp))
                        .background(color),
                )
            }
        }
        Icon(
            imageVector = if (LocalLayoutDirection.current == LayoutDirection.Rtl) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
fun ThemeColorsPage(modifier: Modifier = Modifier) {
    val m3eSource by ThemeManager.colorSource.collectAsStateWithLifecycle()
    val m2Source by ThemeManager.m2ColorSource.collectAsStateWithLifecycle()
    val fluentSource by ThemeManager.fluentColorSource.collectAsStateWithLifecycle()
    val m3eCustomAccentHex by ThemeManager.customAccentHex.collectAsStateWithLifecycle()
    val m2CustomAccentHex by ThemeManager.m2CustomAccentHex.collectAsStateWithLifecycle()
    val fluentCustomAccentHex by ThemeManager.fluentCustomAccentHex.collectAsStateWithLifecycle()
    val paletteStyleId by ThemeManager.paletteStyleId.collectAsStateWithLifecycle()
    val themeStyle by ThemeManager.themeStyle.collectAsStateWithLifecycle()
    val style = ThemeColorUtils.paletteStyleFor(paletteStyleId)
    val dark = LocalDarkTheme.current
    val context = LocalContext.current
    val material2 = themeStyle == THEME_STYLE_M2
    val fluent = themeStyle == THEME_STYLE_FLUENT
    val source = when {
        material2 -> m2Source
        fluent -> fluentSource
        else -> m3eSource
    }
    // Each skin keeps its own custom HEX so editing one never changes the others.
    val customAccentHex = when {
        material2 -> m2CustomAccentHex
        fluent -> fluentCustomAccentHex
        else -> m3eCustomAccentHex
    }
    val activeStyle = when {
        material2 -> ThemeStyle.Material2
        fluent -> ThemeStyle.Fluent
        else -> ThemeStyle.Material3Expressive
    }
    val onSelectSource: (String) -> Unit = when {
        material2 -> { { ThemeManager.setM2ColorSource(it) } }
        fluent -> { { ThemeManager.setFluentColorSource(it) } }
        else -> { { ThemeManager.setColorSource(it) } }
    }
    var accentError by remember { mutableStateOf(false) }
    val wallpaperScheme = when {
        fluent -> MaterialTheme.colorScheme
        material2 -> rememberM2PreviewPalette(ThemeManager.COLOR_SOURCE_MONET, null, dark).scheme
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> ThemeColorUtils.generateColorScheme(ThemeColorUtils.DEFAULT_SOURCE, dark, style)
    }
    val scrollState = rememberLazyListState()
    LazyColumn(modifier = modifier, state = scrollState) {
        if (material2) {
            item(key = "m2-theme-preview") {
                M2ThemePreviewCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
        if (fluent) {
            item(key = "fluent-theme-preview") {
                FluentThemePreviewCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
        // Fluent offers curated brand presets plus custom HEX; there is no wallpaper color source.
        if (!fluent) {
            item(key = "wallpaper") {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (material2) 0.dp else 16.dp,
                        vertical = if (material2) 0.dp else 12.dp,
                    ),
                ) {
                    WallpaperThemeCard(
                        selected = source == ThemeManager.COLOR_SOURCE_MONET,
                        preview = wallpaperScheme,
                        onSelect = { onSelectSource(ThemeManager.COLOR_SOURCE_MONET) },
                    )
                }
            }
        }
        if (material2) {
            // Material 2 offers the classic TiebaLite palette: 经典配色 + Material Design 配色
            // as 56dp radio rows with a 28dp circular swatch, instead of M3E's pastel cards.
            M2ThemeGroup.entries.forEach { group ->
                item(key = "m2-heading-${group.name}") {
                    ThemeSectionHeading(stringResource(group.titleRes))
                }
                item(key = "m2-list-${group.name}") {
                    M2ThemePresetList(
                        presets = M2ThemeColorUtils.presets.filter { it.group == group },
                        selectedSource = source,
                        dark = dark,
                        onSelect = onSelectSource,
                    )
                }
            }
        } else if (fluent) {
            item(key = "fluent-heading") {
                ThemeSectionHeading(stringResource(R.string.theme_color_fluent_title))
            }
            item(key = "fluent-grid") {
                FluentThemePresetGrid(
                    presets = FluentThemeColorUtils.presets,
                    selectedSource = source,
                    dark = dark,
                    onSelect = onSelectSource,
                )
            }
        } else {
            listOf(
                ThemeFamily.SWEET to R.string.theme_category_sweet,
                ThemeFamily.NATURE to R.string.theme_category_nature,
                ThemeFamily.DREAM to R.string.theme_category_dream,
            ).forEach { (family, titleRes) ->
                item(key = "heading-${family.name}") {
                    ThemeSectionHeading(stringResource(titleRes))
                }
                item(key = "grid-${family.name}") {
                    ThemePresetGrid(
                        presets = ThemeColorUtils.presets.filter { it.family == family },
                        selectedSource = source,
                        style = style,
                        dark = dark,
                        material2 = false,
                        onSelect = onSelectSource,
                    )
                }
            }
            item(key = "heading-pride") {
                ThemeSectionHeading(stringResource(R.string.theme_category_pride))
            }
            item(key = "grid-pride") {
                ThemePresetGrid(
                    presets = ThemeColorUtils.presets.filter { it.family == ThemeFamily.PRIDE },
                    selectedSource = source,
                    style = style,
                    dark = dark,
                    material2 = false,
                    onSelect = onSelectSource,
                    isPride = true,
                )
            }
        }
        item(key = "custom") {
            if (material2) {
                val m2 = M2MaterialTheme.colors
                Column(modifier = Modifier.fillMaxWidth()) {
                    ThemeSectionHeading(stringResource(R.string.theme_custom_heading))
                    val customAccentArgb = ThemeColorUtils.parseAccentHex(customAccentHex)
                    val customPreview = rememberM2PreviewPalette(
                        ThemeManager.COLOR_SOURCE_CUSTOM,
                        customAccentArgb,
                        dark,
                    ).scheme
                    val customSwatch = customAccentArgb?.let { Color(it) } ?: customPreview.primary
                    val customSelected = source == ThemeManager.COLOR_SOURCE_CUSTOM
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = M2Tokens.SettingsRowHeight)
                            .selectable(
                                selected = customSelected,
                                role = Role.RadioButton,
                                onClick = { onSelectSource(ThemeManager.COLOR_SOURCE_CUSTOM) },
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(customSwatch),
                        )
                        Spacer(Modifier.width(16.dp))
                        M2Text(
                            text = stringResource(R.string.theme_color_custom),
                            style = M2MaterialTheme.typography.subtitle1,
                            color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                            modifier = Modifier.weight(1f),
                        )
                        AppRadioButton(selected = customSelected, onClick = null)
                    }
                    if (customSelected) {
                        SettingsDivider()
                        SettingsColorEditItem(
                            title = stringResource(R.string.title_custom_accent_hex),
                            value = customAccentHex,
                            onValueChanged = { value ->
                                accentError = !ThemeManager.setCustomAccentHex(activeStyle, value)
                            },
                        )
                        if (accentError) {
                            Text(
                                text = stringResource(R.string.error_invalid_accent_hex),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    ThemeSectionHeading(stringResource(R.string.theme_custom_heading))
                    val customAccentArgb = ThemeColorUtils.parseAccentHex(customAccentHex)
                    val customPreview = if (material2) {
                        rememberM2PreviewPalette(
                            ThemeManager.COLOR_SOURCE_CUSTOM,
                            customAccentArgb,
                            dark,
                        ).scheme
                    } else if (fluent) {
                        rememberFluentPreviewPalette(
                            ThemeManager.COLOR_SOURCE_CUSTOM,
                            customAccentArgb,
                            dark,
                        ).scheme
                    } else {
                        remember(customAccentHex, style, dark) {
                            ThemeColorUtils.generateColorScheme(
                                ThemeManager.COLOR_SOURCE_CUSTOM,
                                dark,
                                style,
                                customAccentArgb,
                            )
                        }
                    }
                    val m2Row = material2
                    val m2Colors = M2MaterialTheme.colors
                    val m2Roles = LocalM2Roles.current
                    val fluentRoles = LocalFluentRoles.current
                    val rowShape: androidx.compose.ui.graphics.Shape = when {
                        m2Row -> RoundedCornerShape(4.dp)
                        fluent -> RoundedCornerShape(FluentTokens.CardCorner)
                        else -> MaterialTheme.shapes.large
                    }
                    val rowSelected = source == ThemeManager.COLOR_SOURCE_CUSTOM
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(rowShape)
                            .then(
                                when {
                                    m2Row -> Modifier.border(
                                        1.dp,
                                        if (rowSelected) {
                                            m2Roles.accentText
                                        } else {
                                            m2Colors.onSurface.copy(alpha = 0.12f)
                                        },
                                        rowShape,
                                    )
                                    fluent -> Modifier.border(
                                        1.dp,
                                        if (rowSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            fluentRoles.cardStroke
                                        },
                                        rowShape,
                                    )
                                    else -> Modifier
                                },
                            )
                            .background(
                                when {
                                    rowSelected && m2Row -> m2Roles.selectedBg
                                    rowSelected && fluent -> MaterialTheme.colorScheme.primaryContainer
                                    rowSelected -> MaterialTheme.colorScheme.secondaryContainer
                                    m2Row -> m2Colors.surface
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                },
                            )
                            .selectable(
                                selected = rowSelected,
                                role = Role.RadioButton,
                                onClick = { onSelectSource(ThemeManager.COLOR_SOURCE_CUSTOM) },
                            )
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.theme_color_custom),
                            color = if (m2Row || fluent) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                Color.Unspecified
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ThemeRolePreview(
                            customPreview.primary,
                            customPreview.secondaryContainer,
                            customPreview.tertiaryContainer,
                        )
                        if (source == ThemeManager.COLOR_SOURCE_CUSTOM) {
                            if (fluent) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = fluentRoles.accentText,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                SelectionMark()
                            }
                        }
                    }
                    if (source == ThemeManager.COLOR_SOURCE_CUSTOM) {
                        if (fluent) {
                            // Keep the HEX editor in the same 8dp card family as the preset tiles.
                            FluentCard(modifier = Modifier.padding(top = 8.dp)) {
                                SettingsEditItem(
                                    title = stringResource(R.string.title_custom_accent_hex),
                                    value = customAccentHex,
                                    onValueChanged = { value ->
                                        accentError = !ThemeManager.setCustomAccentHex(activeStyle, value)
                                    },
                                )
                            }
                        } else {
                            SettingsEditItem(
                                title = stringResource(R.string.title_custom_accent_hex),
                                value = customAccentHex,
                                onValueChanged = { value ->
                                    accentError = !ThemeManager.setCustomAccentHex(activeStyle, value)
                                },
                            )
                        }
                        if (accentError) {
                            Text(
                                text = stringResource(R.string.error_invalid_accent_hex),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
        item(key = "theme-colors-bottom") { NavigationBarsSpacer() }
    }
}

/** M2 preset rows, following TiebaLite's 56dp row with a 28dp circular swatch + radio. */
@Composable
private fun M2ThemePresetList(
    presets: List<M2ThemePreset>,
    selectedSource: String,
    dark: Boolean,
    onSelect: (String) -> Unit,
) {
    val m2 = M2MaterialTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        presets.forEachIndexed { index, preset ->
            if (index > 0) SettingsDivider()
            val selected = selectedSource == preset.id
            val swatchColor = if (dark) Color(preset.darkSeedArgb) else Color(preset.seedArgb)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(M2Tokens.SettingsRowHeight)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(preset.id) },
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(swatchColor),
                )
                Spacer(Modifier.width(16.dp))
                M2Text(
                    text = stringResource(preset.nameRes),
                    style = M2MaterialTheme.typography.subtitle1,
                    color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AppRadioButton(selected = selected, onClick = null)
            }
        }
    }
}

/**
 * TiebaLite ThemePreviewRow: fake colored top bar, two page tabs and a settings row drawn in
 * the active M2 roles so the palette choice shows top bar, accent and selected states together.
 */
@Composable
private fun M2ThemePreviewCard(modifier: Modifier = Modifier) {
    val m2 = M2MaterialTheme.colors
    val roles = LocalM2Roles.current
    M2Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(M2Tokens.Corner),
        color = m2.surface,
        elevation = 1.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(roles.topBar)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M2Text(
                    text = stringResource(R.string.app_name),
                    color = roles.onTopBar,
                    style = M2MaterialTheme.typography.subtitle1,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = roles.onTopBar,
                    modifier = Modifier.size(24.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(roles.divider),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
            ) {
                listOf(
                    stringResource(R.string.title_appearance_settings),
                    stringResource(R.string.settings_title),
                ).forEachIndexed { index, label ->
                    val selected = index == 0
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            M2Text(
                                text = label,
                                color = if (selected) {
                                    roles.accentText
                                } else {
                                    m2.onSurface.copy(alpha = M2Tokens.EmphasisMedium)
                                },
                                style = TextStyle(
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                    letterSpacing = 0.4.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (selected) roles.accentText else Color.Transparent),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = roles.accentText,
                    modifier = Modifier.size(24.dp),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    M2Text(
                        text = stringResource(R.string.settings_title),
                        color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                        style = M2MaterialTheme.typography.subtitle1,
                    )
                    M2Text(
                        text = stringResource(R.string.title_theme_color_source),
                        color = m2.onSurface.copy(alpha = M2Tokens.EmphasisMedium),
                        style = M2MaterialTheme.typography.body2,
                    )
                }
                AppRadioButton(selected = true, onClick = null)
            }
        }
    }
}

@Composable
private fun ThemeSectionHeading(title: String) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // TiebaLite SectionHeader: 12sp Medium accent text above each flat list group.
        M2Text(
            text = title,
            style = TextStyle(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
            ),
            color = M2MaterialTheme.colors.secondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
        )
        return
    }
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(
            start = 20.dp,
            end = 20.dp,
            top = 20.dp,
            bottom = 8.dp,
        ),
    )
}

@Composable
private fun WallpaperThemeCard(
    selected: Boolean,
    preview: androidx.compose.material3.ColorScheme,
    onSelect: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    if (material2) {
        // TiebaLite ThemePresetRow / ThemeEntryRow: 56dp row, 28dp circular swatch, radio end.
        val m2 = M2MaterialTheme.colors
        val enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = M2Tokens.SettingsRowHeight)
                .selectable(
                    selected = selected,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = onSelect,
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(preview.primary),
            )
            Spacer(Modifier.width(16.dp))
            M2Text(
                text = stringResource(R.string.theme_color_monet),
                style = M2MaterialTheme.typography.subtitle1,
                color = m2.onSurface.copy(alpha = M2Tokens.EmphasisHigh),
                modifier = Modifier.weight(1f),
            )
            AppRadioButton(selected = selected, onClick = null, enabled = enabled)
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow)
            .selectable(
                selected = selected,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.theme_color_monet),
                style = MaterialTheme.typography.titleMedium,
                color = Color.Unspecified,
                modifier = Modifier.weight(1f),
            )
            if (selected) SelectionMark()
        }
        ThemeRolePreview(preview.primary, preview.secondaryContainer, preview.tertiaryContainer, large = true)
    }
}

@Composable
private fun SelectionMark() {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(MaterialTheme.colorScheme.primary)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.onPrimary),
        )
    }
}

@Composable
private fun ThemeRolePreview(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    large: Boolean = false,
) {
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val fluent = LocalThemeStyle.current == ThemeStyle.Fluent
    val colors = if (material2) listOf(primary, secondary) else listOf(primary, secondary, tertiary)
    val tileCorner = when {
        material2 -> 4.dp
        fluent -> if (large) FluentTokens.CardCorner else FluentTokens.Corner
        else -> if (large) 14.dp else 9.dp
    }
    Row(
        modifier = Modifier.clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(if (large) 8.dp else 5.dp),
    ) {
        colors.forEach { color ->
            Box(
                Modifier
                    .size(if (large) 38.dp else 24.dp)
                    .clip(RoundedCornerShape(tileCorner))
                    .background(color),
            )
        }
    }
}

@Composable
private fun ThemeModeGrid(
    entries: List<String>,
    values: List<String>,
    selectedValue: String,
    onSelect: (String) -> Unit,
) {
    if (LocalThemeStyle.current == ThemeStyle.Material2) {
        // TiebaLite ThemeEntryRow: flat 56dp single-choice radio rows with full-width dividers.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
        ) {
            entries.zip(values).forEachIndexed { index, (label, value) ->
                if (index > 0) SettingsDivider()
                M2RadioRow(
                    label = label,
                    selected = selectedValue == value,
                    onClick = { onSelect(value) },
                    modifier = Modifier.heightIn(min = M2Tokens.SettingsRowHeight),
                )
            }
        }
        return
    }
    if (LocalThemeStyle.current == ThemeStyle.Fluent) {
        // Fluent selection tiles: 8dp CardCorner squares on Background1, brand-tinted fill +
        // brand stroke when chosen, and a plain 16dp check instead of a circular badge.
        val roles = LocalFluentRoles.current
        val scheme = MaterialTheme.colorScheme
        val tileShape = RoundedCornerShape(FluentTokens.CardCorner)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            val columns = if (maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.3f) 2 else 3
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.zip(values).chunked(columns).forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { (label, value) ->
                            val chosen = selectedValue == value
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(tileShape)
                                    .background(
                                        if (chosen) {
                                            scheme.primaryContainer
                                        } else {
                                            scheme.surfaceContainerLowest
                                        },
                                    )
                                    .border(
                                        1.dp,
                                        if (chosen) scheme.primary else roles.cardStroke,
                                        tileShape,
                                    )
                                    .selectable(
                                        selected = chosen,
                                        role = Role.RadioButton,
                                        onClick = { onSelect(value) },
                                    )
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurface,
                                    maxLines = 2,
                                    modifier = Modifier.weight(1f),
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (chosen) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = roles.accentText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        return
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        val columns = if (maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.3f) 2 else 3
        val material2 = false
        val tileShape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.large
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            entries.zip(values).chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { (label, value) ->
                        val chosen = selectedValue == value
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(M2Tokens.SettingsRowHeight)
                                .clip(tileShape)
                                .then(
                                    if (material2) {
                                        Modifier.border(
                                            1.dp,
                                            if (chosen) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                            },
                                            tileShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .background(
                                    when {
                                        chosen && material2 ->
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        chosen -> MaterialTheme.colorScheme.secondaryContainer
                                        material2 -> Color.Transparent
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                )
                                .selectable(
                                    selected = chosen,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(value) },
                                )
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    chosen && material2 ->
                                        MaterialTheme.colorScheme.onSurface
                                    chosen -> MaterialTheme.colorScheme.onSecondaryContainer
                                    material2 -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 2,
                                modifier = Modifier.weight(1f),
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (chosen) SelectionMark()
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ThemeStyleGrid(
    selectedId: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val items = ThemeColorUtils.paletteOptions
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        val columns = if (maxWidth < 360.dp || LocalDensity.current.fontScale >= 1.3f) 2 else 3
        val material2 = LocalThemeStyle.current == ThemeStyle.Material2
        val tileShape = if (material2) RoundedCornerShape(4.dp) else MaterialTheme.shapes.large
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { option ->
                        val chosen = selectedId == option.id
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(M2Tokens.SettingsRowHeight)
                                .alpha(if (enabled) 1f else 0.38f)
                                .clip(tileShape)
                                .then(
                                    if (material2) {
                                        Modifier.border(
                                            1.dp,
                                            if (chosen) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                            },
                                            tileShape,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .background(
                                    when {
                                        chosen && material2 ->
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                        chosen -> MaterialTheme.colorScheme.secondaryContainer
                                        material2 -> Color.Transparent
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                )
                                .selectable(
                                    selected = chosen,
                                    enabled = enabled,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(option.id) },
                                )
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(option.nameRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    chosen && material2 ->
                                        MaterialTheme.colorScheme.onSurface
                                    chosen -> MaterialTheme.colorScheme.onSecondaryContainer
                                    material2 -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 2,
                                modifier = Modifier.weight(1f),
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (chosen) SelectionMark()
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            items.firstOrNull { it.id == selectedId }?.let { selectedOption ->
                Text(
                    text = stringResource(selectedOption.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (enabled) 1f else 0.38f,
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ThemePresetGrid(
    presets: List<ThemePreset>,
    selectedSource: String,
    style: PaletteStyle,
    dark: Boolean,
    material2: Boolean,
    onSelect: (String) -> Unit,
    isPride: Boolean = false,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val columns = if (maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.3f || isPride) 2 else 3
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { preset ->
                        ThemePresetTile(
                            preset = preset,
                            selected = selectedSource == preset.id,
                            style = style,
                            dark = dark,
                            material2 = material2,
                            modifier = Modifier.weight(1f),
                            onSelect = { onSelect(preset.id) },
                        )
                    }
                    repeat(columns - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePresetTile(
    preset: ThemePreset,
    selected: Boolean,
    style: PaletteStyle,
    dark: Boolean,
    material2: Boolean,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit,
) {
    val preview = if (material2) {
        rememberM2PreviewPalette(preset.id, null, dark).scheme
    } else {
        remember(preset.id, style, dark) {
            ThemeColorUtils.generateColorScheme(preset.id, dark, style)
        }
    }
    val scheme = MaterialTheme.colorScheme
    val material2 = LocalThemeStyle.current == ThemeStyle.Material2
    val tileShape: androidx.compose.ui.graphics.Shape = if (material2) {
        RoundedCornerShape(4.dp)
    } else {
        MaterialTheme.shapes.large
    }
    Column(
        modifier = modifier
            .clip(tileShape)
            .then(
                if (material2) {
                    Modifier.border(
                        1.dp,
                        if (selected) scheme.primary else scheme.onSurface.copy(alpha = 0.12f),
                        tileShape,
                    )
                } else {
                    Modifier
                },
            )
            .background(
                when {
                    selected && material2 -> scheme.primary.copy(alpha = 0.12f)
                    selected -> scheme.secondaryContainer
                    material2 -> scheme.surfaceContainerLowest
                    else -> scheme.surfaceContainerLow
                },
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (preset.family == ThemeFamily.PRIDE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(if (material2) 4.dp else 12.dp))
                    .clearAndSetSemantics { },
            ) {
                preset.flagStripes.forEach { stripe ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(stripe.weight.toFloat())
                            .background(Color(stripe.argb)),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clearAndSetSemantics { },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(preview.primary, preview.secondaryContainer, preview.tertiaryContainer).forEach { color ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(if (material2) 4.dp else 10.dp))
                            .background(color),
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(preset.nameRes),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    selected && material2 -> scheme.onSurface
                    selected -> scheme.onSecondaryContainer
                    else -> scheme.onSurface
                },
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) SelectionMark()
        }
    }
}

/**
 * Fluent ThemePreviewRow: fake colored top bar, two tabs and a settings row drawn in the active
 * Fluent roles (Background1 bar, brand fill accent, threshold-neutral selection) so the palette
 * choice shows top bar, accent and selected states together, in the same spirit as the M2 card.
 */
@Composable
private fun FluentThemePreviewCard(modifier: Modifier = Modifier) {
    val roles = LocalFluentRoles.current
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(FluentTokens.CardCorner)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(roles.card)
            .border(1.dp, roles.cardStroke, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(roles.topBar)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = roles.onTopBar,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = roles.onTopBar,
                modifier = Modifier.size(24.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(roles.divider),
        )
        Row(modifier = Modifier.fillMaxWidth().height(44.dp)) {
            listOf(
                stringResource(R.string.title_appearance_settings),
                stringResource(R.string.settings_title),
            ).forEachIndexed { index, label ->
                val selected = index == 0
                Column(
                    modifier = Modifier.weight(1f).height(44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            color = if (selected) roles.accentText else roles.onTopBarSecondary,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (selected) roles.indicator else Color.Transparent),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(roles.divider),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(shape)
                    .background(roles.accentFill),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.title_theme_color_source),
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(roles.selectedBg)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(roles.onSelectedBg),
                )
            }
        }
    }
}

/** Fluent brand preset grid: the 8 curated presets with token-driven preview tiles. */
@Composable
private fun FluentThemePresetGrid(
    presets: List<FluentThemePreset>,
    selectedSource: String,
    dark: Boolean,
    onSelect: (String) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val columns = if (maxWidth < 320.dp || LocalDensity.current.fontScale >= 1.3f) 2 else 3
        val scheme = MaterialTheme.colorScheme
        val roles = LocalFluentRoles.current
        val shape = RoundedCornerShape(FluentTokens.CardCorner)
        val innerShape = RoundedCornerShape(FluentTokens.Corner)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { preset ->
                        val selected = selectedSource == preset.id
                        val preview = rememberFluentPreviewPalette(preset.id, null, dark)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .background(
                                    if (selected) {
                                        scheme.primaryContainer
                                    } else {
                                        scheme.surfaceContainerLowest
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (selected) scheme.primary else roles.cardStroke,
                                    shape,
                                )
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(preset.id) },
                                )
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clearAndSetSemantics { },
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    preview.roles.accentFill,
                                    preview.roles.selectedBg,
                                    preview.roles.chip,
                                ).forEach { color ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(innerShape)
                                            .background(color),
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(preset.nameRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = roles.accentText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private fun dateFormatCode(style: DateFormatStyle): String = when (style) {
    DateFormatStyle.System -> DATE_FORMAT_SYSTEM
    DateFormatStyle.Ymd -> DATE_FORMAT_YMD
    DateFormatStyle.Dmy -> DATE_FORMAT_DMY
    DateFormatStyle.Mdy -> DATE_FORMAT_MDY
}

private fun dateFormatStyle(code: String): DateFormatStyle = when (code) {
    DATE_FORMAT_YMD -> DateFormatStyle.Ymd
    DATE_FORMAT_DMY -> DateFormatStyle.Dmy
    DATE_FORMAT_MDY -> DateFormatStyle.Mdy
    else -> DateFormatStyle.System
}
