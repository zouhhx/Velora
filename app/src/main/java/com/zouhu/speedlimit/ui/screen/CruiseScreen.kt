package com.zouhu.speedlimit.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zouhu.speedlimit.domain.model.CameraType
import com.zouhu.speedlimit.domain.model.IntervalPhase
import com.zouhu.speedlimit.domain.model.OverSpeedState
import com.zouhu.speedlimit.domain.model.TrafficLightInfo
import com.zouhu.speedlimit.ui.CruiseUiState
import com.zouhu.speedlimit.ui.CruiseViewModel
import com.zouhu.speedlimit.ui.component.CameraCapsule
import com.zouhu.speedlimit.ui.component.IntervalAvgCircle
import com.zouhu.speedlimit.ui.component.LaneGuide
import com.zouhu.speedlimit.ui.component.LimitSign
import com.zouhu.speedlimit.ui.component.SpeedGauge
import com.zouhu.speedlimit.ui.nav.NavScreen
import com.zouhu.speedlimit.ui.component.TrafficLightCapsule
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

private val SlmEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun CruiseScreen(viewModel: CruiseViewModel) {
    var showSettings by remember { mutableStateOf(false) }
    var showNav by remember { mutableStateOf(false) }
    var mapExpanded by remember { mutableStateOf(false) }
    var mapSettled by remember { mutableStateOf(false) }
    val mapProgress = remember { Animatable(0f) }

    BackHandler(enabled = showSettings || mapExpanded || showNav) {
        when {
            showNav -> showNav = false
            showSettings -> showSettings = false
            else -> mapExpanded = false
        }
    }

    LaunchedEffect(mapExpanded) {
        mapProgress.animateTo(
            if (mapExpanded) 1f else 0f,
            tween(620, easing = SlmEase),
        )
    }
    LaunchedEffect(mapExpanded) {
        if (mapExpanded) {
            delay(640)
            mapSettled = true
        } else {
            mapSettled = false
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(LocalSlmColors.current.bg)) {
        val landscape = maxWidth > maxHeight

        // One continuous map layer: the same decorative map lives in the corner and expands.
        MapTransitionLayer(
            viewModel = viewModel,
            progress = mapProgress,
            showStatic = mapSettled,
            loadStatic = mapExpanded,
            landscape = landscape,
            modifier = Modifier.fillMaxSize(),
        )

        AnimatedVisibility(
            visible = !mapExpanded,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(434, easing = SlmEase)) +
                scaleIn(tween(620, easing = SlmEase), initialScale = 0.98f),
            exit = fadeOut(tween(434, easing = SlmEase)) +
                scaleOut(tween(620, easing = SlmEase), targetScale = 0.98f),
        ) {
            CruiseLayer(
                viewModel = viewModel,
                landscape = landscape,
                onOpenMap = { mapExpanded = true },
            )
        }

        AnimatedVisibility(
            visible = mapExpanded,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(527, easing = SlmEase)),
            exit = fadeOut(tween(527, easing = SlmEase)),
        ) {
            MapChromeHost(
                viewModel = viewModel,
                live = mapExpanded,
                onClose = { mapExpanded = false },
                onOpenSettings = { showSettings = true },
                onOpenNav = { showNav = true },
            )
        }

        AnimatedVisibility(
            visible = showSettings,
            modifier = Modifier.fillMaxSize(),
            enter = slideInHorizontally(tween(320, easing = SlmEase)) { it } +
                fadeIn(tween(180, easing = SlmEase)),
            exit = slideOutHorizontally(tween(260, easing = SlmEase)) { it } +
                fadeOut(tween(160, easing = SlmEase)),
        ) {
            SettingsHost(viewModel = viewModel, onClose = { showSettings = false })
        }

        AnimatedVisibility(
            visible = showNav,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(320, easing = SlmEase)) +
                scaleIn(tween(420, easing = SlmEase), initialScale = 0.98f),
            exit = fadeOut(tween(260, easing = SlmEase)) +
                scaleOut(tween(360, easing = SlmEase), targetScale = 0.98f),
        ) {
            NavScreen(viewModel = viewModel, onExit = { showNav = false })
        }
    }
}

@Composable
private fun MapTransitionLayer(
    viewModel: CruiseViewModel,
    progress: Animatable<Float, AnimationVector1D>,
    showStatic: Boolean,
    loadStatic: Boolean,
    landscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val homeScale = if (landscape) 1f else 0.38f
    Box(
        modifier.fillMaxSize().graphicsLayer {
            val p = progress.value.coerceIn(0f, 1f)
            if (landscape) {
                translationX = (1f - p) * size.width / 2f
            } else {
                val scale = homeScale + (1f - homeScale) * p
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(1f, 0f)
            }
            compositingStrategy = CompositingStrategy.Offscreen
        }.drawWithContent {
            drawContent()
            val a = (1f - progress.value).coerceIn(0f, 1f)
            // Erase the map's OWN left/bottom edge alpha to transparent (inside the
            // map's offscreen layer) so the page background shows through. Being part
            // of the map layer itself, it can never be mis-ordered against the map.
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Black.copy(alpha = a),
                    0.13f to Color.Black.copy(alpha = a * 0.5f),
                    0.42f to Color.Transparent,
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstOut,
            )
            if (!landscape) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.78f to Color.Transparent,
                        0.90f to Color.Black.copy(alpha = a * 0.5f),
                        1f to Color.Black.copy(alpha = a),
                    ),
                    blendMode = BlendMode.DstOut,
                )
            }
        },
    ) {
        MapLayerHost(
            viewModel = viewModel,
            showStatic = showStatic,
            loadStatic = loadStatic,
            homeScale = homeScale,
            progress = progress,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun CruiseLayer(
    viewModel: CruiseViewModel,
    landscape: Boolean,
    onOpenMap: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                CruiseContent(state, true, Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.weight(1f))
            }
        } else {
            CruiseContent(state, false, Modifier.fillMaxSize())
        }

        // The map region itself is the entry (tap the map to open it), matching the HTML map-hit.
        Box(
            Modifier
                .align(if (landscape) Alignment.CenterEnd else Alignment.TopEnd)
                .then(
                    // HTML map-hit is 44% x 38% in portrait and the whole right half in landscape.
                    if (landscape) Modifier.fillMaxHeight().fillMaxWidth(0.5f)
                    else Modifier.fillMaxWidth(0.44f).fillMaxHeight(0.38f)
                )
                .clickable(onClick = onOpenMap)
        )
    }
}

private data class MapTarget(
    val ak: String,
    val latitude: Double,
    val longitude: Double,
    val hasFix: Boolean,
)

private data class MapStatus(
    val speedKmh: Int,
    val limit: Int?,
    val over: Boolean,
    val trafficLight: TrafficLightInfo?,
)

@Composable
private fun MapLayerHost(
    viewModel: CruiseViewModel,
    showStatic: Boolean,
    loadStatic: Boolean,
    homeScale: Float,
    progress: Animatable<Float, AnimationVector1D>,
    modifier: Modifier = Modifier,
) {
    val initialTarget = remember(viewModel) {
        val s = viewModel.state.value
        MapTarget(s.directAk, s.latitude, s.longitude, s.gpsHasFix)
    }
    var target by remember(viewModel) { mutableStateOf(initialTarget) }
    LaunchedEffect(viewModel) {
        while (true) {
            val s = viewModel.state.value
            target = MapTarget(s.directAk, s.latitude, s.longitude, s.gpsHasFix)
            delay(500)
        }
    }
    MapLayer(
        ak = target.ak,
        latitude = target.latitude,
        longitude = target.longitude,
        hasFix = target.hasFix,
        showStatic = showStatic,
        loadStatic = loadStatic,
        homeScale = homeScale,
        progress = progress,
        modifier = modifier.fillMaxSize(),
    )
}

@Composable
private fun SettingsHost(viewModel: CruiseViewModel, onClose: () -> Unit) {
    val settingsFlow = remember(viewModel) {
        viewModel.state
            .map { SettingsUi(it.thresholdPct, it.soundEnabled, it.keepScreenOn, it.directAk, it.ttsEnabled) }
            .distinctUntilChanged()
    }
    val state by settingsFlow.collectAsStateWithLifecycle(initialValue = SettingsUi())
    SettingsScreen(
        state = state,
        onThreshold = viewModel::setThreshold,
        onSound = viewModel::setSoundEnabled,
        onTts = viewModel::setTtsEnabled,
        onKeepScreenOn = viewModel::setKeepScreenOn,
        onDirectAk = viewModel::setDirectAk,
        onClose = onClose,
    )
}

@Composable
private fun MapChromeHost(
    viewModel: CruiseViewModel,
    live: Boolean,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNav: () -> Unit,
) {
    val initialStatus = remember(viewModel) {
        val s = viewModel.state.value
        MapStatus(
            speedKmh = s.speedKmh,
            limit = s.limit,
            over = s.overSpeed == OverSpeedState.OVER || s.overSpeed == OverSpeedState.SEVERE,
            trafficLight = s.trafficLight,
        )
    }
    var status by remember(viewModel) { mutableStateOf(initialStatus) }
    LaunchedEffect(viewModel, live) {
        if (!live) return@LaunchedEffect
        // No text invalidation during the transform; resume the live speed once it settles.
        delay(560)
        while (true) {
            val s = viewModel.state.value
            status = MapStatus(
                speedKmh = s.speedKmh,
                limit = s.limit,
                over = s.overSpeed == OverSpeedState.OVER || s.overSpeed == OverSpeedState.SEVERE,
                trafficLight = s.trafficLight,
            )
            delay(120)
        }
    }
    MapChrome(
        speedKmh = status.speedKmh,
        over = status.over,
        limit = status.limit,
        trafficLight = status.trafficLight,
        onClose = onClose,
        onOpenSettings = onOpenSettings,
        onOpenNav = onOpenNav,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun CruiseContent(state: CruiseUiState, landscape: Boolean, modifier: Modifier = Modifier) {
    val inside = state.cameraType == CameraType.INTERVAL && state.interval.phase == IntervalPhase.INSIDE
    val gaugeSize = if (landscape) 180.dp else 296.dp
    val avgSize = if (landscape) 104.dp else 128.dp
    val signSize = gaugeSize * if (landscape) 0.311f else 0.243f
    val topPad = if (landscape) 18.dp else 54.dp
    val bottomPad = if (landscape) 16.dp else 30.dp
    val avgGap by animateDpAsState(if (inside) 26.dp else 0.dp, tween(500, easing = SlmEase))
    val avgEnter = fadeIn(tween(500, easing = SlmEase)) +
        scaleIn(tween(500, easing = SlmEase), initialScale = 0.85f)
    val avgExit = fadeOut(tween(300, easing = SlmEase)) +
        scaleOut(tween(300, easing = SlmEase), targetScale = 0.85f)

    Column(
        modifier = modifier.padding(top = topPad, bottom = bottomPad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (landscape) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GaugeWithSign(state, gaugeSize, signSize)
                    Spacer(Modifier.width(avgGap))
                    AnimatedVisibility(visible = inside, enter = avgEnter, exit = avgExit) {
                        IntervalAvgCircle(
                            state.interval.avgKmh.roundToInt(), state.intervalAvg, state.limit,
                            diameter = avgSize,
                        )
                    }
                }
            } else {
                GaugeWithSign(state, gaugeSize, signSize)
                androidx.compose.animation.AnimatedVisibility(
                    visible = inside,
                    enter = avgEnter,
                    exit = avgExit,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                ) {
                    IntervalAvgCircle(
                        state.interval.avgKmh.roundToInt(), state.intervalAvg, state.limit,
                        diameter = avgSize,
                    )
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        ) {
            LaneGuide(
                lanes = state.lanes,
                visible = state.lanes.isNotEmpty(),
                cellHeight = if (landscape) 42.dp else 54.dp,
                cellMinWidth = if (landscape) 34.dp else 46.dp,
            )
            CameraCapsule(
                visible = state.cameraAhead,
                cameraType = state.cameraType,
                distText = state.cameraDistText,
                label = state.cameraLabel,
                limit = state.limit,
                compact = landscape,
            )
            TrafficLightCapsule(
                info = state.trafficLight,
                compact = landscape,
            )
        }
    }
}

@Composable
private fun GaugeWithSign(state: CruiseUiState, gaugeSize: androidx.compose.ui.unit.Dp, signSize: androidx.compose.ui.unit.Dp) {
    Box(contentAlignment = Alignment.Center) {
        SpeedGauge(state.speedKmh, state.overSpeed, diameter = gaugeSize)
        LimitSign(
            state.limit,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = (-6).dp),
            size = signSize,
        )
    }
}