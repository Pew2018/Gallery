package org.fossify.gallery.next.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every generated palette has to keep the text roles the settings screens use above the
 * WCAG AA body threshold.
 *
 * Why this exists: the screen-orientation picker shipped with a checked label at 1.15:1
 * because the call only overrode the container colours and the content role came from
 * somewhere else. Nothing in the test suite looked at contrast, so the only detector was
 * a screenshot from the device. This covers every preset × palette style × light/dark, so
 * a palette that cannot carry a readable label fails here instead of in a build artifact.
 */
class ThemeContrastTest {

    @Test
    fun everyGeneratedSchemeKeepsBodyTextReadable() {
        val violations = mutableListOf<String>()
        for (preset in ThemeColorUtils.presets) {
            for (option in ThemeColorUtils.paletteOptions) {
                for (dark in listOf(false, true)) {
                    val scheme = ThemeColorUtils.generateColorScheme(
                        source = preset.id,
                        isDark = dark,
                        style = option.style,
                    )
                    val where = "${preset.id}/${option.id}/${if (dark) "dark" else "light"}"
                    fun check(name: String, fg: Color, bg: Color) {
                        val ratio = contrastRatio(fg, bg)
                        if (ratio < AA_BODY) {
                            violations += "$where $name = ${"%.2f".format(ratio)}:1 " +
                                "(${hex(fg)} on ${hex(bg)})"
                        }
                    }
                    // Default and selected states of the orientation picker.
                    check("onSurface/surfaceContainerHighest", scheme.onSurface, scheme.surfaceContainerHighest)
                    check(
                        "onSecondaryContainer/secondaryContainer",
                        scheme.onSecondaryContainer,
                        scheme.secondaryContainer,
                    )
                    // Page text on the page surface, used by every settings page.
                    check("onSurface/surface", scheme.onSurface, scheme.surface)
                    check(
                        "onSurfaceVariant/surfaceContainerHighest",
                        scheme.onSurfaceVariant,
                        scheme.surfaceContainerHighest,
                    )
                }
            }
        }
        assertTrue(
            "Generated palettes below ${AA_BODY}:1 —\n" + violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun contrastRatioIsSymmetricAndBounded() {
        val black = Color(0xFF000000)
        val white = Color(0xFFFFFFFF)
        assertTrue(contrastRatio(black, white) > 20.9)
        assertTrue(contrastRatio(white, black) == contrastRatio(black, white))
        assertTrue(contrastRatio(white, white) == 1.0)
    }

    private fun hex(color: Color): String = "#%06X".format(0xFFFFFF and color.toArgb())

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** WCAG 2.1 relative luminance. */
    private fun relativeLuminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    private companion object {
        /** WCAG AA for body text. */
        const val AA_BODY = 4.5
    }
}
