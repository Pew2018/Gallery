package org.fossify.gallery.next.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class FlatSliderMathTest {

    @Test
    fun stepValueRoundsToNearestInteger() {
        // h = round((max - min) / tickMarkCount)
        assertEquals(2f, sliderStepValue(0f, 100f, 45), 0.0001f)
        assertEquals(0f, sliderStepValue(0f, 100f, 0), 0f)
        assertEquals(0f, sliderStepValue(10f, 10f, 45), 0f)
    }

    @Test
    fun pxPerUnitSpreadsAcrossTicksMinusOne() {
        // i = (width - padding) / (tickMarkCount - 1)
        assertEquals(10f, sliderPxPerUnit(100f, 20f, 9), 0.0001f)
        assertEquals(0f, sliderPxPerUnit(100f, 0f, 1), 0f)
    }

    @Test
    fun valuePxRoundTrip() {
        val pxPerUnit = 10f
        val step = 2f
        val value = 50f
        val px = sliderValueToPx(value, pxPerUnit, step)
        assertEquals(250f, px, 0.0001f)
        val back = sliderPxToValue(px, pxPerUnit, step)
        assertEquals(value, back, 0.0001f)
        assertEquals(0f, sliderValueToPx(0f, pxPerUnit, step), 0f)
        assertEquals(0f, sliderPxToValue(0f, pxPerUnit, step), 0f)
    }

    @Test
    fun tickAlphaFadesAtHalfWidthAndHalvesEveryTen() {
        val half = 48f
        val fade = 48f
        // 距离 0 → 完全可见（(48-0)/48 = 1）
        assertEquals(1f, sliderTickAlpha(0f, half, fade, tickIndex = 1), 0.0001f)
        // 距离 48（半宽）→ 0
        assertEquals(0f, sliderTickAlpha(48f, half, fade, tickIndex = 1), 0f)
        // 超过半宽 → 0（clamp）
        assertEquals(0f, sliderTickAlpha(60f, half, fade, tickIndex = 1), 0f)
        // 距离 24 → 0.5
        assertEquals(0.5f, sliderTickAlpha(24f, half, fade, tickIndex = 1), 0.0001f)
        // 每 10 的倍数刻度再乘 0.5
        assertEquals(0.5f, sliderTickAlpha(0f, half, fade, tickIndex = 10), 0.0001f)
        assertEquals(0.25f, sliderTickAlpha(24f, half, fade, tickIndex = 20), 0.0001f)
    }

    @Test
    fun directionLockZeroesSmallDeltaAfterThreshold() {
        val width = 400f
        // 首次越过 0 后，偏移 < 5% 宽度（20px）时归零
        assertEquals(0f, sliderDirectionLockedDelta(10f, width, lastNonZeroDeltaPx = 30f), 0f)
        // 偏移 >= 5% 宽度时保留
        assertEquals(25f, sliderDirectionLockedDelta(25f, width, lastNonZeroDeltaPx = 30f), 0f)
        // 还没有 lastNonZeroDelta 时不锁（首次移动）
        assertEquals(10f, sliderDirectionLockedDelta(10f, width, lastNonZeroDeltaPx = 0f), 0f)
    }
}
