package com.zouhu.speedlimit.data.tts

import com.zouhu.speedlimit.domain.model.NavManeuver
import com.zouhu.speedlimit.domain.model.NavUiState

/**
 * Navigation instruction text, independent of Compose.
 *
 * Moving this out of `CruiseScreen` is what lets the voice path keep running when the
 * Activity is stopped or the screen is locked (VA-F03): the trigger observes the nav
 * source directly instead of a lifecycle-bound `collectAsStateWithLifecycle`.
 */
fun navVoiceMessage(nav: NavUiState): String? = when {
    nav.arrived -> "已到达目的地"
    nav.reroute -> "偏航，正在重新规划路线"
    nav.turn != null -> {
        val turn = nav.turn
        "前方${turn.distanceM}米${maneuverText(turn.maneuver)}进入${turn.roadName}"
    }
    else -> null
}

fun maneuverText(m: NavManeuver): String = when (m) {
    NavManeuver.LEFT -> "左转"
    NavManeuver.RIGHT -> "右转"
    NavManeuver.UTURN -> "掉头"
    NavManeuver.SLIGHT_LEFT -> "稍向左转"
    NavManeuver.SLIGHT_RIGHT -> "稍向右转"
    NavManeuver.ROUNDABOUT -> "进入环岛"
    NavManeuver.ARRIVE -> "到达"
    NavManeuver.STRAIGHT -> "直行"
}
