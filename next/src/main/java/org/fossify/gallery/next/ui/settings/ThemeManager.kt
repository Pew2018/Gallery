package org.fossify.gallery.next.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.fossify.gallery.next.ui.buildFluentTypography
import org.fossify.gallery.next.userdata.FileAppSettingsStore
import org.fossify.gallery.next.userdata.THEME_ACCENT_DEFAULT
import org.fossify.gallery.next.userdata.THEME_STYLE_FLUENT
import org.fossify.gallery.next.userdata.THEME_STYLE_M2
import org.fossify.gallery.next.userdata.THEME_STYLE_M3E

/**
 * Explicit typography scale: large top app bar and group titles read clearly heavier
 * than body content, while list body stays at the default density.
 */
internal val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Normal,
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Normal,
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Normal,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
)

/**
 * Material 2 skin's own type scale. Same M3 token names as [AppTypography] so pages
 * keep reading `MaterialTheme.typography.*`; only the sizes, weights and tracking change.
 */
internal val AppTypographyM2 = Typography(
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.15.sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.15.sp,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.5.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.25.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.4.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.5.sp,
    ),
)

/**
 * Fluent skin's type scale mapped onto the M3 `Typography` role names (Fluent tokens):
 * Display/LargeTitle/Title1-3/Body1Strong/Body1/Body2Strong/Body2/Caption1Strong/Caption1/Caption2.
 */
internal val AppTypographyFluent: Typography by lazy { buildFluentTypography() }

/**
 * In-memory theme, persisted through [FileAppSettingsStore] (not MMKV).
 * Setters write the store and update the flows so [org.fossify.gallery.next.ui.NextTheme]
 * recomposes immediately. [bind] is called once per activity after the store exists;
 * [refresh] re-reads after a backup restore.
 */
object ThemeManager {
    const val COLOR_SOURCE_MONET = "monet"
    const val COLOR_SOURCE_CUSTOM = "custom"

    // Source compatibility for existing callers. Saved values are migrated and
    // these retired color options are not displayed in the redesigned picker.
    @Deprecated("Use ThemeColorUtils.DEFAULT_SOURCE or a catalog preset ID")
    const val COLOR_SOURCE_PIXEL_BLUE = "pixel_blue"
    @Deprecated("Use a ThemeColorUtils catalog preset ID")
    const val COLOR_SOURCE_MATERIAL_PURPLE = "material_purple"
    @Deprecated("Use a ThemeColorUtils catalog preset ID")
    const val COLOR_SOURCE_TEAL = "teal"
    @Deprecated("Use a ThemeColorUtils catalog preset ID")
    const val COLOR_SOURCE_ROSE = "rose"
    @Deprecated("Use a ThemeColorUtils catalog preset ID")
    const val COLOR_SOURCE_AMBER = "amber"
    @Deprecated("Use a ThemeColorUtils catalog preset ID")
    const val COLOR_SOURCE_INDIGO = "indigo"

    private var store: FileAppSettingsStore? = null

    private val _themeMode = MutableStateFlow("0")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(true)
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    private val _colorSource = MutableStateFlow(COLOR_SOURCE_MONET)
    val colorSource: StateFlow<String> = _colorSource.asStateFlow()

    private val _m2ColorSource = MutableStateFlow(M2ThemeColorUtils.DEFAULT_SOURCE)
    val m2ColorSource: StateFlow<String> = _m2ColorSource.asStateFlow()

    private val _fluentColorSource = MutableStateFlow(FluentThemeColorUtils.DEFAULT_SOURCE)
    val fluentColorSource: StateFlow<String> = _fluentColorSource.asStateFlow()

    private val _paletteStyleId = MutableStateFlow(ThemeColorUtils.DEFAULT_STYLE)
    val paletteStyleId: StateFlow<String> = _paletteStyleId.asStateFlow()

    private val _customAccentHex = MutableStateFlow(THEME_ACCENT_DEFAULT)
    val customAccentHex: StateFlow<String> = _customAccentHex.asStateFlow()

    private val _m2CustomAccentHex = MutableStateFlow(THEME_ACCENT_DEFAULT)
    val m2CustomAccentHex: StateFlow<String> = _m2CustomAccentHex.asStateFlow()

    private val _fluentCustomAccentHex = MutableStateFlow(THEME_ACCENT_DEFAULT)
    val fluentCustomAccentHex: StateFlow<String> = _fluentCustomAccentHex.asStateFlow()

    private val _themeStyle = MutableStateFlow(THEME_STYLE_M3E)
    val themeStyle: StateFlow<String> = _themeStyle.asStateFlow()

    fun bind(store: FileAppSettingsStore) {
        this.store = store
        refresh()
    }

    fun setThemeMode(mode: String) {
        if (mode !in setOf("0", "1", "2")) return
        store?.setUiModeNight(mode)
        _themeMode.value = mode
    }

    fun setColorSource(source: String) {
        val resolved = ThemeColorUtils.restoreSavedSource(source) ?: return
        store?.setThemeColorSource(resolved)
        _dynamicColorEnabled.value = resolved == COLOR_SOURCE_MONET
        _colorSource.value = resolved
    }

    fun setM2ColorSource(source: String) {
        val resolved = M2ThemeColorUtils.restoreSavedSource(source) ?: return
        store?.setM2ThemeColorSource(resolved)
        _m2ColorSource.value = resolved
    }

    fun setFluentColorSource(source: String) {
        val resolved = FluentThemeColorUtils.restoreSavedSource(source) ?: return
        store?.setFluentThemeColorSource(resolved)
        _fluentColorSource.value = resolved
    }

    fun setPaletteStyle(id: String) {
        if (!ThemeColorUtils.isValidPaletteStyle(id)) return
        store?.setThemePaletteStyle(id)
        _paletteStyleId.value = id
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        setColorSource(if (enabled) COLOR_SOURCE_MONET else ThemeColorUtils.DEFAULT_SOURCE)
    }

    fun setCustomAccentHex(value: String): Boolean =
        setCustomAccentHex(ThemeStyle.Material3Expressive, value)

    /** Updates the custom HEX of one skin without touching the other two. */
    fun setCustomAccentHex(style: ThemeStyle, value: String): Boolean {
        val normalized = ThemeColorUtils.normalizeAccentHex(value) ?: return false
        when (style) {
            ThemeStyle.Material3Expressive -> {
                store?.setCustomAccentHex(normalized)
                _customAccentHex.value = normalized
            }
            ThemeStyle.Material2 -> {
                store?.setM2CustomAccentHex(normalized)
                _m2CustomAccentHex.value = normalized
            }
            ThemeStyle.Fluent -> {
                store?.setFluentCustomAccentHex(normalized)
                _fluentCustomAccentHex.value = normalized
            }
        }
        return true
    }

    fun setThemeStyle(style: String) {
        val resolved = when (style) {
            THEME_STYLE_M2 -> THEME_STYLE_M2
            THEME_STYLE_FLUENT -> THEME_STYLE_FLUENT
            else -> THEME_STYLE_M3E
        }
        store?.setThemeStyle(resolved)
        _themeStyle.value = resolved
    }

    fun refresh() {
        val settings = store?.state?.value ?: return
        _themeMode.value = settings.uiModeNight
        _colorSource.value = settings.themeColorSource
        _m2ColorSource.value = settings.m2ThemeColorSource
        _fluentColorSource.value = settings.fluentThemeColorSource
        _dynamicColorEnabled.value = settings.themeColorSource == COLOR_SOURCE_MONET
        _paletteStyleId.value = settings.themePaletteStyle
        _customAccentHex.value = settings.customAccentHex
        _m2CustomAccentHex.value = settings.m2CustomAccentHex
        _fluentCustomAccentHex.value = settings.fluentCustomAccentHex
        _themeStyle.value = settings.themeStyle
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.themeMode.collectAsState()
    return when (mode) {
        "1" -> false
        "2" -> true
        else -> isSystemInDarkTheme()
    }
}

val LocalDarkTheme = compositionLocalOf { false }

/** Selected skin. Only the centered wrappers in `ui/` read this; pages stay style-agnostic. */
enum class ThemeStyle { Material3Expressive, Material2, Fluent }

val LocalThemeStyle = compositionLocalOf { ThemeStyle.Material3Expressive }
