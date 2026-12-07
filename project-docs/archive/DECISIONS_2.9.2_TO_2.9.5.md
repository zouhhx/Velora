# DECISIONS_AND_BOUNDARIES.md — 已确定决策与开发边界

> **【冷归档 · 2026-12-07】** 本文件是 2026-12-06 版 `DECISIONS_AND_BOUNDARIES.md` 的**完整快照**，保留已被后续版本推翻的历史阶段性决策（如 2.9.2 冻结期规则 §9、已失效的工程事实），仅作历史查阅。
> 现行仍生效的架构决策与禁止事项见主目录 **`../DECISIONS_AND_BOUNDARIES.md`**（已与 v3.0.0 源码逐条对齐）。
> 归档方式：逐字复制；**唯一非逐字改动**是把本机绝对路径前缀统一替换为 `<工作区>/`（隐私规范化，结论未改）。

> 基线：**v3.0.0 / versionCode 38** 发版准备（2026-12-06，代码演进至 `00f59f7`，基于历史发行 tag `v2.9.5` / `d589dcd`）。
> 这里记录**已经明确采用**的决策和**禁止/高风险**边界；曾经尝试但未采用的方案放 `archive/DEVELOPMENT_HISTORY.md`，未决问题放 `OPEN_QUESTIONS.md`。

---

## 1. 产品/架构总决策

### 1.1 不做自研地图

- 地图底图、道路、POI 由百度地图 SDK 9.0.2 渲染；我们只做 Compose 界面层和百度 overlay（车标、路线）。
- `MapBackdrop` 只是无 SDK/无 AK 时的占位；`MapImageCache` 只是静态图降级/过渡。**不要写成“自研地图引擎”。**

### 1.2 App 直连百度，不使用自有网关

- `AppGraph` 的活动路径是 direct-only：`MergedBaiduProvider(BaiduCruiseProvider, BaiduHorizonProvider)`。
- `backend/` 仅历史资产；`useRemote()` 仍存在但不是活动路径；设置页没有网关入口。
- 新增数据能力时，优先在手机直连百度；不要恢复网关作为默认路径，除非重新决策。

### 1.3 导航采用 B 方案（ADD_MAP=false）

- 百度导航只跑算路/引导/回调；我们保留自己的 `TextureMapView` + `NavHud`。
- 不使用百度默认导航 UI；不另开独立导航页（当前基线）。
- 导航中相机归百度引擎；`navActive` 阻止我们的相机写入。

### 1.4 导航中单指拖动：共享引擎边界与 `yOffset` 保护（2026-12-05 更新，`b81fd2b` 已真机复测通过）

- 2.9.4 时曾将其归为不可修限制；2026-12-04（`09d23d3`）与 2026-12-05（`b81fd2b`）通过反汇编与实机诊断日志彻底定位并修复：
  1. 导航中 `BNRouteGuider.setBrowseStatus(false)` 会每帧锁回车身，拖前需临时解锁 `setBrowseStatus(true)`；且**禁止在退出总览后的 250ms 延迟回调中无条件重写 `setBrowseStatus(false)`**（曾造成 C++ 锁死而 `navBrowseUnlocked` 仍为 `true` 的状态撕裂）；每次拖动/缩放前均须经 `ensureNavBrowseUnlocked` 取消延迟 pin 并核对 C++ 真实 `isNavBrowseStatus()`；
  2. **禁止在 `selfPan` 中调用公开 `BaiduMap.setMapStatus(newLatLng)`**——它会清除百度原生相机 `yOffset`，导致车标瞬间跳到屏幕正中；必须通过 `MapController.mapStatus` 保留原有 `yOffset` 平移；
  3. 脱离跟随时右下角条件显示「回正」胶囊，手动「回正」与 6 秒闲置自动回正共享平滑 3D 滑行至设定/原始行车姿态后再恢复 `setBrowseStatus(false)`。
- 当前状态：**2026-12-05 真机复测通过（`b81fd2b`）**。

### 1.5 不要重建/条件移除 `TextureMapView`

- 2.9.1 曾为清残留在退出后重建 `TextureMapView`，导致共享 GL 上下文被拆、持续白屏。
- 当前规则：**同一个地图视图始终存在**；不要用 `key(...)`/条件分支销毁重建 `AndroidView`。

### 1.6 导航相机高度控制与百度商业 HD 车道级导航权限边界（2026-12-05 字节码证实，`b81fd2b` 已真机复测通过）

- **商业高精车道级导航（HD Navi）不可用**：反编译 `carnavi:9.0.2` 证实 `IBNProfessionalNaviSetting.enableHdNavi(true)` 强校验 `BNaviAuthManager.hasHdNaviPermission()`（位掩码 `mAkPermission & 262144`）；当前普通 AK 鉴权回包 `ak_permission = 0`，因此**不能启用商务高精车道级导航**，也不得在 UI 命名上误导为“车道级导航开关”。
- **标准矢量底图精细路面与官方固定高度接口免费可用**：百度标准导航底图在 `zoom >= 19.5~20.5` 自动渲染深灰沥青路面与地面车道线/箭头；官方 `IBNProfessionalNaviSetting.setFixedLevelEnable(boolean)` / `setFixedLevel(float)`（直通 `JNISDKMap.setFixedLevel`）与 `setAutoScale(boolean, 0)` 均不校验 `ak_permission`，合法范围为 `15..21`。
- **现行策略（`NavCameraConfig` + `MapSceneController.applyNaviCameraHeight`）**：设置页「显示 → 导航视角高度」提供 4 档持久化配置——**自动**（默认，`setFixedLevelEnable(false)` + `setAutoScale(true, 0)`）、**高视角（`16.8`）**、**标准（`18.2`）**、**近景（`20.0`）**；固定档使用 `setAutoScale(false, 0)` + `setFixedLevel(targetZoom)` 并附 `BNMapController.setLevel` 回读兜底。
- **退出总览与回正快照防污染**：`RGStateCar3D.onActionMapStatus()` 退出总览时写 `fLevel = -1.0f`（沿用当前缩放），因此必须通过 `NavCameraConfig.shouldCaptureDrivingPose` 防止脱离态临时双指缩放污染 `savedNativeDrivingStatus`，并由 `resolveReturnZoom` 统一锚定退出总览及手动/自动回正的目标高度。

## 2. 数据与安全语义

### 2.1 定位三级，不用“未知”文案

- `LocationQuality`：`NONE` / `APPROXIMATE` / `GOOD`。
- 地图只需 `hasPosition`；限速/车道/相机/红绿灯需 `cruiseData`（GOOD + ≤5s）；速度需 `speed`（GOOD + GPS/FUSED + ≤3s + 精度合格）。
- 不显示“限速未知/定位未知”；用少显示/不显示表达。
- 2.5s hold 只用于防止能力闪断，不用于伪造数据。

### 2.2 无电子眼不标红

- 用户已确认：无电子眼 + 超速 + 有限速 → 只显示限速，不标红。
- `OverspeedDetector` 当前符合；不要改回“无电子眼也标红”。

### 2.3 电子眼 800m

- `CAMERA_ALERT_RANGE_M=800.0`；只在 800m 内显示胶囊/参与超速判定；区间 INSIDE 强制保持。
- 800m 是用户接受的口径；不要无证据改成 500/1000 或按速度自适应。

### 2.4 红绿灯主路线 = static + dynamic（B）

- 巡航红绿灯不再使用 `probe_lamp`/鹰眼 service_id/entity_name。
- `LampDynamicClient`：`static_lamp_search` 找灯 → `dynamic_lamp_search` 取多方向/多相位；不依赖鹰眼。
- 倒计时以百度返回的 `timestamp`（数据生成时间）为基准，不得用本地 now 重置。
- 300m 是显示上限，不是保证距离；实际首次出现取决于绑路返回。
- 导航红绿灯是另一条链路（SDK listener），**不得**用巡航链路替代或混为一谈。

### 2.5 区间测速

- `IntervalTracker` 用相机 rawType=5/9 起终点、offset/距离推进；未真机验证。
- 不要因为代码存在就宣布区间已验收；跨 link/终点缺失/60s cooldown 都需真机。

### 2.6 车道

- 巡航车道依赖百度车信 `lane_arrow`；当前账号没有该能力，百度明确为商业收费；用户已决定不再讨论/不采购，**不是代码可绕过**。
- 导航车道用 `LaneDrawableMapper`（drawable 方向），不是结构化车道；按 `carnavi:9.0.2` 字节码查表（`5c8d497`）：须先解码 `2cross_turn_left`/`2cross_turn_right`/`3cross*` 缩写，方向型车道按 `!isGray` 判推荐高亮，特殊车道（HOV/可变/潮汐/公交）按 `_bright` 判推荐高亮。
- 不要把“导航 drawable 车道可用”当成“巡航车道已解决”。

### 2.7 限速对象三分（用户已确认，B2/B3 已按此实现）

- **当前道路限速、前方摄像头限速、区间限速是三个独立对象，不能互相代替。**
- 当前道路限速未知时，**不允许**用前方摄像头限速填充；`RoadData.speedLimit` 只表示道路/link 限速。
- 前方摄像头限速已知时，电子眼提醒区域正常显示该摄像头自己的限速（`cameraSpeedLimit` → `CruiseUiState.cameraLimit` → `CameraCapsule`）。
- 区间平均判定使用区间自己的限速（`intervalSpeedLimit`），不是道路或普通摄像头限速。
- 同一台被选中的相机必须同时提供类型、距离和它的限速；不允许“距离取最近相机、限速取另一台更远相机”。
- 不允许为了保证界面始终有数字而混用数据；未知就隐藏。
- 相关实现：`RoadData.kt`、`BaiduMappers.kt`、`MergedBaiduProvider.kt`、`CruiseViewModel.kt`。状态见 `archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` 的 D01/D02。

### 2.8 导航语音在后台/锁屏继续播报（2026-11-20 用户确认）

- 产品口径：**导航切到后台或手机锁屏后，导航语音仍需继续播报**，不能因为 Activity 停止收集 UI 状态而中断。
- 实现边界：语音触发放在 `BaiduNavSource`（观察自身 `NavUiState`），通过 `NavSpeaker` 调用 `TtsPlayer`；`TtsPlayer` 使用 application context，不依赖 Activity/Compose 生命周期。
- UI 不再持有或触发导航播报；`collectAsStateWithLifecycle` 只服务显示，不作为语音输入。
- 退出导航必须停止当前播报；TTS 开关仍受设置控制。
- 验证要求：锁屏、切后台、开关切换、退出导航四项需真机听感确认；代码存在不等于已验证。

### 2.9 区间缺速度时隐藏平均（Q-24，2026-11-20 确认）

- 区间平均只用“有真实速度样本”的时段累计：`IntervalSnapshot.validSpeedS` 记录有效时间，`speedCoverage = validSpeedS / elapsedS`。
- **覆盖率低于 70%（即缺测超过 30%）时隐藏平均圆盘/平均超速判定**，不把缺测按 0 算出的偏低平均值展示给驾驶员。
- 70% 是当前实现阈值（`IntervalEngine.MIN_SPEED_COVERAGE`）；如果需要更保守/更宽松，只改这个常量并补测试。
- 区间状态、剩余距离、瞬时超速提示不受影响；隐藏的只是“平均”这一项。

### 2.10 旧 `directAk` 迁移（Q-25，2026-11-20 确认）

- **保留用户已保存的巡航 AK**，不因升级自动清空；旧 noBackup `direct_ak` 在启动时一次性迁移到 `EncryptedSharedPreferences`，随后删除旧明文键。
- 在设置 → 数据服务 提供“恢复内置服务端 AK”入口，带确认对话框；执行后删除本机加密值，回退到 `BuildConfig.HORIZON_AK`（若构建也未配置则为空，不发起请求）。
- 该入口只影响服务端/超视距 AK，不改 Android 应用端 AK、MiMo Key、包名或签名；地图 AK 与 TTS Key 各有独立入口。

### 2.11 退役网关清理（Q-26，2026-11-20 确认）

- 删除确认无用的网关实现与测试：`GatewayApi`、`GatewayDtos`、`RemoteProvider` 及其 22 条测试。
- **保留** `GatewaySettingsMigration`（清理旧 `ak` 字段、迁移旧 mode）与 `AppSettings` 中的兼容字段；迁移属于升级兼容，不是活动数据路径。
- 无 AK 时的占位改为 `NoOpProvider`，不再保留“网关可恢复”的假路径。

### 2.12 导航播报节点与双来源语音策略（Q-27，2026-12-04 扩展 `5c8d497`）

- 导航播报支持在设置页「导航语音播报」开启后配置两种**播报内容来源**（默认保持精简播报）及 **MiMo-V2.5-TTS 音色**（`mimo_default`/`冰糖`/`茉莉`/`苏打`/`白桦`）：
  1. **精简播报（`NavVoiceText`，默认）**：维持 1000 / 500 / 300 / 100 / 50m 节点体系；其中 550–1000m 共享单次 `1000` 去重桶但按最近百米四舍五入播报（600/700/800/900/1000m），501–549m 并入 `500` 桶，500m 内仍为 500/300/100/50m 精确节点；按 `cue.key` 去重，到达与偏航立即播报。
  2. **百度原生播报（`IBNOuterTTSPlayerCallback`）**：展开百度 SDK 原生 4 档位（`详细/NOVICE=1`、`简洁/VETERAN=0`、`仅警示/JustPlayWarning=3`、`静音/QUITE=2`），经 `BaiduTtsTextSanitizer` 清洗小写多音字注音与内部音效占位词，由 `NativeTtsDispatcher`（有界顺序队列、`preempt` 打断、8s 过期、4s 去重）驱动 `TtsPlayer.speakAndWait()` 合成播报。
- 精简模式或语音开关关闭时，将百度 SDK 置为 `QUITE (2)` 并忽略原生回调；百度原生模式时隔离 `NavVoiceText`，避免双轨互掐。
- 播报仍由 `BaiduNavSource` 在后台驱动（§2.8），不受 Activity 生命周期影响。

### 2.13 缺精度定位不得判 GOOD（Q-28，2026-11-20 确认）

- `hasAccuracy=false` / `accuracy<=0` 时，定位等级**一律 APPROXIMATE**：可以显示地图，但不显示限速、相机、红绿灯、车道，也不显示速度。
- 不再用“非 NETWORK 默认 30m”把未知精度当成 GOOD；NETWORK 源维持 APPROXIMATE。
- 该规则同时约束 UI 门控与 Provider 数据喂入（`LocationQuality` 是唯一来源）。

### 2.14 搜索排序与双链路检索（Q-21 / VA-O04，2026-12-05 重构并真机验收 `e2106a9`）

- 字节码核查 `BaiduMapSDK_Search:9.0.0` 确认三项关键事实：
  1. `PoiNearbySearchOption.sortType` 在 9.0.0 `com.baidu.platform.core.poi.g` 中从未被写入 HTTP 请求（历史空壳字段）；
  2. `SuggestionSearchOption` 支持 `.city(当前城市)` + `.location(center)` + `.citylimit(false)`，后端自带意图/热度/距离综合排序，并返回 `address`、`tag` 与 `poiChildrenInfoList`（但 `sug.b` 不解析子点 `location`）；
  3. `PoiCitySearchOption` / `PoiNearbySearchOption` 开启 `scope(2)` + `setExtendChildPoi(true)` 可返回 `naviLocation`（导航引导点）与带精确坐标的子 POI；`poi.v3`（`IPoiPlaceSearch`）在 9.0.0 中接口桩为空且走独立 token，暂不采用。
- **现行策略（已真机验收通过）**：
  - **打字联想（260ms 防抖）**：常规查询单走带 `city + location + citylimit(false)` 的 `SuggestionSearch`；泛品类查询额外并行 `PoiNearbySearch(scope=2)`；
  - **点击键盘「搜索」**：主走 `PoiCitySearch(scope=2, setCenter, extendChildPoi=true)`（泛品类走 `PoiNearbySearch(scope=2)`），辅以 `SuggestionSearch` 并合并补齐 `address`/`tag`/`naviLocation`/子点坐标；
  - **双模式排序（`SearchRanking`）**：
    - **特定地名/缩写**（如「昆山南」「上海外滩」「南京禄口」）：尊重百度综合顺位，主实体优先、紧密前缀优先，当 `query` 未含停车/出入口/门意图时自动降权附属子设施（停车场/进站口/出入口/`-` 子点，不误伤「中山门」「天安门」等主地标），避免外围停车场按直线距离压过主枢纽；
    - **泛品类查询**（`isCategoryQuery`，如「健身房」「充电」「附近加油站」）：按相关度分层（T0–T3）+ 层内距离从近到远，未知距离排最后；
  - **子 POI 与精准落点**：列表与路线预览展示最多 4 个可点击子 POI 芯片（无坐标子点点击时按需 `searchPoiDetail(uid)` 解析，1.8s 超时回退父坐标 + `child.uid`）；算路优先使用 `naviLocation` 并传真实终点名；路线预览地图在 `routePts.last()` 渲染红色 `destinationDot` 收尾圆点。

### 2.15 版本与发布节奏（2026-12-06 更新）

- 当前发版基线：**3.0.0（versionCode 38）**（待 HTML 展示页与 `README.md` 更新后统一打 `v3.0.0` tag 推送）；历史发行 tag：`v2.9.5`（`d589dcd`，2.9.5/37）、`v2.9.4`（36）。
- **2.10.0 已跳过**：版本号按既定规则直接由 `2.9.5` 升至 `3.0.0`。
- 公开发行 Release 包为 `<工作区>/Velora-v3.0.0-public.apk`（`debuggable=false`，仅预填地图 AK + MiMo Key，零服务端 AK/SK，不含 Debug 诊断/演示页，沿用原签名 SHA-1 保证地图/导航开箱可用）；`dist/Velora-preview-debug.apk` 保持 `b81fd2b` 未覆盖。
- 开发暂告一段落；未验证项不得写成已解决，后续只在实车道路数据齐备后重启道路项。

### 2.16 开源凭据与高级服务降级（2026-11-26）

- 仓库和 Git 历史不得包含真实 AK/SK、MiMo Key、签名密码或个人路径；`local.properties`、`*.jks`、`*.keystore`、`dist/*.apk`、日志/JSONL 均 gitignored。
- 两套 AK 严格分离：Android 应用端 AK（地图/导航/搜索，绑定包名 + SHA1）与服务端 AK（超视距/HTTP/lamp，高级服务需百度工单）。不得互相替代。
- 运行时凭据存入 `EncryptedSharedPreferences`；设置页只脱敏显示，日志统一经 `SecretRedaction`，不得新写明文。
- 服务端 AK 为空时不创建 Horizon/HTTP/lamp 请求；鉴权失败/到期进入长退避并在设置页温和提示，不伪造限速、电子眼或红绿灯数据。
- Git 历史清理必须另行确认；当前只做工作区脱敏，不重写历史、不 force-push。

### 2.17 零百性能测试（2026-11-27，2026-12-04 更新深色适配）

- 零百只从 **设置 → 工具与服务 → 零百加速** 进入独立 `AccelActivity`；巡航主页/地图/导航不得新增入口、按钮或浮层。
- 测试只读订阅现有 `LocationRepository`，不新建定位会话、不发百度请求、不消耗配额。
- 旧零百核心状态机/计算/记录放在 `feature/accel/core`，不复用旧项目的赛车仪表盘 UI。
- **2026-12-04 更新（`9db33d5`）**：随全局外观模式落地，`AccelActivity` 不再硬编码浅色，改为同步跟随用户设置的「外观模式」（跟随系统 / 浅色模式 / 深色模式）使用 `LightSlmColors` / `DarkSlmColors` 并同步状态栏图标对比度。
- **2026-12-05 补充（`b81fd2b`，✅ 已真机复测通过）**：
  - 零百加速新增持久化历史记录面板（基于 `velora_accel.db`，展示最佳与历次成绩、时间、信号质量，支持点击单条平滑展开 0–60 与 10 km/h 分段明细、单条删除及一键清空二次确认）；
  - 普通展开地图页（非导航、非预览、非首页小地图）新增独立 `48dp` 实时路况轻量开关（默认关闭，持久化 `map_traffic`）；明确**不引入卫星图**。

## 3. 导航显示开关（当前代码事实）

- 2.9.2 代码曾在 `startGuide` 调用：
  - `setIsOnlyDisplayMainRoute(true)`；
  - `setMapTrafficLightEnable(true)`。
- **2.9.4 已移除 `setIsOnlyDisplayMainRoute` 调用**：`carnavi:9.0.2` 的 .so 缺 JNI，真机抛 `UnsatisfiedLinkError`；MAP-04 关闭为 SDK 硬边界。
- `setMapTrafficLightEnable(true)` 仍保留；原生灯是否交付/渲染不作为承诺，HUD 灯是独立链。
- 不要再根据 2.9.2 日志断言“未启用”，也不要重新接入 onlyMain。

## 4. 导航崩溃与依赖

- **RxJava 1.x（2.4.1）**：导航引导页 `RGBottomSheet` 依赖 `rx.subjects.BehaviorSubject`，`carnavi:9.0.2` 未带 RxJava 1.x；缺失导致 `NoClassDefFoundError` → `System.exit(10)`。
- **Glide 4（2026-12-03 真机确认、`09d23d3` 修复）**：`BNGlide4`（`BNGlide4RequestBuilder.buildOptions`）在导航闲置约 2–3 分钟由 `RGFullViewBtn` 触发图标加载时，依赖 `com.bumptech.glide.request.RequestOptions`；缺失同样触发 `NoClassDefFoundError` → `System.exit(10)`。
- 决策：**必须同时保留 `io.reactivex:rxjava:1.3.8`、`com.github.bumptech.glide:glide:4.16.0` 与 `NaviSdkDependencyTest`**；不得以依赖精简为由移除。
- `NavTrace.arm()`/`guarded()` 是取证/防回调杀进程措施，不是根因修复；保留。
- 旧假设（`add_map=false` 地图归属、SUCCESS/TO_NAVI 时序、双地图销毁）已被 2.4.1 证据推翻；不要重新当作根因。

## 5. 地图场景/日夜（2026-12-04 更新）

- 百度地图 SDK 与导航 SDK 共用进程级 native 引擎；`add_map=false` 不改变引擎归属。
- 进入导航：`MapSceneController.enterNaviScene()`；退出：`restoreCruiseScene("pre-destroy"/"post-destroy"/"verify", dark = appDark)` + `restoreTextureMapController(view, dark = appDark)`。
- 退出清理必须无条件执行（即使 `guideManager` 已 null），否则路线/图钉/配色/比例尺会残留。
- **全局外观模式与导航日夜已定稿（Q-05 已关闭，`9db33d5`）**：详见 §12.1–§12.2。
- `setDayNightMode`/`setNightMode`/`setMap2DLook`/`setLayerMode`/`setCarLogoVisible`/`switchDayOrDarkTheme` 属 `comapi` 层，只在 9.0.2 验证；升级 SDK 必须重新核对。

## 6. 身份/名称/图标/地图视觉

- 当前 `strings.xml` 仍是 `Velora`；2.9.2 没有应用名/图标改动纳入基线。
- 名称、图标、地图视觉都是后续产品事项；不要在技术任务中擅自改。
- 任何名称/图标落库不得改 `applicationId`、`namespace`、签名证书/SHA1；否则百度 AK 失效。
- 个性化地图只做过调研，未改样式；`.sty` 不影响主页静态图，公开使用需审核/不能沿用标准审图号。

## 7. 密钥与分发

- `local.properties` / `backend/.env` 均 gitignored；用户授权预填，但**严禁进 git/分发包**。
- APK 的 BuildConfig 内含 `HORIZON_AK`、`MIMO_API_KEY`；不能外发。
- 地图 AK 绑定包名 + SHA1；不要改包名/签名。debug/release 签名变化需回百度控制台更新 SHA1。

## 8. 工程与文档边界

- 当前分支 `main`；2.9.2 已提交（基线 commit `bbdc2a6`）；tag `v2.9.2`；无 remote。
- 改代码前先确认工作区；2.9.2 已是 `main` 基线（commit `bbdc2a6` / tag `v2.9.2`），不要 reset/覆盖。
- 2.9.2 开发日志不是实现证明；遇到日志/代码冲突，以代码为准并在 OPEN_QUESTIONS 记录。
- 本项目文档以 `project-docs/` 为准；根目录旧文档是 2.3.9 前后的历史快照，不能直接当 2.9.2 现状。
- 本轮文档任务只改文档，不改业务代码、配置、依赖或图标。

---

## 9. 2026-11-19 用户真机结论后的产品决策

### 9.1 进入“冻结修补、只做报告”阶段

- 用户明确：**2.9.2 导航显示类问题不再修补，只负责报告。**
- **适用范围**：§9.2–§9.6 列出的退出残留、默认比例尺、导航红绿灯、只显主路线、第二次导航卡顿、搜索排序、车信车道、个性化地图。
- **不适用范围**：四轮审查形成的 59 条 VA。用户已于 2026-11-19 起另行下达 B1–B3 开发指令，并已提交；B4 继续进行。
- 因此：
  - 不再为退出残留、默认比例尺、导航红绿灯、只显主路线、搜索排序等问题改代码；
  - 文档只记录现状、证据和后续可选方案；
  - 不要以“顺手修一下”为由改动导航/搜索/地图代码。

### 9.2 导航现状：失败项保留，不假装修好

- 退出导航残留：**仍存在**（2026-11-19 真机）。
- 导航默认比例尺：**仍不对，太大，无法显示车道级**。
- 导航红绿灯：**仍不行**；地图没有原生红绿灯。
- 只显主路线：**仍不行**，备选路线仍显示。
- 同一 App 会话内第二次导航：**严重卡顿，重启 App 才恢复**（NAV-09）；疑似 native 引擎/路线/GL 资源释放不彻底，未定位。
- HUD 尺寸：**基本合适**，用户接受，不再调整。
- 用户表示导航怎么优化都做不好、**有点想放弃**；这不是正式“删除导航/回退 A”的决议，但意味着：
  - 不要主动承诺导航优化排期；
  - 如未来重启，先重新立项/重新验收，不要在当前架构上继续打补丁。

### 9.3 导航地图原生红绿灯：接受缺失

- 用户认可“导航地图没有原生红绿灯”的当前结果，不再要求修复。
- 不要把“地图原生灯态缺失”写成待修 Bug；HUD 红绿灯是否可用是另一条链路，当前也未达成，但同样不再修补。

### 9.4 搜索：跨城通过，排序/精准度是新问题

- 跨城搜索：**用户确认可以**。
- 搜索排序：**已真机确认有问题**，暂不修：
  - 搜“健身房”，1km 内结果排到几百公里外的同名类型之后；
  - 搜“充电”，2.3km 结果排在 1.1km 前。
- 产品口径（仅记录，不是已实现）：对“充电/健身房”这类目的地类型高度相关、范围很广的关键词，**距离应优先于泛相关度**；跨城关键词仍要保留全国结果。
- 未来修复前必须先定排序策略（本地距离优先/全国相关度兜底/混合权重），不要直接改 `NavSearchScreen`。

### 9.5 车信：商业收费，关闭讨论

- 百度明确车信为商业收费/授权能力；用户决定**不再讨论、不采购**。
- 巡航车道继续缺失；不要写“等待技术修复”或“已修复”。
- 导航 drawable 车道仍可用，但不等于巡航车道。

### 9.6 个性化地图：未排期，当前样式被接受

- 用户认可当前地图样式；个性化地图**未排期**。
- 不要开始地图重绘/`.sty` 实验；`docs/BAIDU_PERSONALIZED_MAP_RESEARCH.md` 只作未来参考。
- 若未来重启，先解决“主页静态图不跟随 `.sty`”和审图号/审核问题。

### 9.7 文档边界

- 以上是**产品状态/决策记录**，不代表代码已改。
- 2.9.2 已提交为 `main` 基线（`bbdc2a6` / tag `v2.9.2`）；旧文档归档到 `docs/legacy/2026-11-19/`；2.10.0 实验源码归档到 `<workspace>/archive/Velora-2.10.0-navactivity/`（实验性、已弃用，不用于开发）；零百加速旧项目归档到 `<workspace>/archive/SpeedMeter-accel-zero100/`（已过期、目前不需要）。

## 10. 16 KB 页大小兼容（2026-11-21）

- 现状：APK 的 zip 条目已 16 KB 对齐；6 个 arm64 原生库中 5 个 `PT_LOAD p_align=0x4000`，唯一不达标的是百度导航库 `libapp_BaiduNaviApplib.so`（`0x1000`，4 KB）。其余“未对齐”提示是 Android 16 兼容模式对话框的汇总展示。
- **临时策略**：`compileSdk 36` + `AndroidManifest` 的 `android:pageSizeCompat="enabled"`，让 Android 16 以兼容模式运行并抑制启动警告对话框。targetSdk 仍为 34，不引入 Android 16 行为变更。
- **不是真正修复**：兼容模式仍有性能/稳定性代价；真正的 16 KB 支持需要百度提供 `libapp_BaiduNaviApplib.so` 的 16 KB 对齐版本。百度导航 SDK 更新日志提到 v7.2.5“导航 so 适配 16k”，但当前 Maven `BaiduMapSDK_Map-Navi:9.0.2` 内该库仍是 4 KB，不能据此宣称已适配。
- **版本对比（2026-11-21）**：2.9.2 与 2.9.3 的 `libapp_BaiduNaviApplib.so` SHA-256 完全相同（`f5505ead…`），6 个 arm64 原生库哈希全部一致，zip 方式/`extractNativeLibs`/依赖版本（`carnavi:9.0.2`）也相同。该 4 KB 库不是 2.9.3 引入；警告差异只能来自运行环境/安装历史，不能归因于 2.9.3 的 native 变更。
- 校验工具：`tools/check_16kb_alignment.py <apk>`；当前会明确报告该库不达标，升级百度 SDK 后应立即重跑。
- **2026-11-21 真机验证**：SM-S9210 实际 `PAGE_SIZE=4096`；非调试包（`debuggable=false`）全新安装不再弹框，`pageSizeCompat` 生效；调试包仍显示“可调试应用”开发者警告，属系统行为，不是属性失效。
- 验证要求：真正的 16 KB 页设备上安装并启动，确认加载/导航/地图 native 功能正常；当前设备不能验证这一点。
- **2026-11-21 用户接受版本对比结论，专项调查结束**；不替换百度 SDK，保留兼容模式，等官方 16 KB 版本。


## 11. 2.9.3 / 2.9.4 最终边界决策（2026-11-22）

### 11.1 退出导航后的底图 POI / 单指拖动（MAP-01）

- `BaiduMapSDK_Map-Navi:9.0.2` + `ADD_MAP=false` 共享引擎下，`setNaviMapMode(NORMAL)`、`handleMapThemeAndScene(1)`、`resetMapOverlays()`、`setMapPoiScene(true)` 均返回成功，但底图 POI 与单指拖动不恢复。
- 决策：**接受为 SDK 硬边界**；按总报告 §12.2 **不重建 TextureMapView**，不再加延迟/重复清理。
- 证据：`nav-diag-20261122-145202.txt` 三次 restore 均 `mapModeNormal=true themeScene=true overlays=true`；退出后触摸仅 `scrollWas=true`。

### 11.2 导航中只显主路线（MAP-04）

- `BNRouteGuider.setIsOnlyDisplayMainRoute` 的 Java 方法存在，但 `carnavi:9.0.2` 的 .so 未实现 JNI，调用抛 `UnsatisfiedLinkError`。
- 决策：**移除调用，接受现状**；不再把备选路线作为待修 Bug。

### 11.3 HTTP 巡航静止节流（`CruiseRequestPolicy`）

- 首次请求立即；移动 ≥5 km/h 最多 30s 一次；静止且已有有效结果位移 <25m 不发；静止无有效结果最多 30s 重试；`status=302` 暂停 15 分钟。
- 目的：避免开发挂机/原地待机耗尽百度日配额；不改变道路数据语义。

### 11.4 Horizon 真实采样时间（`HorizonLocStamp`）

- `loc.ts` 使用 `GpsSample.timestampMs`，不再用发送时刻覆盖；envelope `ts` 仍为发送时刻。
- 缺失/超过 60s/未来超过 5s 的 fix 直接拒绝，不发送旧点。
- 残余：百度服务端对时钟偏移的假设未证实；未开网络对时设备的 `elapsedRealtimeNanos` 漂移列为后续可选观察项，不用在线测试验证。

### 11.5 16 KB 与版本

- 2.9.4/2.9.5 仍含 4 KB 对齐的 `libapp_BaiduNaviApplib.so`；保留 `pageSizeCompat`，等百度 SDK 更新。
- 2.9.5 为当前开源发行基线；后续版本号不得使用 2.10.0。

---

## 12. post-v2.9.5 新增决策与技术边界（2026-12-04）

### 12.1 百度 Map-Navi 9.0.2 自托管 `TextureMapView` 底图主题控制链与 `setMapType` 重置机制（字节码证实）

- **底图深/浅色真实控制链路**：在 `ADD_MAP = false` 下，百度导航内部 `com.baidu.baidunavis.maplayer.a.a(boolean)` 只能操作导航 SDK 自己的 `MapSurfaceView`，访问不到我们自建的 `TextureMapView`；仅调 `BNMapController.setDayNightMode(5)` 不会让自建底图变黑。
- **必需调用组合**：
  1. 自建 `TextureMapView` 侧：`BaiduMap.setMapThemeMode(BMThemeMode.MapThemeModeDark / MapThemeModeDefault)`（主题 ID `21` / `1`）+ `MapController.switchDayOrDarkTheme(21/1, dark)`（封装于 `MapSceneController.applyMapTheme`）；
  2. 导航 SDK 侧：`BaiduNaviManagerFactory.getProfessionalNaviSettingManager().setDayNightMode(DAY_NIGHT_MODE_AUTO=1 / DAY=2 / NIGHT=3, 0)` + `BNMapController.setNightMode(dark)` + `BNMapController.setDayNightMode(STYLE_NAV_NIGHT/DAY)`。
- **`setMapType` 重置陷阱**：反汇编 `BaseMapInner` 证实 `BaiduMap.setMapType(BaiduMap.MAP_TYPE_NORMAL)` 内部会写回 `MapController.setMapTheme(1, Bundle)` 将底图切回白天。**硬规则：任何 `setMapType(MAP_TYPE_NORMAL)` 之后都必须立即重新调用 `MapSceneController.applyMapTheme(view, dark)`**。

### 12.2 全局外观模式与导航夜间防眩目联动（关闭 Q-05，`9db33d5`）

- 设置页移除「导航地图日夜」，改为全局 **「外观模式」**：`跟随系统`（默认）/ `浅色模式` / `深色模式`（旧键 `map_day_night` 的 `"day"`/`"night"` 自动迁移至 `appearance_mode`）。
- 联动规则由纯函数 `ThemePolicy.resolve` 唯一裁决（6 条单测锁定）：
  - **深色模式**：全天强制全局 UI 深色 + 巡航/导航底图深色 + 导航 `DAY_NIGHT_MODE_NIGHT (3)`；拦截 SDK 回调切回白天。
  - **浅色模式**：全局 UI 与巡航底图保持浅色；进入导航自动启用 `DAY_NIGHT_MODE_AUTO (1)` 夜间防眩目（优先跟随 SDK `onDayNightChanged`，初始/兜底 `18:00–06:00`），夜间自动切深色底图 + 深色 `NavHud` + 浅色状态栏图标，退出导航立即恢复浅色。
  - **跟随系统**：随系统深浅色变化；系统夜晚仍为浅色时，进入导航同样触发上述夜间防眩目。
- 切换采用 Compose StateFlow 驱动 `SpeedLimitMeterTheme(darkTheme)` + 窗口背景色 + `WindowCompat` 状态栏图标适配，不调用会重建 Activity 并破坏 `TextureMapView`/系统深浅色真值的 `AppCompatDelegate.setDefaultNightMode`。

### 12.3 退出导航浏览态参数纠偏（`09d23d3`，待真机复核 MAP-01）

- 字节码确认 `NavMapManager.handleMapThemeAndScene(1)` / `setNaviMapMode(1)` 中的 `1`（`MapTypeEnum.NORMAL`）是专业导航态（`mapToNav=true`），普通浏览态参数应为 **`0`**（`NAVI_MAP_MODE_BROWSE`）。
- 退出导航现已改为 `handleMapThemeAndScene(0, 0)`、`setNaviMapMode(0)`、`removeNaviMapListener()`、`handleRoadCondition(0)`、`NavMapModeManager.restoreMapMode()`、`BNRouteGuider.setBrowseStatus(true)` 及 `MapController.forceSetMapThemeScene(themeId, 0, Bundle)` + `setMapControlMode(DEFAULT)`。仍严禁重建 `TextureMapView`；是否彻底恢复 POI 与单指拖动**待真机验证**。

### 12.4 设置页与数据服务页独立 Activity 化（`c6b614b`）

- 设置页与「数据服务与密钥」不再以 Compose `AnimatedVisibility` 浮层叠在 `CruiseScreen` 之上（此前会在首帧冷组合时叠加底层 `TextureMapView` 的 `Offscreen` + `DstOut` 逐帧合成导致转场掉帧，且与原生 Activity 弹簧曲线不一致）。
- 现已拆分为 `SettingsActivity` 与 `DataServicesActivity`（`Theme.SpeedLimitMeter.Page`），与 `AccelActivity` 及两个诊断页共享完全一致的系统硬件合成转场，返回栈自动保留滚动位置。
- `SettingsRepository.latest` 内存缓存消除新 Activity 首帧开关闪烁；`AppSigningInfo.sha1` 内存缓存并在 `Dispatchers.IO` 异步加载，避免首帧主线程 `PackageManager` IPC 阻塞。
- **2026-12-04 二轮跟手度优化（已真机验证）**：
  - `SettingsActivity` 与 `DataServicesActivity` 均为纯 Compose 页面，基类改为轻量 `ComponentActivity`（`Theme.SpeedLimitMeter.Page` 改继承 `android:Theme.Material(.Light).NoActionBar`），消除 `AppCompatDelegate` 初始化开销；
  - 字节码证实百度 `GLTextureView.onPause()` 在主线程持 `GLThreadShareLock.LOCK.wait()` 阻塞等待 GL 线程结束帧渲染，`LiveBaiduMap` 将 `view.onPause()`/`view.onResume()` 从 `ON_PAUSE`/`ON_RESUME` 调整到 `ON_STOP`/`ON_START`（初始创建同步对齐 `Lifecycle.State.STARTED`），彻底移出 `startActivity(SettingsActivity)` 前置阻塞路径，真机验证跟手度与地图恢复均正常；
  - `SlmSegmented` 改用普通 `Box` + `graphicsLayer` 平移消除首帧 `BoxWithConstraints` 子组合，`slmPressable` 合并为单 `pressProgress` 动画减半首帧协程。
- **2026-12-04 更正**：阶段 4 曾尝试用 `res/anim/slm_page_*.xml` + `overrideActivityTransition` 自绘推入/弹出转场，真机复测发现**退化**——enter（0→1）与 exit（1→0）两侧都带 `<alpha>`，转场期间两页同时半透明、背后窗口透出，退出时出现明显叠影；叠加 exit 仅位移到 `-24%` 留有缝隙。**已整体删除**（`SlmPageTransition.kt` + 4 个 anim XML + 全部调用点），恢复平台默认转场。**教训**：本项目的 Activity 转场不要自绘——平台默认（两页均不透明、整体滑动）已足够好，且与未改动的诊断页天然一致；自绘收益为零、风险为负。

### 12.4b 诊断入口隐藏化与 `NavTrace` 文件写入门控（2026-12-04）

- **诊断入口从主列表移除**。原 `if (BuildConfig.DEBUG) { SettingsSection("诊断") { … } }` 位于设置页主列表，看起来像正式功能，会把非产品工具暴露给任何跑 debug APK 的人。现改为：设置 →「关于」→ **连点版本号 7 次**（`DEV_TAP_THRESHOLD = 7`，`DEV_TAP_WINDOW_MS = 3000` 超时重置，最后 2 次给"再点 N 次"提示）→「开发者选项」区块出现在「关于」之后。
- **两个诊断 Activity 刻意不做设计系统适配**。`HorizonDiagActivity`（主动网络探针：自开 `BaiduHorizonClient` WebSocket + 自注册 `GPS_PROVIDER` 1Hz 监听 + 每 2s 轮询 `LampDynamicClient`）与 `NavDiagActivity`（被动日志读取/导出）都在 `app/src/debug` 源集、仅由 debug manifest 声明，**release 包不含**。把永不发布的代码做成 Apple 级 UI 属于无效工时，且会让原始英文报错（如 `Horizon auth failed: … no permission`）看起来像正式功能。风格差异本身就是"这不是产品的一部分"的合理信号。
- **`NavTrace` 文件写入加 `BuildConfig.DEBUG` 门控**。`log()` 与 `writeCrash()` 在 `Log.i` 之后 `if (!BuildConfig.DEBUG) return`。**保留** logcat 输出与 `CrashHandler`（后者是记录百度 SDK 吞掉的 Java 栈的唯一手段，release 必须保留），仅关闭磁盘写入。此前 release 会无轮转、无上限地写 `nav-trace.log`（导航中日志很密），且 release 无任何导出途径。现与 `CameraTrace.kt:48` 早已有的门控一致。

### 12.5 Compose 触摸防护与 Kotlin 初始化顺序边界（`0b18a2c`）

- **禁止**在 Compose 父容器使用 `awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }` 阻止触摸穿透——该做法先于子控件 `Final` 阶段消费事件，会导致所有子按钮/开关/滚动失效；需阻断穿透时使用 Material3 `Surface` 同款的 `.pointerInput(Unit) {}` 或独立 Activity。
- **禁止**在 Kotlin 类中把 `init {}` 块引用的属性（如 `MutableStateFlow`）声明在 `init {}` 之后（曾在 `AccelViewModel` 触发打开即 NPE 闪退）。

### 12.6 设置页极简风格与开源仓库入口（`1e35c78`、`6b5f56d`）

- 用户明确设置页须保持简洁风格：不堆砌说明性小字副标题与卡片底部注释，保持单行统一节奏；底部「关于」提供可点击的 GitHub 开源项目链接 `https://github.com/zouhhx/Velora`。

### 12.7 `carnavi:9.0.2` 转向图标名、组合车道与原生 TTS 回调边界（`5c8d497`，字节码证实）

- **转向图标名边界**：`BNaviInfo.turnIconName` 运行时下发 96 种裸文件名 `turn_<name>.png`，并非资源 ID 形式 `nsdk_drawable_rg_ic_turn_*`；解析器必须同时剥离扩展名与 `turn_` 等前缀并按主动作优先于分支后缀匹配，否则真实左右转会兜底为 `STRAIGHT`。
- **组合车道边界**：`model.m` 中 `2cross_turn_left`/`2cross_turn_right`/`3cross*` 省略未高亮方向词，且全部 125 条方向型车道均以 `!isGray` 表示高亮推荐（非仅 `_bright`）。
- **原生 TTS 回调边界**：`IBNTTSManager.initTTS(IBNOuterTTSPlayerCallback)` 无需百度语音 AppID 即可接管原生播报文本，但 `TTSPlayerControl.commonPlayTTS` 的 4 参路径会绕过 SDK 内置多音字正则并可能下发内部音效词（`叮`/`嘀嘀嘀`/`嗒嗒嗒`/`当当`/`嘀咕`/`吁吁吁`）；因此必须保留 `BaiduTtsTextSanitizer` 清洗与 `getTTSState()` / `TTSPlayerControl.setTTSPlayStatus` 状态回传。

### 12.8 导航态电子眼权限边界、巡航数据透出与过点本地淘汰（`a19f41f`，2026-12-06）

- **SDK 电子眼回调权限边界（字节码证实）**：`carnavi:9.0.2` 的 `IBNaviListener.onCameraInfoChanged` 强校验 `BNaviAuthManager.hasCarCameraInfoPermission()`（位掩码 `mAp & 4`），当前普通 AK 为 `0` 恒返回 `null`；`onSpeedUpdate` 无权限门控可正常下发当前道路限速；SDK 无区间测速回调。
- **导航态复用巡航链路 + 严格三分限速**：`CruiseViewModel` 在位置质量 `GOOD` 时经 `CruiseUiState.navEnforcement` 向导航态透出 `MergedBaiduProvider`（超视距优先 + HTTP 自动保底）800m 电子眼与区间数据；`NavAlertResolver` 严格遵循 §2.7（`displayRoadLimit` 仅取真实道路限速，与摄像头限速、区间限速互不填充），统一复用 `OverspeedDetector`、`IntervalEngine` 与设置页共享阈值/提示音（`BeepPlayer` 走 `STREAM_NOTIFICATION` 与百度原生 TTS 互不抢占 AudioFocus）。
- **HTTP 巡航码值 53 与保守本地过点淘汰**：`BNCameraInfo` 实证码值 `53` 为禁行限行，不得计入 `CameraType.SPEED`；`BaiduCruiseProvider` 丢星/重置时必须调用 `requestPolicy.resetSession()`（保留 `quotaBlockedUntil`）；`PassedCameraTracker` 在 30s 刷新窗口内采用保守双通道淘汰，**禁止淘汰区间起终点（`rawType == 5/9`）且静止/蠕行（`<1.5 m/s`）永不淘汰**。以上真实道路链路为代码与单测通过、待真实道路路测验证。

### 12.9 主页竖屏主表锚定、160 满表动态限速牌与 Debug 专属演示沙盒（`a19f41f`，2026-12-06）

- **主速度计位置硬约束**：竖屏 `CruiseContent` 主 `SpeedGauge`（160 km/h 满表，`80 km/h = 180°` 正左）尺寸与纵坐标仅由安全区决定，**禁止被下方胶囊向上推移侵占右上角微缩地图**；`LimitSign` 按当前道路限速沿弧动态定位并在四周预留对称安全余量避免 `animateContentSize` 裁切；底部胶囊贴底向上排布并按 `resolveCruiseLowerMetrics` 三档自适应缩放（含可读性下限；极端并发时区间均速圆盘与多方向红绿灯水平并排）。
- **组合车道图标一致性**：`LaneGuide` 所有方向与组合车道（含 `UTURN_COMBO` 掉头+左转/直行/右转）必须共享单垂直主干分叉与统一线宽 `w * 0.105f`。
- **Debug 演示页隔离**：`NavAlertDemoActivity` 与 `CruiseDemoActivity` 严格留在 `app/src/debug/` 与 `app/src/testDebug/` 源集并隐藏于 7 连点版本号开启的「开发者选项」内，release 构建零包含、零侵入正式巡航/导航状态机。

### 12.10 B18 底层高危项加固边界（`6ccbf0c`，2026-12-06）

- **SecretStore 瞬时异常禁删原则（H4）**：`SecretStore` 仅在 `SecretRecoveryPolicy.isPermanentCorruption` 确认为永久加密/keyset 损坏时才允许重置 `velora_secrets` 与 Keystore 主密钥；瞬时 Keystore/IPC 故障必须保留磁盘，并在恢复后的首次 `update()` 先通过 `hydrateLocked()` / `mergeDiskIntoInMemory` 合并磁盘既有密钥，禁止用空状态覆写未改动字段。
- **UI 状态脱敏原则（H5）**：`CruiseUiState` 不得携带 `directAk`、`serverSk`、`mimoKey` 等服务端/TTS 密钥；仅保留静态图/检索所需的 `mapAk`，且 `CruiseUiState.toString()` 与 `SecretConfig.toString()` 必须统一经 `SecretRedaction.mask` 脱敏。
- **定位生命周期共享原则**：`LocationRepository` 统一采用 `LocationOwnerGate`（`acquire`/`release`），`CruiseService`（`OWNER_SERVICE`）与 `AccelActivity`（`OWNER_ACCEL`）各自独立持有/释放，禁止直接全局 `stop()` 误伤其他存活调用方；零百测速样本判定 `isUsableAccelSample` 必须与 `LocationQuality.canShowSpeed` 保持一致（要求卫星数 ≥4 或可靠 GPS/GNSS 来源）。
- **TTS 离主线程与临时文件卫生（M10/M11）**：`TtsPlayer` 禁止在 Main 线程调用 `MediaPlayer.prepare()`；所有临时 WAV 采用 `velora-tts-$gen-$seq.wav` 独立序号命名，切回主线程与并发 `stop()` 必须确保异常/取消路径释放 `MediaPlayer` 并删除临时文件。
- **Horizon 红绿灯 1Hz 轮询去冻结（H2）**：`BaiduHorizonProvider` 的 1Hz/10s 轮询切档必须经 `hasNearbyTrafficLight` 基于实时 `offset`/GPS 距离与新鲜度窗口（20s/30s/5s）判定，禁止直接依赖可能冻结的 WebSocket `distanceToPos`。

### 12.11 B19 冷启动首次展开小地图性能边界（`00f59f7`，2026-12-06 真机实测通过）

- **禁止在首次展开弹簧窗口内触发百度导航 SDK 初始化**：`BaiduNavSource` 在 `CruiseScreen` 启动时先调用零 I/O 的 `bindHost(activity)` 绑定宿主；重型 `attach()` / `BaiduNaviManager.init()` 必须由 `shouldTriggerNaviInit` 门控至 580ms 展开动画落稳（`mapSettled == true`）或用户显式进入搜索/导航时再触发。
- **`MapChrome` 离布局预热与根部遥测隔离**：冷启动 750ms 空闲后离布局预热 `MapChrome`（隐藏态必须同时保持 `layout(0, 0) {}`、`clearAndSetSemantics {}` 与 `emptyFlow()`，零触摸拦截且秒点可立即挂载）；`CruiseScreen` 根部仅订阅低频 `CruiseShellSettings`，禁止在根部直接 `collectAsStateWithLifecycle()` 全量 1Hz `CruiseUiState`。
- **展开首帧原生 JNI 去重**：`MapScreen` 对 `setTrafficEnabled`、`marker.position` 与 `lastAppliedDarkMap` 维持变更守卫，避免展开首帧或冷启动期向百度原生 GL 引擎下发重复 JNI。
