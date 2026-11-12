package com.zouhu.speedlimit.provider

import com.zouhu.speedlimit.data.gateway.CruiseGateway
import com.zouhu.speedlimit.data.gateway.GatewayHttpException
import com.zouhu.speedlimit.data.gateway.isFresh
import com.zouhu.speedlimit.data.gateway.isGatewaySample
import com.zouhu.speedlimit.domain.model.ConnectionStatus
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.RoadData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/** A missing/invalid gateway configuration remains offline; it never falls back to simulation. */
class RemoteProvider(
    private val api: CruiseGateway?,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val clock: () -> Long = System::currentTimeMillis,
) : SpeedLimitProvider {
    private val lock = Any()
    private val road = MutableStateFlow(RoadData())
    private val status = MutableStateFlow(ConnectionStatus.OFFLINE)
    override val connectionStatus: StateFlow<ConnectionStatus> = status
    override fun observeRoadData(): StateFlow<RoadData> = road

    private var connected = false
    private var running = false
    private var epoch = 0L
    private var pollJob: Job? = null
    private var expiryJob: Job? = null
    private var requestJob: Job? = null
    private val track = sortedMapOf<Long, GpsSample>()
    private var latest: GpsSample? = null
    private var lastSentMs = 0L
    private var detected = false
    private var sessionId = ""
    private var retryAtMs = 0L

    override fun connect() = synchronized(lock) { connected = true }

    override fun startCruise() = synchronized(lock) {
        if (running || !connected || api == null) return@synchronized
        running = true
        epoch++
        sessionId = UUID.randomUUID().toString()
        lastSentMs = 0
        retryAtMs = 0
        pollJob = scope.launch {
            while (isActive) {
                poll()
                delay(3_000)
            }
        }
        // Independent of network latency and rate-limit backoff: stale data cannot stay on screen.
        expiryJob = scope.launch {
            while (isActive) {
                synchronized(lock) {
                    if (running && ((latest != null && !latest!!.isGatewaySample(clock())) ||
                            (road.value.isValid && !isFresh(road.value.timestampMs, clock())))) {
                        invalidate(clearTrack = true)
                    }
                }
                delay(250)
            }
        }
    }

    private fun poll() = synchronized(lock) {
        if (!running || requestJob?.isActive == true || clock() < retryAtMs) return@synchronized
        val gps = latest
        if (gps == null || !gps.isGatewaySample(clock())) {
            invalidate(clearTrack = true)
            return@synchronized
        }
        val points = track.values.filter { it.timestampMs > lastSentMs && it.isGatewaySample(clock()) }.takeLast(25)
        if (points.isEmpty()) return@synchronized
        lastSentMs = points.last().timestampMs
        track.keys.removeAll { it <= lastSentMs }
        val requestEpoch = epoch
        val requestSession = sessionId
        val refresh = detected
        status.value = ConnectionStatus.CONNECTING
        requestJob = scope.launch {
            try {
                val result = api!!.request(requestSession, points, refresh).toRoadData(clock())
                synchronized(lock) {
                    if (!running || epoch != requestEpoch) return@synchronized
                    if (result.isValid && latest?.isGatewaySample(clock()) == true) {
                        road.value = result
                        detected = true
                        status.value = ConnectionStatus.ONLINE
                    } else {
                        invalidate(clearTrack = false)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                synchronized(lock) {
                    if (!running || epoch != requestEpoch) return@synchronized
                    invalidate(clearTrack = false)
                    if (e is GatewayHttpException && e.status == 429) {
                        val now = clock()
                        val seconds = (e.retryAfterSeconds ?: 3).coerceAtMost((Long.MAX_VALUE - now) / 1000)
                        retryAtMs = now + seconds * 1000
                    }
                }
            }
        }
    }

    private fun invalidate(clearTrack: Boolean) {
        epoch++
        requestJob?.cancel()
        requestJob = null
        detected = false
        road.value = RoadData()
        status.value = ConnectionStatus.OFFLINE
        if (clearTrack) {
            track.clear()
            latest = null
        }
    }

    override fun updateLocation(sample: GpsSample) = synchronized(lock) {
        if (!running) return@synchronized
        if (!sample.isGatewaySample(clock())) {
            invalidate(clearTrack = true)
            return@synchronized
        }
        if (sample.timestampMs <= lastSentMs || track.containsKey(sample.timestampMs)) return@synchronized
        track[sample.timestampMs] = sample
        while (track.size > 25) track.remove(track.firstKey())
        if (latest == null || sample.timestampMs > latest!!.timestampMs) latest = sample
    }

    override fun stopCruise() = synchronized(lock) {
        running = false
        pollJob?.cancel()
        expiryJob?.cancel()
        pollJob = null
        expiryJob = null
        invalidate(clearTrack = true)
    }

    override fun disconnect() = synchronized(lock) {
        connected = false
        stopCruise()
    }
}
