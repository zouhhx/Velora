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
import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.search.core.PoiInfo
import com.baidu.mapapi.search.geocode.GeoCoder
import com.baidu.mapapi.search.geocode.OnGetGeoCoderResultListener
import com.baidu.mapapi.search.geocode.ReverseGeoCodeOption
import com.baidu.mapapi.search.geocode.ReverseGeoCodeResult
import com.baidu.mapapi.search.poi.OnGetPoiSearchResultListener
import com.baidu.mapapi.search.poi.PoiCitySearchOption
import com.baidu.mapapi.search.poi.PoiDetailResult
import com.baidu.mapapi.search.poi.PoiDetailSearchResult
import com.baidu.mapapi.search.poi.PoiIndoorResult
import com.baidu.mapapi.search.poi.PoiResult
import com.baidu.mapapi.search.poi.PoiSearch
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
    var city by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PoiItem>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<PoiItem?>(null) }
    var routePts by remember { mutableStateOf<List<NavPoint>>(emptyList()) }
    val tabs by source.routeTabs.collectAsStateWithLifecycle()
    val navStatus by source.status.collectAsStateWithLifecycle()
    val progress = remember { Animatable(1f) }

    val geo = remember { GeoCoder.newInstance() }
    val poi = remember { PoiSearch.newInstance() }
    DisposableEffect(Unit) { onDispose { geo.destroy(); poi.destroy() } }

    // Baidu POI search requires a city; derive it from the current fix.
    LaunchedEffect(cruise.gpsHasFix, cruise.latitude, cruise.longitude) {
        if (!cruise.gpsHasFix) { status = "等待定位以确定城市…"; return@LaunchedEffect }
        geo.setOnGetGeoCodeResultListener(object : OnGetGeoCoderResultListener {
            override fun onGetGeoCodeResult(result: com.baidu.mapapi.search.geocode.GeoCodeResult?) = Unit

            override fun onGetReverseGeoCodeResult(result: ReverseGeoCodeResult?) {
                city = result?.addressDetail?.city ?: ""
                if (city.isBlank()) status = "无法解析当前城市" else status = ""
            }
        })
        runCatching { geo.reverseGeoCode(ReverseGeoCodeOption().location(LatLng(cruise.latitude, cruise.longitude))) }
    }

    LaunchedEffect(query, city) {
        if (query.isBlank()) { results = emptyList(); status = if (city.isBlank()) "等待定位以确定城市…" else ""; return@LaunchedEffect }
        if (city.isBlank()) { status = "等待定位以确定城市…"; return@LaunchedEffect }
        delay(300)
        poi.setOnGetPoiSearchResultListener(object : OnGetPoiSearchResultListener {
            override fun onGetPoiResult(result: PoiResult?) {
                val list = result?.allPoi.orEmpty()
                results = list.mapNotNull { p -> p.location?.let { PoiItem(p.name ?: "", p.uid ?: "", it.latitude, it.longitude) } }
                status = when {
                    result == null -> "搜索无响应"
                    result.error != com.baidu.mapapi.search.core.SearchResult.ERRORNO.NO_ERROR -> "搜索错误:${result.error}"
                    results.isEmpty() -> "无结果，换个关键词"
                    else -> ""
                }
            }

            override fun onGetPoiDetailResult(result: PoiDetailResult?) = Unit
            override fun onGetPoiDetailResult(result: PoiDetailSearchResult?) = Unit
            override fun onGetPoiIndoorResult(result: PoiIndoorResult?) = Unit
        })
        val started = runCatching {
            poi.searchInCity(PoiCitySearchOption().city(city).keyword(query).pageNum(0).pageCapacity(10))
        }.getOrDefault(false)
        if (!started) status = "搜索请求失败"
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
        if (status.isNotBlank()) {
            Text(status, color = colors.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Text(navStatus, color = colors.dim, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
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
                                status = "规划路线中…"
                                source.plan(
                                    NavPoint(cruise.latitude, cruise.longitude),
                                    NavPoint(item.lat, item.lng),
                                    item.uid,
                                ) { ok ->
                                    if (ok) { routePts = source.state.value.route; status = "" } else status = "算路失败"
                                }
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