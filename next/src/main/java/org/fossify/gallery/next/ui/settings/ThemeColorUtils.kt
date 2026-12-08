package org.fossify.gallery.next.ui.settings

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import java.util.Locale
import org.fossify.gallery.next.R

enum class ThemeFamily { SWEET, NATURE, DREAM, PRIDE }

data class FlagStripe(val argb: Int, val weight: Int = 1)

data class ThemePreset(
    val id: String,
    @StringRes val nameRes: Int,
    val seedArgb: Int,
    val family: ThemeFamily,
    val secondaryArgb: Int? = null,
    val tertiaryArgb: Int? = null,
    val flagStripes: List<FlagStripe> = emptyList(),
)

data class ThemePaletteOption(
    val id: String,
    val style: PaletteStyle,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
)

/**
 * A single catalog for the saved IDs, the picker, and the theme generator.
 * Pride stripes are preserved as recognizable flag artwork; the UI uses
 * accessible Material color roles generated from multiple flag key colors.
 */
object ThemeColorUtils {
    const val DEFAULT_SOURCE = "strawberry_cream"
    const val DEFAULT_STYLE = "expressive"

    val presets: List<ThemePreset> = listOf(
        ThemePreset("strawberry_cream", R.string.theme_preset_strawberry_cream, 0xFFD97197.toInt(), ThemeFamily.SWEET),
        ThemePreset("sakura_oolong", R.string.theme_preset_sakura_oolong, 0xFFC786A7.toInt(), ThemeFamily.SWEET),
        ThemePreset("peach_soda", R.string.theme_preset_peach_soda, 0xFFEF967C.toInt(), ThemeFamily.SWEET),
        ThemePreset("almond_pudding", R.string.theme_preset_almond_pudding, 0xFFD6A16E.toInt(), ThemeFamily.SWEET),
        ThemePreset("honey_yuzu", R.string.theme_preset_honey_yuzu, 0xFFDAB04C.toInt(), ThemeFamily.SWEET),
        ThemePreset("matcha_cloud", R.string.theme_preset_matcha_cloud, 0xFF8CA76D.toInt(), ThemeFamily.NATURE),
        ThemePreset("lime_soda", R.string.theme_preset_lime_soda, 0xFF9BBB63.toInt(), ThemeFamily.NATURE),
        ThemePreset("mint_jelly", R.string.theme_preset_mint_jelly, 0xFF55BDA7.toInt(), ThemeFamily.NATURE),
        ThemePreset("sea_salt_breeze", R.string.theme_preset_sea_salt_breeze, 0xFF459BAF.toInt(), ThemeFamily.NATURE),
        ThemePreset("rainwashed_celadon", R.string.theme_preset_rainwashed_celadon, 0xFF5A9F97.toInt(), ThemeFamily.NATURE),
        ThemePreset("blueberry_foam", R.string.theme_preset_blueberry_foam, 0xFF758BD3.toInt(), ThemeFamily.DREAM),
        ThemePreset("cloudy_sky", R.string.theme_preset_cloudy_sky, 0xFF75B2DE.toInt(), ThemeFamily.DREAM),
        ThemePreset("lavender_dream", R.string.theme_preset_lavender_dream, 0xFFA18ADE.toInt(), ThemeFamily.DREAM),
        ThemePreset("grape_nebula", R.string.theme_preset_grape_nebula, 0xFF9067C6.toInt(), ThemeFamily.DREAM),
        ThemePreset("moonlit_iris", R.string.theme_preset_moonlit_iris, 0xFF786F9D.toInt(), ThemeFamily.DREAM),
        ThemePreset(
            "rainbow_pride", R.string.theme_preset_rainbow_pride, 0xFFE40303.toInt(), ThemeFamily.PRIDE,
            secondaryArgb = 0xFF008026.toInt(), tertiaryArgb = 0xFF750787.toInt(),
            flagStripes = listOf(
                FlagStripe(0xFFE40303.toInt(), 1), FlagStripe(0xFFFF8C00.toInt(), 1),
                FlagStripe(0xFFFFED00.toInt(), 1), FlagStripe(0xFF008026.toInt(), 1),
                FlagStripe(0xFF004DFF.toInt(), 1), FlagStripe(0xFF750787.toInt(), 1),
            ),
        ),
        ThemePreset(
            "lesbian_pride", R.string.theme_preset_lesbian_pride, 0xFFD52D00.toInt(), ThemeFamily.PRIDE,
            secondaryArgb = 0xFFD162A4.toInt(), tertiaryArgb = 0xFFA30262.toInt(),
            flagStripes = listOf(
                FlagStripe(0xFFD52D00.toInt(), 1), FlagStripe(0xFFEF7627.toInt(), 1),
                FlagStripe(0xFFFF9A56.toInt(), 1), FlagStripe(0xFFFFFFFF.toInt(), 1),
                FlagStripe(0xFFD162A4.toInt(), 1), FlagStripe(0xFFB55690.toInt(), 1),
                FlagStripe(0xFFA30262.toInt(), 1),
            ),
        ),
        ThemePreset(
            "gay_men_pride", R.string.theme_preset_gay_men_pride, 0xFF078D70.toInt(), ThemeFamily.PRIDE,
            secondaryArgb = 0xFF7BADE2.toInt(), tertiaryArgb = 0xFF5049CC.toInt(),
            flagStripes = listOf(
                FlagStripe(0xFF078D70.toInt(), 1), FlagStripe(0xFF26CEAA.toInt(), 1),
                FlagStripe(0xFF98E8C1.toInt(), 1), FlagStripe(0xFFFFFFFF.toInt(), 1),
                FlagStripe(0xFF7BADE2.toInt(), 1), FlagStripe(0xFF5049CC.toInt(), 1),
                FlagStripe(0xFF3D1A78.toInt(), 1),
            ),
        ),
        ThemePreset(
            "bisexual_pride", R.string.theme_preset_bisexual_pride, 0xFFD60270.toInt(), ThemeFamily.PRIDE,
            secondaryArgb = 0xFF9B4F96.toInt(), tertiaryArgb = 0xFF0038A8.toInt(),
            flagStripes = listOf(
                FlagStripe(0xFFD60270.toInt(), 2), FlagStripe(0xFF9B4F96.toInt(), 1),
                FlagStripe(0xFF0038A8.toInt(), 2),
            ),
        ),
        ThemePreset(
            "transgender_pride", R.string.theme_preset_transgender_pride, 0xFF5BCEFA.toInt(), ThemeFamily.PRIDE,
            secondaryArgb = 0xFFF5A9B8.toInt(), tertiaryArgb = 0xFFB6A7D9.toInt(),
            flagStripes = listOf(
                FlagStripe(0xFF5BCEFA.toInt(), 1), FlagStripe(0xFFF5A9B8.toInt(), 1),
                FlagStripe(0xFFFFFFFF.toInt(), 1), FlagStripe(0xFFF5A9B8.toInt(), 1),
                FlagStripe(0xFF5BCEFA.toInt(), 1),
            ),
        ),
    )
    val paletteOptions: List<ThemePaletteOption> = listOf(
        ThemePaletteOption("tonal_spot", PaletteStyle.TonalSpot, R.string.theme_style_tonal_spot, R.string.theme_style_desc_tonal_spot),
        ThemePaletteOption("vibrant", PaletteStyle.Vibrant, R.string.theme_style_vibrant, R.string.theme_style_desc_vibrant),
        ThemePaletteOption("expressive", PaletteStyle.Expressive, R.string.theme_style_expressive, R.string.theme_style_desc_expressive),
        ThemePaletteOption("rainbow", PaletteStyle.Rainbow, R.string.theme_style_rainbow, R.string.theme_style_desc_rainbow),
        ThemePaletteOption("fruit_salad", PaletteStyle.FruitSalad, R.string.theme_style_fruit_salad, R.string.theme_style_desc_fruit_salad),
        ThemePaletteOption("neutral", PaletteStyle.Neutral, R.string.theme_style_neutral, R.string.theme_style_desc_neutral),
    )
    private val presetById = presets.associateBy(ThemePreset::id)
    private val paletteById = paletteOptions.associateBy(ThemePaletteOption::id)
    private val retiredPresetMappings = mapOf(
        "pixel_blue" to "cloudy_sky",
        "material_purple" to "lavender_dream",
        "teal" to "mint_jelly",
        "rose" to "strawberry_cream",
        "amber" to "honey_yuzu",
        "indigo" to "blueberry_foam",
    )
    private val accentHexPattern = Regex("^#[0-9A-Fa-f]{6}$")

    fun preset(id: String): ThemePreset? = presetById[id]
    fun presetAccentArgb(id: String): Int? = preset(id)?.seedArgb
    fun isValidSource(id: String): Boolean = id == "monet" || id == "custom" || preset(id) != null

    /** Retired user preferences still resolve without being offered in the new picker. */
    fun restoreSavedSource(id: String?): String? {
        val mapped = retiredPresetMappings[id] ?: id
        return mapped?.takeIf(::isValidSource)
    }

    fun isValidPaletteStyle(id: String): Boolean = paletteById.containsKey(id)
    fun paletteStyleFor(id: String): PaletteStyle =
        paletteById[id]?.style ?: PaletteStyle.Expressive

    fun normalizeAccentHex(value: String): String? =
        value.trim().takeIf(accentHexPattern::matches)?.uppercase(Locale.ROOT)

    fun parseAccentHex(value: String): Int? {
        val hex = normalizeAccentHex(value)?.substring(1) ?: return null
        val rgb = hex.toLongOrNull(16)?.toInt() ?: return null
        return rgb or -0x1000000
    }

    /** Shared by the actual theme and in-picker light/dark previews. */
    fun generateColorScheme(
        source: String,
        isDark: Boolean,
        style: PaletteStyle,
        customAccentArgb: Int? = null,
    ): ColorScheme {
        val preset = preset(source)
        val seed = preset?.seedArgb ?: customAccentArgb
            ?: presetById.getValue(DEFAULT_SOURCE).seedArgb
        return dynamicColorScheme(
            seedColor = Color(seed),
            isDark = isDark,
            style = style,
            specVersion = ColorSpec.SpecVersion.SPEC_2025,
            primary = preset?.takeIf { it.family == ThemeFamily.PRIDE }?.seedArgb?.let { Color(it) },
            secondary = preset?.secondaryArgb?.let { Color(it) },
            tertiary = preset?.tertiaryArgb?.let { Color(it) },
        )
    }
}
