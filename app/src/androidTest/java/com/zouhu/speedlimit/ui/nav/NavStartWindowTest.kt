package com.zouhu.speedlimit.ui.nav

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * VA-F01/F02: the 320 ms window between closing the preview and creating the guide.
 *
 * These tests drive the *production* [NavStartWindowEffect] with a controlled clock.
 * They are instrumentation tests because the behaviour depends on Compose's
 * LaunchedEffect cancellation, which a JVM test cannot reproduce.
 */
@RunWith(AndroidJUnit4::class)
class NavStartWindowTest {

    @get:Rule
    val rule = createComposeRule()

    private class Harness {
        var destination by mutableStateOf("A")
        var showSearch by mutableStateOf(false)
        var pending by mutableStateOf(0)
        val started = mutableListOf<String>()
        val gate = NavStartGate()

        fun request(name: String) {
            destination = name
            pending = gate.request()
        }

        /** Same action as CruiseScreen.setDemo(true). */
        fun startDemo() {
            gate.cancel()
            pending = 0
        }
    }

    private fun setContent(harness: Harness) {
        rule.setContent {
            NavStartWindowEffect(
                pendingStart = harness.pending,
                live = true,
                showSearch = harness.showSearch,
                consume = harness.gate::consume,
                onCancel = {
                    harness.gate.cancel()
                    harness.pending = 0
                },
                onStart = {
                    harness.started += harness.destination
                    harness.pending = 0
                },
            )
        }
    }

    @Test
    fun onlyTheLatestDestinationStartsWithinTheWindow() {
        val harness = Harness()
        rule.mainClock.autoAdvance = false
        setContent(harness)
        rule.waitForIdle()

        harness.request("A")
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(100)
        rule.waitForIdle()
        assertEquals(emptyList<String>(), harness.started)

        // The user picks B before A's 320 ms elapse; A must never start.
        harness.request("B")
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()

        assertEquals(listOf("B"), harness.started)
        assertEquals(0, harness.pending)
    }

    @Test
    fun reopeningSearchCancelsThePendingStart() {
        val harness = Harness()
        rule.mainClock.autoAdvance = false
        setContent(harness)
        rule.waitForIdle()

        harness.request("A")
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(100)

        harness.showSearch = true
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()

        assertEquals(emptyList<String>(), harness.started)
        assertEquals(0, harness.pending)
    }

    @Test
    fun enablingDemoCancelsThePendingStart() {
        val harness = Harness()
        rule.mainClock.autoAdvance = false
        setContent(harness)
        rule.waitForIdle()

        harness.request("A")
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(120)

        harness.startDemo()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()

        assertEquals(emptyList<String>(), harness.started)
        assertEquals(0, harness.pending)
    }

    @Test
    fun aConsumedTokenCannotStartTwice() {
        val harness = Harness()
        rule.mainClock.autoAdvance = false
        setContent(harness)
        rule.waitForIdle()

        harness.request("A")
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(400)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()

        assertEquals(listOf("A"), harness.started)
    }
}
