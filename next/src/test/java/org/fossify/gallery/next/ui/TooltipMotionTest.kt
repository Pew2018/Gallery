package org.fossify.gallery.next.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TooltipMotionTest {

    // 文档 §11.2：Tooltip 入场 300ms，五次缓出 1-(1-t)^5，scale 0.8→1.0。
    @Test
    fun quintOutHitsDocumentedAnchors() {
        assertEquals(0f, quintOut(0f), 0.0001f)
        assertEquals(1f, quintOut(1f), 0.0001f)
        // 1 - 0.5^5 = 1 - 0.03125
        assertEquals(0.96875f, quintOut(0.5f), 0.0001f)
        // 1 - 0.8^5 = 1 - 0.32768
        assertEquals(0.67232f, quintOut(0.2f), 0.0001f)
    }

    @Test
    fun quintOutIsFasterThanQuadraticOut() {
        // 五次缓出起步更快：任意 0<t<1 处都严格大于二次缓出
        for (step in 1..9) {
            val t = step / 10f
            val quint = quintOut(t)
            val inv = 1f - t
            val quad = 1f - inv * inv
            assertTrue("t=$t quint=$quint quad=$quad", quint > quad)
        }
    }

    @Test
    fun quintOutStaysInRangeAndClamps() {
        for (step in 0..100) {
            val v = quintOut(step / 100f)
            assertTrue("t=${step / 100f} 越界: $v", v in 0f..1f)
        }
        assertEquals(0f, quintOut(-0.5f), 0f)
        assertEquals(1f, quintOut(1.5f), 0f)
    }

    @Test
    fun tooltipScaleRunsFromStartScaleToOne() {
        assertEquals(TOOLTIP_START_SCALE, tooltipScale(0f), 0.0001f)
        assertEquals(1f, tooltipScale(1f), 0.0001f)
        // 中点已接近满尺寸（五次缓出特性）
        assertEquals(0.99375f, tooltipScale(0.5f), 0.0001f)
        // 单调不减
        var prev = 0f
        for (step in 0..20) {
            val v = tooltipScale(step / 20f)
            assertTrue("t=${step / 20f} 非单调", v >= prev - 0.00001f)
            prev = v
        }
    }
}
