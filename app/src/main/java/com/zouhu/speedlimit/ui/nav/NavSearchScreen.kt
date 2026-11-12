package com.zouhu.speedlimit.ui.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baidu.mapapi.search.sug.SuggestionSearch
import com.baidu.mapapi.search.sug.SuggestionSearchOption
import com.zouhu.speedlimit.data.nav.BaiduNavSource
import com.zouhu.speedlimit.domain.model.NavPoint
import com.zouhu.speedlimit.ui.CruiseUiState
import com.zouhu.speedlimit.ui.screen.MapLayer
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import kotlinx.coroutines.delay

data class PoiItem(val name: String, val uid: String, val lat: Double, val lng: Double)

/** Phase 1: search -> pick POI -> multi-route preview on our map -> start navigation. */
@Composable
fun NavSearchScreen(
    source: BaiduNavSource,
    cruise: CruiseUiState,
    onStartNav: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalSlmColors.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PoiItem>>(emptyList()) }
    var selected by remember { mutableStateOf<PoiItem?>(null) }
    var routePts by remember { mutableStateOf<List<NavPoint>>(emptyList()) }
    val tabs by source.routeTabs.collectAsStateWithLifecycle()
    val progress = remember { Animatable(1f) }
    val sug = remember { SuggestionSearch.newInstance() }
    DisposableEffect(Unit) { onDispose { sug.destroy() } }

    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); return@LaunchedEffect }
        delay(300)
        sug.setOnGetSuggestionResultListener { res ->
            results = res?.allSuggestions.orEmpty().mapNotNull { s ->
                s.pt?.let { PoiItem(s.key ?: "", s.uid ?: "", it.latitude, it.longitude) }
            }
        }
        runCatching { sug.requestSuggestion(SuggestionSearchOption().keyword(query)) }
    }

    Column(Modifier.fillMaxSize().background(colors.bg).statusBarsPadding().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("返回", color = colors.muted, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onBack))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; selected = null },
                placeholder = { Text("搜索目的地", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        if (selected == null) {
            LazyColumn(Modifier.fillMaxSize().padding(top = 10.dp)) {
                items(results) { item ->
                    Text(
                        item.name,
                        color = colors.text,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = item
                                source.plan(
                                    NavPoint(cruise.latitude, cruise.longitude),
                                    NavPoint(item.lat, item.lng),
                                    item.uid,
                                ) { ok -> if (ok) routePts = source.state.value.route }
                            }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp))) {
                MapLayer(
                    ak = cruise.directAk,
                    latitude = cruise.latitude,
                    longitude = cruise.longitude,
                    hasFix = cruise.gpsHasFix,
                    showStatic = true,
                    loadStatic = true,
                    homeScale = 1f,
                    progress = progress,
                    route = routePts,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEach { tab ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.text.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                    ) {
                        Text(tab.label, color = colors.mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("${tab.lengthM / 1000}公里 · ${tab.timeSec / 60}分钟", color = colors.text, fontSize = 12.sp)
                        Text("${tab.lights} 个红绿灯", color = colors.muted, fontSize = 10.sp)
                    }
                }
            }
            Text(
                "开始导航",
                color = colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.mint)
                    .clickable(enabled = routePts.isNotEmpty()) {
                        source.startGuide(simulate = false)
                        onStartNav()
                    }
                    .padding(vertical = 13.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}