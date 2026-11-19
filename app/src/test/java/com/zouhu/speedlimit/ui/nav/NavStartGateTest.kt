package com.zouhu.speedlimit.ui.nav

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavStartGateTest {
    @Test
    fun `a token can be consumed only once`() {
        val gate = NavStartGate()
        val token = gate.request()

        assertTrue(gate.consume(token))
        assertFalse(gate.consume(token))
    }

    @Test
    fun `a newer request invalidates the older delayed start`() {
        val gate = NavStartGate()
        val first = gate.request()
        val second = gate.request()

        assertFalse(gate.consume(first))
        assertTrue(gate.consume(second))
    }

    @Test
    fun `cancel rejects every pending token`() {
        val gate = NavStartGate()
        val token = gate.request()
        gate.cancel()

        assertFalse(gate.consume(token))
        assertFalse(gate.consume(1))
    }
}
