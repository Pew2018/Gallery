package org.fossify.gallery.next.ui

/**
 * Tooltip 动效纯函数（文档 §11.2 `photos.tooltip.Tooltip$TooltipBehavior`）。
 * 与 Compose 解耦，供 JVM 单测。
 */

/** 入场时长，ms。 */
const val TOOLTIP_SHOW_MS = 300

/** 长按多久后浮现，ms（文档的可选 500ms 延迟）。 */
const val TOOLTIP_DELAY_MS = 500L

/** 入场起始缩放（0.8 → 1.0）。 */
const val TOOLTIP_START_SCALE = 0.8f

/** 累计显示多久后自动消失，ms。 */
const val TOOLTIP_AUTO_HIDE_MS = 1_500L

/**
 * 五次缓出 `1-(1-t)^5`。
 *
 * 比二次缓出（`1-(1-t)^2`）起步更快、尾段更平：t=0.2 时已到 0.67（二次只有 0.36），
 * 所以气泡几乎一出现就接近最终尺寸，只在最后一小段缓慢收尾。
 */
fun quintOut(t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    val inv = 1f - p
    return 1f - inv * inv * inv * inv * inv
}

/** 气泡当前缩放：0.8 → 1.0，按 [quintOut] 缓出。 */
fun tooltipScale(progress: Float): Float =
    TOOLTIP_START_SCALE + (1f - TOOLTIP_START_SCALE) * quintOut(progress)
