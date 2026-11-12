package com.zouhu.speedlimit.provider

import com.zouhu.speedlimit.data.gateway.CruiseGateway
import com.zouhu.speedlimit.data.gateway.GatewayHttpException
import com.zouhu.speedlimit.data.gateway.GatewayResponse
import com.zouhu.speedlimit.data.gateway.GatewayRoad
import com.zouhu.speedlimit.domain.model.ConnectionStatus
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.RoadData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteProviderTest {
    private val base = 1_800_000_000_000L
    private data class Sent(val session: String, val points: List<GpsSample>, val refresh: Boolean)
    private class FakeApi(val now: () -> Long) : CruiseGateway {
        val calls = mutableListOf<Sent>()
        var answer: suspend () -> GatewayResponse = {
            GatewayResponse(1, "gcj02", GatewayRoad(speedLimit = 80, timestampMs = now(), isValid = true))
        }
        override suspend fun request(sessionId: String, points: List<GpsSample>, refresh: Boolean): GatewayResponse {
            calls += Sent(sessionId, points, refresh)
            return answer()
        }
    }
    private fun TestScope.now() = base + testScheduler.currentTime
    private fun TestScope.point() = GpsSample(31.0, 121.0, 10.0, 90.0, 5f, now(), true)
    private fun TestScope.provider(api: FakeApi) = RemoteProvider(api, backgroundScope, clock = { now() })
    private fun RemoteProvider.begin() { connect(); startCruise() }
    private fun assertCleared(provider: RemoteProvider) {
        assertEquals(RoadData(), provider.observeRoadData().value)
        assertEquals(ConnectionStatus.OFFLINE, provider.connectionStatus.value)
    }

    @Test fun `no requests without valid new GPS and start is idempotent`() = runTest {
        val api = FakeApi { now() }
        val provider = provider(api)
        provider.begin(); provider.startCruise()
        runCurrent(); advanceTimeBy(6_000); runCurrent()
        assertTrue(api.calls.isEmpty())
        provider.updateLocation(point())
        advanceTimeBy(3_000); runCurrent()
        assertEquals(1, api.calls.size)
        assertFalse(api.calls.single().refresh)
        UUID.fromString(api.calls.single().session)
        repeat(10) { provider.updateLocation(api.calls.single().points.single()) }
        advanceTimeBy(3_000); runCurrent()
        assertEquals(1, api.calls.size)
        provider.stopCruise()
    }

    @Test fun `only success enables refresh and failures return to detect`() = runTest {
        val api = FakeApi { now() }
        val provider = provider(api)
        provider.begin(); provider.updateLocation(point()); runCurrent()
        assertEquals(ConnectionStatus.ONLINE, provider.connectionStatus.value)
        advanceTimeBy(1_000)
        provider.updateLocation(point())
        api.answer = { throw IOException("offline") }
        advanceTimeBy(2_000); runCurrent()
        assertTrue(api.calls.last().refresh)
        assertCleared(provider)
        advanceTimeBy(1_000)
        provider.updateLocation(point())
        api.answer = { GatewayResponse(1, "gcj02", GatewayRoad(timestampMs = now(), isValid = true)) }
        advanceTimeBy(2_000); runCurrent()
        assertFalse(api.calls.last().refresh)
        assertTrue(provider.observeRoadData().value.isValid)
        assertNull(provider.observeRoadData().value.speedLimit)
        assertEquals(1, api.calls.map { it.session }.distinct().size)
        provider.stopCruise()
    }

    @Test fun `GPS tracks are bounded sorted deduplicated and not reused`() = runTest {
        val api = FakeApi { now() }
        val provider = provider(api)
        provider.begin()
        for (offset in (1..40).reversed()) {
            val point = point().copy(timestampMs = now() - offset)
            provider.updateLocation(point); provider.updateLocation(point)
        }
        runCurrent()
        val points = api.calls.single().points
        assertEquals(25, points.size)
        assertTrue(points.zipWithNext().all { (a, b) -> a.timestampMs < b.timestampMs })
        assertEquals(now() - 1, points.last().timestampMs)
        advanceTimeBy(3_000); runCurrent()
        assertEquals(1, api.calls.size)
        provider.stopCruise()
    }

    @Test fun `lost fix immediately clears data and requires new detection`() = runTest {
        val api = FakeApi { now() }
        val provider = provider(api)
        provider.begin(); provider.updateLocation(point()); runCurrent()
        provider.updateLocation(GpsSample())
        assertCleared(provider)
        advanceTimeBy(1_000); provider.updateLocation(point())
        advanceTimeBy(2_000); runCurrent()
        assertFalse(api.calls.last().refresh)
        provider.stopCruise()
    }

    @Test fun `stale road expires even with fresh GPS and a blocked network call`() = runTest {
        val api = FakeApi { now() }
        val provider = provider(api)
        provider.begin(); provider.updateLocation(point()); runCurrent()
        val gate = CompletableDeferred<GatewayResponse>()
        var cancelled = false
        api.answer = {
            try { gate.await() } catch (e: CancellationException) { cancelled = true; throw e }
        }
        advanceTimeBy(1_000); provider.updateLocation(point())
        advanceTimeBy(2_000); runCurrent()
        advanceTimeBy(11_000); provider.updateLocation(point())
        advanceTimeBy(1_000); runCurrent()
        assertCleared(provider)
        assertTrue(cancelled)
        provider.stopCruise()
    }

    @Test fun `stale GPS and stale response clear all road fields`() = runTest {
        val api = FakeApi { now() }
        val provider = provider(api)
        provider.begin(); provider.updateLocation(point()); runCurrent()
        advanceTimeBy(15_000); runCurrent()
        assertCleared(provider)
        provider.updateLocation(point())
        api.answer = { GatewayResponse(1, "gcj02", GatewayRoad(speedLimit = 100, timestampMs = now() - 15_000, isValid = true)) }
        advanceTimeBy(3_000); runCurrent()
        assertCleared(provider)
        provider.stopCruise()
    }

    @Test fun `429 respects Retry-After and retries detect only for new GPS`() = runTest {
        val api = FakeApi { now() }
        api.answer = { throw GatewayHttpException(429, "RATE_LIMIT", 9) }
        val provider = provider(api)
        provider.begin(); provider.updateLocation(point()); runCurrent()
        assertCleared(provider)
        advanceTimeBy(1_000); provider.updateLocation(point())
        advanceTimeBy(7_999); runCurrent()
        assertEquals(1, api.calls.size)
        advanceTimeBy(1); runCurrent()
        assertEquals(2, api.calls.size)
        assertFalse(api.calls.last().refresh)
        provider.stopCruise()
    }

    @Test fun `stop and disconnect cancel calls clear data and prevent late emissions`() = runTest {
        for (disconnect in listOf(false, true)) {
            val api = FakeApi { now() }
            val gate = CompletableDeferred<GatewayResponse>()
            var cancelled = false
            api.answer = {
                try { gate.await() } catch (e: CancellationException) { cancelled = true; throw e }
            }
            val provider = provider(api)
            provider.begin(); provider.updateLocation(point()); runCurrent()
            if (disconnect) provider.disconnect() else provider.stopCruise()
            runCurrent()
            assertTrue(cancelled)
            gate.complete(GatewayResponse(1, "gcj02", GatewayRoad(speedLimit = 120, timestampMs = now(), isValid = true)))
            runCurrent(); assertCleared(provider)
            provider.updateLocation(point())
            advanceTimeBy(3_000); runCurrent()
            assertEquals(1, api.calls.size)
        }
    }

    @Test fun `restart has new session and rejects results from noncooperative old calls`() = runTest {
        val api = FakeApi { now() }
        val gate = CompletableDeferred<GatewayResponse>()
        api.answer = { withContext(NonCancellable) { gate.await() } }
        val provider = provider(api)
        provider.begin(); provider.updateLocation(point()); runCurrent()
        provider.stopCruise(); advanceTimeBy(1_000)
        api.answer = { GatewayResponse(1, "gcj02", GatewayRoad(speedLimit = 60, timestampMs = now(), isValid = true)) }
        provider.startCruise(); provider.updateLocation(point()); runCurrent()
        assertEquals(2, api.calls.size)
        assertFalse(api.calls.last().refresh)
        assertNotEquals(api.calls.first().session, api.calls.last().session)
        gate.complete(GatewayResponse(1, "gcj02", GatewayRoad(speedLimit = 120, timestampMs = now(), isValid = true)))
        runCurrent()
        assertEquals(60, provider.observeRoadData().value.speedLimit)
        provider.disconnect()
    }

    @Test fun `missing configuration is offline and never simulation`() = runTest {
        val provider = RemoteProvider(null, backgroundScope, clock = { now() })
        provider.begin(); provider.updateLocation(point()); runCurrent()
        assertCleared(provider)
        provider.disconnect()
    }
}
