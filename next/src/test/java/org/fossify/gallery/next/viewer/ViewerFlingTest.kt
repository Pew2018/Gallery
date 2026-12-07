package org.fossify.gallery.next.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewerFlingTest {

    // 文档 §6.3 金值表：位移 ∝ v²（v²/8000 px），时长 ∝ v（0.25·v ms）。
    // 修正记录 §14.2 第 1 条专门强调"早期写成线性，实际是平方"。
    @Test
    fun durationMatchesDocGoldTable() {
        assertEquals(125f, flingDurationMs(500f), 0.0001f)
        assertEquals(250f, flingDurationMs(1000f), 0.0001f)
        assertEquals(500f, flingDurationMs(2000f), 0.0001f)
        assertEquals(1000f, flingDurationMs(4000f), 0.0001f)
    }

    @Test
    fun distanceMatchesDocGoldTable() {
        // 文档 §6.3 表：500→31, 1000→125, 2000→500, 4000→2000（px）。
        // 其中 500 行的 "31" 是 v²/8000=31.25 的显示舍入；其余三行是精确值。
        assertEquals(31.25f, flingDistancePx(500f), 0.001f)
        assertEquals(125f, flingDistancePx(1000f), 0.001f)
        assertEquals(500f, flingDistancePx(2000f), 0.001f)
        assertEquals(2000f, flingDistancePx(4000f), 0.001f)
    }

    @Test
    fun distanceIsQuadraticNotLinear() {
        // 线性模型在 500px/s 会给 125px（远 4 倍），在 4000px/s 给 1000px（近一半）。
        // 平方模型必须分别落到 31px / 2000px。
        assertEquals(31.25f, flingDistancePx(500f), 0.001f)
        assertEquals(2000f, flingDistancePx(4000f), 0.001f)
    }

    @Test
    fun linearDecelerationInvariant() {
        // 线性减速（v→0）的判据：平均速度 = v/2，即 distance/duration×1000 == v/2。
        // 平方位移 + 线性时长必须同时满足这一点，否则曲线不是恒定减速度。
        for (v in listOf(500f, 1000f, 2000f, 4000f, 8000f)) {
            val avgSpeed = flingDistancePx(v) / flingDurationMs(v) * 1000f
            assertEquals(v / 2f, avgSpeed, 0.001f)
        }
    }

    @Test
    fun zeroAndNegativeVelocity() {
        assertEquals(0f, flingDurationMs(0f), 0f)
        assertEquals(0f, flingDistancePx(0f), 0f)
        // 位移与时长均只依赖 |v|，负速度应与正速度对称
        assertEquals(flingDurationMs(2000f), flingDurationMs(-2000f), 0f)
        assertEquals(flingDistancePx(2000f), flingDistancePx(-2000f), 0f)
    }

    @Test
    fun extremeVelocityDoesNotOverflow() {
        // 8000 px/s → 8000px，屏幕级位移，验证 Float 运算不溢出、不产生 NaN。
        val d = flingDistancePx(8000f)
        assertEquals(8000f, d, 0.01f)
        assertEquals(false, d.isNaN())
        assertEquals(false, d.isInfinite())
    }
}
