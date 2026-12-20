package org.fossify.gallery.next.ui.settings

import androidx.annotation.StringRes
import org.fossify.gallery.next.R

/**
 * One Fluent brand color preset. Fluent is a single-brand-hue system, so a preset is just a
 * seed ARGB: [org.fossify.gallery.next.ui.buildFluentBrandRamp] derives the 16-step brand ramp
 * (Color10 darkest … Color160 lightest) from it for both light and dark mode.
 */
data class FluentThemePreset(
    val id: String,
    @param:StringRes val nameRes: Int,
    val seedArgb: Int,
)

/**
 * Fluent-only color catalog (8 curated presets + custom HEX). Kept separate from M3E's
 * [ThemeColorUtils] and M2's [M2ThemeColorUtils]; the selection is stored in its own
 * `fluentThemeColorSource` field so switching skins never overwrites another skin's color.
 */
object FluentThemeColorUtils {
    const val DEFAULT_SOURCE = "fluent_blue"

    val presets: List<FluentThemePreset> = listOf(
        FluentThemePreset("fluent_blue", R.string.fluent_preset_blue, 0xFF0F6CBD.toInt()),
        FluentThemePreset("fluent_teal", R.string.fluent_preset_teal, 0xFF038387.toInt()),
        FluentThemePreset("fluent_green", R.string.fluent_preset_green, 0xFF107C10.toInt()),
        FluentThemePreset("fluent_purple", R.string.fluent_preset_purple, 0xFF5C2E91.toInt()),
        FluentThemePreset("fluent_orange", R.string.fluent_preset_orange, 0xFFCA5010.toInt()),
        FluentThemePreset("fluent_red", R.string.fluent_preset_red, 0xFFC50F1F.toInt()),
        FluentThemePreset("fluent_pink", R.string.fluent_preset_pink, 0xFFE3008C.toInt()),
        FluentThemePreset("fluent_indigo", R.string.fluent_preset_indigo, 0xFF4F52B2.toInt()),
    )

    private val presetById = presets.associateBy(FluentThemePreset::id)

    fun preset(id: String): FluentThemePreset? = presetById[id]

    /** Fluent offers the 8 curated presets plus custom HEX (no wallpaper monet source). */
    fun isValidSource(id: String): Boolean =
        id == ThemeManager.COLOR_SOURCE_CUSTOM || presetById.containsKey(id)

    fun restoreSavedSource(id: String?): String? = id?.takeIf(::isValidSource)

    fun defaultPreset(): FluentThemePreset =
        preset(DEFAULT_SOURCE) ?: presets.first()

    /** Seed for [source]; custom falls back to [customAccentArgb], then to the default preset. */
    fun seedArgbFor(source: String, customAccentArgb: Int? = null): Int {
        if (source == ThemeManager.COLOR_SOURCE_CUSTOM && customAccentArgb != null) {
            return customAccentArgb
        }
        return preset(source)?.seedArgb ?: defaultPreset().seedArgb
    }
}
