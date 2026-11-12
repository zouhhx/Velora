package com.zouhu.speedlimit.data.gateway

import com.zouhu.speedlimit.domain.model.GpsSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class GatewayApiTest {
    private lateinit var server: MockWebServer
    private val now = 1_800_000_000_000L
    private val session = UUID.randomUUID().toString()
    private val sample = GpsSample(31.2, 121.5, 12.5, 45.0, 4f, now, true)
    private val response = """{"schemaVersion":1,"coordType":"gcj02","road":{"timestampMs":$now,"isValid":true}}"""

    @Before fun setup() { server = MockWebServer(); server.start() }
    @After fun teardown() { server.shutdown() }

    private fun api(client: OkHttpClient = OkHttpClient()) = GatewayApi(
        server.url("/").toString(), "unit-test-token", true, client, clock = { now },
    )

    @Test fun `sends exact normalized GPS payload authentication and endpoints`() = runBlocking {
        repeat(2) { server.enqueue(MockResponse().setBody(response)) }
        val api = api()
        for (refresh in listOf(false, true)) {
            assertTrue(api.request(session, listOf(sample), refresh).toRoadData(now).isValid)
            val request = server.takeRequest(2, TimeUnit.SECONDS)!!
            assertEquals(if (refresh) "/cruise/refresh" else "/cruise/detect", request.path)
            assertEquals("POST", request.method)
            assertEquals("Bearer unit-test-token", request.getHeader("Authorization"))
            val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
            assertEquals(setOf("sessionId", "coordType", "points"), body.keys)
            assertEquals(session, body.getValue("sessionId").jsonPrimitive.content)
            assertEquals("wgs84", body.getValue("coordType").jsonPrimitive.content)
            val point = body.getValue("points").jsonArray.single().jsonObject
            assertEquals(setOf("latitude", "longitude", "speedMps", "bearingDeg", "accuracyM", "timestampMs"), point.keys)
            assertEquals("12.5", point.getValue("speedMps").jsonPrimitive.content)
            assertEquals(now.toString(), point.getValue("timestampMs").jsonPrimitive.content)
        }
    }

    @Test fun `rejects invalid batch duplicate timestamps stale GPS and invalid UUID before sending`() = runBlocking {
        val invalid = listOf(emptyList(), List(26) { sample }, listOf(sample, sample),
            listOf(sample.copy(timestampMs = now - 15_000)), listOf(sample.copy(hasFix = false)),
            listOf(sample.copy(latitude = Double.NaN)), listOf(sample.copy(bearingDeg = 360.0)),
            listOf(sample.copy(speedMps = -1.0)), listOf(sample.copy(timestampMs = now + 1)))
        for (points in invalid) {
            try { api().request(session, points, false); fail("Expected invalid track") }
            catch (_: IllegalArgumentException) { }
        }
        try { api().request("not-a-session", listOf(sample), false); fail("Expected invalid session") }
        catch (_: IllegalArgumentException) { }
        assertEquals(0, server.requestCount)
    }

    @Test fun `URL and token validation does not permit credential URL tricks or public cleartext`() {
        for (url in listOf("", "invalid", "https:/example.com", "https:example.com", "https://user:pass@example.com", "https://@example.com",
            "https://example.com?", "https://example.com#", "https://example.com/path",
            "http://example.com", "http://127.0.0.1.evil.test", "https://example.com\\evil", " https://example.com")) {
            assertNull(GatewayConfiguration.parseUrl(url, true))
        }
        assertNotNull(GatewayConfiguration.parseUrl("https://example.com:8443/"))
        assertNull(GatewayConfiguration.parseUrl("http://localhost:8080/"))
        assertNotNull(GatewayConfiguration.parseUrl("http://localhost:8080/", true))
        assertNotNull(GatewayConfiguration.parseUrl("http://127.0.0.1:8080/", true))
        assertNotNull(GatewayConfiguration.parseUrl("http://[::1]:8080/", true))
        for (token in listOf("", "has space", "bad\r\nheader", "中文", "x".repeat(4097))) {
            assertFalse(GatewayConfiguration.validToken(token))
        }
    }

    @Test fun `redirects are never followed or given bearer credentials`() = runBlocking {
        val target = MockWebServer()
        target.start()
        try {
            server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", target.url("/stolen")))
            try { api().request(session, listOf(sample), false); fail("Expected redirect rejection") }
            catch (e: GatewayHttpException) { assertEquals(302, e.status) }
            assertEquals(0, target.requestCount)
        } finally { target.shutdown() }
    }

    @Test fun `HTTP errors preserve safe code and Retry-After but not server message`() = runBlocking {
        for (status in listOf(400, 401, 413, 429, 502, 503, 504)) {
            server.enqueue(MockResponse().setResponseCode(status).addHeader("Retry-After", "9")
                .setBody("""{"error":{"code":"GATEWAY_ERROR","message":"sensitive upstream detail"}}"""))
            try { api().request(session, listOf(sample), false); fail("Expected HTTP error") }
            catch (e: GatewayHttpException) {
                assertEquals(status, e.status)
                assertEquals("GATEWAY_ERROR", e.code)
                assertEquals(9L, e.retryAfterSeconds)
                assertFalse(e.message!!.contains("sensitive"))
            }
        }
    }

    @Test fun `network disconnect and malformed JSON fail`() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        try { api().request(session, listOf(sample), false); fail("Expected network error") }
        catch (_: IOException) { }
        server.enqueue(MockResponse().setBody("not-json"))
        try { api().request(session, listOf(sample), false); fail("Expected malformed payload") }
        catch (_: kotlinx.serialization.SerializationException) { }
    }

    @Test fun `coroutine cancellation cancels the underlying OkHttp call`() = runBlocking {
        val cancelled = AtomicBoolean(false)
        val client = OkHttpClient.Builder().eventListener(object : EventListener() {
            override fun canceled(call: Call) { cancelled.set(true) }
        }).build()
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val job = launch { api(client).request(session, listOf(sample), false) }
        val request = withContext(Dispatchers.IO) { server.takeRequest(2, TimeUnit.SECONDS) }
        assertNotNull(request)
        job.cancelAndJoin()
        assertTrue(cancelled.get())
    }
}
