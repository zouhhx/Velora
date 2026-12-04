package com.zouhu.speedlimit.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
import com.baidu.mapapi.search.poi.PoiNearbySearchOption
import com.baidu.mapapi.search.poi.PoiResult
import com.baidu.mapapi.search.poi.PoiSearch
import com.baidu.mapapi.search.poi.PoiSortType
import com.baidu.mapapi.search.sug.OnGetSuggestionResultListener
import com.baidu.mapapi.search.sug.SuggestionResult
import com.baidu.mapapi.search.sug.SuggestionSearch
import com.baidu.mapapi.search.sug.SuggestionSearchOption
import com.zouhu.speedlimit.data.map.baidu.CoordUtil
import com.zouhu.speedlimit.data.nav.BaiduNavSource
import com.zouhu.speedlimit.data.nav.NavTrace
import com.zouhu.speedlimit.data.search.SearchHistoryStore
import com.zouhu.speedlimit.data.search.SearchPlace
import com.zouhu.speedlimit.data.search.distanceMeters
import com.zouhu.speedlimit.data.search.SearchRanking
import com.zouhu.speedlimit.data.search.formatDistance
import com.zouhu.speedlimit.domain.model.NavPoint
import com.zouhu.speedlimit.ui.CruiseUiState
import com.zouhu.speedlimit.ui.component.SlmBackButton
import com.zouhu.speedlimit.ui.screen.MapLayer
import com.zouhu.speedlimit.ui.theme.LocalSlmColors
import com.zouhu.speedlimit.ui.theme.SlmMotion
import com.zouhu.speedlimit.ui.theme.SlmShapes
import com.zouhu.speedlimit.ui.theme.SlmSpace
import com.zouhu.speedlimit.ui.theme.SlmTypeTokens
import com.zouhu.speedlimit.ui.theme.SlmTypography
import com.zouhu.speedlimit.ui.theme.rememberReducedMotion
import com.zouhu.speedlimit.ui.theme.slmPressable
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean

private enum class SearchPhase { IDLE, SEARCHING, EMPTY }
private enum class PlanPhase { IDLE, NO_POSITION, PLANNING, FAILED }

private sealed interface SearchBanner {
    data object None : SearchBanner
    data class Error(val message: String) : SearchBanner
    data class Progress(val message: String) : SearchBanner
    data class Info(val message: String) : SearchBanner
}

/**
 * `SearchPlace` is not `Parcelable`, so it is persisted field-by-field. Without this the
 * picked destination — and with it the whole route-preview page — vanished on recreation.
 */
private val SearchPlaceSaver: Saver<SearchPlace?, Any> = listSaver(
    save = { place ->
        place?.let {
            listOf(it.name, it.uid, it.lat, it.lng, it.address, it.city, it.area, it.distanceM)
        } ?: emptyList()
    },
    restore = { saved ->
        if (saved.size < 8) {
            null
        } else {
            SearchPlace(
                name = saved[0] as String,
                uid = saved[1] as String,
                lat = saved[2] as Double,
                lng = saved[3] as Double,
                address = saved[4] as String,
                city = saved[5] as String,
                area = saved[6] as String,
                distanceM = saved[7] as Int,
            )
        }
    },
)

/** One page is 20 POIs; nearby search is sorted by distance so page 0 is the near set. */
private const val POI_PAGE_SIZE = 20
private const val NEARBY_RADIUS_M = 5_000
/** Local hits first, then nationwide completions; enough to scroll without flooding. */
/** Safety net: publish whatever arrived if one API never calls back. */
private const val SEARCH_TIMEOUT_MS = 2_500L

/** Phase 1: search -> pick POI -> multi-route preview on our map -> start navigation. */
@Composable
fun NavSearchScreen(
    source: BaiduNavSource,
    cruise: CruiseUiState,
    onStartNav: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Saveable so a font-scale / locale change (now declared in configChanges, so the
    // Activity is no longer recreated) does not discard what the user typed or picked.
    var query by rememberSaveable { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SearchPlace>>(emptyList()) }
    var searchPhase by remember { mutableStateOf(SearchPhase.IDLE) }
    var planPhase by remember { mutableStateOf(PlanPhase.IDLE) }
    var selected by rememberSaveable(stateSaver = SearchPlaceSaver) {
        mutableStateOf<SearchPlace?>(null)
    }
    var searchSeq by remember { mutableStateOf(0) }
    val disposed = remember { AtomicBoolean(false) }
    // System back belongs to the search layer while it is open; otherwise it collapses
    // the map underneath and leaves the preview visible (VA-F09).
    BackHandler { onBack() }
    val history = remember { SearchHistoryStore(context) }
    val searchHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    var recent by remember { mutableStateOf(history.load()) }
    val navState by source.state.collectAsStateWithLifecycle()
    val tabs by source.routeTabs.collectAsStateWithLifecycle()
    val selectedTab by source.selectedRouteIndex.collectAsStateWithLifecycle()
    val navStatus by source.status.collectAsStateWithLifecycle()
    val progress = remember { Animatable(1f) }

    val geo = remember { GeoCoder.newInstance() }
    val poiHolder = remember { arrayOfNulls<PoiSearch>(1) }
    val suggestionHolder = remember { arrayOfNulls<SuggestionSearch>(1) }
    fun freshPoi(): PoiSearch {
        poiHolder[0]?.let { runCatching { it.destroy() } }
        return PoiSearch.newInstance().also { poiHolder[0] = it }
    }
    fun freshSuggestion(): SuggestionSearch {
        suggestionHolder[0]?.let { runCatching { it.destroy() } }
        return SuggestionSearch.newInstance().also { suggestionHolder[0] = it }
    }
    DisposableEffect(Unit) {
        onDispose {
            NavTrace.log("MAP", "search preview dispose")
            // Invalidate every async exit before destroying the SDK objects: a pending
            // 2.5 s timeout or a late result must not touch a destroyed searcher (VA-S01).
            disposed.set(true)
            searchSeq += 1
            searchHandler.removeCallbacksAndMessages(null)
            runCatching { geo.destroy() }
            poiHolder[0]?.let { runCatching { it.destroy() } }
            poiHolder[0] = null
            suggestionHolder[0]?.let { runCatching { it.destroy() } }
            suggestionHolder[0] = null
        }
    }

    fun toPlace(p: PoiInfo, center: LatLng?): SearchPlace? {
        val loc = p.location ?: return null
        val distance = when {
            p.distance > 0 -> p.distance
            center != null -> distanceMeters(center.latitude, center.longitude, loc.latitude, loc.longitude)
            else -> -1
        }
        return SearchPlace(
            name = p.name ?: "",
            uid = p.uid ?: "",
            lat = loc.latitude,
            lng = loc.longitude,
            // PoiInfo carries province/city/area/address; showing them is what lets two
            // same-named banks be told apart.
            address = p.address ?: "",
            city = p.city ?: "",
            area = p.area ?: "",
            distanceM = distance,
        )
    }

    fun publish(seq: Int, places: List<SearchPlace>) {
        if (disposed.get() || seq != searchSeq) return
        results = places
        searchPhase = if (places.isEmpty()) SearchPhase.EMPTY else SearchPhase.IDLE
    }

    fun keyOf(p: SearchPlace): String = p.uid.ifBlank { p.name + "@" + p.city }

    /**
     * City-scoped POI search. Only used when the merged pass found nothing at all.
     */
    fun runCity(q: String, inCity: String, center: LatLng?, seq: Int) {
        if (disposed.get() || seq != searchSeq) return
        if (inCity.isBlank()) {
            publish(seq, emptyList())
            return
        }
        val poi = freshPoi()
        poi.setOnGetPoiSearchResultListener(object : OnGetPoiSearchResultListener {
            override fun onGetPoiResult(result: PoiResult?) {
                if (disposed.get() || seq != searchSeq) return
                val places = result?.allPoi.orEmpty().mapNotNull { toPlace(it, center) }
                NavTrace.log("SEARCH", "city q=$q city=$inCity n=${places.size}")
                publish(seq, SearchRanking.rank(q, places, emptyList()))
            }

            override fun onGetPoiDetailResult(result: PoiDetailResult?) = Unit
            override fun onGetPoiDetailResult(result: PoiDetailSearchResult?) = Unit
            override fun onGetPoiIndoorResult(result: PoiIndoorResult?) = Unit
        })
        val started = runCatching {
            poi.searchInCity(
                PoiCitySearchOption()
                    .city(inCity)
                    .keyword(q)
                    .pageNum(0)
                    .pageCapacity(POI_PAGE_SIZE)
                    .cityLimit(false),
            )
        }.getOrDefault(false)
        if (!started) publish(seq, emptyList())
    }

    /**
     * One search pass: local POIs **and** nationwide suggestions run in parallel and are
     * merged, instead of a chain that stops at the first non-empty answer.
     *
     * Why: `searchNearby` is what fixed small nearby places, but it also matches local
     * noise for a remote query — "上海外滩" in Nanjing hits 上海路 POIs — and the old chain
     * published that and stopped, so the nationwide suggestion call was never reached.
     * Running both removes that coupling: a remote destination is always in the merged
     * list regardless of what the local pass returns.
     */
    fun runSearch(q: String, center: LatLng?, inCity: String, seq: Int) {
        if (disposed.get() || seq != searchSeq) return
        val local = mutableListOf<SearchPlace>()
        val remote = mutableListOf<SearchPlace>()
        var pending = if (center != null) 2 else 1
        var settled = false

        fun finish() {
            if (disposed.get() || settled || seq != searchSeq) return
            settled = true
            val localList = local.distinctBy { keyOf(it) }
            val remoteList = remote.distinctBy { keyOf(it) }
            // Q-21/O04: relevance tier, then distance inside the tier. Cross-city exact
            // destinations stay first; nearby category hits are no longer pushed behind
            // a farther same-category result.
            val places = SearchRanking.rank(q, localList, remoteList)
            NavTrace.log(
                "SEARCH",
                "merge q=$q local=${localList.size} remote=${remoteList.size} total=${places.size}",
            )
            if (places.isNotEmpty()) {
                publish(seq, places)
            } else if (inCity.isNotBlank()) {
                runCity(q, inCity, center, seq)
            } else {
                publish(seq, emptyList())
            }
        }

        fun done() {
            if (disposed.get()) return
            pending -= 1
            if (pending <= 0) finish()
        }

        if (center != null) {
            val poi = freshPoi()
            poi.setOnGetPoiSearchResultListener(object : OnGetPoiSearchResultListener {
                override fun onGetPoiResult(result: PoiResult?) {
                    if (disposed.get() || seq != searchSeq) return
                    local += result?.allPoi.orEmpty().mapNotNull { toPlace(it, center) }
                    NavTrace.log("SEARCH", "nearby q=$q n=${local.size}")
                    done()
                }

                override fun onGetPoiDetailResult(result: PoiDetailResult?) = Unit
                override fun onGetPoiDetailResult(result: PoiDetailSearchResult?) = Unit
                override fun onGetPoiIndoorResult(result: PoiIndoorResult?) = Unit
            })
            val started = runCatching {
                poi.searchNearby(
                    PoiNearbySearchOption()
                        .keyword(q)
                        .location(center)
                        .radius(NEARBY_RADIUS_M)
                        .sortType(PoiSortType.distance_from_near_to_far)
                        .pageNum(0)
                        .pageCapacity(POI_PAGE_SIZE),
                )
            }.getOrDefault(false)
            if (!started) {
                NavTrace.log("SEARCH", "nearby rejected q=$q")
                done()
            }
        }

        // Nationwide, always; `city` only biases ranking once `citylimit(false)`.
        val suggestion = freshSuggestion()
        suggestion.setOnGetSuggestionResultListener(object : OnGetSuggestionResultListener {
            override fun onGetSuggestionResult(result: SuggestionResult?) {
                if (disposed.get() || seq != searchSeq) return
                remote += result?.allSuggestions.orEmpty().mapNotNull { item ->
                    val point = item.pt ?: return@mapNotNull null
                    SearchPlace(
                        name = item.key ?: "",
                        uid = item.uid ?: "",
                        lat = point.latitude,
                        lng = point.longitude,
                        city = item.city ?: "",
                        area = item.district ?: "",
                        distanceM = center?.let {
                            distanceMeters(it.latitude, it.longitude, point.latitude, point.longitude)
                        } ?: -1,
                    )
                }
                NavTrace.log("SEARCH", "suggestion q=$q n=${remote.size}")
                done()
            }
        })
        val started = runCatching {
            suggestion.requestSuggestion(
                SuggestionSearchOption()
                    .keyword(q)
                    .city("全国")
                    .citylimit(false),
            )
        }.getOrDefault(false)
        if (!started) {
            NavTrace.log("SEARCH", "suggestion rejected q=$q")
            done()
        }

        // Never let one silent API swallow the whole search.
        searchHandler.postDelayed({ if (seq == searchSeq) finish() }, SEARCH_TIMEOUT_MS)
    }

    fun pick(place: SearchPlace) {
        keyboardController?.hide()
        focusManager.clearFocus()
        if (!cruise.hasPosition) {
            planPhase = PlanPhase.NO_POSITION
            return
        }
        recent = history.remember(place)
        selected = place
        planPhase = PlanPhase.PLANNING
        NavTrace.log("MAP", "search preview open uid=${place.uid}")
        source.plan(
            NavPoint(cruise.latitude, cruise.longitude),
            NavPoint(place.lat, place.lng),
            place.uid,
        ) { ok ->
            planPhase = if (ok) PlanPhase.IDLE else PlanPhase.FAILED
        }
    }

    fun submitSearch() {
        keyboardController?.hide()
        focusManager.clearFocus()
        val q = query.trim()
        if (q.isBlank()) return
        selected = null
        planPhase = PlanPhase.IDLE
        val seq = searchSeq + 1
        searchSeq = seq
        searchHandler.removeCallbacksAndMessages(null)
        val center = if (cruise.hasPosition) {
            val (bdLat, bdLng) = CoordUtil.wgs84ToBd09(cruise.latitude, cruise.longitude)
            LatLng(bdLat, bdLng)
        } else null
        searchPhase = SearchPhase.SEARCHING
        runSearch(q, center, city, seq)
    }

    // Baidu POI search requires a city; derive it once per search session once a fix arrives.
    // Never key on latitude/longitude (that re-issued reverseGeoCode at ~1 Hz while driving).
    LaunchedEffect(cruise.hasPosition) {
        if (!cruise.hasPosition) return@LaunchedEffect
        if (planPhase == PlanPhase.NO_POSITION) planPhase = PlanPhase.IDLE
        if (city.isNotBlank()) return@LaunchedEffect
        geo.setOnGetGeoCodeResultListener(object : OnGetGeoCoderResultListener {
            override fun onGetGeoCodeResult(result: com.baidu.mapapi.search.geocode.GeoCodeResult?) = Unit

            override fun onGetReverseGeoCodeResult(result: ReverseGeoCodeResult?) {
                if (disposed.get()) return
                val resolved = result?.addressDetail?.city.orEmpty()
                if (resolved.isNotBlank()) city = resolved
            }
        })
        val (bdLat, bdLng) = CoordUtil.wgs84ToBd09(cruise.latitude, cruise.longitude)
        runCatching { geo.reverseGeoCode(ReverseGeoCodeOption().location(LatLng(bdLat, bdLng))) }
    }

    LaunchedEffect(query, city, cruise.hasPosition) {
        if (selected != null) return@LaunchedEffect
        if (query.isBlank()) {
            // Clearing the box is an async exit too: invalidate the previous query so
            // its in-flight callbacks cannot refill the list (VA-S01).
            searchSeq += 1
            searchHandler.removeCallbacksAndMessages(null)
            results = emptyList()
            searchPhase = SearchPhase.IDLE
            return@LaunchedEffect
        }
        // Invalidate immediately, not after the 300 ms debounce, so typing a new query
        // cannot be overwritten by the previous query's results.
        val seq = searchSeq + 1
        searchSeq = seq
        searchHandler.removeCallbacksAndMessages(null)
        delay(300)
        if (disposed.get() || seq != searchSeq) return@LaunchedEffect
        val q = query
        val center = if (cruise.hasPosition) {
            val (bdLat, bdLng) = CoordUtil.wgs84ToBd09(cruise.latitude, cruise.longitude)
            LatLng(bdLat, bdLng)
        } else null
        searchPhase = SearchPhase.SEARCHING
        // Nearby first (complete + distance sorted); city-wide and keyword suggestions are
        // only fallbacks, in that order.
        runSearch(q, center, city, seq)
    }

    val navFailureHint = remember(navStatus) {
        when {
            navStatus.startsWith("导航启动失败") -> "导航启动失败，请重试"
            navStatus.startsWith("切换路线失败") -> "切换路线失败，请重试"
            navStatus.startsWith("导航初始化失败") || navStatus.startsWith("导航初始化异常") ->
                "导航服务初始化失败，请稍后重试"
            navStatus.startsWith("导航授权失败") -> "导航授权失败，请检查密钥配置"
            navStatus == "导航组件不可用" || navStatus == "导航 SDK 未就绪" ->
                "导航服务暂不可用，请稍后重试"
            else -> ""
        }
    }
    // Priority-ordered banner resolution prevents concurrent async callbacks from clobbering errors.
    val banner: SearchBanner = when {
        planPhase == PlanPhase.FAILED -> SearchBanner.Error("算路失败，请重试")
        planPhase == PlanPhase.NO_POSITION -> SearchBanner.Error("等待定位后再规划路线")
        navFailureHint.isNotBlank() -> SearchBanner.Error(navFailureHint)
        planPhase == PlanPhase.PLANNING -> SearchBanner.Progress("规划路线中…")
        searchPhase == SearchPhase.SEARCHING -> SearchBanner.Progress("搜索中…")
        searchPhase == SearchPhase.EMPTY -> SearchBanner.Info("无结果，换个关键词")
        !cruise.hasPosition && selected == null && query.isBlank() ->
            SearchBanner.Info("未定位：仍可搜索全国目的地，规划路线需等待定位")
        else -> SearchBanner.None
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = SlmSpace.screenH, vertical = SlmSpace.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SlmBackButton(onClick = onBack)
            SearchInputField(
                value = query,
                onValueChange = {
                    query = it
                    selected = null
                    planPhase = PlanPhase.IDLE
                },
                onClear = {
                    query = ""
                    selected = null
                    planPhase = PlanPhase.IDLE
                    searchPhase = SearchPhase.IDLE
                },
                onSearch = { submitSearch() },
                modifier = Modifier.weight(1f),
            )
        }
        when (banner) {
            SearchBanner.None -> Unit
            is SearchBanner.Error -> Text(
                text = banner.message,
                color = colors.amber,
                style = SlmTypography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
            is SearchBanner.Progress -> Text(
                text = banner.message,
                color = colors.muted,
                style = SlmTypography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
            is SearchBanner.Info -> Text(
                text = banner.message,
                color = colors.muted,
                style = SlmTypography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
        }

        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                val enterFade = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeInSpec)
                val exitFade = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.FadeOutSpec)
                fadeIn(enterFade) togetherWith fadeOut(exitFade)
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "searchListOrPreview",
        ) { picked ->
            if (picked == null) {
                if (query.isBlank() && recent.isNotEmpty()) {
                    LazyColumn(Modifier.fillMaxSize().padding(top = 10.dp)) {
                        item(key = "recent_header") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("最近搜索", color = colors.muted, style = SlmTypography.bodySmall)
                                Text(
                                    text = "清空",
                                    color = colors.muted,
                                    style = SlmTypography.bodySmall,
                                    modifier = Modifier
                                        .clip(SlmShapes.sm)
                                        .slmPressable(
                                            onClickLabel = "清空最近搜索",
                                            onClick = { recent = history.clear() },
                                        )
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                        }
                        items(recent, key = { "r:" + keyOf(it) }) { place ->
                            PlaceRow(
                                place = place,
                                modifier = Modifier.animateItem(),
                                onClick = { pick(place) },
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = colors.hairline)
                        }
                    }
                } else {
                    LazyColumn(Modifier.fillMaxSize().padding(top = 10.dp)) {
                        items(results, key = { "s:" + keyOf(it) }) { place ->
                            PlaceRow(
                                place = place,
                                modifier = Modifier.animateItem(),
                                onClick = { pick(place) },
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = colors.hairline)
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(SlmShapes.lg)
                            .border(0.5.dp, colors.hairline, SlmShapes.lg),
                    ) {
                        MapLayer(
                            ak = cruise.mapAk,
                            latitude = cruise.latitude,
                            longitude = cruise.longitude,
                            hasPosition = cruise.hasPosition,
                            showStatic = true,
                            loadStatic = true,
                            homeScale = 1f,
                            progress = progress,
                            route = navState.route,
                            fitRoute = navState.route.isNotEmpty(),
                            preview = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (tabs.isNotEmpty()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                val selectedRoute = index == selectedTab
                                val colorSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.ThemeColorSpec)
                                val cardBg by animateColorAsState(
                                    targetValue = if (selectedRoute) colors.accentDim else colors.surface,
                                    animationSpec = colorSpec,
                                    label = "routeTabBg",
                                )
                                val cardBorder by animateColorAsState(
                                    targetValue = if (selectedRoute) colors.accent else colors.hairlineStrong,
                                    animationSpec = colorSpec,
                                    label = "routeTabBorder",
                                )
                                Column(
                                    Modifier
                                        .weight(1f)
                                        .clip(SlmShapes.md)
                                        .background(cardBg)
                                        .border(
                                            width = if (selectedRoute) 1.dp else 0.5.dp,
                                            color = cardBorder,
                                            shape = SlmShapes.md,
                                        )
                                        .slmPressable(
                                            onClickLabel = "选择${tab.label}路线",
                                            onClick = { source.selectRoute(index) },
                                        )
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = tab.label,
                                        color = if (selectedRoute) colors.accent else colors.muted,
                                        style = SlmTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = formatNavEtaDuration(tab.timeSec),
                                        color = colors.text,
                                        style = SlmTypeTokens.tabular.copy(
                                            fontSize = 15.sp,
                                            lineHeight = 19.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${formatNavEtaDistance(tab.lengthM)} · ${tab.lights}灯",
                                        color = colors.muted,
                                        style = SlmTypeTokens.tabular.copy(
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    val routeReady = navState.route.isNotEmpty()
                    val ctaBg by animateColorAsState(
                        targetValue = if (routeReady) colors.accent else colors.accent.copy(alpha = 0.38f),
                        animationSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.ThemeColorSpec),
                        label = "startNavCtaBg",
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 4.dp)
                            .height(48.dp)
                            .clip(SlmShapes.pill)
                            .background(ctaBg)
                            .slmPressable(
                                enabled = routeReady,
                                onClickLabel = "开始导航",
                                onClick = onStartNav,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (routeReady) "开始导航" else "规划路线中…",
                            color = Color.White.copy(alpha = if (routeReady) 1f else 0.85f),
                            style = SlmTypography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchInputField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSlmColors.current
    val reducedMotion = rememberReducedMotion()
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) colors.accent else colors.hairlineStrong,
        animationSpec = SlmMotion.motionOrSnap(reducedMotion, SlmMotion.ThemeColorSpec),
        label = "searchInputBorder",
    )

    Row(
        modifier = modifier
            .height(SlmSpace.touchMin)
            .clip(SlmShapes.md)
            .background(colors.surface)
            .border(if (focused) 1.dp else 0.5.dp, borderColor, SlmShapes.md)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Spacer(
            modifier = Modifier
                .size(16.dp)
                .drawWithCache {
                    val r = size.minDimension * 0.34f
                    val cx = size.width * 0.44f
                    val cy = size.height * 0.44f
                    val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    val start = Offset(cx + r * 0.72f, cy + r * 0.72f)
                    val end = Offset(size.width * 0.88f, size.height * 0.88f)
                    onDrawBehind {
                        drawCircle(colors.muted, radius = r, center = Offset(cx, cy), style = stroke)
                        drawLine(colors.muted, start = start, end = end, strokeWidth = stroke.width, cap = StrokeCap.Round)
                    }
                },
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = "搜索目的地（全国）",
                    color = colors.muted,
                    style = SlmTypography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = SlmTypography.bodyLarge.copy(color = colors.text),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "清除搜索内容" }
                    .slmPressable(
                        onClickLabel = "清除",
                        onClick = onClear,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(colors.surface3),
                    contentAlignment = Alignment.Center,
                ) {
                    Spacer(
                        modifier = Modifier
                            .size(8.dp)
                            .drawWithCache {
                                val sw = 1.6.dp.toPx()
                                onDrawBehind {
                                    drawLine(
                                        color = colors.muted,
                                        start = Offset(0f, 0f),
                                        end = Offset(size.width, size.height),
                                        strokeWidth = sw,
                                        cap = StrokeCap.Round,
                                    )
                                    drawLine(
                                        color = colors.muted,
                                        start = Offset(size.width, 0f),
                                        end = Offset(0f, size.height),
                                        strokeWidth = sw,
                                        cap = StrokeCap.Round,
                                    )
                                }
                            },
                    )
                }
            }
        }
    }
}

/**
 * One search result: name on top, then where it is + how far, then the street address.
 * `PoiInfo` gives city/area/address for free, so same-named places (banks!) are finally
 * distinguishable instead of five identical rows.
 */
@Composable
private fun PlaceRow(
    place: SearchPlace,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalSlmColors.current
    val meta = listOf(place.region, formatDistance(place.distanceM))
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    Column(
        modifier
            .fillMaxWidth()
            .slmPressable(
                pressedScale = 0.99f,
                pressedAlpha = 0.78f,
                haptic = false,
                role = null,
                onClick = onClick,
            )
            .padding(vertical = SlmSpace.rowV, horizontal = 2.dp),
    ) {
        Text(
            text = place.name,
            color = colors.text,
            style = SlmTypography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                color = colors.muted,
                style = SlmTypeTokens.tabular.copy(fontSize = 12.sp, lineHeight = 16.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        if (place.address.isNotBlank() && place.address != place.name) {
            Text(
                text = place.address,
                color = colors.muted,
                style = SlmTypography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
