package com.zouhu.speedlimit.ui.nav

import android.app.Activity
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import com.zouhu.speedlimit.data.settings.AppSettings
import com.zouhu.speedlimit.data.tts.TtsPlayer
import com.zouhu.speedlimit.di.AppGraph
import com.zouhu.speedlimit.domain.model.NavManeuver
import com.zouhu.speedlimit.ui.CruiseViewModel
import com.zouhu.speedlimit.ui.screen.MapLayer
import com.zouhu.speedlimit.ui.theme.LocalSlmColors

/**
 * Navigation host (option B): our own map + Velora HUD. Guidance comes from a
 * [com.zouhu.speedlimit.data.nav.NavSource]: simulation for review, or the real
 * Baidu bridge once a route is planned and started from [NavSearchScreen].
 */
@Composable
fun NavScreen(viewModel: CruiseViewModel, onExit: () -> Unit) {
    val colors = LocalSlmColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sim = remember { SimNavSource() }
    val real = remember { BaiduNavSource() }
    var useReal by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    val cruise by viewModel.state.collectAsStateWithLifecycle()
    val settings by remember { AppGraph.settingsRepository(context).settings }
        .collectAsStateWithLifecycle(initialValue = AppSettings())
    val realActive by real.active.collectAsStateWithLifecycle()
    val nav by (if (useReal) real.state else sim.state).collectAsStateWithLifecycle()
    val tts = remember { TtsPlayer(context) }
    val progress = remember { Animatable(1f) }

    DisposableEffect(Unit) {
        onDispose {
            tts.release()
            real.stop()
            viewModel.setNavActive(false)
        }
    }
    LaunchedEffect(useReal) { if (!useReal) sim.run(scope) }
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
        if (msg != null) tts.speak(msg, settings.gatewayUrl, settings.gatewayToken, cruise.ttsEnabled)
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
        // Baidu guide view (option B has no map); kept GONE so only the Velora HUD shows.
        AndroidView(
            factory = { FrameLayout(it) },
            update = { fl ->
                fl.removeAllViews()
                real.guideView?.let { fl.addView(it) }
            },
            modifier = Modifier.fillMaxSize(),
        )
        NavHud(nav = nav, onExit = onExit)
        Text(
            "搜索",
            color = colors.text,
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surface)
                .clickable { showSearch = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
        if (showSearch) {
            NavSearchScreen(
                source = real,
                cruise = cruise,
                onStartNav = { useReal = true; showSearch = false },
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