package com.zouhu.speedlimit.domain.model

data class IntervalSnapshot(
    val phase: IntervalPhase = IntervalPhase.NONE,
    val distanceToStartM: Double = 0.0,
    val traveledM: Double = 0.0,
    val elapsedS: Double = 0.0,
    val avgKmh: Double = 0.0,
    val lengthM: Double = 0.0,
) {
    val remainingM: Double get() = (lengthM - traveledM).coerceAtLeast(0.0)
}