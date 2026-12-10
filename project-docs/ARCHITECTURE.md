# ARCHITECTURE.md — Velora 真实技术架构

> 基线：**v3.1.0 / versionCode 39**（发行 tag `v3.1.0` → `4e2e071`，2026-12-10 更新）。
> 本文只描述**当前代码实际存在**的结构；未接入/已回退的方案会明确标注。

---

## 1. 总览

```text
MainActivity (AppCompatActivity + Compose, 全局 appearanceMode)
  └─ CruiseScreen (ThemePolicy.resolve 联动地图底图/NavHud/状态栏)
      ├─ CruiseViewModel  ── combine(RoadData, GpsSample, LocationStatus, AppSettings, ServiceStatus)
      ├─ MapTransitionLayer / MapLayerHost
      │    └─ MapScreen: TextureMapView (BMThemeMode/switchDayOrDarkTheme) + Compose overlay
      ├─ MapChromeHost
      │    ├─ MapChrome (顶栏/限速卡/归中/搜索/设置入口)
      │    ├─ NavSearchScreen (搜索/预览/方案)
      │    └─ NavHud (导航 HUD，夜间防眩目时切深色主题)
      └─ NaviGuideHost (百度 guideView，位于地图层下方)

独立子页 Activity（共享原生硬件合成转场，均跟随全局 appearanceMode）
  ├─ SettingsActivity (SettingsScreen)
  ├─ DataServicesActivity (DataServicesPage + 异步缓存 AppSigningInfo.sha1)
  ├─ AccelActivity (AccelScreen + AccelViewModel + AccelVoiceCuePlayer + feature/accel/core)
  └─ Debug: HorizonDiagActivity / NavDiagActivity / NavAlertDemoActivity / CruiseDemoActivity / AccelDebugSimulator

AppGraph (direct-only)
  ├─ LocationRepository ── MultiSourceLocationSource (fused/gps/network)
  ├─ SettingsRepository (DataStore slm_settings + SecretStore EncryptedSharedPreferences + latest 缓存)
  └─ MergedBaiduProvider
       ├─ BaiduCruiseProvider (HTTP 小客车巡航 camera/interval/lane_info)
       └─ BaiduHorizonProvider (超视距 WS + lamp static/dynamic)
```

没有自研地图引擎。地图底图/道路/POI 由百度 `TextureMapView` 原生渲染；我们只画 Compose UI 和百度 overlay（车标/路线）。

## 2. 模块与包结构

| 路径 | 职责 | 关键类/文件 |
|---|---|---|
| `ui/` | Activity、Compose 屏幕、ViewModel、主题 | `MainActivity`、`CruiseScreen`、`CruiseViewModel`、`SettingsActivity`、`DataServicesActivity`、`SettingsScreen`、`MapScreen`、`ThemePolicy`、`Theme`、`Color` |
| `ui/nav/` | 导航 HUD/搜索/启动门控 | `NavHud`、`NavSearchScreen`、`NavStartGate` |
| `ui/component/` | 可复用视觉组件 | `SpeedGauge`、`LimitSign`、`LaneGuide`、`CameraCapsule`、`TrafficLightCapsule`、`IntervalAvgCircle`、`MapBackdrop`、`SlmSwitch`、`SlmSegmented`、`SlmDialog`、`SlmToast`、`SlmTopBar`（规范见 `DESIGN_SYSTEM.md`） |
| `provider/` | 数据提供者接口/合并 | `SpeedLimitProvider`、`NoOpProvider`、`MergedBaiduProvider` |
| `provider/baidu/` | 百度 HTTP/超视距/lamp 实现 | `BaiduCruiseProvider`、`BaiduHorizonProvider`、`BaiduMappers`、`LampDynamicClient`、`CruiseRequestPolicy` |
| `data/location/` | 多源定位与可用性 | `MultiSourceLocationSource`、`LocationRepository`、`LocationQuality` |
| `data/nav/` | 导航桥接/启动门控/相机策略 | `BaiduNavSource`、`MapSceneController`、`NavCameraConfig`、`GuideStartGate`、`LaneDrawableMapper`、`NavSentinels`、`NavTrace` |
| `data/map/baidu/` | 百度地图初始化/协议/缓存/时间门控 | `BaiduMapSdk`、`BaiduCruiseApi`、`BaiduHorizonProtocol`、`HorizonLocStamp`、`MapImageCache`、`CoordUtil` |
| `data/settings/` | DataStore 与加密凭据存储 | `SettingsRepository`、`SecretStore`、`AppSigningInfo`、`SecretRedaction`、`GatewaySettingsMigration`（仅迁移） |
| `data/search/` | 搜索模型/子POI/历史/双模式排序 | `SearchPlace`、`SearchChildPlace`、`SearchHistoryStore`、`SearchRanking` |
| `data/tts/` | MiMo 语音与播报调度 | `TtsPlayer`、`NavSpeaker`、`NavVoiceText`、`VoiceConfig`、`NativeTtsDispatcher` |
| `data/audio/` | 超速提示音 | `BeepPlayer` |
| `domain/model/` | 数据模型 | `RoadData`、`GpsSample`、`TrafficLightInfo`、`IntervalSnapshot`、`NavUiState`、`Lane`、`CameraInfo` |
| `domain/engine/` | 纯逻辑 | `OverspeedDetector`、`SpeedFilter`、`IntervalEngine`、`IntervalTracker`、`NavAlertResolver`、`PassedCameraTracker`、`TrafficLightResolver`、`DistanceFormat`（`LimitTransitionDetector` 为**死代码**，全仓无实例化） |
| `service/` | 前台巡航服务 | `CruiseService` |
| `di/` | 依赖装配 | `AppGraph` |

## 3. 运行时数据流

### 3.1 定位

1. `CruiseService`（`OWNER_SERVICE`）与 `AccelActivity`（`OWNER_ACCEL`）通过 `LocationRepository.acquire(owner)` / `release(owner)`（基于 `LocationOwnerGate` 引用计数）共享底层定位会话，仅在最后一个持有方释放时停止监听。
2. `MultiSourceLocationSource` 注册 `fused`(API31+)/`gps`/`network`，按 tier→精度→新鲜度选最佳；带 sticky 防抖。
3. `LocationRepository` 每 500ms 计算 `LocationStatus`：
   - `hasPosition`：地图可显示（≤120s，非 NONE）；
   - `cruiseData`：只有 GOOD + ≤5s 才可喂道路数据；
   - `speed`：只有 GOOD + GPS/FUSED + ≤3s + 精度合格才可显示速度；
   - 能力掉落后有 2.5s hold，避免仪表闪烁。
4. `CruiseService` 把最新 `GpsSample` 推给 `AppGraph.provider.updateLocation`，并更新通知。

### 3.2 道路数据

`AppGraph` 是 **direct-only**：

- 监听 `SettingsRepository.settings.directAk`；AK 非空 → `MergedBaiduProvider(BaiduCruiseProvider, BaiduHorizonProvider)`；空 → `NoOpProvider`。
- 网关实现已退役，仅保留 `GatewaySettingsMigration`/兼容字段；设置页没有网关入口；backend 仅历史资产。

两个 Provider：

| Provider | 来源 | 主要数据 |
|---|---|---|
| `BaiduHorizonProvider` | 超视距 WebSocket + lamp `static_lamp_search`/`dynamic_lamp_search` | position/link/限速/坡度/曲率/warning、相机、WS 红绿灯、lamp 多方向红绿灯；1Hz/10s 轮询切档经 `hasNearbyTrafficLight` 按实时 `offset`/GPS 距离与 20s/30s/5s 新鲜度窗口判定，防止静态 `distanceToPos` 冻结 |
| `BaiduCruiseProvider` | HTTP 小客车巡航 `detection`/`refresh` | `camera_list`、区间相机、`link_info`/限速；`CruiseRequestPolicy` 门控（移动 30s、静止 25m/无结果 30s、302 退避 15min；`clearState`/世代重置同步 `resetSession()` 避免隧道恢复空等 30s）；`PassedCameraTracker` 30s 刷新窗口内保守本地淘汰已驶过点状测速相机（不淘汰区间 5/9） |

`MergedBaiduProvider` 合并规则（`RoadDataMerger.merge`，post-2.9.2 / B3 之后）：

- 先看 `isValid`：**失效源不得贡献** roadId/pathId/限速/相机/区间/时间戳/置信度；
- `speedLimit`：只表示当前道路限速；horizon 有真实道路限速则用，http 兜底（HTTP 当前没有道路限速字段，所以通常是 `null`，**不再用摄像头限速填充**）；
- `cameras`：horizon **含测速相机**时用 horizon，否则用 http（只看列表非空会把 HTTP 测速点整表遮掉）；
- `cameraSpeedLimit`：跟随所选相机源；`intervalSpeedLimit`：跟随所选区间源；
- `lanes`：horizon 有则用 horizon，否则 http；
- `trafficLight`：horizon 优先，http 兜底；
- `interval`：horizon 非 NONE 优先，否则 http；
- `cameraAhead/cameraType/distance`：跟随所选相机源（同一台相机同时提供类型/距离/自身限速）；
- `confidence/timestamp`：仅在有效源之间取较大；`isValid = horizon || http`。

> 这段是 B1–B3 修改后的真实行为；`DECISIONS_AND_BOUNDARIES.md §2.7` 记录了对应的产品语义。

### 3.3 UI 状态

`CruiseViewModel` 组合：

```text
providerFlow.flatMapLatest { observeRoadData() }
+ LocationRepository.latest
+ LocationRepository.status
+ SettingsRepository.settings
→ CruiseUiState
```

关键门控：

- `roadUsable = status.cruiseData && !navActive`；
- 主页限速/相机/车道/红绿灯只在 `roadUsable` 时展示；**同时**当 `status.cruiseData == true` 时，`CruiseUiState.navEnforcement: CruiseEnforcementSnapshot` 持续向导航态透出 `MergedBaiduProvider` 的 800m 测速电子眼与区间数据（维持超视距优先 + HTTP 自动保底），由 `NavAlertResolver` 结合 `NavUiState` 与设置页共享 `thresholdPct` 产出 `NavAlertState`；
- `cameraAhead = status.cruiseData && road.cameraAhead && distance ≤ 800m`（区间 INSIDE 强制保持）；
- `LimitSign`/超速判定用 `road.speedLimit`；`CameraCapsule` 用 `state.cameraLimit`（来自 `road.cameraSpeedLimit`）；区间平均用 `road.intervalSpeedLimit`；
- `OverspeedDetector.classify(speed, limit, cameraAhead, interval.phase, threshold)`；
- 主页进入 SEVERE 且 `soundEnabled && !navActive` → `BeepPlayer`；导航态 `NavAlertState.severeAlertActive` 上升沿经 `CruiseViewModel.onNavSevereAlert`（3 秒冷却 + `soundEnabled`）→ `BeepPlayer`（`STREAM_NOTIFICATION`，不抢占百度原生 TTS 音频焦点）；
- 主页竖屏 `CruiseContent` 采用两区固定锚定：主 `SpeedGauge`（160 km/h 满表 + 沿弧动态定位 `LimitSign`）位置由安全区固定绝不随下方胶囊上移，下方元素在 `Alignment.BottomCenter` 贴底向上排布并经 `resolveCruiseLowerMetrics` 三档自适应缩放（极端并发下 `IntervalAvgCircle` 与多方向 `TrafficLightCapsule` 水平并排）。

### 3.4 地图

`MapScreen.kt`：

- `MapLayer` 对外组件；`LiveBaiduMap` 持有 `TextureMapView`（`BaiduMapSdk.available` 时）或静态/占位降级；对 `setTrafficEnabled`、`marker.position` 与 `lastAppliedDarkMap` 保持变更守卫避免首帧冗余 JNI；
- 主页角落与展开地图是**同一个 View**：`CruiseScreen.MapTransitionLayer` 用 `scaleX/scaleY + graphicsLayer` 做 580ms 临界阻尼弹簧过渡，不重建；`CruiseScreen` 根部仅订阅低频 6 字段 `CruiseShellSettings` 避免 1Hz 遥测整树重组；`MapChromeHost` 在首页冷启动空闲 750ms 后离布局（`layout(0, 0) {}` + `clearAndSetSemantics` + `emptyFlow()`）预热，展开切换为纯 GPU `graphicsLayer { alpha }` 淡入；`BaiduNavSource` 在 `CruiseScreen` 启动时先零 I/O `bindHost`，重型 `attach()` / `BaiduNaviManager.init()` 延后至展开弹簧落稳（`shouldTriggerNaviInit`）或显式进入搜索/导航时触发；
- `HOME_MAP_ZOOM=18f`；`detailMapZoom(homeScale)=18+log2(0.38)≈16.60`；横屏 `homeScale=1f`；
- 相机与手势：
  - 巡航/浏览/搜索预览：`BaiduMap.setMapStatus`；
  - 导航中：`navActive` 阻止巡航相机写入；单指拖动/双指缩放通过 `ensureNavBrowseUnlocked` 取消 250ms 延迟 pin 并核对 C++ 真实 `isNavBrowseStatus()` 后解锁 `setBrowseStatus(true)`，以 `MapController.mapStatus` 保留原生 `yOffset` 平移；手动点击「回正」与 6 秒闲置自动回正共享平滑 3D 滑行至 `NavCameraConfig.resolveReturnZoom` 后再恢复 `setBrowseStatus(false)` 并应用设定相机高度；进入总览按 `shouldCaptureDrivingPose` 禁止脱离态覆盖行车快照；
  - 实时路况：仅展开浏览地图（`detail && !preview && !navActive`）按持久化 `map_traffic` 开关调用 `BaiduMap.setTrafficEnabled`（默认关闭，首页小地图与路线预览始终关闭）；
  - 归中：`recenterKey` + `recenterZoomReset`；按钮复位默认 zoom，收起地图保持当前 zoom；
- 底图深浅色同步：`MapLayer`/`LiveBaiduMap` 接收 `darkMap`（由 `ThemePolicy.resolve` 产出），在 `setMapType(MAP_TYPE_NORMAL)` 后、首帧回调、`darkMap` 变更及退出导航复位时均调用 `MapSceneController.applyMapTheme(view, darkMap)`（`BMThemeMode.MapThemeModeDark/Default` + `switchDayOrDarkTheme(21/1, dark)`），并在巡航态刷新角落边缘快照。
- 跟随：`follow` 只在 GOOD 时传 true；死区 `max(20m, accuracy×0.8)`；
- 路线 fit：`newLatLngBounds(bounds, fitW, fitH)`，`fitW/H = view 尺寸 - 28dp×2`；记录 `applied` + zoom；
- 搜索预览：`fitRoute`/`preview` 分支；绘制蓝色路线 `Polyline` 并在 `routePts.last()` 渲染与起点圆点呼应的红色 `destinationDot` 终点圆点（`zIndex(11)`，随子 POI / 方案切换同步更新，进导航或清空路线时移除）；预览结束后回中心。
- `MapChrome`：收起、搜索、设置、红绿灯胶囊、底部速度/限速卡、实时路况开关（归中上方 `48dp` 圆形按钮）、归中按钮。
- 降级：无 AK/SDK 不可用 → `MapBackdrop` 占位；静态图 `MapImageCache` 仅用于过渡/降级，不代表自研地图。

### 3.5 导航

`BaiduNavSource`（`ADD_MAP=false`）：

1. `plan()`：把 WGS84 起点转 bd09，百度路线规划；收集多方案 `routeTabs`/`routePaths`；算路 `handleMessage`、延迟 `scheduleCapture` 与 `SelectRouteListener` 统一包入 `runGuardedRouteCallback` 异常护栏，全链路状态更新采用 `_state.update` 原子更新。
2. `startGuide()`：
   - 检查 activity/naviInited/routeReady；
   - `ADD_MAP=false`、`IS_REALNAVI=true`、`IS_SUPPORT_FULL_SCREEN=false`；
   - `MapSceneController.enterNaviScene()` + `applyNaviDayNight(dark = navDark, autoMode = naviAutoMode)`；
   - `setStartByFullView(false)`；`onCreate` 之前预先按 `NavCameraConfig` 调用 `MapSceneController.pinNaviView(fixedZoom)`（自动档启用 `setAutoScale(true, 0)` + `setFixedLevelEnable(false)`；固定档调用 `setAutoScale(false, 0)` + `setFixedLevel(targetZoom)` 并附 `setLevel` 回读兜底）与 `setInterruptOverviewAutoZoom(true)`；
   - `applyNaviDisplaySettings(true)`（关闭 `setMultiRouteEnable(false)`、清理 6 个原生气泡层、保留地图原生红绿灯开关；`onlyMain` 已因 JNI 缺失移除）；
   - `manager.onCreate(activity, config)` → guideView；
   - `NavTrace.arm()` 多次抢回 crash handler；
   - guideView 可见、放在 `NaviGuideHost`（地图下方）；
   - 等待布局后 `onStart/onResume`；引导回调中 `parseNavManeuver` 解析全部 96 种 `turn_*.png`，`LaneDrawableMapper` 解码 `2cross`/`3cross` 与 `!isGray` 推荐态。
3. 回调：`IBNaviListener`/`TrafficLightListener` 全部包 `guardedActive()`，异常只记 `[CALLBACK]`，避免 SDK 线程杀进程；`IBNTTSManager.IBNOuterTTSPlayerCallback` 接管百度原生播报文本（含 `getTTSState()` 与 `TTSPlayerControl.setTTSPlayStatus`），通过 `NativeTtsDispatcher` 顺序调度至 `TtsPlayer.speakAndWait()`。
4. HUD：`NavHud` 读 `NavUiState` 与 `NavAlertResolver` 产出的 `NavAlertState`，展示顶部全宽一体化转向 + 嵌入式高对比车道 + 条件平滑收展第 3 行 `60dp` 红底电子眼/区间提醒栏、左下角 `80dp` 等宽纯竖向三卡（**当前道路限速 → 区间均速 → 实时车速**）、条件显隐「回正」胶囊（`shouldShowNavRecenter`）、ETA、总览/淡红警示退出（配 `SlmDialog` 二次确认），以及 `SEVERE` 态同步呼吸的 100% 触摸穿透全屏四边红光 `NavSevereEdgeGlow`；在 `CruiseScreen` 中外包 `SpeedLimitMeterTheme(darkTheme = resolvedTheme.navDark)` 以支持导航夜间防眩目。
5. 退出：`stop()` 主线程化、重入保护；`pre-destroy` 清场景 → `onPause/onStop/onDestroy(false)` → 移除 guideView → `applyNaviDisplaySettings(false)` → `post-destroy` 清场景（传 `dark = appDark`、浏览态参数 `0`、`removeNaviMapListener`、`restoreMapMode`）+ `sceneRevision++`（驱动 `MapScreen` 执行 `restoreTextureMapController(view, dark)` + `applyMapTheme`）→ 600ms verify。
6. 日夜：`ThemePolicy.resolve` 统一裁决 `appDark`/`navDark`/`naviAutoMode`/`mapDark`；`MapSceneController.applyNaviDayNight` 调用官方 `getProfessionalNaviSettingManager().setDayNightMode(AUTO=1 / DAY=2 / NIGHT=3, 0)` + `BNMapController.setNightMode` + `setDayNightMode`；`onDayNightChanged` 在 `naviAutoMode=true` 时把 SDK 昼夜回传到 `sdkNightMode` 驱动 `TextureMapView` 与 `NavHud`，强制深色模式下重申锁定夜间。

**当前导航显示边界（2026-12-04）**：

- `setIsOnlyDisplayMainRoute` 已移除：`carnavi:9.0.2` 的 .so 未实现 JNI，真机 `UnsatisfiedLinkError`；改以 `setMultiRouteEnable(false)` + 气泡层清理抑制备选气泡。
- `setMapTrafficLightEnable(true)` 仍保留；原生灯数据/渲染不作承诺，HUD 灯是独立链。
- 退出复位（浏览态 `0` + `restoreTextureMapController`）与导航中 `yOffset` 单指拖动均已在 `09d23d3` 落地代码，**待真机复验**；仍严禁重建 `TextureMapView`。

### 3.6 搜索

`NavSearchScreen` + `SearchRanking` + `SearchHistoryStore`：

- `reverseGeoCode` 仅首次解析当前城市写入非状态引用 `cityRef`（避免城市回传触发列表二次闪刷）；
- 两条检索路径：
  - **打字联想（260ms 防抖 `runSuggest`）**：以带 `city + location + citylimit(false)` 的 `SuggestionSearch` 为主力，完整解析 `address`/`tag`/`poiChildrenInfoList`；仅当 `SearchRanking.isCategoryQuery(q)` 时并行 `PoiNearbySearch(5km, scope=2, extendChildPoi=true)`；为空时自动降级 `PoiCitySearch`；
  - **显式搜索（IME Search `runFullSearch`）**：主走 `PoiCitySearch(scope=2, setCenter, extendChildPoi=true, cityLimit=false)`（泛品类走 `PoiNearbySearch(scope=2)`）并辅以 `SuggestionSearch`，拿齐 `naviLocation` 与精确子点坐标；
- `SearchRanking.rank()` 按 uid（空则 `name@city`）合并去重并融合互补字段（`address`/`tag`/`naviLocation`/`children`），上限 30，2.5s 超时兜底；特定地名保留百度顺位并降权未请求的附属子设施，泛品类词按层内距离优先；
- 点击无坐标子 POI（来自 `SuggestionSearch`）时按需调 `searchPoiDetail(uid)` 解析精准 `naviLocation`/`location`（1.8s 超时回退父坐标 + `child.uid`）；
- `seq` / `detailSeq` 令牌与 `disposed` 守卫丢弃过期回调；
- `SearchHistoryStore`（SharedPreferences，最多 10 条）支持单条删除与实时定位距离重算；路线预览页支持顶栏修改与顶部子 POI 一键切换重算。

### 3.7 设置与语音

`SettingsRepository` & `SettingsActivity`：

- DataStore `slm_settings`：threshold/sound/tts/`nav_voice_source`/`baidu_voice_mode`/`mimo_voice`/keepScreenOn/`map_traffic`/`nav_camera_height`/`appearance_mode`（自动迁移旧 `map_day_night`）/debugLog；内存缓存 `latest` 保证独立 Activity 首帧无闪烁；
- `SecretStore`（EncryptedSharedPreferences，由 `backup_rules.xml`/`data_extraction_rules.xml` 排除云备份）：服务端 AK/SK、MiMo Key、Android 应用端 AK；通过 `SecretRecoveryPolicy` 仅对永久加密/keyset 损坏执行重置，瞬时 Keystore/IPC 故障保留磁盘并在恢复后首次 `update()` 先合并磁盘既有密钥；`SecretConfig.toString()` 与 `CruiseUiState.toString()` 全量脱敏（`CruiseUiState` 不携带 `directAk`/`serverSk`/`mimoKey`）；旧 `gateway_auth.preferences_pb` 只在启动时一次性迁移后删除；
- `SettingsActivity` 与 `DataServicesActivity` 独立承载设置页与数据服务页，直接订阅 `AppGraph.settingsRepository` 与 `ServiceStatusStore`，共享原生硬件转场与返回栈滚动状态；`AppSigningInfo.sha1` 内存缓存并经 `Dispatchers.IO` 异步加载；
- `TtsPlayer` 直连 `https://api.xiaomimimo.com/v1/chat/completions`（动态读取 `mimo_voice`：`mimo_default`/`冰糖`/`茉莉`/`苏打`/`白桦`），Key 由 `SecretStore` 提供（回退 `BuildConfig.MIMO_API_KEY`）；支持 `speak()` 与队列等待式 `speakAndWait()`；`MediaPlayer()` 与同步 `prepare()` 全部在 `Dispatchers.IO` 执行，临时 WAV 按 `velora-tts-$gen-$seq.wav` 命名并经 `TtsCacheCleaner.pruneOrphans` 与切播/取消/`stop()` 兜底清理；空 Key 不请求；无网关。
- 导航语音双链路：`BaiduNavSource` 在「精简播报」模式下由 `NavVoiceText`（按 `cue.key` 去重）驱动 `TtsPlayer.speak()` 并将 SDK 设为 `QUITE=2`；在「百度原生」模式下启用 `setVoiceMode(NOVICE/VETERAN/JustPlayWarning/QUITE, 0)`，由 `IBNOuterTTSPlayerCallback` → `BaiduTtsTextSanitizer` → `NativeTtsDispatcher` → `TtsPlayer.speakAndWait()` 播报。

### 3.8 诊断

- `NavTrace`：`nav-trace.log`；`[APP]` 版本/设备；`[GUIDE]`、`[HEARTBEAT]`、`[SCENE]`、`[CAM]`、`[FIT]`、`[SEARCH]`、`[NAVI]`、`[CALLBACK]`；`arm()` 在 SDK 覆盖 handler 后抢回。**文件写入仅 debug**（2026-12-04）：`log()` 与 `writeCrash()` 在 `Log.i` 之后 `if (!BuildConfig.DEBUG) return`，release 保留 logcat 与 `CrashHandler`、不写磁盘。
- `NavDiagActivity`（debug）：导出 `nav-trace.log`/`crash.log`/`horizon-diag.log` + `ApplicationExitInfo`。
- `HorizonDiagActivity`（debug）：超视距/lamp 诊断。
- `NavAlertDemoActivity` / `CruiseDemoActivity`（debug，`app/src/debug/java/.../diag/`）：仅 Debug 构建可见的导航提醒（8 段）与主页巡航胶囊（10 段）沉浸式演示沙盒，直接复用生产 `NavAlertResolver` / `NavHud` / `CruiseContent` / `BeepPlayer` 与实时 Settings，零侵入正式巡航/导航状态机。
- 以上入口均隐藏于：设置 →「关于」→ 连点版本号 7 次 →「开发者选项」。release 构建不含这四个 Activity。
- `JsonlDebugLogger`：**当前未接线**（`BaiduCruiseProvider` 仅保留可空 `logger` 形参，`main` 中从未构造）。

### 3.9 零百性能测试（独立功能）

- 入口仅设置 → 工具与服务 → `AccelActivity`；不进入 `CruiseScreen` 的布局/状态流。
- `AccelViewModel` 通过 `AccelActivity` 的 `LocationRepository.acquire(OWNER_ACCEL)` / `release(OWNER_ACCEL)` 共享现有定位流，并经 `isUsableAccelSample`（与 `LocationQuality.canShowSpeed` 对齐，接受卫星数 ≥4 的 GPS/FUSED 样本）过滤进入测速引擎；不发百度请求、不独立新建定位会话；进页自动待命，日常低速误触（`< 40 km/h`）静默回退待命且不写历史。
- `feature/accel/core`：`ZeroHundredSession`、`PerformanceCalculator`、`TestMode` 等纯 Java 核心（`t0Ns` 严格保持在纯 GNSS 时钟域，终点确认放宽正常松油门/动能回收回落至 `12 km/h` 并保留过终点瞬移防护）；`AccelSpeedFilter` 仅做 UI 显示平滑预测。
- 离线语音播报：`AccelMilestoneTracker` 严格依据原生 GNSS 速度在 60 / 100 km/h 各触发一次，`AccelVoiceCuePlayer` 通过 `SoundPool`（带 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`）播放 `res/raw/accel_*.wav` 预制 MiMo 音频（默认「冰糖」音色，独立于导航语音设置）。
- `TestStore` 保存到本机 `velora_accel.db`（tests/samples/segments）；主测速页仅保留圆环、单槽位状态与 0–60 / 0–100 / 最佳成绩卡，历史记录页支持点击展开 0–60 与 10 km/h 分段明细、单条删除 `SlmDialog` 二次确认与一键清空确认（元信息不展示采样率）。
- UI 随全局 `appearanceMode` 切换 `LightSlmColors` / `DarkSlmColors`，顶栏改用 `SlmTopBar`（含图标语音/历史按钮），表盘与主页 `SpeedGauge` 统一为 `296dp`、`45°/270°` 渐变弧、`Light` 字重与无定位呼吸态 `—`。
- Debug 专属桌面模拟面板（`app/src/debug/.../feature/accel/{AccelDebugSimulator,ui/AccelDebugControls}.kt`）在 `app/src/release/` 对应空壳桩，不进入正式发布包。

## 4. 外部依赖与职责

| 依赖 | 用途 | 约束 |
|---|---|---|
| `BaiduMapSDK_Map-Navi:9.0.2` | 地图渲染 + 导航引导 | 自带地图 SDK；不要重复加 `BaiduMapSDK_Map` |
| `BaiduMapSDK_Search:9.0.0` | POI/建议搜索 | 需地图 AK |
| `rxjava:1.3.8` | 导航引导页 `RGBottomSheet` 的 `BehaviorSubject` | **不能移除**；缺失会 `NoClassDefFoundError` + `System.exit(10)`（`NaviSdkDependencyTest` 守护） |
| `glide:4.16.0` | `BNGlide4`（`RGFullViewBtn` 闲置 2–3 分钟图标加载） | **不能移除**；缺失会 `NoClassDefFoundError: RequestOptions` + `System.exit(10)`（`NaviSdkDependencyTest` 守护） |
| `okhttp:4.12` | HTTP/WS/lamp/TTS | — |
| Compose BOM 2025.12.00 | UI（Compose 1.10 / Material3 1.4） | — |
| DataStore 1.1.1 + security-crypto 1.0.0 | 设置与加密密钥存储 | — |
| Lottie 3.6.0 | 动画资产（如使用） | — |

## 5. 状态所有权（关键）

- **地图相机**：巡航/浏览归我们；导航中归百度引擎；`navActive` 是唯一门控。
- **地图场景**：共享 native 引擎；`MapSceneController` 负责导航场景进入/退出、日夜、图层模式。
- **道路数据**：Provider 产出 `RoadData`；`MergedBaiduProvider` 合并；`CruiseViewModel` 按定位质量门控后给 UI。
- **定位**：`LocationRepository` 是唯一状态源；UI 不直接读 `LocationManager`。
- **导航**：`BaiduNavSource` 是唯一桥；`NavUiState` 给 HUD；巡航胶囊在 `navActive` 时被抑制。
- **设置**：`SettingsRepository` 唯一；`AppGraph` 只监听 `directAk` 切换 Provider。

## 6. 工程/构建

- `applicationId`/`namespace` 固定 `com.zouhu.speedlimit`；改包名或签名会让百度 AK 失效。
- `minSdk 26`、`targetSdk 34`、`compileSdk 36`；`arm64-v8a` 单 ABI；debug/release 均 `minifyEnabled false`；**仓库内无 `signingConfigs`**（公开包签名是仓库外独立步骤）。
- `build.ps1` → `dist/Velora-preview-debug.apk`；`test.ps1` → `testDebugUnitTest`；开发验证构建用 `gradlew.bat assembleDebug`。
- 当前发行基线：**3.1.0 / 39**（tag `v3.1.0` → `4e2e071`）；远端 `origin` = `https://github.com/zouhhx/Velora.git`。
- 备份：旧 `backups/` 已清理；历史 2.9.2 以 tag `v2.9.2` 为准，v3.0.0 以 `v3.0.0`（`069c57f`）为准，当前以 `v3.1.0` 为准。

## 7. 架构边界（不要误判为 Bug）

1. **导航中单指拖动与 `yOffset`**：`ADD_MAP=false` 下必须通过 `ensureNavBrowseUnlocked` 核对 C++ `isNavBrowseStatus()` + `setBrowseStatus(true)` + `MapController.mapStatus` 保留 `yOffset` 平移（不可用公开 `BaiduMap.setMapStatus(newLatLng)`），且禁止退出总览 250ms 延迟回调无条件重写 `setBrowseStatus(false)`；`b81fd2b` 已真机复测通过。
2. **不要重建/条件移除 `TextureMapView`**：2.9.1 因此白屏（共享 GL 上下文被拆）；当前始终保留同一 View。
3. **导航相机高度与商业 HD 车道权限**：百度商业高精车道导航（`enableHdNavi`）需 `ak_permission & 262144`（当前 AK 为 `0`）；当前通过免费官方 `setAutoScale` + `setFixedLevelEnable/setFixedLevel`（附 `setLevel` 回读兜底）实现 4 档「导航视角高度」（自动 / 高 16.8 / 标准 18.2 / 近景 20.0），`b81fd2b` 已真机复测通过。
4. **不要在 `setMapType(MAP_TYPE_NORMAL)` 后遗漏 `applyMapTheme`**：`BaseMapInner` 会内部重置底图主题为 `1`（白天）；必须紧随其后重新应用 `BMThemeMode` + `switchDayOrDarkTheme`。
5. **不要在 Compose 父容器消费 `PointerEventPass.Final`**：会破坏子控件点击与滚动；应使用 `.pointerInput(Unit) {}` 或独立 Activity。
6. **巡航车道不等于导航车道**：巡航依赖车信 `lane_arrow`（未授权）；导航用 drawable mapper。
7. **共享引擎**：导航退出必须按 `appDark` 清理图层/场景并复位 `TextureMapView` 控制器。
8. **架构描述不等于验收**：本文只描述结构；各项的验证状态与证据等级统一见 `BUG_TRACKER.md` §3 与 `HANDOFF.md` §3（多项已真机复测通过，其余为代码 + 单测通过、待真机/真实道路验证）。
9. **启动门控**：`GuideStartGate` 要求宿主 RESUMED；`NavStartGate` 管 320ms token。
10. **长时重复导航性能未解决**：短时二次导航冒烟正常，但同进程长时间连续导航仍可能卡顿（O02）；未定位、未修。
