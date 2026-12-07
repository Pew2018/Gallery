package org.fossify.gallery.next.viewer

import androidx.compose.animation.core.CubicBezierEasing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerSettleTest {

    @Test
    fun decelerateIsQuadraticEaseOut() {
        assertEquals(0f, decelerate(0f), 0f)
        assertEquals(1f, decelerate(1f), 0f)
        assertEquals(0.75f, decelerate(0.5f), 0.0001f)
    }

    @Test
    fun bezierControlPointsMatchObservedCurves() {
        assertEquals(0.042f, FastSettleBezier.x1, 0f)
        assertEquals(0.194f, FastSettleBezier.y1, 0f)
        assertEquals(0.282f, FastSettleBezier.x2, 0f)
        assertEquals(1f, FastSettleBezier.y2, 0f)
        assertEquals(0.402f, SlowSettleBezier.x1, 0f)
        assertEquals(0.003f, SlowSettleBezier.y1, 0f)
        assertEquals(0.198f, SlowSettleBezier.x2, 0f)
        assertEquals(0.998f, SlowSettleBezier.y2, 0f)
    }

    // 文档 §7.4 的 201 点 LUT 采样表（t=0.1/0.2/0.3/0.5/0.7/0.9）。
    // 文档已把 LUT 反解为等价三次贝塞尔，故用运行时同款 CubicBezierEasing 求值，
    // 容差 0.005 吸收文档反解时约 0.0004 的舍入误差。
    @Test
    fun slowSettleCurveMatchesDocLut() {
        val easing = CubicBezierEasing(
            SlowSettleBezier.x1, SlowSettleBezier.y1,
            SlowSettleBezier.x2, SlowSettleBezier.y2,
        )
        val doc = listOf(0.026f, 0.134f, 0.367f, 0.776f, 0.938f, 0.994f)
        val ts = listOf(0.1f, 0.2f, 0.3f, 0.5f, 0.7f, 0.9f)
        ts.zip(doc).forEach { (t, expected) ->
            assertEquals("fmj t=$t", expected, easing.transform(t), 0.005f)
        }
    }

    @Test
    fun fastSettleCurveMatchesDocLut() {
        val easing = CubicBezierEasing(
            FastSettleBezier.x1, FastSettleBezier.y1,
            FastSettleBezier.x2, FastSettleBezier.y2,
        )
        val doc = listOf(0.304f, 0.500f, 0.645f, 0.839f, 0.947f, 0.995f)
        val ts = listOf(0.1f, 0.2f, 0.3f, 0.5f, 0.7f, 0.9f)
        ts.zip(doc).forEach { (t, expected) ->
            assertEquals("fmk t=$t", expected, easing.transform(t), 0.005f)
        }
    }

    @Test
    fun equalityAtThresholdUsesSlowSettle() {
        assertFalse(useFastSettle(450f, 450f))
        assertFalse(useFastSettle(-450f, 450f))
        assertTrue(useFastSettle(451f, 450f))
        assertTrue(useFastSettle(-451f, 450f))
        assertEquals(SlowSettleBezier, settleBezier(450f, 450f))
        assertEquals(FastSettleBezier, settleBezier(451f, 450f))
    }

    @Test
    fun dismissVelocityContinuesTowardTheCell() {
        assertEquals(0f, dismissProgressVelocity(0f, 60f), 0.0001f)
        assertEquals(-2f, dismissProgressVelocity(120f, 60f), 0.0001f)
        assertEquals(-2f, dismissProgressVelocity(-120f, 60f), 0.0001f)
        assertEquals(0f, dismissProgressVelocity(120f, 0f), 0.0001f)
    }

    @Test
    fun settleFlightStartsOnTheFingerAndKeepsSpeed() {
        val linear: (Float) -> Float = { it }
        assertEquals(1f, settleFlightProgress(1f, 0f, 150, linear, 0f), 0.0001f)
        val earlyStill = settleFlightProgress(1f, 15f, 150, linear, 0f)
        val earlyFast = settleFlightProgress(1f, 15f, 150, linear, -8f)
        assertTrue(earlyFast < earlyStill)
        assertEquals(0f, settleFlightProgress(1f, 150f, 150, linear, -8f), 0.0001f)
        assertEquals(0f, settleFlightProgress(1f, 200f, 150, linear, -8f), 0.0001f)
    }

    @Test
    fun closeLandingIsFrozenAtCommit() {
        val live = ViewerRect(10f, 20f, 110f, 120f)
        val open = ViewerRect(200f, 300f, 300f, 400f)
        val moved = ViewerRect(400f, 500f, 500f, 600f)
        val frozen = freezeCloseLanding(live, open)
        assertSame(live, frozen)
        // Mid-flight grid motion must not replace the captured landing.
        assertSame(frozen, freezeCloseLanding(frozen, moved))
        assertSame(open, freezeCloseLanding(null, open))
        assertSame(open, freezeCloseLanding(ViewerRect.Zero, open))
        assertNull(freezeCloseLanding(null, null))
    }

    @Test
    fun closeElevationRampsLinearlyToEightDp() {
        assertEquals(0f, closeElevationDp(0f), 0f)
        assertEquals(4f, closeElevationDp(112.5f), 0.0001f)
        assertEquals(8f, closeElevationDp(225f), 0.0001f)
        // 超过 225ms 保持 8dp，不继续增长
        assertEquals(8f, closeElevationDp(300f), 0f)
        assertEquals(8f, closeElevationDp(1000f), 0f)
    }

    // 文档 §11.1：程序化翻页 600ms + AccelerateDecelerate。
    // AccelerateDecelerateInterpolator = cos((t+1)π)/2 + 0.5，关于中点对称：
    // t=0.5 时进度刚好 0.5（速度最大），不是 1；t=0.75 才到 0.8536。
    @Test
    fun accelerateDecelerateStartsAndEndsAtRest() {
        assertEquals(0f, accelerateDecelerate(0f), 0.0001f)
        assertEquals(1f, accelerateDecelerate(1f), 0.0001f)
        assertEquals(0.5f, accelerateDecelerate(0.5f), 0.0001f)
        assertEquals(0.8536f, accelerateDecelerate(0.75f), 0.0001f)
        assertEquals(0.1464f, accelerateDecelerate(0.25f), 0.0001f)
    }

    @Test
    fun accelerateDecelerateIsSymmetricAndHasNoOvershoot() {
        // 关于中点对称：f(t) + f(1-t) == 1
        for (step in 0..10) {
            val t = step / 10f
            assertEquals(1f, accelerateDecelerate(t) + accelerateDecelerate(1f - t), 0.0001f)
        }
        // 无过冲：全程落在 [0,1]
        for (step in 0..100) {
            val v = accelerateDecelerate(step / 100f)
            assertTrue("t=${step / 100f} 越界: $v", v in 0f..1f)
        }
        // 越界输入被 clamp
        assertEquals(0f, accelerateDecelerate(-1f), 0f)
        assertEquals(1f, accelerateDecelerate(2f), 0f)
    }

    // 文档 §11.1：Ken Burns 10s，scale 1.0↔1.1，随机 pivot。
    @Test
    fun kenBurnsScaleRampsInThenOut() {
        assertEquals(1f, kenBurnsScale(0f), 0.0001f)
        // 中点达到最大 1.1
        assertEquals(1.1f, kenBurnsScale(0.5f), 0.0001f)
        // 一轮结束回到 1.0
        assertEquals(1f, kenBurnsScale(1f), 0.0001f)
        // 全程不超出 [1.0, 1.1]
        for (step in 0..100) {
            val v = kenBurnsScale(step / 100f)
            assertTrue("t=${step / 100f} 越界: $v", v in 1f..1.1f)
        }
    }

    @Test
    fun kenBurnsScaleIsSymmetricAboutHalf() {
        for (step in 0..10) {
            val t = step / 10f
            assertEquals(kenBurnsScale(t), kenBurnsScale(1f - t), 0.0001f)
        }
        // 越界 clamp
        assertEquals(1f, kenBurnsScale(-1f), 0f)
        assertEquals(1f, kenBurnsScale(2f), 0f)
    }

    @Test
    fun kenBurnsPivotIsStablePerSeedAndAvoidsEdges() {
        val a = kenBurnsPivot(42)
        val b = kenBurnsPivot(42)
        // 同 seed 稳定
        assertEquals(a.first, b.first, 0f)
        assertEquals(a.second, b.second, 0f)
        // 收敛在中间 60%，不贴边
        for (seed in listOf(0, 1, 7, 42, 999, Int.MAX_VALUE, Int.MIN_VALUE)) {
            val (x, y) = kenBurnsPivot(seed)
            assertTrue("seed=$seed x=$x", x in 0.2f..0.8f)
            assertTrue("seed=$seed y=$y", y in 0.2f..0.8f)
        }
        // 不同 seed 一般不同（抽查两个）
        assertTrue(kenBurnsPivot(1) != kenBurnsPivot(2))
    }
}
