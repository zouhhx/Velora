package com.zouhu.speedlimit.provider.baidu

import com.zouhu.speedlimit.domain.model.ConnectionStatus
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.RoadData
import com.zouhu.speedlimit.provider.SpeedLimitProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

object RoadDataMerger {
    fun merge(horizon: RoadData, http: RoadData): RoadData {
        // Horizon may be the better source for the current link, but a list that only
        // contains non-speed cameras must not hide a speed-enforcement camera that only
        // HTTP returned. Choose the camera source by whether it can actually alert.
        val hasHorizonSpeedCameras = horizon.cameras.any { it.type.isSpeedEnforcement }
        val cameraSource = if (hasHorizonSpeedCameras) horizon else http
        return RoadData(
            roadId = horizon.roadId ?: http.roadId,
            pathId = horizon.pathId ?: http.pathId,
            roadName = horizon.roadName ?: http.roadName,
            // Road and camera limits are separate objects. HTTP currently has no
            // current-link limit, so this only falls back if a future source supplies a
            // real road limit, never a camera point limit.
            speedLimit = horizon.speedLimit ?: http.speedLimit,
            speedLimitType = if (horizon.speedLimit != null) horizon.speedLimitType else http.speedLimitType,
            cameraSpeedLimit = cameraSource.cameraSpeedLimit,
            cameras = if (hasHorizonSpeedCameras) horizon.cameras else http.cameras,
            lanes = horizon.lanes.ifEmpty { http.lanes },
            trafficLight = horizon.trafficLight ?: http.trafficLight,
            cameraAhead = cameraSource.cameraAhead,
            cameraType = cameraSource.cameraType,
            distanceToCameraM = cameraSource.distanceToCameraM,
            interval = horizon.interval.takeIf { it.phase != IntervalPhase.NONE } ?: http.interval,
            intervalSpeedLimit = if (horizon.interval.phase != IntervalPhase.NONE) {
                horizon.intervalSpeedLimit
            } else {
                http.intervalSpeedLimit
            },
            confidence = maxOf(horizon.confidence, http.confidence),
            dataVersion = horizon.dataVersion ?: http.dataVersion,
            timestampMs = maxOf(horizon.timestampMs, http.timestampMs),
            isValid = horizon.isValid || http.isValid,
        )
    }

    fun connectionStatus(a: ConnectionStatus, b: ConnectionStatus): ConnectionStatus = when {
        a == ConnectionStatus.ONLINE || b == ConnectionStatus.ONLINE -> ConnectionStatus.ONLINE
        a == ConnectionStatus.CONNECTING || b == ConnectionStatus.CONNECTING -> ConnectionStatus.CONNECTING
        else -> ConnectionStatus.OFFLINE
    }
}

class MergedBaiduProvider(
    private val http: SpeedLimitProvider,
    private val horizon: SpeedLimitProvider,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : SpeedLimitProvider {
    private val road = MutableStateFlow(RoadData())
    private val status = MutableStateFlow(ConnectionStatus.OFFLINE)
    override val connectionStatus: StateFlow<ConnectionStatus> = status
    override fun observeRoadData(): StateFlow<RoadData> = road

    init {
        scope.launch {
            combine(http.observeRoadData(), horizon.observeRoadData()) { h, w ->
                RoadDataMerger.merge(horizon = w, http = h)
            }.collect { road.value = it }
        }
        scope.launch {
            combine(http.connectionStatus, horizon.connectionStatus) { a, b ->
                RoadDataMerger.connectionStatus(a, b)
            }.collect { status.value = it }
        }
    }

    override fun connect() {
        http.connect()
        horizon.connect()
    }

    override fun disconnect() {
        http.disconnect()
        horizon.disconnect()
    }

    override fun startCruise() {
        http.startCruise()
        horizon.startCruise()
    }

    override fun stopCruise() {
        http.stopCruise()
        horizon.stopCruise()
    }

    override fun updateLocation(sample: GpsSample) {
        http.updateLocation(sample)
        horizon.updateLocation(sample)
    }
}
