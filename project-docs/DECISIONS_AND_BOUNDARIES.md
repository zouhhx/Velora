# DECISIONS_AND_BOUNDARIES.md — 已确定决策与开发边界（v3.1.1 现行版）

> 基线：**v3.1.1 / versionCode 40**（发行 tag `v3.1.1`，2026-12-11 更新）。
> 本文只保留**当前仍生效**的决策与禁止/高风险边界，并已与 v3.0.0 源码逐条对齐。
> 已被后续版本推翻的历史阶段性决策（如 2.9.2 冻结期规则）已冷归档至 `archive/DECISIONS_2.9.2_TO_2.9.5.md`；未决问题见 `OPEN_QUESTIONS.md`。
> **编号刻意沿用历史编号**（§1–§12），以便其它文档与归档文件中的交叉引用继续有效；§9 已改为归档指针。

---

## 1. 产品/架构总决策

### 1.1 不做自研地图

- 地图底图、道路、POI 由百度地图 SDK 9.0.2 渲染；我们只做 Compose 界面层和百度 overlay（车标、路线）。
- `MapBackdrop` 只是无 SDK/无 AK 时的占位；`MapImageCache` 只是静态图降级/过渡。**不要写成“自研地图引擎”。**

### 1.2 App 直连百度，不使用自有网关

- `AppGraph` 的活动路径是 direct-only：`MergedBaiduProvider(BaiduCruiseProvider, BaiduHorizonProvider)`。
- 网关实现已按 Q-26 决策 A **删除**（`GatewayApi`/`GatewayDtos`/`RemoteProvider` 及其测试）；**`useRemote()` 已不存在**；仅保留 `GatewaySettingsMigration` 与兼容字段。
- `backend/` 仅历史资产（已标 `DEPRECATED.md`），不部署、不扩展；设置页没有网关入口。
- 新增数据能力时优先在手机直连百度；不要恢复网关作为默认路径，除非重新决策。

### 1.3 导航采用 B 方案（ADD_MAP=false）

- 百度导航只跑算路/引导/回调；我们保留自己的 `TextureMapView` + `NavHud`。
- 不使用百度默认导航 UI；不另开独立导航页（2.9.3/2.10.0 实验已失败并归档，见 `archive/EXP_NAV_ACTIVITY.md`）。
- 导航中相机归百度引擎；`navActive` 阻止我们的相机写入。

### 1.4 导航中单指拖动：共享引擎边界与 `yOffset` 保护（`b81fd2b` 已真机复测通过）

1. 导航中 `BNRouteGuider.setBrowseStatus(false)` 会每帧锁回车身，拖前需临时解锁 `setBrowseStatus(true)`；**禁止在退出总览后的 250ms 延迟回调中无条件重写 `setBrowseStatus(false)`**（曾造成 C++ 锁死而 `navBrowseUnlocked` 仍为 `true` 的状态撕裂）；每次拖动/缩放前均须经 `ensureNavBrowseUnlocked` 取消延迟 pin 并核对 C++ 真实 `isNavBrowseStatus()`。
2. **禁止在 `selfPan` 中调用公开 `BaiduMap.setMapStatus(newLatLng)`**——它会清除百度原生相机 `yOffset`，导致车标瞬间跳到屏幕正中；必须通过 `MapController.mapStatus` 保留原有 `yOffset` 平移。
3. 脱离跟随时右下角条件显示「回正」胶囊；手动「回正」与 6 秒闲置自动回正共享平滑 3D 滑行至设定/原始行车姿态后再恢复 `setBrowseStatus(false)`。

### 1.5 不要重建/条件移除 `TextureMapView`

- 2.9.1 曾为清残留在退出后重建 `TextureMapView`，导致共享 GL 上下文被拆、持续白屏。
- 当前规则：**同一个地图视图始终存在**（v3.0.0 复核：`MapScreen` 内无任何 `key(...)`，仅在 `BaiduMapSdk.available` 为真时挂载一次，`destroyMapOnce` 由 `mapDestroyed` CAS 保证幂等）；不要用 `key(...)`/条件分支销毁重建 `AndroidView`。

### 1.6 导航相机高度控制与百度商业 HD 车道级导航权限边界（`b81fd2b` 已真机复测通过）

- **商业高精车道级导航（HD Navi）不可用**：反编译 `carnavi:9.0.2` 证实 `IBNProfessionalNaviSetting.enableHdNavi(true)` 强校验 `BNaviAuthManager.hasHdNaviPermission()`（位掩码 `mAkPermission & 262144`）；当前普通 AK 鉴权回包 `ak_permission = 0`，**不能启用**，也不得在 UI 命名上误导为“车道级导航开关”。
- **标准矢量底图精细路面与官方固定高度接口免费可用**：`zoom >= 19.5~20.5` 自动渲染沥青路面与地面车道线；`setFixedLevelEnable(boolean)` / `setFixedLevel(float)` 与 `setAutoScale(boolean, 0)` 均不校验 `ak_permission`，合法范围 `15..21`。
- **现行策略（`NavCameraConfig` + `MapSceneController.applyNaviCameraHeight`）**：设置页「显示 → 导航视角高度」4 档持久化——**自动**（默认，`setFixedLevelEnable(false)` + `setAutoScale(true, 0)`）、**高视角 `16.8`**、**标准 `18.2`**、**近景 `20.0`**；固定档 `setAutoScale(false, 0)` + `setFixedLevel(targetZoom)` 并附 `BNMapController.setLevel` 回读兜底。
- **退出总览与回正快照防污染**：`RGStateCar3D.onActionMapStatus()` 退出总览时写 `fLevel = -1.0f`（沿用当前缩放），因此必须通过 `NavCameraConfig.shouldCaptureDrivingPose` 防止脱离态临时双指缩放污染 `savedNativeDrivingStatus`，并由 `resolveReturnZoom` 统一锚定目标高度。

---

## 2. 数据与安全语义

### 2.1 定位三级，不用“未知”文案

- `LocationQuality`：`NONE` / `APPROXIMATE` / `GOOD`。
- 地图只需 `hasPosition`；限速/车道/相机/红绿灯需 `cruiseData`（GOOD + ≤5s）；速度需 `speed`（GOOD + GPS/FUSED + ≤3s + 精度合格）。
- 不显示“限速未知/定位未知”；用少显示/不显示表达。2.5s hold 只用于防止能力闪断，不用于伪造数据。
- 定位生命周期由 `LocationRepository` 的 `LocationOwnerGate`（`acquire`/`release` 引用计数）统一管理，`CruiseService`（`OWNER_SERVICE`）与 `AccelActivity`（`OWNER_ACCEL`）各自独立持有/释放，**禁止直接全局 `stop()` 误伤其他存活调用方**（B18）。

### 2.2 无电子眼不标红 · 提示与警示彻底划清（2026-12-11 v3.1.1 全端统一）

- **提示与警示分离**：当前道路限速（`RoadData.speedLimit` / `NavAlertState.displayRoadLimit`）的唯一意义是日常限速提示，**不再参与**主表/导航车速卡的标红或红光闪烁判定。
- **唯一警示依据**：标红与全屏四边红光闪烁（共享 `SevereEdgeGlow`，100% 触摸穿透）**唯一依据**当前活跃测速电子眼（`cameraSpeedLimit`）或区间测速（`intervalSpeedLimit`）的自身限速值；无有效测速电子眼/区间，或电子眼/区间本身未下发限速值时，无论车速或道路限速如何，**一律不标红、不闪烁**（绝不回退道路限速）。
- **取消超速提示音**：已彻底移除巡航态、导航态与演示沙盒的超速提示音及设置页「超速提示音」开关，严重超速（`SEVERE`）仅保留视觉警示（表盘/车速卡红闪 + 全屏四边红光闪烁）。
- 巡航主页（`CruiseViewModel` / `buildCruiseUiState` / `SevereEdgeGlow`）、导航态（`NavAlertResolver` / `SevereEdgeGlow`）与 Debug 演示（`CruiseDemoScenario`）全端统一遵循本口径；真实道路表现仍为【未验证】。

### 2.3 电子眼 800m

- `CAMERA_ALERT_RANGE_M=800.0`；只在 800m 内显示胶囊/参与超速判定；区间 INSIDE 强制保持。
- 800m 是用户接受的口径；不要无证据改成 500/1000 或按速度自适应。

### 2.4 红绿灯主路线 = static + dynamic（B）

- 巡航红绿灯不使用 `probe_lamp`/鹰眼 service_id/entity_name；`LampDynamicClient`：`static_lamp_search` 找灯 → `dynamic_lamp_search` 取多方向/多相位。
- 倒计时以百度返回的 `timestamp`（数据生成时间）为基准，**不得用本地 now 重置**；300m 是显示上限，不是保证距离。
- 导航红绿灯是另一条链路（SDK listener），**不得**用巡航链路替代或混为一谈。

### 2.5 区间测速

- `IntervalTracker` 用相机 rawType=5/9 起终点、offset/距离推进；**未真实道路验证**。
- 不要因为代码存在就宣布区间已验收；跨 link/终点缺失/60s cooldown 都需真实道路。

### 2.6 车道

- 巡航车道依赖百度车信 `lane_arrow`；当前账号无该能力，百度明确为商业收费；用户已决定不再讨论/不采购，**不是代码可绕过**。
- 导航车道用 `LaneDrawableMapper`（drawable 方向），不是结构化车道；按 `carnavi:9.0.2` 字节码查表（`5c8d497`）：须先解码 `2cross_turn_left`/`2cross_turn_right`/`3cross*` 缩写，方向型车道按 `!isGray` 判推荐高亮，特殊车道（HOV/可变/潮汐/公交）按 `_bright` 判推荐高亮。
- 不要把“导航 drawable 车道可用”当成“巡航车道已解决”。

### 2.7 限速对象三分（用户已确认，B2/B3 已按此实现）

- **当前道路限速、前方摄像头限速、区间限速是三个独立对象，不能互相代替。**
- 当前道路限速未知时**不允许**用前方摄像头限速填充；`RoadData.speedLimit` 只表示道路/link 限速。
- 前方摄像头限速已知时，电子眼提醒区域显示该摄像头自己的限速（`cameraSpeedLimit` → `CruiseUiState.cameraLimit` → `CameraCapsule`）；区间平均判定使用区间自己的限速（`intervalSpeedLimit`）。
- 同一台被选中的相机必须同时提供类型、距离和它的限速；不允许“距离取最近相机、限速取另一台更远相机”。
- 不允许为了保证界面始终有数字而混用数据；**未知就隐藏**。
- 导航态同样严格遵循本条（`NavAlertResolver.displayRoadLimit` 仅取真实道路限速）。

### 2.8 导航语音在后台/锁屏继续播报（2026-11-20 用户确认）

- 产品口径：**导航切到后台或手机锁屏后，导航语音仍需继续播报**。
- 实现边界：语音触发放在 `BaiduNavSource`（观察自身 `NavUiState`），通过 `NavSpeaker` 调用 `TtsPlayer`；`TtsPlayer` 使用 application context，不依赖 Activity/Compose 生命周期。
- UI 不再持有或触发导航播报；`collectAsStateWithLifecycle` 只服务显示。
- 退出导航必须停止当前播报；TTS 开关仍受设置控制。**锁屏、切后台、开关切换、退出导航四项需真机听感确认。**

### 2.9 区间缺速度时隐藏平均（Q-24）

- 区间平均只用“有真实速度样本”的时段累计；`speedCoverage = validSpeedS / elapsedS`。
- **覆盖率低于 70%（缺测 >30%）时隐藏平均圆盘/平均超速判定**（`IntervalEngine.MIN_SPEED_COVERAGE`）；如需更保守/更宽松，只改这个常量并补测试。

### 2.10 旧 `directAk` 迁移（Q-25）

- **保留用户已保存的巡航 AK**，不因升级自动清空；旧 noBackup `direct_ak` 启动时一次性迁移到 `EncryptedSharedPreferences` 后删除明文键。
- 设置 → 数据服务提供“恢复内置服务端 AK”入口（带确认），执行后删除本机加密值并回退 `BuildConfig.HORIZON_AK`。
- 该入口只影响服务端/超视距 AK，不改 Android 应用端 AK、MiMo Key、包名或签名。

### 2.11 退役网关清理（Q-26）

- 已删除 `GatewayApi`、`GatewayDtos`、`RemoteProvider` 及其 22 条测试；**保留** `GatewaySettingsMigration` 与 `AppSettings` 兼容字段（升级兼容，不是活动数据路径）。
- 无 AK 时的占位为 `NoOpProvider`，不再保留“网关可恢复”的假路径。

### 2.12 导航播报节点与双来源语音策略（Q-27，`5c8d497` 扩展）

- 两种**播报内容来源**（默认精简播报）+ **MiMo-V2.5-TTS 音色**（`mimo_default`/`冰糖`/`茉莉`/`苏打`/`白桦`）：
  1. **精简播报（`NavVoiceText`，默认）**：1000/500/300/100/50m 节点；550–1000m 共享单次 `1000` 去重桶但按最近百米四舍五入播报，501–549m 并入 `500` 桶；按 `cue.key` 去重，到达与偏航立即播报。
  2. **百度原生播报（`IBNOuterTTSPlayerCallback`）**：4 档（`详细/NOVICE=1`、`简洁/VETERAN=0`、`仅警示/JustPlayWarning=3`、`静音/QUITE=2`），经 `BaiduTtsTextSanitizer` 清洗后由 `NativeTtsDispatcher`（有界顺序队列、`preempt` 打断、8s 过期、4s 去重）驱动 `TtsPlayer.speakAndWait()`。
- 精简模式或语音关闭时把 SDK 置为 `QUITE (2)` 并忽略原生回调；百度原生模式时隔离 `NavVoiceText`，避免双轨互掐。
- 播报仍由 `BaiduNavSource` 在后台驱动（§2.8）。

### 2.13 缺精度定位不得判 GOOD（Q-28）

- `hasAccuracy=false` / `accuracy<=0` 时定位等级**一律 APPROXIMATE**；NETWORK 源维持 APPROXIMATE。
- 该规则同时约束 UI 门控与 Provider 数据喂入（`LocationQuality` 是唯一来源）。缺航向仍按原样上传 0，未纳入本决策。

### 2.14 搜索排序与双链路检索（Q-21，`e2106a9` 真机验收）

- 字节码核查 `BaiduMapSDK_Search:9.0.0`：`PoiNearbySearchOption.sortType` 从未写入请求；`SuggestionSearchOption` 支持 `city + location + citylimit(false)` 并返回 `address`/`tag`/`poiChildrenInfoList`；`PoiCitySearchOption`/`PoiNearbySearchOption` 开 `scope(2)` + `setExtendChildPoi(true)` 可返回 `naviLocation` 与带坐标子 POI。
- **现行策略**：打字联想（260ms 防抖）单走带 `city + location + citylimit(false)` 的 `SuggestionSearch`（泛品类并行 `PoiNearbySearch(scope=2)`）；点键盘「搜索」主走 `PoiCitySearch(scope=2, setCenter, extendChildPoi=true)` 并融合联想结果。
- **双模式排序（`SearchRanking`）**：特定地名/缩写尊重百度综合顺位、主实体优先、紧密前缀优先，并在用户未请求停车/出入口/门意图时降权附属子设施；泛品类词按相关度分层（T0–T3）+ 层内距离优先；上限 30，2.5s 超时兜底。
- 子 POI 芯片（最多 4 个）、无坐标子点按需 `searchPoiDetail(uid)`（1.8s 超时回退父坐标）、算路优先 `naviLocation` 与真实终点名、路线预览终点红色 `destinationDot`。
- ⚠️ **已知偏差（2026-12-07 复核）**：`AUXILIARY_INTENT_TOKENS` 含裸字符 `"门"`，导致任何含「门」的查询（如「厦门」）都被判定为“用户要门意图”而**完全关闭附属设施降权**，与本条意图不符。详见 `BUG_TRACKER.md` §4。

### 2.15 版本与发布节奏（2026-12-11 更新）

- 当前发行基线：**3.1.1（versionCode 40）**，发行 tag `v3.1.1`，GitHub Release 已上线；历史 tag `v3.1.0`（`4e2e071`）/ `v3.0.0`（`069c57f`）/ `v2.9.5`（`d589dcd`）/ `v2.9.4`/`v2.9.3`/`v2.9.2` 保留。
- **2.10.0 已跳过**（版本号由 `2.9.5` 直接升至 `3.0.0`）；后续版本不得使用 `2.10.0`。
- 远端：`origin` = `https://github.com/zouhhx/Velora.git`。
- 公开发行包 `Velora-v3.1.1-public.apk`（已上传 GitHub Release 存档，本地不保留，不纳入 Git）：`debuggable=false`，按发版决策内置地图 AK + 服务端 `HORIZON_AK` + MiMo Key 以支持开箱即用（不含 `HORIZON_SK` 与任何 Debug 诊断/演示/模拟页，沿用原签名 SHA-1）；**Git 源码仓库仍严格保持零密钥**。
- 开发暂告一段落；**未验证项不得写成已解决**，后续只在实车道路数据齐备后重启道路项。

### 2.16 开源凭据与高级服务降级

- 仓库与 Git 历史不得包含真实 AK/SK、MiMo Key、签名密码或**个人路径**；`local.properties`、`*.jks`、`*.keystore`、`dist/*.apk`、日志/JSONL 均 gitignored。
- 两套 AK 严格分离：Android 应用端 AK（地图/导航/搜索，绑定包名 + SHA1）与服务端 AK（超视距/HTTP/lamp，高级服务需百度工单），不得互相替代。
- 运行时凭据存入 `EncryptedSharedPreferences`；设置页只脱敏显示，日志统一经 `SecretRedaction`，不得新写明文。
- 服务端 AK 为空时不创建 Horizon/HTTP/lamp 请求；鉴权失败/到期进入长退避并在设置页温和提示，**不伪造限速、电子眼或红绿灯数据**。
- **Git 历史已于 2026-12-01 用 `git filter-repo` 全 refs 重写**（作者改为 GitHub noreply，移除密钥与身份信息）；密钥轮换按用户决定暂缓。详见 `archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` §19。

### 2.17 零百性能测试（v3.1.0 更新）

- 零百只从 **设置 → 工具与服务 → 零百加速** 进入独立 `AccelActivity`；巡航主页/地图/导航不得新增入口、按钮或浮层。
- 测试只读订阅现有 `LocationRepository`（经 `OWNER_ACCEL` 引用计数共享），不新建定位会话、不发百度请求、不消耗配额。
- 测速核心状态机/计算/记录放在 `feature/accel/core`，不复用旧项目的赛车仪表盘 UI；**`t0Ns` 严格保持在纯 GNSS 时钟域**（不混用跨时钟域 IMU 时间戳，防止未校准时钟偏差或缓起步伪造虚假纪录）；终点确认允许正常松油门/动能回收回落不超过 `12 km/h`（`≥ 88 km/h`），过终点帧仍防异常跳变（`25 m/s²`）。
- 自动待命交互：进页自动待命，无需手动「开始准备」/「重置」；日常低速误触（`< 40 km/h`）静默回退待命且不写入历史库。
- 离线语音播报：预制 5 套 MiMo 音色 × 60/100 本地 WAV（`res/raw/accel_*.wav`），经 `SoundPool` 离线低延迟播报并带 `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` 混音压低；**默认使用「冰糖」音色**（独立存 `velora_accel_prefs`，不影响导航或设置页音色）；严格依据原生 GNSS 速度触发。
- 随全局外观模式切换 `LightSlmColors` / `DarkSlmColors` 并同步状态栏图标对比度；表盘视觉与主页 `SpeedGauge` 统一。
- 历史记录面板（`velora_accel.db`）：最佳与历次成绩、时间、信号质量（不展示多余采样率）、点击单条平滑展开 0–60 与 10 km/h 分段明细、单条删除带极简 `SlmDialog` 二次确认及一键清空二次确认。
- 测速样本判定 `isUsableAccelSample` 必须与 `LocationQuality.canShowSpeed` 保持一致（要求卫星数 ≥4 或可靠 GPS/GNSS 来源）（B18）。
- Debug 专属桌面模拟面板（`AccelDebugSimulator` / `AccelDebugControls`）严格留在 `app/src/debug/`，release 侧为 `app/src/release/` 空壳桩，绝不进入发布包。

---

## 3. 导航显示开关（当前代码事实）

- **不要重新接入 `setIsOnlyDisplayMainRoute`**：`carnavi:9.0.2` 的 .so 缺 JNI，真机抛 `UnsatisfiedLinkError`（v3.0.0 复核：全仓无调用点，仅存注释）；改以 `setMultiRouteEnable(false)` + 气泡层清理抑制备选气泡。
- `setMapTrafficLightEnable(true)` 仍保留；原生灯是否交付/渲染不作为承诺，HUD 灯是独立链。
- 不要根据 2.9.2 开发日志断言“未启用”。

## 4. 导航崩溃与依赖

- **RxJava 1.x**：`RGBottomSheet` 依赖 `rx.subjects.BehaviorSubject`，`carnavi:9.0.2` 未带；缺失 → `NoClassDefFoundError` → `System.exit(10)`。
- **Glide 4**（2026-12-03 真机确认、`09d23d3` 修复）：`BNGlide4` 在导航闲置约 2–3 分钟由 `RGFullViewBtn` 触发图标加载，依赖 `com.bumptech.glide.request.RequestOptions`；缺失同样 `System.exit(10)`。
- 决策：**必须同时保留 `io.reactivex:rxjava:1.3.8`、`com.github.bumptech.glide:glide:4.16.0` 与 `NaviSdkDependencyTest`**（v3.0.0 复核：三者均在）；不得以依赖精简为由移除。
- `NavTrace.arm()`/`guarded()`/`runGuardedRouteCallback` 是取证/防回调杀进程措施，不是根因修复；保留。
- 旧假设（`add_map=false` 地图归属、SUCCESS/TO_NAVI 时序、双地图销毁）已被 2.4.1 证据推翻；不要重新当作根因。

## 5. 地图场景/日夜

- 百度地图 SDK 与导航 SDK 共用进程级 native 引擎；`add_map=false` 不改变引擎归属。
- 进入导航：`MapSceneController.enterNaviScene()`；退出：`restoreCruiseScene("pre-destroy"/"post-destroy"/"verify", dark = appDark)` + `restoreTextureMapController(view, dark = appDark)`。
- 退出清理必须**无条件**执行（即使 `guideManager` 已 null），否则路线/图钉/配色/比例尺会残留。
- 全局外观模式与导航日夜已定稿（Q-05 已关闭，`9db33d5`）：详见 §12.1–§12.2。
- `setDayNightMode`/`setNightMode`/`setMap2DLook`/`setLayerMode`/`setCarLogoVisible`/`switchDayOrDarkTheme` 属 `comapi` 层，只在 9.0.2 验证；升级 SDK 必须重新核对。

## 6. 身份/名称/图标/地图视觉

- 当前 `strings.xml` 仍是 `Velora`；名称、图标、地图视觉都是后续产品事项，**不要在技术任务中擅自改**。
- 任何名称/图标落库不得改 `applicationId`、`namespace`、签名证书/SHA1；否则百度 AK 失效。
- 个性化地图只做过调研，未改样式；`.sty` 不影响主页静态图，公开使用需审核/不能沿用标准审图号。

## 7. 密钥与分发

- `local.properties` / `backend/.env` 均 gitignored；用户授权预填，但**严禁进 git/分发包**。
- 调试 APK 的 `BuildConfig` 内含 `local.properties` 凭据且 `debuggable=true`；**调试包不能外发**。公开发布包（`Velora-v3.0.0-public.apk`）为 `debuggable=false` 的独立签名 Release 包，已按作者发版决策内置地图 AK + 服务端 `HORIZON_AK` + MiMo Key（不含 `HORIZON_SK` 与 Debug 页），Git 源码严禁出现任何真实密钥。
- 地图 AK 绑定包名 + SHA1；不要改包名/签名。debug/release 签名变化需回百度控制台更新 SHA1。
- **仓库内没有 `signingConfigs`**（v3.0.0 复核）：`assembleRelease` 产出未签名 APK，公开包签名是仓库外的独立步骤；改动构建配置时不要假定 `gradlew assembleRelease` 能直接产出可分发包。

## 8. 工程与文档边界

- 当前分支 `main`；远端 `origin` = `https://github.com/zouhhx/Velora.git`；历史基线 commit `bbdc2a6` / tag `v2.9.2` 不要 reset/覆盖。
- 改代码前先确认工作区；2.9.2 开发日志不是实现证明，遇日志/代码冲突以代码为准。
- 本项目文档以 `project-docs/` 为准；**根目录只有 `README.md`，没有旧版 `HANDOFF.md`/`BUG_TRACKER.md` 快照**（旧文档在 `docs/legacy/`）。
- 文档冷热分离：主目录为 v3.0.0 现行热文档，`archive/` 为历史冷归档（索引见 `IMPLEMENTATION_STATUS.md` §3）。
- **只读原件**：`archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 禁止修改。

## 9. 2.9.2 冻结期产品决策 → 已归档

> 2026-11-19 的“冻结修补、只做报告”阶段性规则（含 §9.1–§9.7 全部原文）已被后续 B1–B19 的授权开发与 v3.0.0 发版事实推翻，**不再生效**。
> 其中仍有效的结论已并入本文现行条目：单指拖动已修复（§1.4）、搜索排序已修复并真机验收（§2.14）、巡航车道关闭讨论（§2.6）、导航原生红绿灯接受缺失（§3）、个性化地图未排期（§6）。
> 完整历史原文见 `archive/DECISIONS_2.9.2_TO_2.9.5.md` §9。

## 10. 16 KB 页大小兼容

- 6 个 arm64 原生库中 5 个 `PT_LOAD p_align=0x4000`，唯一不达标是百度导航库 `libapp_BaiduNaviApplib.so`（`0x1000`，4 KB）。
- **临时策略**：`compileSdk 36` + `AndroidManifest` 的 `android:pageSizeCompat="enabled"`，让 Android 16 以兼容模式运行并抑制启动警告对话框；`targetSdk` 仍 34。
- **不是真正修复**：真正的 16 KB 支持需百度提供对齐版本；当前 Maven `BaiduMapSDK_Map-Navi:9.0.2` 内该库仍是 4 KB，不能据此宣称已适配。
- 校验工具 `tools/check_16kb_alignment.py <apk>`；升级百度 SDK 后应立即重跑。
- 真机验证（SM-S9210，实际 `PAGE_SIZE=4096`）：非调试包全新安装不弹框；调试包仍显示“可调试应用”开发者警告（系统行为，不是属性失效）。真正的 16 KB 页设备上仍需验证。

## 11. 2.9.3 / 2.9.4 最终边界决策

### 11.1 退出导航后的底图 POI / 单指拖动（MAP-01）

- `BaiduMapSDK_Map-Navi:9.0.2` + `ADD_MAP=false` 共享引擎下，`setNaviMapMode(NORMAL)`、`handleMapThemeAndScene(1)`、`resetMapOverlays()`、`setMapPoiScene(true)` 均返回成功但 POI 与手势不恢复。
- 决策：**接受为 SDK 硬边界**；按总报告 §12.2 **不重建 TextureMapView**。
- `09d23d3` 已把退出参数纠偏为浏览态 `0`（详见 §12.3），**是否彻底恢复 POI 与单指拖动仍待真机验证**。

### 11.2 导航中只显主路线（MAP-04）

- `setIsOnlyDisplayMainRoute` 的 .so 未实现 JNI；决策：**移除调用，接受现状**，不再把备选路线作为待修 Bug。

### 11.3 HTTP 巡航静止节流（`CruiseRequestPolicy`）

- 首次请求立即；移动 ≥5 km/h 最多 30s 一次；静止且已有有效结果位移 <25m 不发；静止无有效结果最多 30s 重试；`status=302` 暂停 15 分钟。
- 目的：避免开发挂机/原地待机耗尽百度日配额；不改变道路数据语义。
- **丢星/隧道恢复必须同步 `requestPolicy.resetSession()`**（`a19f41f` 已补），否则新 fix 要空等旧 30s 定时器。

### 11.4 Horizon 真实采样时间（`HorizonLocStamp`）

- `loc.ts` 使用 `GpsSample.timestampMs`；envelope `ts` 仍为发送时刻；缺失/超过 60s/未来超过 5s 的 fix 直接拒绝。
- 残余：百度服务端对时钟偏移的假设未证实；列为后续可选观察项，不用在线测试验证。

### 11.5 16 KB 与版本

- 仍含 4 KB 对齐的 `libapp_BaiduNaviApplib.so`；保留 `pageSizeCompat`，等百度 SDK 更新。
- 发行基线已由 `v2.9.5` 升至 `v3.0.0`（§2.15）；后续版本号不得使用 `2.10.0`。

---

## 12. post-v2.9.5 新增决策与技术边界

### 12.1 百度 Map-Navi 9.0.2 自托管 `TextureMapView` 底图主题控制链与 `setMapType` 重置机制（字节码证实）

- `ADD_MAP = false` 下百度导航内部 `com.baidu.baidunavis.maplayer.a.a(boolean)` 访问不到我们自建的 `TextureMapView`；仅调 `BNMapController.setDayNightMode(5)` 不会让自建底图变黑。
- **必需调用组合**：① 自建 `TextureMapView` 侧 `BaiduMap.setMapThemeMode(BMThemeMode.MapThemeModeDark / MapThemeModeDefault)`（主题 ID `21`/`1`）+ `MapController.switchDayOrDarkTheme(21/1, dark)`（封装于 `MapSceneController.applyMapTheme`）；② 导航 SDK 侧 `getProfessionalNaviSettingManager().setDayNightMode(AUTO=1 / DAY=2 / NIGHT=3, 0)` + `BNMapController.setNightMode(dark)` + `BNMapController.setDayNightMode(STYLE_NAV_NIGHT/DAY)`。
- **`setMapType` 重置陷阱**：反汇编 `BaseMapInner` 证实 `BaiduMap.setMapType(MAP_TYPE_NORMAL)` 内部会写回 `MapController.setMapTheme(1, Bundle)` 将底图切回白天。**硬规则：任何 `setMapType(MAP_TYPE_NORMAL)` 之后都必须立即重新调用 `MapSceneController.applyMapTheme(view, dark)`**（v3.0.0 复核：全仓仅 2 处 `setMapType`，均紧随 `applyMapTheme`）。

### 12.2 全局外观模式与导航夜间防眩目联动（Q-05 已关闭，`9db33d5`）

- 设置页「外观模式」：`跟随系统`（默认）/ `浅色模式` / `深色模式`（旧键 `map_day_night` 的 `day`/`night` 自动迁移至 `appearance_mode`）。
- 纯函数 `ThemePolicy.resolve` 唯一裁决（6 条单测锁定）：**深色模式**全天强制 UI 深色 + 巡航/导航底图深色 + `DAY_NIGHT_MODE_NIGHT (3)`；**浅色模式**进入导航启用 `DAY_NIGHT_MODE_AUTO (1)`（优先 SDK `onDayNightChanged`，兜底 `18:00–06:00`），退出导航立即恢复浅色；**跟随系统**随系统变化，系统夜晚仍浅色时进入导航同样触发防眩目。
- 切换用 Compose StateFlow 驱动 `SpeedLimitMeterTheme(darkTheme)` + 窗口背景色 + `WindowCompat` 状态栏图标；**不调用** `AppCompatDelegate.setDefaultNightMode`。

### 12.3 退出导航浏览态参数纠偏（`09d23d3`，待真机复核 MAP-01）

- `NavMapManager.handleMapThemeAndScene(1)` / `setNaviMapMode(1)` 中的 `1` 是专业导航态（`mapToNav=true`），普通浏览态参数应为 **`0`**（`NAVI_MAP_MODE_BROWSE`）。
- 退出导航现改为 `handleMapThemeAndScene(0, 0)`、`setNaviMapMode(0)`、`removeNaviMapListener()`、`handleRoadCondition(0)`、`NavMapModeManager.restoreMapMode()`、`BNRouteGuider.setBrowseStatus(true)` 及 `MapController.forceSetMapThemeScene(themeId, 0, Bundle)` + `setMapControlMode(DEFAULT)`。仍严禁重建 `TextureMapView`；**是否彻底恢复 POI 与单指拖动待真机验证**。

### 12.4 设置页与数据服务页独立 Activity 化（`c6b614b`）

- 设置页与「数据服务与密钥」拆为 `SettingsActivity` / `DataServicesActivity`（`Theme.SpeedLimitMeter.Page`），与 `AccelActivity` 及诊断页共享系统硬件合成转场，返回栈自动保留滚动位置。
- `SettingsRepository.latest` 内存缓存消除首帧开关闪烁；`AppSigningInfo.sha1` 内存缓存并在 `Dispatchers.IO` 异步加载。
- 二轮跟手度优化（已真机验证）：两页基类改轻量 `ComponentActivity`（`Theme.SpeedLimitMeter.Page` 继承 `android:Theme.Material(.Light).NoActionBar`）；`LiveBaiduMap` 将 `view.onPause()/onResume()` 从 `ON_PAUSE/ON_RESUME` 移至 `ON_STOP/ON_START`（百度 `GLTextureView.onPause()` 在主线程持 `GLThreadShareLock.LOCK.wait()`）；`SlmSegmented` 移除 `BoxWithConstraints` 子组合；`slmPressable` 合并为单 `pressProgress` 动画。
- **转场教训**：阶段 4 曾用 `res/anim/slm_page_*.xml` + `overrideActivityTransition` 自绘转场，真机复测**退化**（enter/exit 两侧都带 `<alpha>` → 两页同时半透明、退出叠影）。**已整体删除**，恢复平台默认转场。**本项目的 Activity 转场不要自绘**。

### 12.4b 诊断入口隐藏化与 `NavTrace` 文件写入门控

- 诊断入口：设置 →「关于」→ **连点版本号 7 次**（`DEV_TAP_THRESHOLD = 7`，`DEV_TAP_WINDOW_MS = 3000` 超时重置，最后 2 次给"再点 N 次"提示）→「开发者选项」。
- 两个诊断 Activity（`HorizonDiagActivity` / `NavDiagActivity`）**刻意不做设计系统适配**（永不进 release 的开发者仪器）；两个演示 Activity（`NavAlertDemoActivity` / `CruiseDemoActivity`）复用正式 Compose 组件但严格留在 `app/src/debug/`。
- `NavTrace.log()` / `writeCrash()` 在 `Log.i` 之后 `if (!BuildConfig.DEBUG) return`：**保留** logcat 与 `CrashHandler`（记录百度 SDK 吞掉的 Java 栈的唯一手段），仅关闭磁盘写入。

### 12.5 Compose 触摸防护与 Kotlin 初始化顺序边界（`0b18a2c`）

- **禁止**在 Compose 父容器使用 `awaitPointerEvent(PointerEventPass.Final).changes.forEach { it.consume() }` 阻止触摸穿透；需阻断时用 `.pointerInput(Unit) {}` 或独立 Activity。
- **禁止**在 Kotlin 类中把 `init {}` 引用的属性声明在 `init {}` 之后（曾在 `AccelViewModel` 触发打开即 NPE）。

### 12.6 设置页极简风格与开源仓库入口

- 设置页须保持简洁：不堆砌说明性小字副标题与卡片底部注释，保持单行统一节奏；底部「关于」提供可点击 GitHub 链接 `https://github.com/zouhhx/Velora`。

### 12.7 `carnavi:9.0.2` 转向图标名、组合车道与原生 TTS 回调边界（`5c8d497`，字节码证实）

- **转向图标名**：`BNaviInfo.turnIconName` 运行时下发 96 种裸文件名 `turn_<name>.png`；解析器必须剥离扩展名与 `turn_` 等前缀并按主动作优先于分支后缀匹配，否则真实左右转会兜底为 `STRAIGHT`。
- **组合车道**：`2cross_turn_left`/`2cross_turn_right`/`3cross*` 省略未高亮方向词；全部 125 条方向型车道均以 `!isGray` 表示高亮推荐。
- **原生 TTS 回调**：`initTTS(IBNOuterTTSPlayerCallback)` 无需百度语音 AppID 即可接管文本，但 `TTSPlayerControl.commonPlayTTS` 的 4 参路径会绕过 SDK 内置多音字正则并可能下发内部音效词（`叮`/`嘀嘀嘀`/`嗒嗒嗒`/`当当`/`嘀咕`/`吁吁吁`）；必须保留 `BaiduTtsTextSanitizer` 清洗与 `getTTSState()` / `TTSPlayerControl.setTTSPlayStatus` 状态回传。

### 12.8 导航态电子眼权限边界、巡航数据透出与过点本地淘汰（`a19f41f`）

- **SDK 电子眼回调权限边界（字节码证实）**：`IBNaviListener.onCameraInfoChanged` 强校验 `hasCarCameraInfoPermission()`（位掩码 `mAp & 4`），当前普通 AK 为 `0` 恒返回 `null`；`onSpeedUpdate` 无门控可下发道路限速；SDK 无区间测速回调。
- **导航态复用巡航链路 + 严格三分限速**：`CruiseViewModel` 在位置质量 `GOOD` 时经 `CruiseUiState.navEnforcement` 透出 `MergedBaiduProvider`（超视距优先 + HTTP 保底）800m 电子眼与区间数据；`NavAlertResolver` 严格遵循 §2.7 与 §2.2，统一复用 `OverspeedDetector`、`IntervalEngine` 与设置页共享超速阈值（严重超速仅保留纯视觉全屏四边红光闪烁，超速提示音已移除；`BeepPlayer` 仅保留供 `BaiduNavSource` 百度原生 TTS 音效占位符使用）。
- **HTTP 巡航码值 53 与保守本地过点淘汰**：`BNCameraInfo` 实证码值 `53` 为禁行限行，不得计入 `CameraType.SPEED`；丢星/重置必须调用 `requestPolicy.resetSession()`（保留 `quotaBlockedUntil`）；`PassedCameraTracker` 在 30s 刷新窗口内保守双通道淘汰，**禁止淘汰区间起终点（`rawType == 5/9`）且静止/蠕行（`<1.5 m/s`）永不淘汰**。
- 以上真实道路链路为**代码与单测通过、待真实道路路测验证**。

### 12.9 主页竖屏主表锚定、160 满表动态限速牌与 Debug 专属演示沙盒（`a19f41f`）

- **主速度计位置硬约束**：竖屏主 `SpeedGauge`（160 km/h 满表，`80 km/h = 180°` 正左）尺寸与纵坐标仅由安全区决定，**禁止被下方胶囊上推侵占右上角微缩地图**；`LimitSign` 沿弧动态定位并预留对称安全余量；底部胶囊贴底向上排布并按 `resolveCruiseLowerMetrics` 三档自适应缩放。
- **组合车道图标一致性**：`LaneGuide` 所有方向与组合车道（含 `UTURN_COMBO`）共享单垂直主干分叉与统一线宽 `w * 0.105f`。
- **Debug 演示页隔离**：`NavAlertDemoActivity` / `CruiseDemoActivity` 严格留在 `app/src/debug/` 与 `app/src/testDebug/`，隐藏于 7 连点「开发者选项」，release 零包含、零侵入。

### 12.10 B18 底层高危项加固边界（`6ccbf0c`）

- **SecretStore 瞬时异常禁删原则**：`SecretStore` 仅在 `SecretRecoveryPolicy.isPermanentCorruption` 确认为永久加密/keyset 损坏时才允许重置 `velora_secrets` 与 Keystore 主密钥；瞬时 Keystore/IPC 故障必须保留磁盘，并在恢复后的首次 `update()` 先合并磁盘既有密钥，**禁止用空状态覆写未改动字段**。
- **UI 状态脱敏原则**：`CruiseUiState` 不得携带 `directAk`、`serverSk`、`mimoKey`；仅保留静态图/检索所需的 `mapAk`，且 `CruiseUiState.toString()` 与 `SecretConfig.toString()` 必须统一经 `SecretRedaction.mask` 脱敏。
- **定位生命周期共享原则**：见 §2.1（`LocationOwnerGate`）。
- **TTS 离主线程与临时文件卫生**：`TtsPlayer` **禁止在 Main 线程调用 `MediaPlayer.prepare()`**（已在 `Dispatchers.IO` 执行）；临时 WAV 采用 `velora-tts-$gen-$seq.wav` 独立序号命名，切回主线程与并发 `stop()` 必须确保异常/取消路径释放 `MediaPlayer` 并删除临时文件（`TtsCacheCleaner.pruneOrphans`）。
- **Horizon 红绿灯 1Hz 轮询去冻结**：1Hz/10s 切档必须经 `hasNearbyTrafficLight` 基于实时 `offset`/GPS 距离与新鲜度窗口（WS 灯 30s / lamp 20s / position 5s）判定，**禁止直接依赖可能冻结的 WebSocket `distanceToPos`**。
- **算路回调护栏与原子状态**：`BaiduNavSource` 全部 read-modify-write 统一 `_state.update` / `updateForSession`；算路 `handleMessage`、`scheduleCapture` 重试与 `SelectRouteListener` 统一包入 `runGuardedRouteCallback`（异常只记录并投递失败，不杀主线程）。

### 12.11 B19 冷启动首次展开小地图性能边界（`00f59f7`，真机冷启动实测通过）

- **禁止在首次展开弹簧窗口内触发百度导航 SDK 初始化**：`CruiseScreen` 启动时先调用零 I/O 的 `bindHost(activity)`；重型 `attach()` / `BaiduNaviManager.init()` 必须由 `shouldTriggerNaviInit` 门控至展开弹簧落稳（`mapExpanded && mapSettled`）或用户显式进入搜索/导航时再触发。
  - ⚠️ 精确边界：`ensureInit()` 的目录创建与 `init()` **仍在调用线程（主线程）同步执行**，B19 只是**延后触发时机**，并未移到后台线程；因此不要把它描述为“已异步化”。
- **`MapChrome` 离布局预热与根部遥测隔离**：冷启动 750ms（`MAP_CHROME_PREWARM_DELAY_MS`）空闲后离布局预热 `MapChrome`（隐藏态必须同时 `layout(0, 0) {}` + `clearAndSetSemantics {}` + `emptyFlow()`，零触摸拦截、零过度绘制、秒点可立即挂载）；`CruiseScreen` 根部只订阅低频 6 字段 `CruiseShellSettings`，**禁止**在根部直接 `collectAsStateWithLifecycle()` 全量 1Hz `CruiseUiState`。
- **展开首帧原生 JNI 去重**：`MapScreen` 对 `setTrafficEnabled`（`lastTrafficApplied`）、`marker.position`（`lastMarkerTarget`）与主题（`lastAppliedDarkMap`）维持变更守卫，避免展开首帧或冷启动期向百度原生 GL 引擎下发重复 JNI。
- **仍可继续优化（未做）**：仓库无 Baseline Profile / `profileinstaller`（v3.0.0 复核），首次执行的 Compose 代码仍走解释器/JIT。
