package com.zouhu.speedlimit.domain.engine

import com.zouhu.speedlimit.domain.model.CameraInfo
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.IntervalSnapshot

/**
 * Turns the HTTP cruise camera list into the interval-section state machine.
 *
 * Baidu camera types: 5 = interval start, 9 = interval end. When both are present on
 * the same link we use the offset difference as the section length; otherwise we fall
 * back to the sum of the two distances. The UI only needs phase/distance/avg, and all
 * of that stays in [IntervalSnapshot].
 */
object IntervalTracker {
    private const val START_TYPE = 5
    private const val END_TYPE = 9

    fun update(
        current: IntervalSnapshot,
        cameras: List<CameraInfo>,
        speedMps: Double,
        dtS: Double,
    ): IntervalSnapshot {
        val dt = dtS.coerceIn(0.0, 5.0)
        val start = cameras.filter { it.rawType == START_TYPE }.minByOrNull { it.distanceM }
        val end = cameras.filter { it.rawType == END_TYPE }.minByOrNull { it.distanceM }

        return when (current.phase) {
            IntervalPhase.NONE -> {
                if (start == null) return current
                val length = lengthBetween(start, end)
                if (start.distanceM <= 5.0 && end != null) {
                    IntervalSnapshot(
                        phase = IntervalPhase.INSIDE,
                        lengthM = length.takeIf { it > 1.0 } ?: end.distanceM.coerceAtLeast(0.0),
                    )
                } else {
                    IntervalSnapshot(
                        phase = IntervalPhase.APPROACH,
                        distanceToStartM = start.distanceM.coerceAtLeast(0.0),
                        lengthM = length,
                    )
                }
            }

            IntervalPhase.APPROACH -> {
                var length = current.lengthM
                if (length <= 1.0 && end != null) {
                    length = current.distanceToStartM + end.distanceM
                }
                var next = IntervalEngine.advance(
                    current.copy(lengthM = length.coerceAtLeast(0.0)),
                    speedMps,
                    dt,
                    length,
                )
                if (next.phase == IntervalPhase.INSIDE && next.lengthM <= 1.0 && end != null) {
                    next = next.copy(lengthM = next.traveledM + end.distanceM.coerceAtLeast(0.0))
                }
                if (next.phase == IntervalPhase.INSIDE && end != null && end.distanceM <= 5.0) {
                    IntervalSnapshot()
                } else {
                    next
                }
            }

            IntervalPhase.INSIDE -> {
                var length = current.lengthM
                if (length <= 1.0 && end != null) {
                    length = current.traveledM + end.distanceM
                }
                if (length <= 1.0) {
                    // No end camera yet: keep accumulating so the average circle still works.
                    val traveled = current.traveledM + speedMps.coerceAtLeast(0.0) * dt
                    val elapsed = current.elapsedS + dt
                    current.copy(
                        traveledM = traveled,
                        elapsedS = elapsed,
                        avgKmh = if (elapsed > 0.0) traveled / elapsed * 3.6 else 0.0,
                    )
                } else {
                    val next = IntervalEngine.advance(
                        current.copy(lengthM = length),
                        speedMps,
                        dt,
                        length,
                    )
                    if (next.phase == IntervalPhase.INSIDE && end != null && end.distanceM <= 5.0) {
                        IntervalSnapshot()
                    } else {
                        next
                    }
                }
            }

            else -> current
        }
    }

    private fun lengthBetween(start: CameraInfo, end: CameraInfo?): Double {
        if (end == null) return 0.0
        if (start.linkId != null && end.linkId != null &&
            start.linkId == end.linkId && end.offsetM > start.offsetM
        ) {
            return end.offsetM - start.offsetM
        }
        return (start.distanceM + end.distanceM).coerceAtLeast(0.0)
    }
}
