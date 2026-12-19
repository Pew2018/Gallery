package org.fossify.gallery.next.ui.settings

import androidx.annotation.StringRes
import org.fossify.gallery.next.R

/** Classic Material 2 theme groups, matching TiebaLite's 经典配色 / Material Design 配色 split. */
enum class M2ThemeGroup(@StringRes val titleRes: Int) {
    OXYGEN(R.string.m2_theme_group_oxygen),
    MATERIAL(R.string.m2_theme_group_material),
}

/**
 * One Material 2 color preset. Light and dark seeds are the classic Material 2 / TiebaLite
 * primary values (light seed for light mode, lifted seed for dark mode); the Material 2 palette
 * builder keeps the primary fill at that exact seed and derives the readable accent from it.
 */
data class M2ThemePreset(
    val id: String,
    @StringRes val nameRes: Int,
    val seedArgb: Int,
    val darkSeedArgb: Int,
    val group: M2ThemeGroup,
)

/**
 * Material 2-only color catalog. M3E keeps its own [ThemeColorUtils] pastel/pride presets; M2
 * stores its selection in a separate setting so switching skins never overwrites the other one.
 */
object M2ThemeColorUtils {
    const val DEFAULT_SOURCE = "m2_material_blue"

    val presets: List<M2ThemePreset> = listOf(
        // 经典配色
        M2ThemePreset("m2_oxygen_blue", R.string.m2_theme_preset_oxygen_blue, 0xFF42A5F5.toInt(), 0xFF82C4F8.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_deep_sea_blue", R.string.m2_theme_preset_oxygen_deep_sea_blue, 0xFF0071CD.toInt(), 0xFF57A1DE.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_golden", R.string.m2_theme_preset_oxygen_golden, 0xFFCC6F4E.toInt(), 0xFFDDA08A.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_lemon_yellow", R.string.m2_theme_preset_oxygen_lemon_yellow, 0xFFE6A545.toInt(), 0xFFEEC484.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_grass_green", R.string.m2_theme_preset_oxygen_grass_green, 0xFF7DC22F.toInt(), 0xFFA9D776.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_jade_green", R.string.m2_theme_preset_oxygen_jade_green, 0xFF01998C.toInt(), 0xFF57BCB3.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_charm_purple", R.string.m2_theme_preset_oxygen_charm_purple, 0xFF9575CD.toInt(), 0xFFB9A4DE.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_indigo_blue", R.string.m2_theme_preset_oxygen_indigo_blue, 0xFF3F3DA2.toInt(), 0xFF807FC2.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_sky_blue", R.string.m2_theme_preset_oxygen_sky_blue, 0xFF26C6DA.toInt(), 0xFF70D9E7.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_vigour_red", R.string.m2_theme_preset_oxygen_vigour_red, 0xFFF06292.toInt(), 0xFFF597B7.toInt(), M2ThemeGroup.OXYGEN),
        M2ThemePreset("m2_oxygen_fashion_pink", R.string.m2_theme_preset_oxygen_fashion_pink, 0xFFBA68C8.toInt(), 0xFFD19BDB.toInt(), M2ThemeGroup.OXYGEN),
        // Material Design 配色
        M2ThemePreset("m2_material_blue", R.string.m2_theme_preset_material_blue, 0xFF2196F3.toInt(), 0xFF6CBAF7.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_teal", R.string.m2_theme_preset_material_teal, 0xFF009688.toInt(), 0xFF57BAB0.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_green", R.string.m2_theme_preset_material_green, 0xFF4CAF50.toInt(), 0xFF89CA8C.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_red", R.string.m2_theme_preset_material_red, 0xFFF44336.toInt(), 0xFFF8837A.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_orange", R.string.m2_theme_preset_material_orange, 0xFFFF9800.toInt(), 0xFFFFBB57.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_purple", R.string.m2_theme_preset_material_purple, 0xFF9C27B0.toInt(), 0xFFBE70CB.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_cyan", R.string.m2_theme_preset_material_cyan, 0xFF00BCD4.toInt(), 0xFF57D3E3.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_indigo", R.string.m2_theme_preset_material_indigo, 0xFF3F51B5.toInt(), 0xFF808CCE.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_pink", R.string.m2_theme_preset_material_pink, 0xFFE91E63.toInt(), 0xFFF06A98.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_blue_grey", R.string.m2_theme_preset_material_blue_grey, 0xFF607D8B.toInt(), 0xFF96A9B2.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_deep_orange", R.string.m2_theme_preset_material_deep_orange, 0xFFFF5722.toInt(), 0xFFFF906D.toInt(), M2ThemeGroup.MATERIAL),
        M2ThemePreset("m2_material_light_green", R.string.m2_theme_preset_material_light_green, 0xFF8BC34A.toInt(), 0xFFB2D788.toInt(), M2ThemeGroup.MATERIAL),
    )

    private val presetById = presets.associateBy(M2ThemePreset::id)

    fun preset(id: String): M2ThemePreset? = presetById[id]

    fun isValidSource(id: String): Boolean =
        id == ThemeManager.COLOR_SOURCE_MONET ||
            id == ThemeManager.COLOR_SOURCE_CUSTOM ||
            presetById.containsKey(id)

    fun restoreSavedSource(id: String?): String? = id?.takeIf(::isValidSource)

    fun defaultPreset(): M2ThemePreset =
        preset(DEFAULT_SOURCE) ?: presets.first()
}
