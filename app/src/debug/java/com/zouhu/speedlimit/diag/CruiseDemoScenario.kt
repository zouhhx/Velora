package com.zouhu.speedlimit.diag

import com.zouhu.speedlimit.domain.engine.DistanceFormat
import com.zouhu.speedlimit.domain.engine.IntervalEngine
import com.zouhu.speedlimit.domain.engine.OverspeedDetector
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.DirectionalTrafficLight
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.IntervalSnapshot
import com.zouhu.speedlimit.domain.model.Lane
import com.zouhu.speedlimit.domain.model.LaneDirection
import com.zouhu.speedlimit.domain.model.OverSpeedState
import com.zouhu.speedlimit.domain.model.TrafficLightFlow
import com.zouhu.speedlimit.domain.model.TrafficLightInfo
import com.zouhu.speedlimit.domain.model.TrafficLightPhase
import com.zouhu.speedlimit.domain.model.TrafficLightState
import com.zouhu.speedlimit.ui.CruiseUiState
import kotlin.math.floor
import kotlin.math.roundToInt

data class CruiseDemoStep(
    val id: String,
    val stageNumber: Int,
    val title: String,
    val expectation: String,
    val durationMs: Long,
)

data class CruiseDemoFrame(
    val stepIndex: Int,
    val step: CruiseDemoStep,
    val stepProgress: Float,
    val totalProgress: Float,
    val finished: Boolean,
    val uiState: CruiseUiState,
    val severeAlertActive: Boolean,
)

/**
 * Pure deterministic timeline for the debug-only Home Cruise capsule & layout showcase.
 *
 * Drives the exact production [OverspeedDetector], [IntervalEngine], [DistanceFormat], and
 * [CruiseUiState] models — including Horizon-only features (road speed limit, multi-direction
 * traffic lights, cruise lane guide) — so all capsules, transitions, and high-density concurrent
 * layouts can be verified on device regardless of live server entitlements.
 */
object CruiseDemoScenario {
    const val ROAD_LIMIT_KMH = 80
    const val POINT_CAM_LIMIT_KMH = 60
    const val INTERVAL_LIMIT_KMH = 80
    private const val INTERVAL_LENGTH_M = 3_000.0

    val steps: List<CruiseDemoStep> = listOf(
        CruiseDemoStep(
            id = "searching_to_live",
            stageNumber = 1,
            title = "搜星占位 → 车速与限速点亮",
            expectation = "先展示「—」搜星呼吸占位，随后切换实速 52 与左下角 60 限速牌（沿 160 满表刻度定位）",
            durationMs = 4_800L,
        ),
        CruiseDemoStep(
            id = "plain_overspeed",
            stageNumber = 2,
            title = "普通路段超速（无电子眼）",
            expectation = "车速高于道路限速 80，但无电子眼与区间时保持正常色、无徽章、无红光",
            durationMs = 4_500L,
        ),
        CruiseDemoStep(
            id = "point_camera_over",
            stageNumber = 3,
            title = "单点电子眼 + 轻度超速（OVER）",
            expectation = "底部弹出 60 限速单点测速胶囊（与道路限速 80 独立）；车速静态变红、无红光闪烁",
            durationMs = 5_000L,
        ),
        CruiseDemoStep(
            id = "point_camera_severe",
            stageNumber = 4,
            title = "单点电子眼 + 严重超速（SEVERE）",
            expectation = "车速表、「超速」徽章与全屏四边红光同步闪烁，胶囊距离持续递减",
            durationMs = 5_500L,
        ),
        CruiseDemoStep(
            id = "lanes_and_single_light",
            stageNumber = 5,
            title = "巡航车道 + 单方向红绿灯切换",
            expectation = "展示 4 车道引导 + 单灯实时倒计时（绿 → 黄 → 红自动翻相）",
            durationMs = 5_500L,
        ),
        CruiseDemoStep(
            id = "wide_lanes_and_multi_light",
            stageNumber = 6,
            title = "5 车道组合 + 多方向红绿灯",
            expectation = "限速 40 滑至左下刻度；核验左转+掉头单主干粗细一致与多方向红绿灯贴底排版",
            durationMs = 5_500L,
        ),
        CruiseDemoStep(
            id = "interval_approach",
            stageNumber = 7,
            title = "进入区间测速前（≤800m）",
            expectation = "底部切换为「进入区间测速」胶囊与 80 限速，平均圆盘此时仍隐藏",
            durationMs = 4_500L,
        ),
        CruiseDemoStep(
            id = "interval_inside_normal",
            stageNumber = 8,
            title = "区间测速中 · 均速正常",
            expectation = "车速表平滑微缩，下方弹出「区间平均」圆盘（正常态）与剩余距离胶囊",
            durationMs = 4_000L,
        ),
        CruiseDemoStep(
            id = "interval_inside_over",
            stageNumber = 8,
            title = "区间测速中 · 均速轻度超速",
            expectation = "均速与瞬时均轻度超限：圆盘与主表静态变红，不触发全屏红光闪烁",
            durationMs = 4_000L,
        ),
        CruiseDemoStep(
            id = "interval_inside_severe",
            stageNumber = 8,
            title = "区间测速中 · 均速严重超速",
            expectation = "实时车速回落正常，均速超阈值触发圆盘与全屏四边红光同步闪烁",
            durationMs = 4_500L,
        ),
        CruiseDemoStep(
            id = "realistic_max_concurrent",
            stageNumber = 9,
            title = "现实极限并发（均速+车道+胶囊）",
            expectation = "主速度计绝对不动不侵占地图，下方紧凑容纳区间均速 + 5 车道 + 区间测速胶囊",
            durationMs = 5_000L,
        ),
        CruiseDemoStep(
            id = "max_density_concurrent",
            stageNumber = 9,
            title = "极端并发压测（叠加三方向红绿灯）",
            expectation = "主速度计仍纹丝不动，区间均速与三方向红绿灯自动并排适配，完整无裁切",
            durationMs = 6_500L,
        ),
        CruiseDemoStep(
            id = "interval_exit_clean",
            stageNumber = 10,
            title = "高速 120 限速 · 胶囊全部退场",
            expectation = "底部胶囊与区间圆盘全部平滑收起，120 限速牌滑至左上刻度且圆环完整无裁切",
            durationMs = 4_200L,
        ),
    )

    val totalDurationMs: Long = steps.sumOf { it.durationMs }

    fun stepStartMs(index: Int): Long {
        val clamped = index.coerceIn(0, steps.lastIndex)
        var acc = 0L
        for (i in 0 until clamped) acc += steps[i].durationMs
        return acc
    }

    fun stepIndexAt(elapsedMs: Long): Int {
        val clamped = elapsedMs.coerceIn(0L, totalDurationMs)
        var acc = 0L
        for (i in steps.indices) {
            val end = acc + steps[i].durationMs
            if (clamped < end || i == steps.lastIndex) return i
            acc = end
        }
        return steps.lastIndex
    }

    internal fun mildOverSpeed(limit: Int, thresholdPct: Int): Int {
        if (thresholdPct <= 0) return limit + 1
        val severeEdge = floor(limit * (1.0 + thresholdPct / 100.0)).toInt()
        val mid = ((limit + severeEdge) / 2.0).roundToInt()
        return mid.coerceIn(limit + 1, severeEdge.coerceAtLeast(limit + 1))
    }

    internal fun severeOverSpeed(limit: Int, thresholdPct: Int): Int =
        floor(limit * (1.0 + thresholdPct / 100.0)).toInt() + 4

    fun frameAt(
        elapsedMs: Long,
        thresholdPct: Int,
        stepAnchorEpochMs: Long = 1_700_000_000_000L,
    ): CruiseDemoFrame {
        val clampedMs = elapsedMs.coerceIn(0L, totalDurationMs)
        val finished = elapsedMs >= totalDurationMs
        val stepIdx = stepIndexAt(clampedMs)
        val baseStep = steps[stepIdx]
        val localMs = (clampedMs - stepStartMs(stepIdx)).coerceIn(0L, baseStep.durationMs)
        val p = (localMs.toFloat() / baseStep.durationMs.toFloat()).coerceIn(0f, 1f)
        val totalP = (clampedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)

        val mildCamera = mildOverSpeed(POINT_CAM_LIMIT_KMH, thresholdPct)
        val severeCamera = severeOverSpeed(POINT_CAM_LIMIT_KMH, thresholdPct)
        val severeRoad = severeOverSpeed(ROAD_LIMIT_KMH, thresholdPct)
        val mildInterval = mildOverSpeed(INTERVAL_LIMIT_KMH, thresholdPct)
        val severeInterval = severeOverSpeed(INTERVAL_LIMIT_KMH, thresholdPct)

        val step = if (thresholdPct == 0 && (baseStep.id == "point_camera_over" || baseStep.id == "interval_inside_over")) {
            baseStep.copy(expectation = "当前设置为 +0% 阈值，超限即直接触发 SEVERE 严重报警")
        } else {
            baseStep
        }

        var showSpeed = true
        var speedKmh = 62
        var roadLimit: Int? = ROAD_LIMIT_KMH
        var lanes: List<Lane> = emptyList()
        var cameraAhead = false
        var cameraType = CameraType.OTHER
        var cameraDistText = ""
        var cameraLabel = ""
        var cameraLimit: Int? = null
        var trafficLight: TrafficLightInfo? = null
        var interval = IntervalSnapshot()
        var intervalLimit: Int? = null
        var intervalAvgVisible = false

        when (baseStep.id) {
            "searching_to_live" -> {
                if (p < 0.45f) {
                    showSpeed = false
                    speedKmh = 0
                    roadLimit = null
                } else {
                    showSpeed = true
                    speedKmh = 52
                    roadLimit = 60
                }
            }
            "plain_overspeed" -> {
                speedKmh = severeRoad
                roadLimit = ROAD_LIMIT_KMH
            }
            "point_camera_over" -> {
                speedKmh = mildCamera
                cameraAhead = true
                cameraType = CameraType.SPEED
                cameraDistText = DistanceFormat.format(lerp(720.0, 460.0, p))
                cameraLabel = "测速拍照"
                cameraLimit = POINT_CAM_LIMIT_KMH
            }
            "point_camera_severe" -> {
                speedKmh = severeCamera
                cameraAhead = true
                cameraType = CameraType.SPEED
                cameraDistText = DistanceFormat.format(lerp(440.0, 110.0, p))
                cameraLabel = "测速拍照"
                cameraLimit = POINT_CAM_LIMIT_KMH
            }
            "lanes_and_single_light" -> {
                speedKmh = 54
                lanes = FOUR_LANES
                trafficLight = TrafficLightInfo(
                    distanceM = 140.0,
                    timestampMs = stepAnchorEpochMs,
                    phases = listOf(
                        TrafficLightPhase(TrafficLightState.GREEN, countdownSec = 2, periodSec = 2),
                        TrafficLightPhase(TrafficLightState.YELLOW, countdownSec = 2, periodSec = 2),
                        TrafficLightPhase(TrafficLightState.RED, countdownSec = 25, periodSec = 25),
                    ),
                )
            }
            "wide_lanes_and_multi_light" -> {
                speedKmh = 38
                roadLimit = 40
                lanes = FIVE_LANES
                trafficLight = multiDirectionLight(stepAnchorEpochMs)
            }
            "interval_approach" -> {
                speedKmh = 78
                val distStart = lerp(680.0, 140.0, p)
                interval = IntervalSnapshot(
                    phase = IntervalPhase.APPROACH,
                    distanceToStartM = distStart,
                )
                intervalLimit = INTERVAL_LIMIT_KMH
                cameraAhead = true
                cameraType = CameraType.INTERVAL
                cameraLabel = "进入区间测速"
                cameraDistText = DistanceFormat.format(distStart)
                cameraLimit = INTERVAL_LIMIT_KMH
            }
            "interval_inside_normal" -> {
                speedKmh = 76
                val traveled = lerp(250.0, 1_050.0, p)
                interval = IntervalSnapshot(
                    phase = IntervalPhase.INSIDE,
                    traveledM = traveled,
                    elapsedS = 45.0,
                    validSpeedS = 45.0,
                    avgKmh = 75.0,
                    lengthM = INTERVAL_LENGTH_M,
                )
                intervalLimit = INTERVAL_LIMIT_KMH
                intervalAvgVisible = true
                cameraAhead = true
                cameraType = CameraType.INTERVAL
                cameraLabel = "区间测速结束"
                cameraDistText = DistanceFormat.format(interval.remainingM)
                cameraLimit = INTERVAL_LIMIT_KMH
            }
            "interval_inside_over" -> {
                speedKmh = mildInterval
                val traveled = lerp(1_050.0, 1_850.0, p)
                interval = IntervalSnapshot(
                    phase = IntervalPhase.INSIDE,
                    traveledM = traveled,
                    elapsedS = 80.0,
                    validSpeedS = 80.0,
                    avgKmh = mildInterval.toDouble(),
                    lengthM = INTERVAL_LENGTH_M,
                )
                intervalLimit = INTERVAL_LIMIT_KMH
                intervalAvgVisible = true
                cameraAhead = true
                cameraType = CameraType.INTERVAL
                cameraLabel = "区间测速结束"
                cameraDistText = DistanceFormat.format(interval.remainingM)
                cameraLimit = INTERVAL_LIMIT_KMH
            }
            "interval_inside_severe" -> {
                speedKmh = 76
                val traveled = lerp(1_850.0, 2_500.0, p)
                interval = IntervalSnapshot(
                    phase = IntervalPhase.INSIDE,
                    traveledM = traveled,
                    elapsedS = 115.0,
                    validSpeedS = 115.0,
                    avgKmh = severeInterval.toDouble(),
                    lengthM = INTERVAL_LENGTH_M,
                )
                intervalLimit = INTERVAL_LIMIT_KMH
                intervalAvgVisible = true
                cameraAhead = true
                cameraType = CameraType.INTERVAL
                cameraLabel = "区间测速结束"
                cameraDistText = DistanceFormat.format(interval.remainingM)
                cameraLimit = INTERVAL_LIMIT_KMH
            }
            "realistic_max_concurrent" -> {
                speedKmh = severeRoad
                lanes = FIVE_LANES
                val traveled = lerp(2_420.0, 2_620.0, p)
                interval = IntervalSnapshot(
                    phase = IntervalPhase.INSIDE,
                    traveledM = traveled,
                    elapsedS = 122.0,
                    validSpeedS = 122.0,
                    avgKmh = severeInterval.toDouble(),
                    lengthM = INTERVAL_LENGTH_M,
                )
                intervalLimit = INTERVAL_LIMIT_KMH
                intervalAvgVisible = true
                cameraAhead = true
                cameraType = CameraType.INTERVAL
                cameraLabel = "区间测速结束"
                cameraDistText = DistanceFormat.format(interval.remainingM)
                cameraLimit = INTERVAL_LIMIT_KMH
            }
            "max_density_concurrent" -> {
                speedKmh = severeRoad
                lanes = FIVE_LANES
                val traveled = lerp(2_620.0, 2_860.0, p)
                interval = IntervalSnapshot(
                    phase = IntervalPhase.INSIDE,
                    traveledM = traveled,
                    elapsedS = 132.0,
                    validSpeedS = 132.0,
                    avgKmh = severeInterval.toDouble(),
                    lengthM = INTERVAL_LENGTH_M,
                )
                intervalLimit = INTERVAL_LIMIT_KMH
                intervalAvgVisible = true
                cameraAhead = true
                cameraType = CameraType.INTERVAL
                cameraLabel = "区间测速结束"
                cameraDistText = DistanceFormat.format(interval.remainingM)
                cameraLimit = INTERVAL_LIMIT_KMH
                trafficLight = multiDirectionLight(stepAnchorEpochMs)
            }
            "interval_exit_clean" -> {
                speedKmh = 108
                roadLimit = 120
            }
        }

        val enforcementLimit = when {
            interval.phase == IntervalPhase.INSIDE -> intervalLimit
            interval.phase == IntervalPhase.APPROACH && cameraType == CameraType.INTERVAL -> intervalLimit
            cameraAhead -> cameraLimit
            else -> null
        }
        val overSpeed = if (!showSpeed || !cameraAhead) {
            OverSpeedState.NORMAL
        } else {
            OverspeedDetector.classify(
                speedKmh = speedKmh.toDouble(),
                limit = enforcementLimit,
                cameraAhead = true,
                intervalPhase = interval.phase,
                thresholdPct = thresholdPct,
            )
        }
        val intervalAvgState = if (intervalAvgVisible) {
            IntervalEngine.averageState(interval.avgKmh, intervalLimit, thresholdPct)
        } else {
            OverSpeedState.NORMAL
        }
        val severeAlertActive = overSpeed == OverSpeedState.SEVERE ||
            (intervalAvgVisible && intervalAvgState == OverSpeedState.SEVERE)

        val uiState = CruiseUiState(
            speedKmh = speedKmh,
            limit = roadLimit,
            lanes = lanes,
            overSpeed = overSpeed,
            cameraAhead = cameraAhead,
            cameraType = cameraType,
            cameraDistText = cameraDistText,
            cameraLabel = cameraLabel,
            cameraLimit = cameraLimit,
            trafficLight = trafficLight,
            interval = interval,
            intervalLimit = intervalLimit,
            intervalAvg = intervalAvgState,
            intervalAvgVisible = intervalAvgVisible,
            thresholdPct = thresholdPct,
            hasPosition = true,
            showCruiseData = showSpeed,
            showSpeed = showSpeed,
        )

        return CruiseDemoFrame(
            stepIndex = stepIdx,
            step = step,
            stepProgress = p,
            totalProgress = totalP,
            finished = finished,
            uiState = uiState,
            severeAlertActive = severeAlertActive,
        )
    }

    private fun multiDirectionLight(anchorEpochMs: Long) = TrafficLightInfo(
        distanceM = 160.0,
        timestampMs = anchorEpochMs,
        directions = listOf(
            DirectionalTrafficLight(
                flow = TrafficLightFlow.STRAIGHT,
                phases = listOf(
                    TrafficLightPhase(TrafficLightState.RED, countdownSec = 18, periodSec = 18),
                    TrafficLightPhase(TrafficLightState.GREEN, countdownSec = 24, periodSec = 24),
                ),
            ),
            DirectionalTrafficLight(
                flow = TrafficLightFlow.LEFT,
                phases = listOf(
                    TrafficLightPhase(TrafficLightState.GREEN, countdownSec = 11, periodSec = 11),
                    TrafficLightPhase(TrafficLightState.YELLOW, countdownSec = 3, periodSec = 3),
                    TrafficLightPhase(TrafficLightState.RED, countdownSec = 26, periodSec = 26),
                ),
            ),
            DirectionalTrafficLight(
                flow = TrafficLightFlow.RIGHT,
                phases = listOf(
                    TrafficLightPhase(TrafficLightState.FLASHING_YELLOW, countdownSec = 60, periodSec = 60),
                ),
            ),
        ),
    )

    private fun lerp(start: Double, end: Double, fraction: Float): Double =
        start + (end - start) * fraction.coerceIn(0f, 1f)

    private val FOUR_LANES: List<Lane> = listOf(
        Lane(setOf(LaneDirection.LEFT)),
        Lane(setOf(LaneDirection.STRAIGHT)),
        Lane(setOf(LaneDirection.STRAIGHT, LaneDirection.RIGHT)),
        Lane(setOf(LaneDirection.RIGHT)),
    )

    private val FIVE_LANES: List<Lane> = listOf(
        Lane(setOf(LaneDirection.UTURN, LaneDirection.LEFT)),
        Lane(setOf(LaneDirection.LEFT)),
        Lane(setOf(LaneDirection.STRAIGHT)),
        Lane(setOf(LaneDirection.STRAIGHT, LaneDirection.RIGHT)),
        Lane(setOf(LaneDirection.RIGHT)),
    )
}
