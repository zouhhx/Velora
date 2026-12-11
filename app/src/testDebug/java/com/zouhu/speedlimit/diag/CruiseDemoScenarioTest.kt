package com.zouhu.speedlimit.diag

import com.zouhu.speedlimit.domain.engine.TrafficLightResolver
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.OverSpeedState
import com.zouhu.speedlimit.domain.model.TrafficLightInfo
import com.zouhu.speedlimit.domain.model.TrafficLightState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CruiseDemoScenarioTest {
    private val anchorMs = 1_700_000_000_000L

    private fun frameOf(stepId: String, thresholdPct: Int = 10, fraction: Float = 0.5f): CruiseDemoFrame {
        val idx = CruiseDemoScenario.steps.indexOfFirst { it.id == stepId }
        require(idx >= 0) { "Missing step $stepId" }
        val step = CruiseDemoScenario.steps[idx]
        val t = CruiseDemoScenario.stepStartMs(idx) + (step.durationMs * fraction).toLong()
        return CruiseDemoScenario.frameAt(
            elapsedMs = t,
            thresholdPct = thresholdPct,
            stepAnchorEpochMs = anchorMs,
        )
    }

    @Test
    fun `covers searching placeholder, overspeed states, cameras, interval, lights, lanes, and max concurrency`() {
        // 1. Searching -> live speed + road limit
        val searching = frameOf("searching_to_live", fraction = 0.2f)
        assertFalse(searching.uiState.showSpeed)
        assertNull(searching.uiState.limit)

        val live = frameOf("searching_to_live", fraction = 0.8f)
        assertTrue(live.uiState.showSpeed)
        assertEquals(52, live.uiState.speedKmh)
        assertEquals(60, live.uiState.limit)

        // 2. Plain overspeed without camera/interval never marks red
        val plain = frameOf("plain_overspeed")
        assertTrue(plain.uiState.speedKmh > 80)
        assertEquals(OverSpeedState.NORMAL, plain.uiState.overSpeed)
        assertFalse(plain.severeAlertActive)

        // 3 & 4. Point camera OVER & SEVERE driven strictly by camera limit (60 != road 80)
        val over = frameOf("point_camera_over", thresholdPct = 10)
        assertTrue(over.uiState.cameraAhead)
        assertEquals(80, over.uiState.limit)
        assertEquals(60, over.uiState.cameraLimit)
        assertTrue(over.uiState.speedKmh in 61..66)
        assertEquals(OverSpeedState.OVER, over.uiState.overSpeed)
        assertFalse(over.severeAlertActive)

        val severe = frameOf("point_camera_severe", thresholdPct = 10)
        assertTrue(severe.uiState.speedKmh in 67..79)
        assertEquals(OverSpeedState.SEVERE, severe.uiState.overSpeed)
        assertTrue(severe.severeAlertActive)

        // 5. Lanes + single traffic light phase transition (GREEN -> YELLOW -> RED)
        val singleLight = frameOf("lanes_and_single_light")
        assertEquals(4, singleLight.uiState.lanes.size)
        val tl = singleLight.uiState.trafficLight
        assertNotNull(tl)
        assertEquals(TrafficLightState.GREEN, TrafficLightResolver.resolve(tl!!, anchorMs)?.state)
        assertEquals(TrafficLightState.YELLOW, TrafficLightResolver.resolve(tl, anchorMs + 2_500L)?.state)
        assertEquals(TrafficLightState.RED, TrafficLightResolver.resolve(tl, anchorMs + 4_500L)?.state)

        // 6. 5 lanes + 3-direction traffic light (RED / GREEN / FLASHING_YELLOW) + 40 km/h limit
        val multi = frameOf("wide_lanes_and_multi_light")
        assertEquals(40, multi.uiState.limit)
        assertEquals(5, multi.uiState.lanes.size)
        val dirs = multi.uiState.trafficLight?.directions.orEmpty()
        assertEquals(3, dirs.size)
        val dirStates = dirs.map {
            TrafficLightResolver.resolve(
                TrafficLightInfo(distanceM = 160.0, timestampMs = anchorMs, phases = it.phases),
                anchorMs,
            )?.state
        }
        assertEquals(
            listOf(TrafficLightState.RED, TrafficLightState.GREEN, TrafficLightState.FLASHING_YELLOW),
            dirStates,
        )

        // 7 & 8. Interval approach -> inside (NORMAL / OVER / SEVERE)
        val approach = frameOf("interval_approach")
        assertEquals(IntervalPhase.APPROACH, approach.uiState.interval.phase)
        assertEquals("进入区间测速", approach.uiState.cameraLabel)
        assertFalse(approach.uiState.intervalAvgVisible)

        val insideNormal = frameOf("interval_inside_normal")
        assertEquals(IntervalPhase.INSIDE, insideNormal.uiState.interval.phase)
        assertTrue(insideNormal.uiState.intervalAvgVisible)
        assertEquals(OverSpeedState.NORMAL, insideNormal.uiState.intervalAvg)
        assertFalse(insideNormal.severeAlertActive)

        val insideOver = frameOf("interval_inside_over", thresholdPct = 10)
        assertEquals(OverSpeedState.OVER, insideOver.uiState.intervalAvg)
        assertFalse(insideOver.severeAlertActive)

        val insideSevere = frameOf("interval_inside_severe", thresholdPct = 10)
        assertEquals(OverSpeedState.NORMAL, insideSevere.uiState.overSpeed)
        assertEquals(OverSpeedState.SEVERE, insideSevere.uiState.intervalAvg)
        assertTrue(insideSevere.severeAlertActive)

        // 9a. Realistic max concurrency (avg + 5 lanes + interval capsule, no light)
        val realisticMax = frameOf("realistic_max_concurrent", thresholdPct = 10)
        assertEquals(80, realisticMax.uiState.limit)
        assertTrue(realisticMax.uiState.intervalAvgVisible)
        assertEquals(5, realisticMax.uiState.lanes.size)
        assertTrue(realisticMax.uiState.cameraAhead)
        assertNull(realisticMax.uiState.trafficLight)

        // 9b. Max-density concurrent stress stage has ALL home cruise elements visible together
        val maxDensity = frameOf("max_density_concurrent", thresholdPct = 10)
        assertEquals(80, maxDensity.uiState.limit)
        assertTrue(maxDensity.uiState.intervalAvgVisible)
        assertEquals(OverSpeedState.OVER, maxDensity.uiState.overSpeed)
        assertEquals(OverSpeedState.SEVERE, maxDensity.uiState.intervalAvg)
        assertTrue(maxDensity.severeAlertActive)
        assertEquals(5, maxDensity.uiState.lanes.size)
        assertTrue(maxDensity.uiState.cameraAhead)
        assertEquals(CameraType.INTERVAL, maxDensity.uiState.cameraType)
        assertEquals(3, maxDensity.uiState.trafficLight?.directions?.size)

        // 10. Exit stage restores clean cruising state with 120 km/h highway limit
        val exit = frameOf("interval_exit_clean")
        assertEquals(120, exit.uiState.limit)
        assertFalse(exit.uiState.cameraAhead)
        assertFalse(exit.uiState.intervalAvgVisible)
        assertTrue(exit.uiState.lanes.isEmpty())
        assertNull(exit.uiState.trafficLight)
        assertEquals(OverSpeedState.NORMAL, exit.uiState.overSpeed)
        assertFalse(exit.severeAlertActive)
    }

    @Test
    fun `adapts dynamically across Settings thresholds 0 to 20 percent`() {
        for (pct in listOf(5, 10, 15, 20)) {
            assertEquals(OverSpeedState.OVER, frameOf("point_camera_over", pct).uiState.overSpeed)
            assertEquals(OverSpeedState.SEVERE, frameOf("point_camera_severe", pct).uiState.overSpeed)
            assertEquals(OverSpeedState.OVER, frameOf("interval_inside_over", pct).uiState.intervalAvg)
            assertEquals(OverSpeedState.SEVERE, frameOf("interval_inside_severe", pct).uiState.intervalAvg)
        }
        val zeroPct = frameOf("point_camera_over", thresholdPct = 0)
        assertEquals(OverSpeedState.SEVERE, zeroPct.uiState.overSpeed)
        assertTrue(zeroPct.severeAlertActive)

        val end = CruiseDemoScenario.frameAt(CruiseDemoScenario.totalDurationMs, thresholdPct = 10)
        assertTrue(end.finished)
    }
}
