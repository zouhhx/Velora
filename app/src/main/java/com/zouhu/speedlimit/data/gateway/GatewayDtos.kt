package com.zouhu.speedlimit.data.gateway

import com.zouhu.speedlimit.domain.model.CameraInfo
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.IntervalSnapshot
import com.zouhu.speedlimit.domain.model.Lane
import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.RoadData
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

const val GATEWAY_FRESHNESS_MS = 15_000L

fun isFresh(timestampMs: Long, nowMs: Long): Boolean =
    timestampMs > 0 && timestampMs <= nowMs && nowMs - timestampMs < GATEWAY_FRESHNESS_MS

fun GpsSample.isGatewaySample(nowMs: Long): Boolean = hasFix &&
    latitude.isFinite() && latitude in -90.0..90.0 &&
    longitude.isFinite() && longitude in -180.0..180.0 &&
    speedMps.isFinite() && speedMps >= 0 &&
    bearingDeg.isFinite() && bearingDeg >= 0 && bearingDeg < 360 &&
    accuracyM.isFinite() && accuracyM >= 0 && isFresh(timestampMs, nowMs)

@Serializable
data class GatewayPoint(
    val latitude: Double,
    val longitude: Double,
    val speedMps: Double,
    val bearingDeg: Double,
    val accuracyM: Float,
    val timestampMs: Long,
) {
    companion object {
        fun from(sample: GpsSample) = GatewayPoint(sample.latitude, sample.longitude,
            sample.speedMps, sample.bearingDeg, sample.accuracyM, sample.timestampMs)
    }
}

@Serializable
data class CruiseRequest(
    val sessionId: String,
    val coordType: String = "wgs84",
    val points: List<GatewayPoint>,
)

@Serializable
data class GatewayResponse(
    val schemaVersion: Int,
    val coordType: String,
    val road: GatewayRoad,
    val capabilities: JsonObject = JsonObject(emptyMap()),
) {
    fun toRoadData(nowMs: Long): RoadData {
        require(schemaVersion == 1 && coordType == "gcj02") { "Unsupported gateway schema" }
        return road.toRoadData(nowMs)
    }
}

@Serializable
data class GatewayRoad(
    val roadId: String? = null,
    val pathId: String? = null,
    val roadName: String? = null,
    val speedLimit: Int? = null,
    val speedLimitType: Int? = null,
    val cameras: List<GatewayCamera> = emptyList(),
    val lanes: List<GatewayLane> = emptyList(),
    val cameraAhead: Boolean = false,
    val cameraType: String = "OTHER",
    val distanceToCameraM: Double = 0.0,
    val interval: GatewayInterval = GatewayInterval(),
    val confidence: Double = 0.0,
    val dataVersion: String? = null,
    val timestampMs: Long,
    val isValid: Boolean = false,
) {
    fun toRoadData(nowMs: Long): RoadData {
        if (!isValid || !isFresh(timestampMs, nowMs)) return RoadData()
        require(distanceToCameraM.isFinite() && distanceToCameraM >= 0 && confidence in 0.0..1.0)
        return RoadData(
            roadId = roadId, pathId = pathId, roadName = roadName,
            speedLimit = speedLimit?.takeIf { it > 0 }, speedLimitType = speedLimitType,
            cameras = cameras.map { it.toCamera() }, lanes = lanes.map { it.toLane() },
            cameraAhead = cameraAhead, cameraType = enumOr(cameraType, CameraType.OTHER),
            distanceToCameraM = distanceToCameraM, interval = interval.toInterval(),
            confidence = confidence, dataVersion = dataVersion, timestampMs = timestampMs, isValid = true,
        )
    }
}

@Serializable
data class GatewayCamera(
    val type: String = "OTHER",
    val speedLimit: Int? = null,
    val priority: Int = 0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val linkId: String? = null,
    val offsetM: Double = 0.0,
    val distanceM: Double = 0.0,
) {
    fun toCamera(): CameraInfo {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
            offsetM.isFinite() && offsetM >= 0 && distanceM.isFinite() && distanceM >= 0)
        return CameraInfo(enumOr(type, CameraType.OTHER), speedLimit?.takeIf { it > 0 },
            priority, latitude, longitude, linkId, offsetM, distanceM)
    }
}

@Serializable
data class GatewayLane(val directions: Set<String> = emptySet(), val validityPeriod: String? = null) {
    fun toLane() = Lane(directions.map { enumOr(it, LaneDirection.EMPTY) }.toSet(), validityPeriod)
}

@Serializable
data class GatewayInterval(
    val phase: String = "NONE",
    val distanceToStartM: Double = 0.0,
    val traveledM: Double = 0.0,
    val elapsedS: Double = 0.0,
    val avgKmh: Double = 0.0,
    val lengthM: Double = 0.0,
) {
    fun toInterval(): IntervalSnapshot {
        require(listOf(distanceToStartM, traveledM, elapsedS, avgKmh, lengthM).all { it.isFinite() && it >= 0 })
        return IntervalSnapshot(enumOr(phase, IntervalPhase.NONE), distanceToStartM, traveledM, elapsedS, avgKmh, lengthM)
    }
}

private inline fun <reified T : Enum<T>> enumOr(value: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

@Serializable
internal data class GatewayErrorBody(val error: GatewayError)

@Serializable
internal data class GatewayError(val code: String, val message: String)
