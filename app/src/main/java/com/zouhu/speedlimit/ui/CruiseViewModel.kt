package com.zouhu.speedlimit.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zouhu.speedlimit.data.audio.BeepPlayer
import com.zouhu.speedlimit.data.settings.AppSettings
import com.zouhu.speedlimit.di.AppGraph
import com.zouhu.speedlimit.domain.engine.DistanceFormat
import com.zouhu.speedlimit.domain.engine.IntervalEngine
import com.zouhu.speedlimit.domain.engine.OverspeedDetector
import com.zouhu.speedlimit.domain.engine.SpeedFilter
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.IntervalSnapshot
import com.zouhu.speedlimit.domain.model.Lane
import com.zouhu.speedlimit.domain.model.OverSpeedState
import com.zouhu.speedlimit.domain.model.RoadData
import com.zouhu.speedlimit.domain.model.TrafficLightInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Show the camera capsule / enable over-speed enforcement this far ahead. */
private const val CAMERA_ALERT_RANGE_M = 800.0

data class CruiseUiState(
    val speedKmh: Int = 0,
    val limit: Int? = null,
    val lanes: List<Lane> = emptyList(),
    val overSpeed: OverSpeedState = OverSpeedState.NORMAL,
    val cameraAhead: Boolean = false,
    val cameraType: CameraType = CameraType.OTHER,
    val cameraDistText: String = "",
    val cameraLabel: String = "",
    val trafficLight: TrafficLightInfo? = null,
    val interval: IntervalSnapshot = IntervalSnapshot(),
    val intervalAvg: OverSpeedState = OverSpeedState.NORMAL,
    val thresholdPct: Int = 10,
    val soundEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val dayNightMode: String = "day",
    val gpsHasFix: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val directAk: String = "",
)

@OptIn(ExperimentalCoroutinesApi::class)
class CruiseViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsRepo = AppGraph.settingsRepository(app)
    private val locationRepo = AppGraph.locationRepository(app)
    private val _state = MutableStateFlow(CruiseUiState())
    val state: StateFlow<CruiseUiState> = _state
    private val beepPlayer = BeepPlayer()
    private var lastOverSpeed = OverSpeedState.NORMAL
    private val _navActive = MutableStateFlow(false)

    /** Navigation arbitration: while nav is active, cruise capsules/beep are suppressed. */
    fun setNavActive(v: Boolean) { _navActive.value = v }

    init {
        viewModelScope.launch {
            val roadFlow = AppGraph.providerFlow.flatMapLatest { it.observeRoadData() }
            combine(roadFlow, locationRepo.latest, settingsRepo.settings) { road, gps, settings ->
                build(road, gps, settings, _navActive.value)
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { next ->
                    val enteringSevere = next.overSpeed == OverSpeedState.SEVERE &&
                        lastOverSpeed != OverSpeedState.SEVERE
                    lastOverSpeed = next.overSpeed
                    _state.value = next
                    if (enteringSevere && next.soundEnabled && !_navActive.value) beepPlayer.beep()
                }
        }
        AppGraph.attachUi(app)
    }

    private fun build(road: RoadData, gps: GpsSample, settings: AppSettings, navActive: Boolean): CruiseUiState {
        val speed = SpeedFilter.filter(gps.speedKmh)
        val th = settings.thresholdPct
        val isInterval = road.cameraType == CameraType.INTERVAL
        val inside = isInterval && road.interval.phase == IntervalPhase.INSIDE
        // Only surface a camera when it is actually close. Inside an interval section
        // the section UI stays visible even if the next camera is farther away.
        val cameraNear = road.cameraAhead && road.distanceToCameraM <= CAMERA_ALERT_RANGE_M
        val cameraAhead = cameraNear || inside
        val over = OverspeedDetector.classify(speed, road.speedLimit, cameraAhead, road.interval.phase, th)
        val label: String
        val distText: String
        when {
            inside -> { label = "区间测速结束"; distText = DistanceFormat.format(road.interval.remainingM) }
            !cameraAhead -> { label = ""; distText = "" }
            isInterval -> { label = "进入区间测速"; distText = DistanceFormat.format(road.interval.distanceToStartM) }
            else -> { label = "测速拍照"; distText = DistanceFormat.format(road.distanceToCameraM) }
        }
        val avg = IntervalEngine.averageState(road.interval.avgKmh, road.speedLimit, th)
        return CruiseUiState(
            speedKmh = speed.roundToInt(),
            limit = road.speedLimit,
            lanes = if (navActive) emptyList() else road.lanes,
            overSpeed = over,
            cameraAhead = cameraAhead && !navActive,
            cameraType = road.cameraType,
            cameraDistText = distText,
            cameraLabel = label,
            trafficLight = if (navActive) null else road.trafficLight,
            interval = road.interval,
            intervalAvg = avg,
            thresholdPct = th,
            soundEnabled = settings.soundEnabled,
            ttsEnabled = settings.ttsEnabled,
            keepScreenOn = settings.keepScreenOn,
            dayNightMode = settings.dayNightMode,
            gpsHasFix = gps.hasFix,
            latitude = gps.latitude,
            longitude = gps.longitude,
            directAk = settings.directAk,
        )
    }

    fun setThreshold(v: Int) { viewModelScope.launch { settingsRepo.setThreshold(v) } }
    fun setSoundEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setSoundEnabled(v) } }
    fun setTtsEnabled(v: Boolean) { viewModelScope.launch { settingsRepo.setTtsEnabled(v) } }
    fun setKeepScreenOn(v: Boolean) { viewModelScope.launch { settingsRepo.setKeepScreenOn(v) } }
    fun setDayNightMode(v: String) { viewModelScope.launch { settingsRepo.setDayNightMode(v) } }
    fun setDirectAk(v: String) { viewModelScope.launch { settingsRepo.setDirectAk(v) } }

    override fun onCleared() {
        beepPlayer.release()
        AppGraph.detachUi()
        super.onCleared()
    }
}