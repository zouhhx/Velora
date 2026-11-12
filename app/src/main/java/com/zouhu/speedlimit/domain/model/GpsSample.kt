package com.zouhu.speedlimit.domain.model

data class GpsSample(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speedMps: Double = 0.0,
    val bearingDeg: Double = 0.0,
    val accuracyM: Float = 0f,
    val timestampMs: Long = 0L,
    val hasFix: Boolean = false,
) {
    val speedKmh: Double get() = speedMps * 3.6
}