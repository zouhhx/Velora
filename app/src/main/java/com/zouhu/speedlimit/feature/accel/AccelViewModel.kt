package com.zouhu.speedlimit.feature.accel

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zouhu.speedlimit.data.location.LocationQuality
import com.zouhu.speedlimit.data.location.LocationRepository
import com.zouhu.speedlimit.di.AppGraph
import com.zouhu.speedlimit.domain.model.GpsSample
import com.zouhu.speedlimit.domain.model.LocationSource
import com.zouhu.speedlimit.feature.accel.core.AccelSpeedFilter
import com.zouhu.speedlimit.feature.accel.core.GnssFix
import com.zouhu.speedlimit.feature.accel.core.PerformanceCalculator
import com.zouhu.speedlimit.feature.accel.core.SegmentResult
import com.zouhu.speedlimit.feature.accel.core.TestMode
import com.zouhu.speedlimit.feature.accel.core.TestRecord
import com.zouhu.speedlimit.feature.accel.core.TestStore
import com.zouhu.speedlimit.feature.accel.core.ZeroHundredSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class AccelAction {
    START,
    CANCEL_STANDBY,
    END,
    RETRY,
}

data class AccelResultUi(
    val durationText: String,
    val zeroTo60Text: String,
    val zeroTo100Text: String,
    val bestText: String,
    val valid: Boolean,
    val qualityText: String,
    val reason: String?,
    val isNewBest: Boolean,
)

data class AccelHistoryItem(
    val id: Long,
    val durationText: String,
    val startedAtMs: Long,
    val valid: Boolean,
    val qualityText: String,
    val gpsRateText: String,
    val reason: String?,
    val totalGText: String,
    val assistEnabled: Boolean,
    val assistValidated: Boolean,
    val isBest: Boolean,
)

data class AccelSegmentItem(
    val rangeLabel: String,
    val durationText: String,
    val avgGText: String,
    val valid: Boolean,
)

data class AccelHistoryDetail(
    val id: Long,
    val zeroTo60Text: String,
    val totalGText: String,
    val assistText: String,
    val segments: List<AccelSegmentItem>,
)

/**
 * Pure formatting helpers for persisted zero-to-100 runs so JVM unit tests can verify best-run
 * selection, duration precision, signal quality labels, and 0-60 / 10 km/h segment derivation
 * without Android SQLite.
 */
internal object AccelHistoryFormatter {
    fun formatDuration(ms: Long, rateHz: Double): String {
        if (ms <= 0L) return "—"
        val seconds = ms / 1000.0
        return if (rateHz >= 5.0) {
            String.format(Locale.US, "%.2f", seconds)
        } else {
            String.format(Locale.US, "%.1f", seconds)
        }
    }

    fun formatDurationWithUnit(ms: Long, rateHz: Double): String {
        val core = formatDuration(ms, rateHz)
        return if (core == "—") core else "$core s"
    }

    fun qualityLabel(quality: String?): String = when (quality) {
        TestRecord.QUALITY_GOOD -> "正常"
        TestRecord.QUALITY_FAIR -> "一般"
        TestRecord.QUALITY_POOR -> "低置信"
        TestRecord.QUALITY_INTERRUPTED -> "信号中断"
        TestRecord.QUALITY_ABORTED -> "已取消"
        else -> "数据不足"
    }

    fun formatGpsRate(rateHz: Double): String {
        if (!rateHz.isFinite() || rateHz <= 0.0) return ""
        return if (rateHz >= 1.5) {
            String.format(Locale.US, "%.0f Hz", rateHz)
        } else {
            String.format(Locale.US, "%.1f Hz", rateHz)
        }
    }

    fun formatG(g: Double): String =
        if (g.isFinite() && g > 0.0) String.format(Locale.US, "%.2f G", g) else "—"

    fun formatTimestamp(epochMs: Long, locale: Locale = Locale.getDefault()): String {
        if (epochMs <= 0L) return ""
        val fmt = SimpleDateFormat("M月d日 HH:mm", locale)
        return fmt.format(Date(epochMs))
    }

    fun buildHistoryItems(
        records: List<TestRecord>,
        mode: TestMode = TestMode.ZERO_100,
    ): List<AccelHistoryItem> {
        val filtered = records.filter { it.mode == null || it.mode == mode }
        val bestId = filtered
            .filter { it.valid && it.durationMs > 0L }
            .minWithOrNull(compareBy<TestRecord> { it.durationMs }.thenByDescending { it.startedAtMs })
            ?.id
        return filtered.map { record ->
            val timestamp = if (record.startedAtMs > 0L) record.startedAtMs else record.createdAtMs
            AccelHistoryItem(
                id = record.id,
                durationText = if (record.valid && record.durationMs > 0L) {
                    formatDurationWithUnit(record.durationMs, record.gpsRateHz)
                } else {
                    "—"
                },
                startedAtMs = timestamp,
                valid = record.valid && record.durationMs > 0L,
                qualityText = qualityLabel(record.quality),
                gpsRateText = formatGpsRate(record.gpsRateHz),
                reason = record.reason?.takeIf { !record.valid && it.isNotBlank() },
                totalGText = formatG(record.totalG),
                assistEnabled = record.assistEnabled,
                assistValidated = record.assistValidated,
                isBest = bestId != null && record.id == bestId,
            )
        }
    }

    fun buildDetail(record: TestRecord): AccelHistoryDetail {
        val rate = record.gpsRateHz
        val crossing60 = PerformanceCalculator.crossing(record.samples, 60.0)?.tMs
        val zeroTo60Text = if (record.valid && crossing60 != null) {
            formatDurationWithUnit(crossing60.roundToLong(), rate)
        } else {
            // Fallback: sum valid 0..60 km/h segments if raw samples are absent.
            val segs60 = record.segments.filter { it.upperKmh <= 60.0 + 1e-6 }
            val allValid = segs60.size == 6 && segs60.all { it.durationMs != null && it.durationMs > 0L }
            if (record.valid && allValid) {
                val sumMs = segs60.sumOf { it.durationMs ?: 0L }
                formatDurationWithUnit(sumMs, rate)
            } else {
                "—"
            }
        }
        val assistText = when {
            !record.assistEnabled -> "未启用"
            record.assistValidated -> "已辅助"
            else -> "未触发"
        }
        val segments = record.segments.map { seg ->
            val validSeg = seg.durationMs != null && seg.durationMs > 0L &&
                (seg.status == SegmentResult.OK || seg.status == SegmentResult.LOW)
            AccelSegmentItem(
                rangeLabel = seg.label(),
                durationText = if (seg.durationMs != null && seg.durationMs > 0L) {
                    String.format(Locale.US, "%.2f s", seg.durationMs / 1000.0)
                } else {
                    "—"
                },
                avgGText = if (seg.avgG != null && seg.avgG.isFinite() && seg.avgG > 0.0) {
                    String.format(Locale.US, "%.2f G", seg.avgG)
                } else {
                    "—"
                },
                valid = validSeg,
            )
        }
        return AccelHistoryDetail(
            id = record.id,
            zeroTo60Text = zeroTo60Text,
            totalGText = formatG(record.totalG),
            assistText = assistText,
            segments = segments,
        )
    }
}

/**
 * Structured status so the UI never branches on display copy.
 *
 * `statusTitle` / `statusDetail` come from `ZeroHundredSession` as human-readable strings;
 * comparing them (`== "完成"`) would silently break the moment that copy changes.
 */
enum class AccelStatusKind {
    WAITING_GPS,
    READY,
    STANDBY,
    RUNNING,
    FINISHED_VALID,
    FINISHED_INVALID,
}

data class AccelUiState(
    val modeLabel: String = "0–100 km/h",
    val statusTitle: String = "等待 GPS",
    val statusDetail: String = "首次定位约 5–30 秒",
    val statusKind: AccelStatusKind = AccelStatusKind.WAITING_GPS,
    val timerText: String = "0.00",
    val speedKmh: Int = 0,
    val progress: Float = 0f,
    val hasFix: Boolean = false,
    val bestText: String = "—",
    val bestDateMs: Long? = null,
    val assistEnabled: Boolean = false,
    val assistAvailable: Boolean = true,
    val assistToggleEnabled: Boolean = true,
    val action: AccelAction = AccelAction.START,
    val result: AccelResultUi? = null,
    /** Populated only for an invalid run; previously computed but never surfaced. */
    val resultReason: String? = null,
    /** Signal-quality label for the last run; previously computed but never surfaced. */
    val resultQuality: String? = null,
    val isNewBest: Boolean = false,
    val history: List<AccelHistoryItem> = emptyList(),
    val historyValidCount: Int = 0,
    val expandedHistoryId: Long? = null,
    val expandedDetail: AccelHistoryDetail? = null,
    val loadingDetailId: Long? = null,
)

/**
 * Read-only adapter around Velora's existing location flow.
 *
 * It never starts a network provider and never touches Baidu; the old zero-to-100
 * state machine and calculator consume the same GpsSample values as the cruise UI.
 */
class AccelViewModel(app: Application) : AndroidViewModel(app) {
    private val mode = TestMode.ZERO_100
    private val location: LocationRepository = AppGraph.locationRepository(app)
    private val store = TestStore(app)
    private val storeExecutor = Executors.newSingleThreadExecutor()
    private val filter = AccelSpeedFilter()
    private val recent = ArrayDeque<GnssFix>()
    private val prefs = app.getSharedPreferences("velora_accel_prefs", Context.MODE_PRIVATE)
    private var assistEnabled = prefs.getBoolean(KEY_ASSIST, false)
    private val assistSensor = AccelAssistSensor(app) { linear, gyro, eventNs ->
        session?.onAccel(linear, gyro, eventNs)
    }
    private var assistAvailable = assistSensor.available

    private var session: ZeroHundredSession? = null
    private var lastRecord: TestRecord? = null
    private var bestRecord: TestRecord? = null
    private var historyItems: List<AccelHistoryItem> = emptyList()
    private var expandedHistoryId: Long? = null
    private var expandedDetail: AccelHistoryDetail? = null
    private var loadingDetailId: Long? = null
    private var lastFixNanos = 0L
    private var foreground = false
    private var newBest = false

    private val _state = kotlinx.coroutines.flow.MutableStateFlow(AccelUiState())
    val state: kotlinx.coroutines.flow.StateFlow<AccelUiState> = _state

    private val listener = object : ZeroHundredSession.Listener {
        override fun onSessionUpdated() {
            updateState()
        }

        override fun onTestFinished(record: TestRecord?) {
            lastRecord = record
            newBest = false
            if (record != null && record.valid) {
                val oldBest = bestRecord?.durationMs
                newBest = oldBest == null || oldBest <= 0L || record.durationMs < oldBest
            }
            updateState()
            assistSensor.stop()
            if (record != null) saveRecord(record)
        }
    }

    init {
        loadHistory()
        viewModelScope.launch {
            location.latest.collect { sample -> onLocation(sample) }
        }
        viewModelScope.launch {
            while (isActive) {
                delay(50L)
                if (foreground) {
                    session?.tick(SystemClock.elapsedRealtimeNanos())
                    updateState()
                }
            }
        }
    }

    fun onHostStart() {
        foreground = true
        syncAssistSensor()
        updateState()
    }

    fun onHostStop() {
        foreground = false
        assistSensor.stop()
        // Same contract as the old zero-to-100 page: leaving while timing invalidates
        // the run; waiting/finished sessions stay visible if the screen comes back.
        session?.let { if (it.isRunningLike) it.stopAndInvalidate() }
        updateState()
    }

    fun setAssistEnabled(enabled: Boolean) {
        if (session?.isRunningLike == true) return
        assistEnabled = enabled
        prefs.edit().putBoolean(KEY_ASSIST, enabled).apply()
        session?.setAssistEnabled(enabled)
        syncAssistSensor()
        updateState()
    }

    fun toggleExpandHistory(id: Long) {
        if (expandedHistoryId == id) {
            expandedHistoryId = null
            expandedDetail = null
            loadingDetailId = null
            updateState()
            return
        }
        expandedHistoryId = id
        expandedDetail = null
        loadingDetailId = id
        updateState()
        storeExecutor.execute {
            val loaded = runCatching { store.load(id) }.getOrNull()
            val detail = loaded?.let { AccelHistoryFormatter.buildDetail(it) }
            viewModelScope.launch(Dispatchers.Main.immediate) {
                if (expandedHistoryId == id) {
                    expandedDetail = detail
                    loadingDetailId = null
                    updateState()
                }
            }
        }
    }

    fun deleteHistoryRecord(id: Long) {
        if (expandedHistoryId == id) {
            expandedHistoryId = null
            expandedDetail = null
            loadingDetailId = null
        }
        if (lastRecord?.id == id) {
            lastRecord = null
            newBest = false
        }
        storeExecutor.execute {
            runCatching { store.delete(id) }
            val all = runCatching { store.loadAll() }.getOrDefault(emptyList())
            val best = runCatching { store.bestValid(mode) }.getOrNull()
            val items = AccelHistoryFormatter.buildHistoryItems(all, mode)
            viewModelScope.launch(Dispatchers.Main.immediate) {
                bestRecord = best
                historyItems = items
                updateState()
            }
        }
    }

    fun clearHistory() {
        expandedHistoryId = null
        expandedDetail = null
        loadingDetailId = null
        lastRecord = null
        newBest = false
        storeExecutor.execute {
            runCatching { store.deleteAll() }
            viewModelScope.launch(Dispatchers.Main.immediate) {
                bestRecord = null
                historyItems = emptyList()
                updateState()
            }
        }
    }

    private fun syncAssistSensor() {
        if (!assistAvailable) {
            assistSensor.stop()
            session?.setAssistSensorMissing(true)
            return
        }
        val current = session
        val should = AccelAssistPolicy.shouldRegister(
            assistEnabled = assistEnabled,
            foreground = foreground,
            sessionActive = current != null,
            sessionFinished = current?.isFinishedLike == true,
            sensorAvailable = assistAvailable,
        )
        if (should) {
            if (!assistSensor.start()) {
                assistAvailable = false
                session?.setAssistSensorMissing(true)
            }
        } else {
            assistSensor.stop()
        }
        session?.setAssistEnabled(assistEnabled)
    }

    fun onPrimaryAction() {
        val current = session
        when {
            current == null -> startPrepare()
            current.isRunningLike -> current.cancel()
            current.isFinishedLike -> {
                resetSession()
                startPrepare()
            }
            else -> {
                // Cancel standby before the run has started.
                session = null
                lastRecord = null
                assistSensor.stop()
                updateState()
            }
        }
    }

    fun reset() {
        session?.reset()
        session = null
        lastRecord = null
        newBest = false
        assistSensor.stop()
        filter.reset()
        updateState()
    }

    private fun startPrepare() {
        if (session != null) return
        val next = ZeroHundredSession(listener, mode)
        next.setAssistEnabled(assistEnabled)
        next.setForcedStart(false)
        next.setAssistSensorMissing(!assistAvailable)
        if (mode.isStationary) {
            // Reuse the old page's pre-roll injection so a driver who just stopped
            // does not have to wait another full two seconds after pressing start.
            // Feed ALL recent fixes in chronological order (not just stationary ones)
            // so any intervening or current movement properly resets standstill state.
            val cutoff = SystemClock.elapsedRealtimeNanos() - 4_000_000_000L
            for (fix in recent) {
                if (fix.elapsedNanos >= cutoff) {
                    next.onGnssFix(fix)
                }
            }
        }
        lastRecord = null
        newBest = false
        session = next
        syncAssistSensor()
        updateState()
    }

    private fun resetSession() {
        session?.reset()
        session = null
        lastRecord = null
        newBest = false
        assistSensor.stop()
        updateState()
    }

    private fun onLocation(sample: GpsSample) {
        if (!isUsableAccelSample(sample)) return
        if (lastFixNanos > 0L && sample.elapsedRealtimeNanos <= lastFixNanos) return

        val fix = GnssFix(
            sample.elapsedRealtimeNanos,
            sample.timestampMs,
            sample.speedMps,
            if (sample.hasAccuracy) sample.accuracyM.toDouble() else Double.NaN,
            if (sample.hasSpeedAccuracy) sample.speedAccuracyMps.toDouble() else Double.NaN,
            sample.latitude,
            sample.longitude,
        )
        lastFixNanos = fix.elapsedNanos
        recent.addLast(fix)
        while (recent.isNotEmpty() && recent.first.elapsedNanos < fix.elapsedNanos - 6_000_000_000L) {
            recent.removeFirst()
        }
        filter.onFix(sample.speedMps, fix.elapsedNanos)
        if (foreground) {
            session?.onGnssFix(fix)
            updateState()
        }
    }

    private fun updateState() {
        val now = SystemClock.elapsedRealtimeNanos()
        val current = session
        val hasFix = lastFixNanos > 0L && now - lastFixNanos <= 3_000_000_000L
        val displayKmh = if (hasFix) filter.tick(now) else 0.0
        val elapsed = current?.getElapsedMs(now) ?: 0.0
        val timer = formatTimer(elapsed)
        val progress = when {
            current?.isFinishedLike == true -> 1f
            else -> (displayKmh / 100.0).toFloat().coerceIn(0f, 1f)
        }
        val title = when {
            current != null -> current.statusTitle
            hasFix -> "准备就绪"
            else -> "等待 GPS"
        }
        val detail = when {
            current != null -> {
                val base = current.statusDetail
                if (!hasFix) "$base · GPS 准备中" else base
            }
            hasFix -> "停稳 2 秒后起步"
            else -> "首次定位约 5–30 秒"
        }
        val action = when {
            current == null -> AccelAction.START
            current.isRunningLike -> AccelAction.END
            current.isFinishedLike -> AccelAction.RETRY
            else -> AccelAction.CANCEL_STANDBY
        }
        val builtResult = lastRecord?.let { buildResult(it) }
        val statusKind = when {
            current == null -> if (hasFix) AccelStatusKind.READY else AccelStatusKind.WAITING_GPS
            current.isRunningLike -> AccelStatusKind.RUNNING
            current.isFinishedLike ->
                if (lastRecord?.valid == true) AccelStatusKind.FINISHED_VALID
                else AccelStatusKind.FINISHED_INVALID
            else -> AccelStatusKind.STANDBY
        }
        val best = bestRecord?.takeIf { it.durationMs > 0L }
        _state.value = AccelUiState(
            modeLabel = mode.label,
            statusTitle = title,
            statusDetail = detail,
            statusKind = statusKind,
            timerText = timer,
            speedKmh = displayKmh.roundToInt().coerceAtLeast(0),
            progress = progress,
            hasFix = hasFix,
            bestText = best?.let { AccelHistoryFormatter.formatDurationWithUnit(it.durationMs, it.gpsRateHz) } ?: "—",
            bestDateMs = best?.startedAtMs?.takeIf { it > 0L },
            assistEnabled = assistEnabled,
            assistAvailable = assistAvailable,
            assistToggleEnabled = AccelAssistPolicy.canToggle(current?.isRunningLike == true),
            action = action,
            result = builtResult,
            resultReason = builtResult?.reason,
            resultQuality = builtResult?.qualityText,
            isNewBest = builtResult?.isNewBest == true,
            history = historyItems,
            historyValidCount = historyItems.count { it.valid },
            expandedHistoryId = expandedHistoryId,
            expandedDetail = expandedDetail,
            loadingDetailId = loadingDetailId,
        )
    }

    private fun buildResult(record: TestRecord): AccelResultUi {
        val rate = record.gpsRateHz
        val zeroTo60 = PerformanceCalculator.crossing(record.samples, 60.0)?.tMs
        val quality = AccelHistoryFormatter.qualityLabel(record.quality)
        return AccelResultUi(
            durationText = if (record.valid) AccelHistoryFormatter.formatDurationWithUnit(record.durationMs, rate) else "—",
            zeroTo60Text = if (record.valid && zeroTo60 != null) {
                AccelHistoryFormatter.formatDurationWithUnit(zeroTo60.roundToLong(), rate)
            } else {
                "—"
            },
            zeroTo100Text = if (record.valid) AccelHistoryFormatter.formatDurationWithUnit(record.durationMs, rate) else "—",
            bestText = bestRecord?.takeIf { it.durationMs > 0L }?.let {
                AccelHistoryFormatter.formatDurationWithUnit(it.durationMs, it.gpsRateHz)
            } ?: "—",
            valid = record.valid,
            qualityText = quality,
            reason = record.reason?.takeIf { !record.valid && it.isNotBlank() },
            isNewBest = newBest && record.valid,
        )
    }

    private fun saveRecord(record: TestRecord) {
        storeExecutor.execute {
            runCatching { store.save(record) }
            val all = runCatching { store.loadAll() }.getOrDefault(emptyList())
            val best = runCatching { store.bestValid(mode) }.getOrNull()
            val items = AccelHistoryFormatter.buildHistoryItems(all, mode)
            viewModelScope.launch(Dispatchers.Main.immediate) {
                bestRecord = best
                historyItems = items
                updateState()
            }
        }
    }

    private fun loadHistory() {
        storeExecutor.execute {
            val all = runCatching { store.loadAll() }.getOrDefault(emptyList())
            val best = runCatching { store.bestValid(mode) }.getOrNull()
            val items = AccelHistoryFormatter.buildHistoryItems(all, mode)
            viewModelScope.launch(Dispatchers.Main.immediate) {
                bestRecord = best
                historyItems = items
                updateState()
            }
        }
    }

    private fun formatTimer(ms: Double): String {
        if (ms <= 0.0) return "0.00"
        return String.format(Locale.US, "%.2f", ms / 1000.0)
    }

    private companion object {
        const val KEY_ASSIST = "zero100_assist"
    }

    override fun onCleared() {
        assistSensor.stop()
        // Close SQLite only after any queued saveRecord() completes, off the main thread.
        storeExecutor.execute { runCatching { store.close() } }
        storeExecutor.shutdown()
        super.onCleared()
    }
}

/**
 * Pure GNSS speed gate for zero-to-100 timing aligned with [LocationQuality.canShowSpeed].
 *
 * Accepts native GPS (when satellite count is absent or >= 4) and FUSED fixes that carry either
 * borrowed GNSS speed (`speedFromGnss`) OR a real platform GNSS satellite count (>= 4), while
 * still rejecting indoor/unbacked FUSED fixes and mocked locations.
 */
internal fun isUsableAccelSample(sample: GpsSample): Boolean {
    if (!sample.hasFix || !sample.hasSpeed || sample.elapsedRealtimeNanos <= 0L) return false
    if (sample.isMock) return false
    if (sample.hasSatelliteCount && sample.satelliteCount < LocationQuality.MIN_SPEED_SATELLITES) {
        return false
    }
    return when (sample.source) {
        LocationSource.GPS -> true
        LocationSource.FUSED -> sample.speedFromGnss || sample.hasSatelliteCount
        else -> false
    }
}
