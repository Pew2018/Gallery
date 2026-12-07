package org.fossify.gallery.next.editor

import kotlin.math.abs
import kotlin.math.round

/**
 * FlatSlider 几何与淡出的纯函数（文档 `07-widgets/flat-slider.md`）。
 * 与 Compose 解耦，供 JVM 单测；UI 层（FlatSlider composable）只做绘制与动画。
 */

/** 每段值：h = round((max - min) / tickMarkCount)。 */
fun sliderStepValue(min: Float, max: Float, tickMarkCount: Int): Float =
    if (tickMarkCount <= 0) 0f else round((max - min) / tickMarkCount)

/** 每单位像素：i = (width - padding) / (tickMarkCount - 1)。 */
fun sliderPxPerUnit(widthPx: Float, paddingPx: Float, tickMarkCount: Int): Float =
    if (tickMarkCount <= 1) 0f else (widthPx - paddingPx) / (tickMarkCount - 1)

/** 值 → 像素：px = v / h * i（值除以每段值，再乘每段像素）。 */
fun sliderValueToPx(value: Float, pxPerUnit: Float, stepValue: Float): Float =
    if (stepValue == 0f) 0f else value / stepValue * pxPerUnit

/** 像素 → 值：v = px / i * h。 */
fun sliderPxToValue(px: Float, pxPerUnit: Float, stepValue: Float): Float =
    if (pxPerUnit == 0f) 0f else px / pxPerUnit * stepValue

/**
 * 刻度淡出透明度：alpha = clamp01((半宽 - 距离) / fadeDistance)，
 * 每 10 的倍数刻度再乘 0.5。
 *
 * @param distancePx 刻度到中心（当前值）的像素距离
 * @param halfWidthPx 可绘制半宽
 * @param fadeDistancePx 淡出半径（文档 48dp）
 * @param tickIndex 刻度索引（决定是否 ×0.5）
 */
fun sliderTickAlpha(
    distancePx: Float,
    halfWidthPx: Float,
    fadeDistancePx: Float,
    tickIndex: Int,
): Float {
    val base = ((halfWidthPx - distancePx) / fadeDistancePx).coerceIn(0f, 1f)
    return if (tickIndex % 10 == 0) base * 0.5f else base
}

/**
 * 拖拽方向锁：首次越过 0 后，若本次偏移小于 5% 宽度，则把增量归零（防抖）。
 * 返回本次实际生效的增量。
 */
fun sliderDirectionLockedDelta(
    deltaPx: Float,
    widthPx: Float,
    lastNonZeroDeltaPx: Float,
): Float {
    val threshold = widthPx * 0.05f
    return if (abs(deltaPx) < threshold && lastNonZeroDeltaPx != 0f) 0f else deltaPx
}
