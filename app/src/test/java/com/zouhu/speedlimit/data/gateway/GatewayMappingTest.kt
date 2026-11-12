package com.zouhu.speedlimit.data.gateway

import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.RoadData
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class GatewayMappingTest {
    private val now = 1_800_000_000_000L

    @Test fun `maps only normalized road camera lane and interval fields`() {
        val json = """{
          "schemaVersion":1,"coordType":"gcj02","capabilities":{"lanes":true},
          "road":{"roadId":"road-1","pathId":"path-1","roadName":"Test Road",
          "speedLimit":80,"speedLimitType":1,"cameraAhead":true,"cameraType":"INTERVAL",
          "distanceToCameraM":125.5,"confidence":0.8,"dataVersion":"v2","timestampMs":$now,"isValid":true,
          "cameras":[{"type":"SPEED","speedLimit":60,"priority":3,"latitude":31.0,"longitude":121.0,
          "linkId":"link-1","offsetM":2.5,"distanceM":125.5}],
          "lanes":[{"directions":["STRAIGHT","LEFT"],"validityPeriod":"07:00-09:00"}],
          "interval":{"phase":"INSIDE","distanceToStartM":0,"traveledM":400,"elapsedS":20,"avgKmh":72,"lengthM":1000}}
        }"""
        val road = Json.decodeFromString<GatewayResponse>(json).toRoadData(now)
        assertEquals("road-1", road.roadId)
        assertEquals("path-1", road.pathId)
        assertEquals("Test Road", road.roadName)
        assertEquals(80, road.speedLimit)
        assertEquals(1, road.speedLimitType)
        assertEquals(CameraType.INTERVAL, road.cameraType)
        assertTrue(road.cameraAhead)
        assertEquals(125.5, road.distanceToCameraM, 0.0)
        assertEquals("v2", road.dataVersion)
        assertEquals(0.8, road.confidence, 0.0)
        assertEquals(CameraType.SPEED, road.cameras.single().type)
        assertEquals(60, road.cameras.single().speedLimit)
        assertEquals("link-1", road.cameras.single().linkId)
        assertEquals(setOf(LaneDirection.STRAIGHT, LaneDirection.LEFT), road.lanes.single().directions)
        assertEquals("07:00-09:00", road.lanes.single().validityPeriod)
        assertEquals(IntervalPhase.INSIDE, road.interval.phase)
        assertEquals(600.0, road.interval.remainingM, 0.0)
        assertEquals(20.0, road.interval.elapsedS, 0.0)
        assertEquals(72.0, road.interval.avgKmh, 0.0)
    }

    @Test fun `unknown limit stays unknown with no inferred camera limit`() {
        for (limit in listOf(null, 0, -1)) {
            val road = GatewayRoad(speedLimit = limit, cameras = listOf(GatewayCamera(speedLimit = 80)),
                timestampMs = now, isValid = true).toRoadData(now)
            assertFalse(road.limitKnown)
            assertNull(road.speedLimit)
            assertTrue(road.isValid)
        }
    }

    @Test fun `expired future invalid and missing timestamps never surface stale road data`() {
        for (timestamp in listOf(0L, now - 15_000, now + 1)) {
            assertEquals(RoadData(), GatewayRoad(speedLimit = 80, timestampMs = timestamp, isValid = true).toRoadData(now))
        }
        assertEquals(RoadData(), GatewayRoad(speedLimit = 80, timestampMs = now, isValid = false).toRoadData(now))
    }

    @Test fun `new enum names safely degrade instead of inventing known guidance`() {
        val road = GatewayRoad(timestampMs = now, isValid = true, cameraType = "FUTURE_TYPE",
            lanes = listOf(GatewayLane(setOf("FUTURE_DIRECTION")))).toRoadData(now)
        assertEquals(CameraType.OTHER, road.cameraType)
        assertEquals(setOf(LaneDirection.EMPTY), road.lanes.single().directions)
    }

    @Test fun `rejects wrong version or coordinates`() {
        for (response in listOf(GatewayResponse(2, "gcj02", GatewayRoad(timestampMs = now)),
            GatewayResponse(1, "wgs84", GatewayRoad(timestampMs = now)))) {
            try { response.toRoadData(now); fail("Expected unsupported schema") }
            catch (_: IllegalArgumentException) { }
        }
    }
}
