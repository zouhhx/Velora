package com.zouhu.speedlimit.domain.model

data class RoadData(
    val roadId: String? = null,
    val pathId: String? = null,
    val roadName: String? = null,
    val speedLimit: Int? = null,
    val speedLimitType: Int? = null,
    val cameras: List<CameraInfo> = emptyList(),
    val lanes: List<Lane> = emptyList(),
    val trafficLight: TrafficLightInfo? = null,
    val cameraAhead: Boolean = false,
    val cameraType: CameraType = CameraType.OTHER,
    val distanceToCameraM: Double = 0.0,
    val interval: IntervalSnapshot = IntervalSnapshot(),
    val confidence: Double = 0.0,
    val dataVersion: String? = null,
    val timestampMs: Long = 0L,
    val isValid: Boolean = false,
) {
    val limitKnown: Boolean get() = speedLimit != null
    val laneKnown: Boolean get() = lanes.isNotEmpty()
}