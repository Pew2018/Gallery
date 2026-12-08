package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerPinchTest {

    @Test
    fun stepScaleDiscardsOutOfRangeIncrements() {
        assertEquals(1f, stepScale(1f, 0.5f), 0f)
        // 上界 10：10*1.1=11 越界，丢弃
        assertEquals(10f, stepScale(10f, 1.1f), 0f)
        // 下限是适应屏幕：缩到 1 可以，再小的增量整段丢弃
        assertEquals(1f, stepScale(1f, 0.8f), 0f)
        assertEquals(1f, stepScale(2f, 0.5f), 0.0001f)
        assertEquals(2f, stepScale(2f, 0.4f), 0f)
        assertEquals(8f, stepScale(4f, 2f), 0.0001f)
        assertEquals(4f, stepScale(4f, 0.1f), 0f)
    }

    @Test
    fun stepScaleAllowsUpToTenTimes() {
        // 8→9 在 10 上界内，应通过（旧上界 8 会丢弃）
        assertEquals(9f, stepScale(8f, 9f / 8f), 0.0001f)
        // 9→10 仍在界内
        assertEquals(10f, stepScale(9f, 10f / 9f), 0.0001f)
        // 10→10.5 越界丢弃
        assertEquals(10f, stepScale(10f, 1.05f), 0f)
    }
}
