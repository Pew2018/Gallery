package org.fossify.gallery.next.ui

/**
 * Pane width, in dp, from which unselected bottom-bar slots still have room
 * for their text. Narrower panes fall back to icons. This is the width of the
 * pane the bar sits in, not the bar's current content width.
 */
const val NAV_SLOT_LABEL_MIN_WIDTH_DP = 360f

/**
 * Font scale below which unselected slots keep their text. At this scale and
 * above they fall back to icons, matching the other compact layouts.
 */
const val NAV_SLOT_LABEL_MAX_FONT_SCALE = 1.3f

/**
 * Whether one bottom-bar slot draws its text label.
 *
 * - The selected slot always shows its label, next to the filled icon.
 * - An unselected slot shows its label only when [availableWidthDp] is at
 *   least [NAV_SLOT_LABEL_MIN_WIDTH_DP] and [fontScale] is strictly below
 *   [NAV_SLOT_LABEL_MAX_FONT_SCALE]. Otherwise it is icon-only.
 *
 * Positive infinity counts as wide. NaN and any width below the minimum count
 * as narrow. A non-finite font scale counts as large.
 */
fun showNavSlotLabel(
    selected: Boolean,
    availableWidthDp: Float,
    fontScale: Float,
): Boolean {
    if (selected) return true
    val wideEnough = when {
        availableWidthDp.isNaN() -> false
        availableWidthDp == Float.POSITIVE_INFINITY -> true
        else -> availableWidthDp >= NAV_SLOT_LABEL_MIN_WIDTH_DP
    }
    val fontOk = fontScale.isFinite() && fontScale < NAV_SLOT_LABEL_MAX_FONT_SCALE
    return wideEnough && fontOk
}
