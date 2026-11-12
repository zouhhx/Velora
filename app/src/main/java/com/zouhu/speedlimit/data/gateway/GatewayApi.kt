package com.zouhu.speedlimit.data.gateway

import com.zouhu.speedlimit.domain.model.GpsSample
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface CruiseGateway {
    suspend fun request(sessionId: String, points: List<GpsSample>, refresh: Boolean): GatewayResponse
}

object GatewayConfiguration {
    fun parseUrl(value: String, allowLocalHttp: Boolean = false): HttpUrl? {
        // Reject URL decorations even when the parser would normalize them away.
        if (!(value.startsWith("https://") || value.startsWith("http://")) ||
            value != value.trim() || value.any { it.isWhitespace() || it == '\\' } ||
            value.contains('@') || value.contains('?') || value.contains('#')) return null
        val url = value.toHttpUrlOrNull() ?: return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty() || url.query != null || url.fragment != null ||
            url.encodedPath != "/") return null
        if (url.isHttps) return url
        return url.takeIf { allowLocalHttp && it.scheme == "http" &&
            it.host in setOf("localhost", "127.0.0.1", "::1") }
    }

    fun validToken(token: String): Boolean = token.isNotEmpty() && token.length <= 4096 &&
        token.all { it.code in 33..126 }

    fun isValid(url: String, token: String, allowLocalHttp: Boolean = false): Boolean =
        parseUrl(url, allowLocalHttp) != null && validToken(token)
}

class GatewayHttpException(
    val status: Int,
    val code: String?,
    val retryAfterSeconds: Long?,
) : IOException("Gateway HTTP $status")

class GatewayApi(
    url: String,
    private val token: String,
    allowLocalHttp: Boolean = false,
    client: OkHttpClient = OkHttpClient(),
    private val clock: () -> Long = System::currentTimeMillis,
) : CruiseGateway {
    private val baseUrl = requireNotNull(GatewayConfiguration.parseUrl(url, allowLocalHttp)) { "Invalid gateway URL" }
    // Never forward Authorization across redirects, including HTTPS to HTTP downgrades.
    private val http = client.newBuilder()
        .followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .callTimeout(10, TimeUnit.SECONDS)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    init { require(GatewayConfiguration.validToken(token)) { "Invalid gateway token" } }

    override suspend fun request(sessionId: String, points: List<GpsSample>, refresh: Boolean): GatewayResponse {
        require(UUID.fromString(sessionId).toString().equals(sessionId, ignoreCase = true)) { "Invalid session ID" }
        require(points.size in 1..25 && points.all { it.isGatewaySample(clock()) } &&
            points.zipWithNext().all { (a, b) -> a.timestampMs < b.timestampMs }) { "Invalid GPS track" }
        val body = CruiseRequest(sessionId, points = points.map(GatewayPoint::from))
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments(if (refresh) "cruise/refresh" else "cruise/detect").build())
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .post(json.encodeToString(body).toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return suspendCancellableCoroutine { continuation ->
            val call = http.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(IOException("Gateway network failure", e))
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val result = response.use { r ->
                            // Bound server-controlled payload size without retaining a Response across suspension.
                            val source = r.body?.source() ?: throw IOException("Empty gateway response")
                            if (source.request(1_048_577L)) throw IOException("Gateway response too large")
                            val text = source.readUtf8()
                            if (!r.isSuccessful) {
                                val error = runCatching { json.decodeFromString<GatewayErrorBody>(text) }.getOrNull()
                                val retry = r.header("Retry-After")?.toLongOrNull()?.takeIf { it >= 0 }
                                throw GatewayHttpException(r.code, error?.error?.code, retry)
                            }
                            json.decodeFromString<GatewayResponse>(text)
                        }
                        if (continuation.isActive) continuation.resume(result)
                    } catch (e: Exception) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }
                }
            })
        }
    }
}
