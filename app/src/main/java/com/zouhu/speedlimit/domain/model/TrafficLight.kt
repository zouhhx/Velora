package com.zouhu.speedlimit.domain.model

enum class TrafficLightState {
    RED,
    YELLOW,
    GREEN,
    FLASHING_YELLOW,
    OFF,
    UNKNOWN,
    ;

    companion object {
        fun fromLampStatus(code: Int): TrafficLightState = when (code) {
            21 -> RED
            22 -> YELLOW
            23 -> GREEN
            24 -> FLASHING_YELLOW
            11 -> OFF
            else -> UNKNOWN
        }
    }
}

data class TrafficLightPhase(
    val state: TrafficLightState,
    val countdownSec: Int,
    val periodSec: Int,
)

data class TrafficLightInfo(
    val distanceM: Double = 0.0,
    val timestampMs: Long = 0L,
    val phases: List<TrafficLightPhase> = emptyList(),
)
