package com.zouhu.speedlimit.ui.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zouhu.speedlimit.data.nav.SimNavSource
import com.zouhu.speedlimit.ui.CruiseViewModel
import com.zouhu.speedlimit.ui.screen.MapLayer
import com.zouhu.speedlimit.ui.theme.LocalSlmColors

/**
 * Navigation host (option B): our own map + custom Velora HUD, no Baidu navi view.
 * Guidance comes from a [com.zouhu.speedlimit.data.nav.NavSource]; today a simulation,
 * later the backend navi bridge implementing the same NavUiState contract.
 */
@Composable
fun NavScreen(viewModel: CruiseViewModel, onExit: () -> Unit) {
    val colors = LocalSlmColors.current
    val source = remember { SimNavSource() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(source) { source.run(scope) }
    val nav by source.state.collectAsStateWithLifecycle()
    val cruise by viewModel.state.collectAsStateWithLifecycle()
    val progress = remember { Animatable(1f) }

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
        NavHud(nav = nav, onExit = onExit)
    }
}