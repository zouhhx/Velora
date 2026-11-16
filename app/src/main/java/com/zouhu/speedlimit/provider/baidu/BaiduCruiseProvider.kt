package com.zouhu.speedlimit.provider.baidu

import android.util.Log
import android.os.SystemClock
import com.zouhu.speedlimit.data.location.LocationQuality
import com.zouhu.speedlimit.data.log.JsonlDebugLogger
import com.zouhu.speedlimit.data.map.baidu.BaiduCruiseApi
import com.zouhu.speedlimit.data.map.baidu.BaiduMappers
import com.zouhu.speedlimit.data.map.baidu.CoordUtil
import com.zouhu.speedlimit.domain.engine.IntervalTracker
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.ConnectionStatus
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.RoadData
import com.zouhu.speedlimit.provider.SpeedLimitProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class BaiduCruiseProvider(
    private val api: BaiduCruiseApi,
    private val logger: JsonlDebugLogger? = null,
) : SpeedLimitProvider {
    private val _roadData = MutableStateFlow(RoadData())
    private val _status = MutableStateFlow(ConnectionStatus.OFFLINE)
    override val connectionStatus: StateFlow<ConnectionStatus> = _status
    override fun observeRoadData(): StateFlow<RoadData> = _roadData

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val trackLock = Any()
    private val track = ArrayList<GpsSample>()
    @Volatile
    private var latestGps: GpsSample? = null
    private var lastGpsAt = 0L
    private var intervalCooldownUntil = 0L

    override fun connect() {
        _status.value = ConnectionStatus.CONNECTING
    }

    override fun disconnect() {
        job?.cancel()
        job = null
        _status.value = ConnectionStatus.OFFLINE
    }

    override fun startCruise() {
        if (job?.isActive == true) return
        lastGpsAt = 0L
        intervalCooldownUntil = 0L
        job = scope.launch {
            var first = true
            var lastAttemptAt = 0L
            var lastSuccessAt = 0L
            while (isActive) {
                val snapshot = synchronized(trackLock) { track.toList() }
                val gps = latestGps ?: snapshot.lastOrNull() ?: GpsSample()
                // Only query when the position can actually be matched to a road. A
                // coarse network fix would return a limit for the wrong street.
                if (usable(gps) && snapshot.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    val moving = gps.speedKmh >= 5.0
                    // Static cameras only need a fresh query while moving; distances update locally per GPS fix.
                    val due = first || (moving && now - lastAttemptAt >= 30_000L)
                    if (due) {
                        lastAttemptAt = now
                        first = false
                        try {
                            val useDetection = now - lastSuccessAt > 60_000L
                            val resp = if (useDetection) api.detection(snapshot) else api.refresh(snapshot)
                            lastSuccessAt = now
                            val road = BaiduMappers.toRoadData(resp, gps, now)
                            _roadData.value = road
                            _status.value = if (road.isValid) ConnectionStatus.ONLINE else ConnectionStatus.OFFLINE
                            logger?.log(road, gps)
                        } catch (e: Exception) {
                            _status.value = ConnectionStatus.OFFLINE
                            Log.w(TAG, "cruise request failed: ${e.javaClass.simpleName}: ${e.message}")
                        }
                    }
                }
                delay(5_000)
            }
        }
    }

    override fun stopCruise() {
        job?.cancel()
        job = null
    }

    override fun updateLocation(sample: GpsSample) {
        // A coarse fix never enters the track: Baidu's point_list is a driving track,
        // and one 500 m outlier poisons the whole detection window.
        if (!usable(sample)) return
        latestGps = sample
        synchronized(trackLock) {
            track.add(sample)
            if (track.size > 25) track.removeAt(0)
        }
        recomputeCameraDistances(sample)
    }

    private fun usable(sample: GpsSample): Boolean =
        LocationQuality.canFeedRoadData(
            sample,
            SystemClock.elapsedRealtimeNanos(),
            System.currentTimeMillis(),
        )

    private fun recomputeCameraDistances(gps: GpsSample) {
        if (!usable(gps)) return
        val current = _roadData.value
        if (!current.isValid || current.cameras.isEmpty()) return
        val dtS = if (lastGpsAt > 0L) {
            ((gps.timestampMs - lastGpsAt) / 1000.0).coerceIn(0.0, 5.0)
        } else {
            0.0
        }
        lastGpsAt = gps.timestampMs
        val (lat, lng) = CoordUtil.wgs84ToGcj02(gps.latitude, gps.longitude)
        val cameras = current.cameras.map { camera ->
            if (camera.latitude == 0.0 && camera.longitude == 0.0) {
                camera
            } else {
                camera.copy(distanceM = BaiduMappers.haversine(lat, lng, camera.latitude, camera.longitude))
            }
        }
        val nearest = cameras
            .filter { it.type.isSpeedEnforcement }
            .minByOrNull { it.distanceM }
        val interval = if (current.interval.phase == IntervalPhase.NONE &&
            gps.timestampMs < intervalCooldownUntil
        ) {
            current.interval
        } else {
            val next = IntervalTracker.update(
                current = current.interval,
                cameras = cameras,
                speedMps = gps.speedMps,
                dtS = dtS,
            )
            if (current.interval.phase == IntervalPhase.INSIDE && next.phase == IntervalPhase.NONE) {
                // The end camera may stay in the list for a while; do not immediately
                // restart the same section from its start camera.
                intervalCooldownUntil = gps.timestampMs + INTERVAL_COOLDOWN_MS
            }
            next
        }
        val updated = current.copy(
            cameras = cameras,
            interval = interval,
            cameraAhead = nearest != null,
            cameraType = nearest?.type ?: CameraType.OTHER,
            distanceToCameraM = nearest?.distanceM ?: 0.0,
        )
        if (updated != current) _roadData.value = updated
    }

    private companion object {
        const val TAG = "VeloraCruise"
        const val INTERVAL_COOLDOWN_MS = 60_000L
    }
}