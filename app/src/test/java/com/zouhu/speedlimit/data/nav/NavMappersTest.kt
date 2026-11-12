package com.zouhu.speedlimit.data.nav

import com.zouhu.speedlimit.domain.model.LaneDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaneDrawableMapperTest {
    @Test
    fun parsesG0Sample() {
        val lanes = LaneDrawableMapper.fromResourceNames(
            listOf(
                "nsdk_ic_lane_turn_left_90_gray",
                "nsdk_ic_lane_2cross_left_straight_gray",
                "nsdk_ic_lane_turn_right_90",
            ),
        )
        assertEquals(3, lanes.size)
        assertEquals(listOf(LaneDirection.LEFT), lanes[0].directions)
        assertFalse(lanes[0].recommended)
        assertTrue(lanes[1].directions.contains(LaneDirection.LEFT))
        assertTrue(lanes[1].directions.contains(LaneDirection.STRAIGHT))
        assertFalse(lanes[1].recommended)
        assertEquals(listOf(LaneDirection.RIGHT), lanes[2].directions)
        assertTrue(lanes[2].recommended)
    }

    @Test
    fun exactlyOneRecommended() {
        val lanes = LaneDrawableMapper.fromResourceNames(
            listOf("nsdk_ic_lane_straight_gray", "nsdk_ic_lane_straight"),
        )
        assertEquals(1, lanes.count { it.recommended })
    }

    @Test
    fun ignoresNonLaneResources() {
        assertNull(LaneDrawableMapper.parse("nsdk_ic_turn_right"))
        assertNull(LaneDrawableMapper.parse("abc"))
    }

    @Test
    fun emptyWhenNoNames() {
        assertTrue(LaneDrawableMapper.fromResourceNames(emptyList()).isEmpty())
    }
}

class NavSentinelsTest {
    @Test
    fun limitSentinels() {
        assertNull(NavSentinels.limit(500))
        assertNull(NavSentinels.limit(0))
        assertNull(NavSentinels.limit(-1))
        assertEquals(60, NavSentinels.limit(60))
    }

    @Test
    fun speedSentinels() {
        assertNull(NavSentinels.speed(-1))
        assertEquals(0, NavSentinels.speed(0))
        assertEquals(62, NavSentinels.speed(62))
    }
}