package org.fossify.gallery.next.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Font scale as three tiers (D059).
 *
 * `sp` grows with the system font size but `dp` does not, so every row built as
 * "text plus a fixed height" clips at 1.3x and is unreadable at 2x. Rather than let each
 * screen invent its own thresholds, the whole app asks this one value.
 */
enum class FontTier {
    /** Normal, and up to just below 1.3x. */
    Compact,

    /** 1.3x to just below 1.5x: text fits, rows need a little air. */
    Comfortable,

    /** 1.5x and above: multi-line labels, stacked labels, taller rows. */
    Large,
    ;

    /** Rows that stack a title over a subtitle need two text lines at this tier. */
    val stacksText: Boolean get() = this == Large
}

fun fontTierFor(fontScale: Float): FontTier = when {
    fontScale >= 1.5f -> FontTier.Large
    fontScale >= 1.3f -> FontTier.Comfortable
    else -> FontTier.Compact
}

@Composable
fun rememberFontTier(): FontTier {
    val scale = LocalDensity.current.fontScale
    return fontTierFor(scale)
}

/**
 * Row height for a "icon + label" control. Grows in tiers rather than by scaling the dp
 * linearly: a 2.0x linear growth would waste half the screen on padding.
 */
fun tieredRowHeight(tier: FontTier, compact: Dp = 48.dp): Dp = when (tier) {
    FontTier.Compact -> compact
    FontTier.Comfortable -> compact + 4.dp
    FontTier.Large -> compact + 8.dp
}

/** Viewer bottom bar cell: 64dp normally, taller when a two-line label is needed. */
fun viewerBarHeight(tier: FontTier): Dp = when (tier) {
    FontTier.Compact -> 64.dp
    FontTier.Comfortable -> 72.dp
    FontTier.Large -> 80.dp
}

/** Editor control row: 48dp normally; the panel height follows from four of these. */
fun editorRowHeight(tier: FontTier): Dp = tieredRowHeight(tier, 48.dp)

/** Picker row: 56dp normally, since it always shows a subtitle. */
fun pickerRowHeightFor(tier: FontTier): Dp = when (tier) {
    FontTier.Compact -> 56.dp
    FontTier.Comfortable -> 64.dp
    FontTier.Large -> 72.dp
}

/** Label column in the editor panel; stacked above the control at the largest tier. */
fun editorLabelWidth(tier: FontTier): Dp = if (tier.stacksText) 0.dp else 64.dp
