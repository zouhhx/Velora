package com.zouhu.speedlimit.data.nav

import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.NavLane

/**
 * G0 finding: Baidu navi exposes lanes only as drawable resource names
 * (nsdk_ic_lane_*), never structured directions/recommended. Derive structure:
 * a "_gray" suffix marks a NON-recommended lane; the non-gray drawable is the
 * recommended one. Directions are parsed from the name tokens.
 */
object LaneDrawableMapper {
    fun fromResourceNames(names: List<String>): List<NavLane> = names.mapNotNull { parse(it) }

    fun parse(rawName: String): NavLane? {
        val name = rawName.substringAfterLast('/')
        if (!name.startsWith("nsdk_ic_lane")) return null
        val recommended = !name.endsWith("_gray")
        val body = name.removePrefix("nsdk_ic_lane_").removeSuffix("_gray")
        val dirs = LinkedHashSet<LaneDirection>()
        if (body.contains("uturn")) dirs.add(LaneDirection.UTURN)
        if (body.contains("slight_left") || body.contains("left_front")) dirs.add(LaneDirection.SLIGHT_LEFT)
        if (body.contains("slight_right") || body.contains("right_front")) dirs.add(LaneDirection.SLIGHT_RIGHT)
        if (body.contains("left") && !body.contains("slight_left") && !body.contains("left_front")) dirs.add(LaneDirection.LEFT)
        if (body.contains("right") && !body.contains("slight_right") && !body.contains("right_front")) dirs.add(LaneDirection.RIGHT)
        if (body.contains("straight") || body.contains("2cross") || dirs.isEmpty()) dirs.add(LaneDirection.STRAIGHT)
        return NavLane(dirs.toList(), recommended)
    }
}