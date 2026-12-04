package com.zouhu.speedlimit.data.nav

import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.NavLane

/**
 * G0 finding: Baidu navi exposes lanes only as drawable resource names
 * (nsdk_ic_lane_*), never structured directions/recommended. Derive structure from
 * the name tokens.
 *
 * Recommendation: the shipped 9.0.2 resources carry three variants of each shape —
 * plain, `_bright` and `_gray`. Only `_bright` means "recommended"; plain is a legal but
 * un-highlighted lane and must stay neutral, otherwise a payload without `_bright`
 * lights up every lane that is not `_gray` (the old rule) and the row reads as several
 * competing recommendations.
 *
 * We deliberately do NOT derive the recommendation from the current manoeuvre: the lane
 * set can belong to a nearer junction than the one on the turn card, and guessing there
 * would highlight the wrong lane — a driving-safety problem, not a cosmetic one.
 */
object LaneDrawableMapper {
    private const val BRIGHT = "_bright"
    private const val GRAY = "_gray"

    /** `resName` is a platform type from the SDK and can be null; drop it, never throw. */
    fun fromResourceNames(names: List<String?>): List<NavLane> =
        names.filterNotNull().mapNotNull { parse(it) }

    fun parse(rawName: String): NavLane? {
        val name = rawName.substringAfterLast('/')
        if (!name.startsWith("nsdk_ic_lane_")) return null
        // Separator lines and text-only badges (dotted_line, bus_text, tidal_text, etc.)
        // are not directional lane cells.
        if (name.contains("dotted_line") || name.endsWith("_text") || name.contains("_text_")) {
            return null
        }
        val clean = name.removeSuffix("_night")
        val recommended = clean.endsWith(BRIGHT)
        val body = clean
            .removePrefix("nsdk_ic_lane_")
            .removeSuffix(BRIGHT)
            .removeSuffix(GRAY)
        val normalized = body
            .replace("turn_around_left", "uturn")
            .replace("turn_around_right", "uturn")
            .replace("around_left_and_", "uturn_and_")
            .replace("_and_around_left", "_and_uturn")
            .replace("around_right_and_", "uturn_and_")
            .replace("_and_around_right", "_and_uturn")
            .replace("slight_left", "slightleft")
            .replace("left_front", "slightleft")
            .replace("slight_right", "slightright")
            .replace("right_front", "slightright")
        val tokens = normalized.split('_')
        val dirs = ArrayList<LaneDirection>(3)
        for (token in tokens) {
            when (token) {
                "uturn", "around", "back" -> dirs.add(LaneDirection.UTURN)
                "slightleft" -> dirs.add(LaneDirection.SLIGHT_LEFT)
                "slightright" -> dirs.add(LaneDirection.SLIGHT_RIGHT)
                "left" -> dirs.add(LaneDirection.LEFT)
                "right" -> dirs.add(LaneDirection.RIGHT)
                "straight", "front" -> dirs.add(LaneDirection.STRAIGHT)
            }
        }
        if (dirs.isEmpty()) {
            when {
                "hov" in tokens -> dirs.add(LaneDirection.HOV)
                "variable" in tokens || "changable" in tokens -> dirs.add(LaneDirection.VARIABLE)
                "tidal" in tokens -> dirs.add(LaneDirection.TIDAL)
                "bus" in tokens -> dirs.add(LaneDirection.BUS)
                else -> return null
            }
        }
        // Fixed display order: left/uturn -> straight -> right.
        val ordered = dirs.distinct().sortedBy { orderOf(it) }
        return NavLane(ordered, recommended)
    }

    private fun orderOf(d: LaneDirection): Int = when (d) {
        LaneDirection.UTURN -> 0
        LaneDirection.LEFT -> 1
        LaneDirection.SLIGHT_LEFT -> 2
        LaneDirection.STRAIGHT -> 3
        LaneDirection.SLIGHT_RIGHT -> 4
        LaneDirection.RIGHT -> 5
        else -> 6
    }
}
