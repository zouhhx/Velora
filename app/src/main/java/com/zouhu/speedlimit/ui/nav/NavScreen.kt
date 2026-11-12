package com.zouhu.speedlimit.ui.nav

import android.app.Activity
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zouhu.speedlimit.data.nav.BaiduNavSource
import com.zouhu.speedlimit.data.nav.SimNavSource
import com.zouhu.speedlimit.data.tts.TtsPlayer
import com.zouhu.speedlimit.domain.model.NavManeuver
import com.zouhu.speedlimit.domain.model.NavUiState
import com.zouhu.speedlimit.ui.CruiseViewModel
import com.zouhu.speedlimit.ui.screen.MapLayer
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import kotlinx.coroutines.Job

/**
 * Navigation host (option B): our own map + Velora HUD. Entry is IDLE (real GPS speed,
 * no guidance) until a route is planned and started; a deliberate "演示" toggle runs
 * the simulation for review. Real guidance comes from [BaiduNavSource].
 */
@Composable
fun NavScreen(viewModel: CruiseViewModel, onExit: () -> Unit) {
    val colors = LocalSlmColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sim = remember { SimNavSource() }
    val real = remember { BaiduNavSource() }
    var useReal by remember { mutableStateOf(false) }
    var demo by remember { mutableStateOf(false) }
    var simJob by remember { mutableStateOf<Job?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    val cruise by viewModel.state.collectAsStateWithLifecycle()
    val realActive by real.active.collectAsStateWithLifecycle()
    val realState by real.state.collectAsStateWithLifecycle()
    val simState by sim.state.collectAsStateWithLifecycle()
    val nav = when {
        useReal -> realState
        demo -> simState
        else -> NavUiState(speedKmh = cruise.speedKmh, speedLimit = cruise.limit)
    }
    val tts = remember { TtsPlayer(context) }
    val progress = remember { Animatable(1f) }

    DisposableEffect(Unit) {
        onDispose {
            simJob?.cancel()
            tts.release()
            real.stop()
            viewModel.setNavActive(false)
        }
    }
    LaunchedEffect(demo) {
        if (demo) simJob = sim.run(scope) else { simJob?.cancel(); simJob = null }
    }
    LaunchedEffect(Unit) { (context as? Activity)?.let { real.attach(it) } }
    LaunchedEffect(useReal, realActive) { viewModel.setNavActive(useReal && realActive) }

    LaunchedEffect(nav.arrived, nav.reroute, nav.turn?.roadName, nav.turn?.distanceM) {
        val turn = nav.turn
        val msg = when {
            nav.arrived -> "已到达目的地"
            nav.reroute -> "偏航，正在重新规划路线"
            turn != null -> "前方${turn.distanceM}米${maneuverText(turn.maneuver)}进入${turn.roadName}"
            else -> null
        }
        if (msg != null) tts.speak(msg, cruise.ttsEnabled)
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        MapLayer(
            ak = cruise.directAk,
            latitude = cruise.latitude,
            longitude = cruise.longitude,
            hasFix = cruise.gpsHasFix,
            showStatic = true,
            loadStatic = true,
            homeScale = 1f,
            progress = progress,
            route = nav.route,
            modifier = Modifier.fillMaxSize(),
        )
        AndroidView(
            factory = { FrameLayout(it) },
            update = { fl ->
                fl.removeAllViews()
                real.guideView?.let { fl.addView(it) }
            },
            modifier = Modifier.fillMaxSize(),
        )
        NavHud(nav = nav, onExit = onExit)

        if (!useReal && !demo && nav.route.isEmpty()) {
            Text(
                "点击右上「搜索」选择目的地开始导航",
                color = colors.muted,
                fontSize = 13.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surface)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }

        Row(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (demo) "演示中" else "演示",
                color = if (demo) colors.mint else colors.muted,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surface)
                    .clickable { demo = !demo }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
            Text(
                "搜索",
                color = colors.text,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surface)
                    .clickable { showSearch = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        if (showSearch) {
            NavSearchScreen(
                source = real,
                cruise = cruise,
                onStartNav = { useReal = true; demo = false; showSearch = false },
                onBack = { showSearch = false },
            )
        }
    }
}

private fun maneuverText(m: NavManeuver): String = when (m) {
    NavManeuver.LEFT -> "左转"
    NavManeuver.RIGHT -> "右转"
    NavManeuver.UTURN -> "掉头"
    NavManeuver.SLIGHT_LEFT -> "稍向左转"
    NavManeuver.SLIGHT_RIGHT -> "稍向右转"
    NavManeuver.ROUNDABOUT -> "进入环岛"
    NavManeuver.ARRIVE -> "到达"
    else -> "直行"
}