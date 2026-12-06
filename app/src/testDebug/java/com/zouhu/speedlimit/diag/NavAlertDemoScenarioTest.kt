package com.zouhu.speedlimit.diag

import com.zouhu.speedlimit.domain.engine.NavAlertKind
import com.zouhu.speedlimit.domain.engine.NavAlertResolver
import com.zouhu.speedlimit.domain.model.OverSpeedState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavAlertDemoScenarioTest {

    private fun resolveStep(stepId: String, thresholdPct: Int = 10, midFraction: Float = 0.5f) =
        NavAlertDemoScenario.steps.indexOfFirst { it.id == stepId }.let { idx ->
            require(idx >= 0) { "Missing step $stepId" }
            val step = NavAlertDemoScenario.steps[idx]
            val t = NavAlertDemoScenario.stepStartMs(idx) + (step.durationMs * midFraction).toLong()
            val frame = NavAlertDemoScenario.frameAt(t, thresholdPct)
            frame to NavAlertResolver.resolve(frame.nav, frame.cruise, thresholdPct)
        }

    @Test
    fun `all 8 demo scenarios drive real NavAlertResolver into expected states`() {
        // 1. Plain overspeed without camera/interval: normal, no banner, no severe.
        val (f1, a1) = resolveStep("plain_overspeed")
        assertTrue(f1.nav.speedKmh > NavAlertDemoScenario.ROAD_LIMIT_KMH)
        assertNull(a1.banner)
        assertEquals(OverSpeedState.NORMAL, a1.speedOverState)
        assertFalse(a1.severeAlertActive)

        // 2. Point camera approach: banner expands with countdown, normal speed.
        val (_, a2Start) = resolveStep("point_approach", midFraction = 0.1f)
        val (_, a2End) = resolveStep("point_approach", midFraction = 0.9f)
        assertEquals(NavAlertKind.POINT_CAMERA, a2Start.banner?.kind)
        assertEquals(80, a2Start.banner?.limit)
        assertTrue(a2Start.banner?.distanceText != a2End.banner?.distanceText)
        assertEquals(OverSpeedState.NORMAL, a2Start.speedOverState)
        assertFalse(a2Start.severeAlertActive)

        // 3. Point camera mild overspeed (OVER): red static, no severe.
        val (_, a3) = resolveStep("point_over", thresholdPct = 10)
        assertEquals(OverSpeedState.OVER, a3.speedOverState)
        assertFalse(a3.severeAlertActive)

        // 4. Point camera severe overspeed (SEVERE): severeAlertActive = true.
        val (_, a4) = resolveStep("point_severe", thresholdPct = 10)
        assertEquals(OverSpeedState.SEVERE, a4.speedOverState)
        assertTrue(a4.severeAlertActive)

        // 5. Passed point camera: banner clears, back to NORMAL.
        val (_, a5) = resolveStep("point_passed")
        assertNull(a5.banner)
        assertEquals(OverSpeedState.NORMAL, a5.speedOverState)
        assertFalse(a5.severeAlertActive)

        // 6. Interval approach (<=800m): enter banner shown, avg card hidden.
        val (_, a6) = resolveStep("interval_approach")
        assertEquals(NavAlertKind.INTERVAL_APPROACH, a6.banner?.kind)
        assertEquals("进入区间测速", a6.banner?.label)
        assertEquals(80, a6.banner?.limit)
        assertFalse(a6.intervalAvgVisible)

        // 7a. Interval inside normal: banner = 区间测速, avg card visible & NORMAL.
        val (_, a7a) = resolveStep("interval_inside_normal")
        assertEquals(NavAlertKind.INTERVAL_INSIDE, a7a.banner?.kind)
        assertEquals("区间测速", a7a.banner?.label)
        assertTrue(a7a.intervalAvgVisible)
        assertEquals(OverSpeedState.NORMAL, a7a.intervalAvgState)
        assertFalse(a7a.severeAlertActive)

        // 7b. Interval inside mild OVER: avg card OVER, no severe.
        val (_, a7b) = resolveStep("interval_inside_over", thresholdPct = 10)
        assertTrue(a7b.intervalAvgVisible)
        assertEquals(OverSpeedState.OVER, a7b.intervalAvgState)
        assertFalse(a7b.severeAlertActive)

        // 7c. Interval inside SEVERE avg (with normal instantaneous speed).
        val (_, a7c) = resolveStep("interval_inside_severe", thresholdPct = 10)
        assertTrue(a7c.intervalAvgVisible)
        assertEquals(OverSpeedState.NORMAL, a7c.speedOverState)
        assertEquals(OverSpeedState.SEVERE, a7c.intervalAvgState)
        assertTrue(a7c.severeAlertActive)

        // 8a. Interval ending (remaining <= 500m): label switches to 区间测速结束.
        val (_, a8a) = resolveStep("interval_ending")
        assertEquals(NavAlertKind.INTERVAL_INSIDE, a8a.banner?.kind)
        assertEquals("区间测速结束", a8a.banner?.label)
        assertTrue(a8a.intervalAvgVisible)
        assertEquals(OverSpeedState.NORMAL, a8a.intervalAvgState)
        assertFalse(a8a.severeAlertActive)

        // 8b. Interval exited: everything cleanly collapsed and normal.
        val (_, a8b) = resolveStep("interval_exited")
        assertNull(a8b.banner)
        assertFalse(a8b.intervalAvgVisible)
        assertEquals(OverSpeedState.NORMAL, a8b.speedOverState)
        assertFalse(a8b.severeAlertActive)
    }

    @Test
    fun `demo dynamically adapts to Settings thresholds from 0 percent to 20 percent`() {
        for (pct in listOf(5, 10, 15, 20)) {
            val (_, over) = resolveStep("point_over", thresholdPct = pct)
            val (_, severe) = resolveStep("point_severe", thresholdPct = pct)
            val (_, avgOver) = resolveStep("interval_inside_over", thresholdPct = pct)
            val (_, avgSevere) = resolveStep("interval_inside_severe", thresholdPct = pct)

            assertEquals("point_over @ $pct%", OverSpeedState.OVER, over.speedOverState)
            assertEquals("point_severe @ $pct%", OverSpeedState.SEVERE, severe.speedOverState)
            assertEquals("avg_over @ $pct%", OverSpeedState.OVER, avgOver.intervalAvgState)
            assertEquals("avg_severe @ $pct%", OverSpeedState.SEVERE, avgSevere.intervalAvgState)
        }

        // At 0% threshold, any speed > limit triggers SEVERE immediately.
        val (_, zeroOver) = resolveStep("point_over", thresholdPct = 0)
        assertEquals(OverSpeedState.SEVERE, zeroOver.speedOverState)
        assertTrue(zeroOver.severeAlertActive)

        // End of timeline marks finished cleanly.
        val endFrame = NavAlertDemoScenario.frameAt(NavAlertDemoScenario.totalDurationMs, 10)
        assertTrue(endFrame.finished)
        assertNotNull(endFrame.step)
    }
}
