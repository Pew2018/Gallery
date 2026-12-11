package org.fossify.gallery.next.editor

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * One colour in HSV. [hue] is degrees 0..360, [saturation] and [value] are 0..1.
 * Hue is kept separate from the ARGB value because the picker has to remember the angle
 * of a fully black or fully white colour: round-tripping those through ARGB collapses the
 * hue to 0 and the wheel thumb jumps to red while the finger is still moving.
 */
data class HsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
) {
    companion object {
        val Red = HsvColor(0f, 1f, 1f)
    }
}

/** HSV → ARGB, fully opaque. Hue wraps; saturation and value clamp. */
fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val chroma = v * s
    val second = chroma * (1f - abs((h / 60f) % 2f - 1f))
    val match = v - chroma
    val r: Float
    val g: Float
    val b: Float
    when {
        h < 60f -> { r = chroma; g = second; b = 0f }
        h < 120f -> { r = second; g = chroma; b = 0f }
        h < 180f -> { r = 0f; g = chroma; b = second }
        h < 240f -> { r = 0f; g = second; b = chroma }
        h < 300f -> { r = second; g = 0f; b = chroma }
        else -> { r = chroma; g = 0f; b = second }
    }
    fun channel(unit: Float): Int = ((unit + match) * 255f).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
}

/** ARGB → HSV. Alpha is ignored; a fully transparent colour reads as black. */
fun argbToHsv(argb: Int): HsvColor {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val hue = when {
        delta < 1e-6f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    return HsvColor(
        hue = ((hue % 360f) + 360f) % 360f,
        saturation = if (max <= 0f) 0f else delta / max,
        value = max,
    )
}

/**
 * `#RGB`, `#RRGGBB`, `RGB` or `RRGGBB` → opaque ARGB. Anything else is null.
 * The hex field accepts what a user types, so the short form is expanded here rather than
 * being rejected as "too short".
 */
fun parseBrushHex(text: String): Int? {
    val raw = text.trim().removePrefix("#").removePrefix("＃")
    val expanded = when (raw.length) {
        3 -> raw.map { "$it$it" }.joinToString("")
        6 -> raw
        else -> return null
    }
    if (!expanded.all { it.isLetterOrDigit() && it.code < 128 }) return null
    val rgb = expanded.toLongOrNull(16) ?: return null
    return (0xFF shl 24) or rgb.toInt()
}

/**
 * Black or white, whichever reads better on [argb]. The swatch check mark and the ring of a
 * selected colour have to survive both a white and a yellow swatch.
 */
fun brushContentOn(argb: Int): Int {
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val luminance = 0.299f * r + 0.587f * g + 0.114f * b
    return if (luminance > 0.6f) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
}

/** `#RRGGBB`, upper-case, no alpha. */
fun formatBrushHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

/**
 * Colours the user picked by hand, most recent first.
 *
 * Process-local on purpose: persisting them would add a field to the settings contract and
 * to the backup payload, which is a product decision rather than part of this pass (D054).
 * The list still survives leaving and re-entering the editor, which is what makes it useful.
 */
internal object BrushPaletteMemory {
    private const val CAPACITY = 5

    private val recent = ArrayDeque<Int>()

    fun recent(): List<Int> = recent.toList()

    fun remember(argb: Int) {
        val opaque = argb or (0xFF shl 24)
        recent.remove(opaque)
        recent.addFirst(opaque)
        while (recent.size > CAPACITY) recent.removeLast()
    }
}
