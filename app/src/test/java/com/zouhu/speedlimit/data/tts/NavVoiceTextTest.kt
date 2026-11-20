package com.zouhu.speedlimit.data.tts

import com.zouhu.speedlimit.domain.model.NavManeuver
import com.zouhu.speedlimit.domain.model.NavTurn
import com.zouhu.speedlimit.domain.model.NavUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** VA-F03: the instruction text is now produced outside Compose. */
class NavVoiceTextTest {

    @Test
    fun `arrival wins over a stale turn`() {
        val nav = NavUiState().copy(
            arrived = true,
            turn = NavTurn(120, "仙林大道", NavManeuver.RIGHT),
        )
        assertEquals("已到达目的地", navVoiceMessage(nav))
    }

    @Test
    fun `reroute is spoken without distances`() {
        assertEquals("偏航，正在重新规划路线", navVoiceMessage(NavUiState().copy(reroute = true)))
    }

    @Test
    fun `turn message keeps distance road and maneuver`() {
        val nav = NavUiState().copy(turn = NavTurn(300, "仙林大道", NavManeuver.RIGHT))
        assertEquals("前方300米右转进入仙林大道", navVoiceMessage(nav))
    }

    @Test
    fun `idle state has nothing to say`() {
        assertNull(navVoiceMessage(NavUiState()))
    }

    @Test
    fun `maneuver words match the existing UI wording`() {
        assertEquals("左转", maneuverText(NavManeuver.LEFT))
        assertEquals("稍向右转", maneuverText(NavManeuver.SLIGHT_RIGHT))
        assertEquals("进入环岛", maneuverText(NavManeuver.ROUNDABOUT))
        assertEquals("到达", maneuverText(NavManeuver.ARRIVE))
        assertEquals("直行", maneuverText(NavManeuver.STRAIGHT))
    }
}
