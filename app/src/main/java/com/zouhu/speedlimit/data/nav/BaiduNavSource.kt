package com.zouhu.speedlimit.data.nav

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.view.View
import com.baidu.navisdk.adapter.BaiduNaviManagerFactory
import com.baidu.navisdk.adapter.BNRoutePlanNode
import com.baidu.navisdk.adapter.BNaviCommonParams
import com.baidu.navisdk.adapter.struct.BNaviInitConfig
import com.baidu.navisdk.adapter.IBNRouteGuideManager
import com.baidu.navisdk.adapter.IBNRoutePlanManager
import com.baidu.navisdk.adapter.IBNaviListener
import com.baidu.navisdk.adapter.IBaiduNaviManager
import com.baidu.navisdk.adapter.struct.BNCameraInfo
import com.baidu.navisdk.adapter.struct.BNGuideConfig
import com.baidu.navisdk.adapter.struct.BNTrafficLight
import com.baidu.navisdk.adapter.struct.BNaviInfo
import com.baidu.navisdk.adapter.struct.BNavLineItem
import com.baidu.navisdk.adapter.struct.GuidePanelMessage
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.NavCamera
import com.zouhu.speedlimit.domain.model.NavEta
import com.zouhu.speedlimit.domain.model.NavManeuver
import com.zouhu.speedlimit.domain.model.NavPoint
import com.zouhu.speedlimit.domain.model.NavState
import com.zouhu.speedlimit.domain.model.NavTrafficLight
import com.zouhu.speedlimit.domain.model.NavTurn
import com.zouhu.speedlimit.domain.model.NavUiState
import com.zouhu.speedlimit.domain.model.TrafficLightState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real navigation bridge (Phase 2). Implements the frontend [NavSource] contract on
 * top of Baidu Map-Navi, option B (ADD_MAP=false): no Baidu map is created, our own
 * TextureMapView stays visible and the Velora HUD renders [state].
 *
 * G0 mitigations baked in: lanes via [LaneDrawableMapper], speed/limit via
 * [NavSentinels], per-light countdown only when the SDK actually delivers it.
 */
class BaiduNavSource : NavSource {
    private val _state = MutableStateFlow(NavUiState())
    override val state: StateFlow<NavUiState> = _state.asStateFlow()

    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private val _status = MutableStateFlow("导航未初始化")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _routeTabs = MutableStateFlow<List<RouteTab>>(emptyList())
    val routeTabs: StateFlow<List<RouteTab>> = _routeTabs.asStateFlow()

    data class RouteTab(val label: String, val lengthM: Int, val timeSec: Int, val lights: Int)

    private var activity: Activity? = null
    private var guideManager: IBNRouteGuideManager? = null
    private var naviInited = false
    private var initStarted = false
    private var pendingPlan: (() -> Unit)? = null
    var guideView: View? = null
        private set
    private var routePoints: List<NavPoint> = emptyList()
    private var currentRoad: String = ""
    private var remainLights: Int = 0

    fun attach(a: Activity) {
        activity = a
        ensureInit(a)
    }

    private fun ensureInit(a: Activity) {
        if (initStarted) return
        initStarted = true
        val naviRoot = java.io.File(a.getExternalFilesDir(null) ?: a.filesDir, "BaiduNaviSDK").apply { mkdirs() }
        val listener = object : IBaiduNaviManager.INaviInitListener {
            override fun onAuthResult(status: Int, msg: String?) {
                Log.i(TAG, "navi auth status=$status")
                _status.value = if (status == 0) "导航授权OK" else "导航授权失败 status=$status"
            }

            override fun initStart() = Unit

            override fun initSuccess() {
                naviInited = true
                runCatching { BaiduNaviManagerFactory.getCommonSettingManager().setMultiRouteEnable(true) }
                Log.i(TAG, "navi initSuccess")
                _status.value = "导航就绪"
                pendingPlan?.invoke()
                pendingPlan = null
            }

            override fun initFailed(errorCode: Int) {
                Log.w(TAG, "navi initFailed errorCode=$errorCode")
                _status.value = "导航初始化失败 code=$errorCode"
            }
        }
        runCatching {
            val config = BNaviInitConfig.Builder()
                .sdcardRootPath(naviRoot.absolutePath)
                .naviInitListener(listener)
                .build()
            BaiduNaviManagerFactory.getBaiduNaviManager().init(a.applicationContext, config)
        }.onFailure { Log.w(TAG, "navi init throw: ${it.message}") }
    }

    fun plan(start: NavPoint, end: NavPoint, endUid: String?, onResult: (Boolean) -> Unit) {
        // GPS start is WGS84; Baidu route plan expects bd09. End (POI) is already bd09.
        val (sLat, sLng) = com.zouhu.speedlimit.data.map.baidu.CoordUtil.wgs84ToBd09(start.lat, start.lng)
        val s = BNRoutePlanNode.Builder().name("起点").latitude(sLat).longitude(sLng).build()
        val eb = BNRoutePlanNode.Builder().name("终点").latitude(end.lat).longitude(end.lng)
        if (!endUid.isNullOrBlank()) eb.id(endUid)
        _status.value = "算路中…"
        val handler = object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                when (msg.what) {
                    IBNRoutePlanManager.MSG_NAVI_ROUTE_PLAN_SUCCESS,
                    IBNRoutePlanManager.MSG_NAVI_ROUTE_PLAN_TO_NAVI,
                    -> { captureRoute(); _status.value = "算路成功 ${routePoints.size}点"; onResult(true) }
                    IBNRoutePlanManager.MSG_NAVI_ROUTE_PLAN_FAILED,
                    IBNRoutePlanManager.MSG_NAVI_ROUTE_PLAN_CANCELED,
                    -> { _status.value = "算路失败 msg=${msg.what}"; onResult(false) }
                }
            }
        }
        val doPlan = {
            val ok = runCatching {
                BaiduNaviManagerFactory.getRoutePlanManager()
                    .routePlan(listOf(s, eb.build()), IBNRoutePlanManager.RoutePlanPreference.ROUTE_PLAN_PREFERENCE_DEFAULT, Bundle(), handler)
            }.getOrDefault(false)
            if (!ok) onResult(false)
        }
        // routePlan only works after navi initSuccess; queue until then.
        if (naviInited) doPlan() else pendingPlan = doPlan
    }

    private fun captureRoute() {
        val info = runCatching { BaiduNaviManagerFactory.getRoutePlanManager().getRoutePlanInfo() }.getOrNull() ?: return
        routePoints = info.routeInfoLatLngLists.orEmpty().firstOrNull()?.flatten().orEmpty()
            .map { NavPoint(it.latitude, it.longitude) }
        _routeTabs.value = info.routeTabInfos.orEmpty().map {
            RouteTab(it.pusLabelName ?: "", it.length.toInt(), it.passTime.toInt(), it.lights)
        }
        _state.value = _state.value.copy(route = routePoints)
    }

    fun startGuide(simulate: Boolean = false) {
        val a = activity ?: return
        val manager = runCatching { BaiduNaviManagerFactory.getRouteGuideManager() }.getOrNull() ?: return
        guideManager = manager
        val bundle = Bundle().apply {
            putBoolean(BNaviCommonParams.ProGuideKey.ADD_MAP, false) // option B: our map
            putBoolean(BNaviCommonParams.ProGuideKey.IS_REALNAVI, !simulate)
            putBoolean(BNaviCommonParams.ProGuideKey.IS_SUPPORT_FULL_SCREEN, false)
        }
        val view = runCatching { manager.onCreate(a, BNGuideConfig.Builder().params(bundle).build()) }.getOrNull()
        guideView = view
        view?.visibility = View.GONE // hide Baidu HUD; Velora HUD renders instead
        manager.setNaviListener(naviListener)
        manager.setTrafficLightListener(trafficLightListener)
        manager.onStart()
        manager.onResume()
        _active.value = true
        _state.value = _state.value.copy(navState = NavState.CRUISE, route = routePoints, arrived = false, reroute = false)
    }

    fun stop() {
        runCatching { guideManager?.onPause() }
        runCatching { guideManager?.onStop() }
        runCatching { guideManager?.onDestroy(false) }
        guideManager = null
        guideView = null
        _active.value = false
        _state.value = NavUiState()
    }

    private fun update(f: (NavUiState) -> NavUiState) { _state.value = f(_state.value) }

    private val naviListener = object : IBNaviListener() {
        override fun onGuideInfoUpdate(info: BNaviInfo?, panel: GuidePanelMessage?) {
            if (info == null) return
            update {
                it.copy(
                    navState = if (it.arrived) NavState.ARRIVED else NavState.TURN,
                    turn = NavTurn(info.distance, info.roadName ?: currentRoad, maneuver(info.turnIconName)),
                )
            }
        }

        override fun onRoadNameUpdate(name: String?) { currentRoad = name ?: "" }

        override fun onRemainInfoUpdate(remainDistance: Int, remainTime: Int) {
            update { it.copy(eta = NavEta(remainTime, remainDistance, System.currentTimeMillis() + remainTime * 1000L)) }
        }

        override fun onLaneInfoUpdate(action: IBNaviListener.Action?, items: MutableList<BNavLineItem>?) {
            val lanes = if (action == IBNaviListener.Action.SHOW) {
                LaneDrawableMapper.fromResourceNames(items.orEmpty().map { it.resName })
            } else emptyList()
            update { it.copy(lanes = lanes, navState = if (lanes.isNotEmpty()) NavState.INTERSECTION else it.navState) }
        }

        override fun onSpeedUpdate(speed: Int, speedLimit: Int) {
            update { it.copy(speedKmh = NavSentinels.speed(speed) ?: 0, speedLimit = NavSentinels.limit(speedLimit)) }
        }

        override fun onCameraInfoChanged(list: MutableList<BNCameraInfo>?) {
            val c = list.orEmpty().firstOrNull()
            update {
                it.copy(
                    camera = c?.let { cam -> NavCamera(CameraType.fromBaiduCode(cam.type), cam.dist, NavSentinels.limit(cam.speedLimit)) },
                    navState = if (c != null) NavState.CAMERA else it.navState,
                )
            }
        }

        override fun onRemainLightsUpdate(remainLights: Int, remainTime: Int) { this@BaiduNavSource.remainLights = remainLights }

        override fun onArriveDestination() { update { it.copy(arrived = true, navState = NavState.ARRIVED, turn = null, lanes = emptyList()) } }

        override fun onStartYawing(reason: String?) { update { it.copy(reroute = true, navState = NavState.REROUTE) } }

        override fun onYawingSuccess() { update { it.copy(reroute = false) } }

        override fun onNaviGuideEnd() { _active.value = false }
    }

    private val trafficLightListener = object : IBNRouteGuideManager.TrafficLightListener {
        override fun onTrafficLightUpdate(lights: ArrayList<BNTrafficLight>?) {
            val detail = lights.orEmpty().firstOrNull()?.detailList?.firstOrNull { it.isMainFlow }
                ?: lights.orEmpty().firstOrNull()?.detailList?.firstOrNull()
            if (detail == null) { update { it.copy(trafficLight = null) }; return }
            update {
                it.copy(
                    trafficLight = NavTrafficLight(color(detail.color), detail.countdownTime.takeIf { c -> c > 0 }),
                    navState = NavState.LIGHT,
                )
            }
        }
    }

    private fun maneuver(turnIconName: String?): NavManeuver {
        val n = turnIconName.orEmpty()
        return when {
            n.contains("uturn") -> NavManeuver.UTURN
            n.contains("slight_left") -> NavManeuver.SLIGHT_LEFT
            n.contains("slight_right") -> NavManeuver.SLIGHT_RIGHT
            n.contains("left") -> NavManeuver.LEFT
            n.contains("right") -> NavManeuver.RIGHT
            n.contains("round") -> NavManeuver.ROUNDABOUT
            else -> NavManeuver.STRAIGHT
        }
    }

    // SDK color codes verified against real-device logs in Phase 2; default UNKNOWN.
    private fun color(code: Int): TrafficLightState = when (code) {
        1 -> TrafficLightState.RED
        2 -> TrafficLightState.GREEN
        3 -> TrafficLightState.YELLOW
        else -> TrafficLightState.UNKNOWN
    }

    private companion object {
        const val TAG = "VeloraNav"
    }
}