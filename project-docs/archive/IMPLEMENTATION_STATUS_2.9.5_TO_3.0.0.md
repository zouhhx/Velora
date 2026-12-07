# POST_2.9.2_IMPLEMENTATION_STATUS.md

> **【冷归档 · 2026-12-07】** 本文件是 v2.9.2 → v3.0.0 的**累计实施记录原件**（含 §1 状态口径、§2 批次总览 B1–B19、§32–§42 逐批实施明细），自 v3.0.0 纪元起仅作历史查阅。
> - 面向 v3.0.0+ 的轻量化实施记录与历史索引见主目录 **`../IMPLEMENTATION_STATUS.md`**。
> - v2.9.2 至 v2.9.5 封版前的实施详情（原 §3–§31）另见同目录 `IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md`。
> - 归档方式：原 `project-docs/POST_2.9.2_IMPLEMENTATION_STATUS.md` 逐字移动至此；**唯一非逐字改动**是把本机绝对路径前缀统一替换为 `<工作区>/`（隐私规范化，结论与数值未改）。

> 从 **v2.9.2** 起的长期累计实施记录。不是 v2.9.3 专属文件，后续版本继续在本文件追加，不重建、不清空。
>
> 代码基准：起始 `main` / `v2.9.2` HEAD `6cbbb45`，应用代码基线 `bbdc2a6`，`versionCode=34`。
>
> 问题基准：[`VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`](VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md)（只读，同目录）。通过 `VA-*` 编号逐一对应。
>
> 历史归档：v2.9.2 至 v2.9.5 封版前的实施详情（原 §3–§31）已完整归档至 [`IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md`](IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md)（同目录）；本文件保留 §1 状态口径、§2 全量批次总览（B1–B12）及自 v2.9.5 起的最新记录（§32 起）。
>
> 最近更新：**2026-12-06（v3.0.0 / versionCode 38 发版收尾就绪，在 `v2.9.5` 基础上累计完成 B9–B19 全部开发、重构、加固与性能优化，并完成公开 Release 包 `<工作区>/Velora-v3.0.0-public.apk` 构建与安全核验，见 §32–§42）**。**代码修改不等于问题解决；未执行的测试不记为通过。**

## 1. 状态口径

- `尚未开始`
- `正在处理`
- `代码已修改，等待验证`
- `已验证解决`
- `部分解决`
- `等待产品决策`
- `等待设备或真实道路验证`
- `暂缓处理`
- `不再适用/已撤回`
- `回归`

说明：
- “代码已修改，等待验证”表示已有实际代码变更，但没有真机/道路验收；不能写成已解决。
- “部分解决”表示只覆盖了原问题的一部分触发路径，剩余路径仍保留在原 VA 记录中。
- “不再适用/已撤回”保留原始审查记录，不重新采用已撤回的判断。
- `VA-E02` 是原报告中的 **A 类测试债**，不是 E 类撤回项；不得和 `VA-R*` 撤回项混写。

## 2. 批次总览

| 批次 | 版本/提交 | 范围 | 自动化结果 | 真机/道路 |
|---|---|---|---|---|
| B1 | `930784b`（post-2.9.2，未发版） | D03/I01/I04/I05/F05/F06/N09/M01/M04；P01 部分；E02 部分 | `testDebugUnitTest` 118/0 failures/2 skipped；`assembleDebug` 成功 | 未执行 |
| B2 | `5290ed6`（post-2.9.2，未发版） | P01/P02/P03、D01/D02、F01/F02；E02 继续部分 | `testDebugUnitTest` 125/0 failures/2 skipped；`assembleDebug` 成功 | 未执行 |
| B3a | `a33f1e7`（post-2.9.2，未发版） | B2 验证接缝、Provider 生命周期测试、D01/D02 来源有效性加固、F01/F02 token 补测 | 该提交后单测 132/0/2；B3b 后最终 134/0/2 | 未执行 |
| B3b | `57452d5`（post-2.9.2，未发版） | I02 区间配对、N01/N02/N03 失败闭环、N04 部分 guard | 最终 `testDebugUnitTest` 134/0 failures/2 skipped；`assembleDebug` 成功 | 未执行 |
| B4 | 已收官（`5021599`、`0f21dc6`、`fb896af`、`964ade6`、`b7e3124`、`98947fd`、`aada233`、`f9ece15`、`ed3c691`、`bec0593`、`7419b76`、`850d91a`、`32ac15f`、`851aacb`） | 文档一致性、C01 采集器、F01/F02 instrumentation、N05–N08、P04/P05、M03、S01、M02 证据日志、L02/L03、F09、F11、F07、F03、N04、F08、Q24–Q28、Q21、地图恢复、配额节流、AUTH 脱敏 | JVM `151/0/2`；`assembleDebug` 成功；instrumentation 4/4（SM-S9210） | 室内已验（4/4 + 一次导航启停） |
| B5 | `16797e8`（2.9.4/36，封版） | 仅 F10/F01/F02/G03 四项：RESUMED 门控、启动 token 边界、真实/演示互斥、Horizon 真实 loc.ts | JVM `166/0/2`；lint 0；`assembleDebug` 成功 | 2026-11-22 装机冒烟通过：主页定位/限速、演示、真实导航启停正常；极窄窗口/G03 道路样本顺路观察 |
| B6 | 工作区（基于 `614d24c`/v2.9.4，未提交） | 开源脱敏、双 AK 配置/加密存储、空配置与权限过期退避、日志脱敏 | JVM `175/0/2`；lint 0 errors；`assembleDebug` 成功 | 未真机；动态地图 AK 注入待验证 |
| B7 | 工作区（基于 `main`，未提交） | 零百加速整合：设置入口 + 独立 Activity + 旧核心状态机/计算/记录 + 浅色 UI | JVM `195/0/2`；lint 0 errors；`assembleDebug` 成功 | 未真机/真车；无 adb 设备 |
| B8 | 工作区（基于 `main`，未提交） | 设置二级页/SHA-1 复制、加速度计辅助接回、零百 UI 极简化 | JVM `198/0/2`；lint 0 errors；`assembleDebug` 成功 | 未真机/真车；传感器与二级页待实测 |
| B9 | `3f18d96`..`7c0fa00`（post-2.9.5，2026-11-29 ~ 12-01） | 根目录 `README.md` 完善与表格收敛、身份信息脱敏、清理原始审计聊天记录并记录历史清理 | 文档改动 | — |
| B10 | `09d23d3`..`0b18a2c`（6 个单主题提交，2026-12-04） | 全量四模块 Bug 审计并分批合并：导航退出复位/备选气泡/Glide 4/单指拖动 `yOffset`/总览/转向车道播报、HTTP `lane_info`/区间限速与中点/配额分类、导航线程安全与 TTS/搜索隔离、核心并发/SecretStore/FGS/MainActivity、零百与 UI 动画/重叠/触摸防护 | JVM `204/0/2`；lint 0 errors；`assembleDebug` 成功 | Glide 4 崩溃与拖动跳变已由真机定位；全量修复待真机复测 |
| B11 | `1e35c78`..`c6b614b`（4 个提交，2026-12-04） | 设置页简洁重排 + GitHub 链接；将设置页与数据服务页升级为独立原生 `SettingsActivity`/`DataServicesActivity`，消除 OpenGL 底图离屏合成导致的转场卡顿掉帧；缓存 `SettingsRepository.latest` 与异步缓存 `AppSigningInfo.sha1` | JVM `204/0/2`；lint 0 errors；`assembleDebug` 成功 | 待真机复测（已传 Google Drive `Velora-settings-ui-debug.apk`） |
| B12 | `9db33d5`（2026-12-04） | 百度 Map-Navi 9.0.2 日夜机制字节码排查；设置页改为全局「外观模式」（跟随系统/浅色/深色）+ 导航夜间防眩目联动；修复 `TextureMapView` 底图主题控制链、零百页与核心 UI 深色适配 | JVM `210/0/2`（含新增 6 条 `ThemePolicyTest`）；lint 0 errors；`assembleDebug` 成功 | 待真机复测 |
| B13 | `5c8d497`（2026-12-04） | 导航路试修复（左下角车速卡/ETA 重叠、起步相机/主题跳变、96 种 `turn_*.png` 转向解析、`2cross`/`3cross` 与 `!isGray` 车道解析、矢量箭头重绘、>500m 播报就近百米取整）+ 导航语音双来源（精简 vs 百度原生 `IBNOuterTTSPlayerCallback` 4 档）+ MiMo-V2.5-TTS 5 音色 + 清洗/队列调度 | JVM `222/0/2`（220 passed，新增 `NavHudFormatTest`/`VoiceConfigTest`/`NativeTtsDispatcherTest` 等）；lint 0 新增错误；`assembleDebug` 成功 | 左下角 HUD 重叠已真机验证解决；路试修复与语音多模式待实测 |
| B14 | `d0283f6`..`a4f4f9f`（2026-12-04） | UI/UX 与动效系统重构阶段 0–4 及设置页跟手度二轮优化（详见 `UI_REFACTOR_PLAN.md`） | JVM `232/0/0`；`assembleDebug` + `compileDebugAndroidTestKotlin` 通过 | 转场回退平台默认、语音展开及设置页跟手度已真机复测通过 |
| B15 | `e2106a9`（2026-12-05） | 导航目的地搜索全面重构（`BaiduMapSDK_Search:9.0.0` 字节码核查、双链路检索、`SearchRanking` 主实体优先与泛品类距离优先、列表/预览子 POI 芯片与按需详情解析、`naviLocation` 与真实终点名、交互打磨）+ 路线预览红色 `destinationDot` 终点圆点标记 | JVM `240/0/2`（238 passed；`SearchPlaceTest` 7、`SearchRankingTest` 11）；`assembleDebug` + `compileDebugAndroidTestKotlin` 通过 | **2026-12-05 真机实测验收通过**（排序、子 POI 切换、交互与终点收尾圆点均已确认） |
| B16 | `b81fd2b`（2026-12-05） | 零百加速持久化历史记录（展开 0–60/分段明细、单删/清空）、展开地图轻量实时路况开关、导航 HUD 一体化上移紧凑精修 + 退出二次确认 + 条件「一键回正」、总览高度漂移与 250ms 拖图锁死竞态彻底修复、设置页「导航视角高度」4 档（自动/高/标准/近景） | JVM `251/0/2`（249 passed；新增 `AccelHistoryFormatterTest` 4、`NavHudFormatTest` +1、`NavCameraConfigTest` 6）；`assembleDebug` + `compileDebugAndroidTestKotlin` 通过 | **2026-12-05 真机复测通过**（6 项新需求与修复均已确认） |
| B17 | `a19f41f`（2026-12-06） | 导航态接入巡航 800m 电子眼与区间测速（`NavAlertResolver` 严格三分限速 + 共享 `OverspeedDetector`/阈值/提示音）、`NavHud` 顶部内嵌第 3 行提醒栏 + 左下角竖向等宽三卡 + 全屏四边红光；HTTP 巡航码值 53 非测速修正 + 过隧道 `resetSession()` + `PassedCameraTracker` 保守本地过点淘汰；主页 `LimitSign` 裁切修复 + 160 满表动态沿弧限速牌 + 主速度计锚定不动 + 组合车道单主干统一 + 底部三档贴底自适应；Debug 专属导航/巡航双演示页 | JVM `274/0/2`（272 passed，52 suites；新增 `NavAlertResolverTest` 8、`PassedCameraTrackerTest` 6、`CruiseLayoutMetricsTest` 2、`NavAlertDemoScenarioTest` 2、`CruiseDemoScenarioTest` 2、`BaiduMappersTest` +1、`BaiduCruiseProviderLifecycleTest` +2）；`assembleDebug` 通过 | **UI 排版/动效/交互/触摸穿透/提示音已于 2026-12-06 经 Debug 双演示页真机复测通过**；真实道路 HTTP 巡航电子眼、区间测速与已驶过本地淘汰为**代码与单测通过、待真实道路路测验证** |
| B18 | `6ccbf0c`（2026-12-06） | 历史审计高危项精准加固（批次 A）：`SecretStore` 瞬时异常保盘与恢复合并（H4）、`BaiduNavSource` 算路回调异常护栏与 `_state` 原子更新、`TtsPlayer` 离主线程 `prepare()` 与孤儿 WAV 清理（M10/M11）、`BaiduHorizonProvider` 红绿灯 1Hz 实时距离与新鲜度门控（H2）、`CruiseUiState` 明文密钥脱敏（H5）、`LocationRepository`/`CruiseService`/`AccelActivity` 引用计数与 `AccelViewModel` FUSED 卫星数对齐 | JVM `304/0/2`（302 passed，59 suites；新增 7 套 30 例：`SecretRecoveryPolicyTest` 6、`RouteCallbackGuardTest` 4、`TtsCacheCleanerTest` 4、`NearbyTrafficLightPollTest` 5、`CruiseUiStateRedactionTest` 2、`LocationOwnerGateTest` 4、`AccelSampleGateTest` 5）；`assembleDebug` 通过 | **2026-12-06 室内冒烟复测通过**（密钥显示正常、导航启停与语音播报正常、零百进出正常）；室外 FUSED 零百与红绿灯 1Hz 路况表现留待实车路测观察 |
| B19 | `00f59f7`（2026-12-06） | 冷启动首次展开右上角小地图轻微掉帧优化（批次 B）：`BaiduNavSource.bindHost` + `shouldTriggerNaviInit` 将百度导航 SDK 重初始化移出 580ms 展开弹簧窗口；首页 750ms 空闲后离布局预热 `MapChrome`（`layout(0,0){}` + `clearAndSetSemantics` + `emptyFlow()`）；`CruiseScreen` 根部改订 6 字段 `CruiseShellSettings` 并收敛状态栏 IPC；`MapScreen` 增加 `setTrafficEnabled`/`marker.position`/`lastAppliedDarkMap` 冗余 JNI 守卫 | JVM `308/0/2`（306 passed，60 suites；新增 `MapExpandPolicyTest` 4）；`assembleDebug` 通过 | **2026-12-06 真机冷启动实测通过**（冷启动首次展开动画流畅无卡顿） |
| v3.0.0 | 发版准备（3.0.0 / 38，2026-12-06） | `app/build.gradle` 升级为 `versionName "3.0.0"`、`versionCode 38`；全仓源码零密钥核验；构建 16 KB 对齐公开 Release 包 `<工作区>/Velora-v3.0.0-public.apk`（仅预填 `baidu.map.ak` + `mimo.api.key`，不含 `HORIZON_AK`/`HORIZON_SK` 及任何 Debug 诊断/演示页） | JVM `308/0/2`（306 passed，60 suites）；`assembleRelease`（含 `lintVitalRelease`）与 `apksigner verify` 通过 | 待 HTML 展示页与 `README.md` 更新后统一打 `v3.0.0` tag 推送 |


> **历史详情索引**：§3–§31（B1–B8、v2.9.2–v2.9.5）已移至 [IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md](IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md)。

---

## 32. v2.9.5 后续 README 完善与仓库历史脱敏（2026-11-29 ~ 2026-12-01）

- 提交范围：`3f18d96`..`7c0fa00`（10 个文档提交，位于 `v2.9.5` tag `d589dcd` 之后）：
  - `3f18d96`、`6d7b5c9`、`1058669`、`0b8aa5e`、`fd68317`、`7c7a66d`、`10dee6e`、`90610c4`、`f63031f`：更新并收敛根目录 `README.md` 内容、链接（含 `EXP_NAV_ACTIVITY.md`）与表格排版。
  - `7c0fa00`：对 `project-docs/HANDOFF.md`、`POST_2.9.2_IMPLEMENTATION_STATUS.md`、`project-docs/README.md` 与 `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 完成身份信息脱敏，移除原始审计聊天日志并记录 Git 历史重写清理。

---

## 33. 全量四模块 Bug 审计与分批合并（2026-12-04）

### 33.1 背景与合并策略

- 对巡航/定位、核心引擎/服务、导航/地图、零百/UI 四个模块做了全量代码审计，并结合用户真机反馈（导航闲置 2–3 分钟闪退、单指拖动车标瞬间跳回屏幕中间、设置页触摸失效与进入零百闪退、设置页子页返回滚回顶部），拆分为 **6 个单主题小批提交** 逐批验证合入 `main`（完整审计备份分支 `backup/full-audit-20261203` 留存本机）。

### 33.2 六批实际提交清单

1. **`09d23d3` `fix(nav): restore browse map on exit, hide alt bubbles, add Glide 4, fix nav camera/drag/overview and turn/lane/voice mapping`**
   - **BNGlide4 闲置闪退修复（真机定位）**：新增 `com.github.bumptech.glide:glide:4.16.0`（`app/build.gradle`）并在 `NaviSdkDependencyTest` 锁定，修复导航闲置约 2–3 分钟时 `RGFullViewBtn` 触发 `NoClassDefFoundError: com.bumptech.glide.request.RequestOptions` 导致 SDK 静默 `System.exit(10)`。
   - **退出导航底图复位修正**：反汇编确认旧代码传给 `NavMapManager.handleMapThemeAndScene(1)` / `setNaviMapMode(1)` 的 `1` 实为专业导航态而非浏览态；改为传 `0`（`NAVI_MAP_MODE_BROWSE`），补齐 `removeNaviMapListener()`、`handleRoadCondition(0)`、`NavMapModeManager.restoreMapMode()`、`BNRouteGuider.setBrowseStatus(true)`，并在 `restoreTextureMapController` 中调用 `MapController.forceSetMapThemeScene(theme, 0, Bundle)` + `setMapControlMode(DEFAULT)`。
   - **导航中单指拖动与相机修复（真机定位）**：不再在 `selfPan` 中调公开 `BaiduMap.setMapStatus(newLatLng)`（会抹掉百度原生 `yOffset` 导致车标瞬间跳到屏幕正中）；改为通过 `BNRouteGuider.setBrowseStatus(true)` + `MapController.mapStatus` 保留 `yOffset` 平移，抬手后延迟 `setBrowseStatus(false)` 交还原生居中；保持 `setAutoScale(true, 0)` 开启以维持车道级缩放；总览退出同步恢复 `setBrowseStatus(false)` 与 `fullView(false)`。
   - **备选气泡/转向/车道/播报**：导航期间关闭 `setMultiRouteEnable(false)` 并清理 6 个原生气泡层；完善 `LaneDrawableMapper` 与 `NavVoiceText` 映射并补齐 `NavMappersTest`、`NavVoiceTextTest`。
2. **`287d06b` `fix(cruise,settings): parse HTTP api_cruise lane_info, fix interval ring limit, preserve Settings scroll position`**
   - 解析 HTTP `api_cruise` `lane_info` 位掩码（`BaiduDtos`/`BaiduMappers` + `BaiduMappersTest`）；
   - 修复 `CruiseViewModel` 区间平均圆盘限速来源与状态；
   - 修复设置页返回后滚动位置重置问题。
3. **`c33ea81` `fix(cruise): fix interval midpoint exit/length, stale cameraSpeedLimit, and quota rate-limit/classification`**
   - 修复 `IntervalTracker` 区间中点退出与长度计算、`BaiduCruiseProvider` 残留 `cameraSpeedLimit` 清理、`CruiseRequestPolicy` / `ServiceFailurePolicy` 配额限流与错误分类，并补齐单测。
4. **`d62a4a2` `fix(nav): thread-safe NavTrace, leak-free TtsPlayer, isolated search queries, and NavHud state/camera labels`**
   - `NavTrace` 线程安全加固；`TtsPlayer` 释放与防泄漏；`NavSearchScreen` 查询隔离；`NavHud` 状态与电子眼标签修正。
5. **`2bf7921` `fix(core): harden horizon/lamp/location concurrency, SecretStore recovery, CruiseService FGS, AppGraph, MainActivity, and BeepPlayer`**
   - `BaiduHorizonProvider` / `LampDynamicClient` / `LampProbeClient` / `LocationRepository` / `MultiSourceLocationSource` 并发与生命周期加固；
   - `SecretStore` Keystore 损坏自愈与 `backup_rules.xml` / `data_extraction_rules.xml` 排除加密凭据备份；
   - `CruiseService` Android 14+ 前台服务加固；`AppGraph`、`MainActivity`（`uiMode` 配置变更与权限重检）、`BeepPlayer`、`CameraTrace` 加固。
6. **`0b18a2c` `fix(accel,ui): fix accel session tick/timestamps/store, gate idle blink animations, fix portrait overlap, font-scale clipping, and settings touch bleed`**
   - 修复 `AccelViewModel` 属性声明晚于 `init {}` 引起的冷启动 NPE，修正计时 tick/时间戳/存储与 `AccelSpeedFilter`/`ZeroHundredSession`；
   - 门控闲置闪烁动画（`SpeedGauge`、`IntervalAvgCircle`、`TrafficLightCapsule`、`StatusBadge`），修复竖屏重叠与大字号裁切；
   - 设置页容器采用 `.pointerInput(Unit) {}` 阻断点击穿透到底层地图，同时避免消费 `PointerEventPass.Final` 破坏子控件点击/滚动。

### 33.3 验证与产物

- JVM：**204 / 0 failures / 2 skipped**；`lintDebug` **0 errors**；`assembleDebug` 成功。
- 阶段产物：`<工作区>/Velora-batch4-final-debug.apk`（SHA-256：`945BB7B9...`，`dist/Velora-preview-debug.apk` 未覆盖）。
- 状态：代码与单测通过，**待真机完整道路复测**。

---

## 34. 设置页简洁重排与独立原生 Activity 化（2026-12-04）

### 34.1 背景与排查

- 用户反馈两点：
  1. 原设置页分组零散且小字注释过多，需要在底部「关于」加入项目 GitHub 链接（`https://github.com/zouhhx/Velora`）；
  2. 设置页与「数据服务与密钥」使用 Compose `AnimatedVisibility` 浮层时，进出动画比零百加速/诊断页卡顿掉帧且手感不一致。
- 根因确认：
  - 零百加速与两个诊断页是独立 Android `Activity`，转场由 WindowManager + SurfaceFlinger 硬件合成并暂停底层地图 OpenGL 渲染；
  - 设置页内嵌在 `CruiseScreen` 上方，首帧需在主线程冷组合设置树，同时底层带 `CompositingStrategy.Offscreen` + `DstOut` 蒙版的 `TextureMapView` 每帧持续合成；且 `SecurityCodeRow` 原在 UI 线程同步调用 `PackageManager.getPackageInfo` + SHA-1 计算。

### 34.2 提交清单与改动

- `1e35c78`：统一设置页与子页横滑过渡、重构分组卡片排版、底部「关于」新增可点击 GitHub 开源项目链接。
- `6b5f56d`：按用户“简洁风格”要求移除所有冗余小字副标题与卡片底部注释，统一单行列表节奏。
- `7c3e353`：曾先将 Compose 横滑时长与曲线调至 `450ms` 尝试对齐，但真机复测仍存在掉帧与手感差异。
- `c6b614b`：**最终架构方案**——新增 `SettingsActivity` 与 `DataServicesActivity`（`ui/screen/SettingsActivity.kt`，注册于 `AndroidManifest.xml`，配日夜自适应底色 `Theme.SpeedLimitMeter.Page` 与高刷请求），移除 `CruiseScreen` / `SettingsScreen` 内嵌浮层；在 `SettingsRepository` 缓存 `latest` 消除首帧开关闪烁；在 `AppSigningInfo` 内存缓存 SHA-1 并在 `SecurityCodeRow` 中改用 `Dispatchers.IO` 异步加载。

### 34.3 验证与产物

- JVM：**204 / 0 failures / 2 skipped**；`lintDebug` **0 errors**；`assembleDebug` 成功。
- 产物：`<工作区>/Velora-settings-ui-debug.apk`（SHA-256：`7A03EF8C0858E7ACE082686A0ECEAC7070FE8C27A35868CD1CAC4FB2234B6B9F`，并已上传 Google Drive `1XvW_WRK855R27m3OkSP1TFRsAMdfYlY6`）。
- 状态：代码与构建通过，**待真机确认转场丝滑度与滚动位置保持**。

---

## 35. 百度 SDK 9.0.2 日夜机制排查与全局外观模式 + 导航夜间防眩目（2026-12-04）

### 35.1 百度 SDK 字节码排查结论（`BaiduMapSDK_Map-Navi:9.0.2` + `carnavi:9.0.2`）

之前设置「导航地图夜间模式」仍呈白色底板的真实原因（经 `javap` 反汇编确认）：

1. **底图控制链断开（核心根因）**：旧代码仅调用 `BNMapController.setDayNightMode(STYLE_NAV_NIGHT = 5)`，该接口仅作用于导航图层/天空盒；真正把底图切黑的是底图主题 ID **`21`**（`BMThemeMode.MapThemeModeDark`，白天为 **`1`** `BMThemeMode.MapThemeModeDefault`），由 `BaiduMap.setMapThemeMode(BMThemeMode)` 与 `MapController.switchDayOrDarkTheme(21/1, isDark)` 驱动。因 Velora 使用 `ADD_MAP = false` 自托管 `TextureMapView`，导航 SDK 内部 `com.baidu.baidunavis.maplayer.a.a(boolean)` 访问不到自建 `TextureMapView`，底图始终停在默认 `theme = 1`。
2. **未调用官方导航日夜设置接口**：从未调用 `BaiduNaviManagerFactory.getProfessionalNaviSettingManager().setDayNightMode(mode, 0)`（`DAY_NIGHT_MODE_AUTO = 1`、`DAY_NIGHT_MODE_DAY = 2`、`DAY_NIGHT_MODE_NIGHT = 3`，写入 `BNSettingManager` 供 `BNAutoDayNightHelper` 驱动），也未调用 `BNMapController.setNightMode(boolean)`。
3. **`setMapType` 重置底图主题**：反汇编 `BaseMapInner` 证实 `BaiduMap.setMapType(MAP_TYPE_NORMAL)` 内部会写回 `MapController.setMapTheme(1, Bundle)`；且旧 `restoreTextureMapController` 写死了 `MAP_THEME_NORMAL = 1`。

### 35.2 实际改动（commit `9db33d5`）

- **主题策略与单测**：新增 `ui/theme/ThemePolicy.kt` 与 `ThemePolicyTest.kt`（6 条单测），将设置项由「导航地图日夜」升级为全局 **「外观模式」**（`跟随系统` / `浅色模式` / `深色模式`，自动迁移旧 `map_day_night` 键 `"day"`/`"night"`）：
  - **深色模式**：全天强制软件全局 UI 深色 + 百度底图深色 + 导航强制 `DAY_NIGHT_MODE_NIGHT (3)`。
  - **浅色模式**：全局 UI 保持浅色；进入导航后启用 `DAY_NIGHT_MODE_AUTO (1)` 夜间防眩目——白天浅色，夜晚（优先响应百度 `onDayNightChanged`，初始/兜底按本地 `18:00–06:00` 并按分钟刷新）自动切换导航底图、导航引擎与 `NavHud` 为深色；退出导航立刻还原浅色。
  - **跟随系统**：随系统深浅色切换；系统在夜晚仍为浅色时，进入导航同样触发夜间深色防眩目。
- **地图与导航控制链**：
  - `MapSceneController.applyMapTheme(view, dark)` 同时调用 `BaiduMap.setMapThemeMode(BMThemeMode.MapThemeModeDark / Default)` 与 `MapController.switchDayOrDarkTheme(21/1, dark)`；
  - `MapSceneController.applyNaviDayNight(dark, autoMode)` 调用 `getProfessionalNaviSettingManager().setDayNightMode(...)` + `BNMapController.setNightMode(dark)` + `setDayNightMode(STYLE_NAV_NIGHT/DAY)`；
  - `MapScreen` 在 `setMapType(MAP_TYPE_NORMAL)` 后、首帧回调、`darkMap` 变化及退出导航复位时均重新应用 `applyMapTheme`；
  - `BaiduNavSource` 暴露 `sdkNightMode` 并在 `onDayNightChanged` 中区分自动防眩目（联动同步）与强制深色（锁定重申）。
- **全局深色适配与硬编码修复**：
  - `MainActivity`、`SettingsActivity`、`DataServicesActivity`、**`AccelActivity`**（移除旧版硬编码 `darkTheme = false` 与浅色状态栏）全部接入全局 `appearanceMode`，实时同步窗口背景色与状态栏/导航栏图标对比度；
  - `Theme.kt` 补全 Material3 `surfaceContainerHigh`/`surfaceVariant`/`onSurfaceVariant`/`outline`；
  - `NavSearchScreen.kt` 修正「开始导航」蓝底按钮文字为 `Color.White`。

### 35.3 验证与待真机验证清单

- **自动化**：JVM **210 / 0 failures / 2 skipped**；`lintDebug` **0 errors**；`assembleDebug` 成功。
- **最新测试包**：`<工作区>/Velora-theme-night-nav-debug.apk`（SHA-256：`A1B0B4BBC720D2874C86006D02BD89503D5DA0701A6FFD40BCC9EFF3B9BCEDC2`；`dist/Velora-preview-debug.apk` 未覆盖）。
- **待真机验证清单（以下均属“代码已改，待真机”，尚未签收）**：
  1. **外观模式切换与冷启动恢复**：设置页切换 `深色模式` / `浅色模式` / `跟随系统` 立即生效；杀进程重启后保持上次选择；主页/设置页/数据服务页/零百加速页/搜索页/弹窗无硬编码白底或低对比度文字。
  2. **深色模式白天导航**：白天切 `深色模式` 进入导航，确认百度底图真正呈深色底板（不再白底），退出导航后巡航地图保持深色。
  3. **浅色/浅色系统夜间防眩目**：将手机时间设为 18:00–06:00（或夜间实测），在 `浅色模式` 下软件与巡航地图保持浅色；进入导航自动切深色底图 + 深色 `NavHud` + 浅色状态栏图标；退出导航立即恢复浅色。
  4. **独立 Activity 转场流畅度**：地图 ↔ 设置 ↔ 数据服务 / 零百加速 / 诊断页均与原生转场一致且不掉帧，返回设置页保持滚动位置。
  5. **全量修复回归**：退出导航后底图 POI 与单指拖动恢复、导航中单指拖动不瞬移跳中、无备选气泡、导航闲置 >3 分钟不闪退、HTTP 巡航车道与区间平均圆盘、设置页 GitHub 链接跳转。

---

## 36. 导航路试问题修复与导航语音双来源 / MiMo 多音色扩展（2026-12-04，commit `5c8d497`）

### 36.1 导航 HUD 重叠与起步视角跳变修复（阶段包 `Velora-nav-ui-fix-debug.apk` / `95DF2470...`）

- **左下角车速卡与 ETA 胶囊压边重叠（✅ 已真机验证解决）**：重构 `NavHud.kt` 底部布局为垂直间距约束，确保车速卡与下方 ETA 胶囊不重叠；补充长路名截断与深浅色对比度细节；新增 `NavHudFormatTest`（3 条单测）。
- **起步视角/比例尺跳变收敛**：排查并移除 `MapScreen.kt`、`MapSceneController.kt`、`BaiduNavSource.kt` 中导航启动阶段冗余的延时相机写入、滞后 `setAutoScale` 设置以及主题未变更时的重复刷新，将 `setAutoScale(true, 0)` 与 `setInterruptOverviewAutoZoom(true)` 提前至 `onCreate` 之前配置，减少启动视角顿挫。

### 36.2 实际路试缺陷排查与修复（阶段包 `Velora-nav-roadfix-debug.apk` / `242BA23C...`）

1. **真实左右转误报为“直行”**：
   - 反汇编 `carnavi:9.0.2`（`com.baidu.navisdk.api.commonresource.data.{a,b,c}`）证实，SDK 运行时 `BNaviInfo.turnIconName` 下发的 96 种值全部为裸文件名 `turn_<name>.png`（如 `turn_left.png`、`turn_right.png`、`turn_na_ring.png`），而旧 `parseNavManeuver` 仅剥离 `nsdk_drawable_rg_ic_turn_` 前缀，导致所有转向兜底为 `STRAIGHT`。
   - 修复：`BaiduNavSource.parseNavManeuver` 剥离 `.png`/`.webp`/`_dark` 与 `turn_`/`nsdk_drawable_rg_hud_turn_`/`nsdk_ic_turn_` 等全部前缀，补全全部 96 种图标映射，并记录转向名变化日志。
2. **起步 >500m 播报距离失真（600 多米误报 1000 米）**：
   - `NavVoiceText.kt` 新增 `resolveVoiceDistance`：550–1000m 保留单次去重桶 `1000`（进入区间只播一次），播报距离按最近百米四舍五入（600/700/800/900/1000m）；501–549m 并入 `500` 桶避免 500m 处重复播报；500m 以内维持 `500/300/100/50m` 固定节点不变。
   - `BaiduNavSource` 播报流由 `distinctUntilChanged()` 改为 `distinctUntilChangedBy { it?.key }`，避免 550–1000m 内取整值变化（如 700m → 600m）重复触发或打断播报。
3. **“直行+左转”等组合车道丢方向与推荐态纠偏**：
   - 反汇编 `com.baidu.navisdk.ui.routeguide.model.m` 核实：`2cross_turn_left`（左+直）、`2cross_turn_right`（直+右）与 `3cross*`（左+直+右）在文件名中省略了未高亮方向；且全部 125 条方向型车道中 `_gray`（34/34）均无高亮位，非 `_gray`（71 条普通 + 20 条 `_bright`）均含高亮位。
   - 修复：`LaneDrawableMapper.kt` 显式解码 `2cross`/`3cross` 缩写、兼容 `nsdk_np_ic_lane_`/`ba_ic_lane_` 前缀与 `right_and_back` 掉头，方向型车道按 `!isGray` 判定推荐高亮，特殊车道（HOV/可变/潮汐/公交）仍按 `_bright` 判定。
4. **主转向与车道矢量图标重绘**：
   - `NavHud.kt` 重绘极简风格矢量箭头：丁字路口「左转+右转」改为共享主干 + 左右 90° 圆角直角分叉（替代原 45° 斜向 V 字）；统一优化单向/组合箭头的圆角转折曲线与视觉重心。

### 36.3 导航语音双来源、百度原生 4 档播报与 MiMo-V2.5-TTS 音色扩展（最新包 `Velora-nav-tts-modes-debug.apk` / `0DEEFEF4...`）

- **SDK 字节码调研与官方音色核对**：
  - 证实 `carnavi:9.0.2` 具备完整原生多档播报能力：`IBNOuterSettingParams.VoiceMode`（`NOVICE=1` 详细、`VETERAN=0` 简洁、`JustPlayWarning=3` 仅警示、`QUITE=2` 静音），相关 JNI 符号均存在于 `libapp_BaiduNaviApplib.so`；`BaiduNaviManagerFactory.getTTSManager().initTTS(IBNOuterTTSPlayerCallback)` 无需百度语音 AppID 即可接管下发文本；同时发现 `TTSPlayerControl.commonPlayTTS` 经 4 参路径绕过 SDK 内置多音字正则并可能下发内部音效占位词（`叮`/`嘀嘀嘀`/`嗒嗒嗒`/`当当`/`嘀咕`/`吁吁吁`），需 App 侧显式清洗。
  - 核对小米官方文档（`speech-synthesis-v2.5`），确认 `mimo-v2.5-tts` 可用中文/默认预设音色：`mimo_default`（默认，国内集群默认对应冰糖）、`冰糖`、`茉莉`、`苏打`、`白桦`。
- **代码实现**：
  - `data/tts/VoiceConfig.kt`：配置常量、归一化、`effectiveBaiduSdkVoiceMode`（关闭语音或精简模式下自动将 SDK 设为 `QUITE=2`）与 `BaiduTtsTextSanitizer`（剥离小写多音字注音而保留 `(G50)` 等大写道路编号，分离内部音效占位词）。
  - `data/tts/NativeTtsDispatcher.kt`：有界顺序队列（上限 2、溢出丢最旧）、`preempt` 抢占打断、8s 过期丢弃、4s 去重、800ms 提示音防抖（复用 `BeepPlayer`）及 `isPlaying` / `onPlayStateChanged` 回传。
  - `data/tts/NavSpeaker.kt` & `data/tts/TtsPlayer.kt`：新增 `voiceProvider: () -> String` 动态传递 `audio.voice`，新增线程安全的 `speakAndWait()` 等待 `MediaPlayer` 播放完毕/异常/被打断。
  - `data/nav/BaiduNavSource.kt`：注册 `IBNOuterTTSPlayerCallback`（实现 `getTTSState()` 并回传 `TTSPlayerControl.setTTSPlayStatus`），与 `NavVoiceText` 精简播报彻底隔离互不打断。
  - `data/settings/SettingsRepository.kt`、`ui/CruiseViewModel.kt`、`ui/screen/SettingsActivity.kt`、`ui/screen/SettingsScreen.kt`、`ui/screen/CruiseScreen.kt`：持久化并在「导航语音播报」开启后平滑展开「播报内容」「播报档位（仅百度原生）」「播报音色」。

### 36.4 验证与产物

- **自动化**：JVM **222 / 220 passed / 0 failures / 2 live skipped**（新增 `NavHudFormatTest` 3、`VoiceConfigTest` 4、`NativeTtsDispatcherTest` 3，扩充 `NavMappersTest`、`NavVoiceTextTest`）；`lintDebug` 0 新增错误/警告；`assembleDebug` 通过。
- **最新测试包**：`<工作区>/Velora-nav-tts-modes-debug.apk`（SHA-256：`0DEEFEF428C355DFEA613020D2A57AD69DA5BF6FD87AC2BC44075C28DC0FAA2B`；`dist/Velora-preview-debug.apk` 未覆盖）。
- **状态**：左下角 HUD 重叠已真机验证解决；路试转向/车道/距离播报修复与百度原生 4 档 / MiMo 5 音色为**代码 + 单测 + 构建通过，待真机实测**。

---

## 37. 导航目的地搜索全面重构与路线预览终点圆点标记（2026-12-05，commit `e2106a9`，✅ 已真机验收）

### 37.1 `BaiduMapSDK_Search:9.0.0` 独立字节码调研结论

- 反汇编 `com.baidu.platform.core.poi.g`、`com.baidu.platform.core.poi.f`、`com.baidu.platform.core.sug.b/c` 与 `com.baidu.platform.core.poi.v3.b` 查明：
  1. `PoiNearbySearchOption.sortType` 在 9.0.0 请求组装代码中**从未被读取**；
  2. `SuggestionSearchOption` 完整支持 `.city(当前城市)` + `.location(center)` + `.citylimit(false)`，后端按意图/热度/距离综合排序并返回 `address`、`tag`、`poiChildrenInfoList`（其中 Sug 子点不解析 `location`）；旧实现传 `.city("全国")` 且不传 `location`，并丢弃了上述字段与百度原始顺位；
  3. `PoiCitySearchOption` / `PoiNearbySearchOption` 开启 `scope(2)` + `setExtendChildPoi(true)` 可返回 `naviLocation` 与带精确坐标的子 POI；`poi.v3` 在 9.0.0 中接口桩为空且走独立 token，不采用；
  4. 旧版 `SearchRanking` 把所有 `contains(query)` 压平到同一层并纯按直线距离重排，导致搜「昆山南」时外围更近的「昆山南站某某停车场」稳压「昆山南站」本体。

### 37.2 实际改动（commit `e2106a9`）

- **双链路检索与双模式排序**（`NavSearchScreen.kt`、`SearchRanking.kt`）：
  - 打字 260ms 防抖走带 `city + location + citylimit(false)` 的 `SuggestionSearch`（泛品类词并行 5km `PoiNearbySearch(scope=2)`，空结果降级 `PoiCitySearch`）；点击键盘「搜索」走 `PoiCitySearch(scope=2, setCenter, extendChildPoi=true)` 并融合联想结果。
  - `SearchRanking` 区分特定地名/缩写与泛品类查询（`isCategoryQuery`）：特定地名尊重百度综合顺位、紧密前缀优先，并在用户未请求停车/出入口/门时降权附属子设施（`isAuxiliarySubPlace`，不误伤「中山门/天安门」）；泛品类词保持层内距离优先；合并去重自动融合互补元数据与子 POI 精确坐标。
- **子 POI 芯片、`naviLocation` 与交互打磨**（`SearchHistoryStore.kt`、`NavSearchScreen.kt`、`BaiduNavSource.kt`）：
  - 新增 `SearchChildPlace`（可空坐标，兼容 Sug 无坐标子点）；列表与路线预览页顶部展示最多 4 个 `Slm` 风格可点击子 POI 芯片，支持无坐标子点点击后按需调 `searchPoiDetail(uid)` 解析 `naviLocation`/`location`（1.8s 超时回退父坐标 + `child.uid`）。
  - `BaiduNavSource.plan` 优先使用 `place.navLat/navLng` 并传入真实 `place.name` 替代写死的 `"终点"`。
  - 落地进入自动聚焦、预览顶栏「修改」摘要条、返回键优先回结果列表（不乱弹键盘）、静默 `cityRef` 缓存防二次闪刷、历史记录实时重算距离与单条 `×` 删除。
- **路线预览终点收尾标记**（`MapScreen.kt`）：
  - 新增与起点蓝点 `locationDot` 同尺寸（`36dp`）同结构呼应的红色 `destinationDot`（柔和外晕 + 白环 + 红芯 + 白中心点），`zIndex(11)` 锚定 `routePts.last()`，随子 POI / 方案重算同步更新，进导航或清空路线时自动移除。

### 37.3 验证与真机验收

- **自动化**：JVM **240 / 238 passed / 0 failures / 2 live skipped**（`SearchPlaceTest` 7、`SearchRankingTest` 11）；`assembleDebug` + `compileDebugAndroidTestKotlin` 通过。
- **产物**：`dist/Velora-preview-debug.apk`（SHA-256：`C50ECB2F14245278FB500D4F2C92441F75B69040C4AD09EA72587630F93124D8`）。
- **真机验收（2026-12-05）**：用户实机测试确认搜索排序（「昆山南」→「昆山南站」居首）、路线预览页顶部子 POI 芯片切换（南/北进站口、停车场等）、交互流程与蓝色路线末端红色终点收尾圆点均**通过验收**。

---

## 38. 零百历史记录、导航 HUD 精修/一键回正/路况开关、总览与拖图修复、导航视角高度设置（2026-12-05，commit `b81fd2b`，✅ 已真机复测通过）

### 38.1 背景与 SDK/日志根因定位

1. **产品扩展（第一轮）**：新增零百历史记录回顾（支持点击展开 0–60 与分段明细、单删/清空）、导航中条件显隐「一键回正」按钮、导航 HUD 顶部一体化重构与退出防误触二次确认、普通展开地图页持久化实时路况轻量开关（明确不做卫星图）。
2. **静态导航复测问题排查与字节码核查（第二轮）**：
   - **取消总览高度漂移**：`nav-trace.log` 证实同一位置先后滑回 `20.5` / `17.70` / `16.0` / `15.77` / `18.225`；根因是 `MapScreen` 进入总览时无条件把临时缩放值覆盖进 `savedNativeDrivingStatus`、6 秒自动回正未复位缩放，且反编译 `RGStateCar3D.onActionMapStatus()` 证实 SDK 退出总览刻意写入 `fLevel = -1.0f` 沿用当前缩放。
   - **取消总览后概率无法单指拖图**：日志两次精确捕获竞态（`08:57:30` / `08:57:45`）——`BaiduNavSource.finishExitFullViewHandover()` 埋了不可取消的 250ms 延迟闭包盲调 `setBrowseStatus(false)`，用户若在 250ms 窗口内拖图，C++ 在几十毫秒后被从背后重新锁死，而 `MapScreen.navBrowseUnlocked` 仍为 `true`，导致后续拖动不再下发解锁直至 6 秒超时或重切总览。
   - **百度车道级导航与相机高度能力核查**：反编译 `carnavi:9.0.2` 证实 `IBNProfessionalNaviSetting.enableHdNavi(boolean)` 校验 `BNaviAuthManager.hasHdNaviPermission()`（`ak_permission & 262144`，而当前普通 AK 鉴权回包 `ak_permission = 0`，无法调用商务高精车道导航）；但标准矢量底图在 `zoom >= 19.5~20.5` 免费渲染沥青路面与地面车道线，且官方 `setFixedLevelEnable(boolean)` / `setFixedLevel(float)`（直通 `JNISDKMap.setFixedLevel`）与 `setAutoScale(boolean, 0)` 均免费可用。

### 38.2 实际改动（commit `b81fd2b`）

- **零百历史记录**（`AccelViewModel.kt`、`AccelScreen.kt`、`SlmDialog.kt`）：接入本地 `velora_accel.db` 列表查询/删除/清空，提供简洁历史记录面板（最佳成绩摘要、时间与质量标签、点击单条平滑展开 0–60 与 10 km/h 分段明细、单条删除与一键清空确认），新增 `AccelHistoryFormatterTest`（4 条）。
- **普通展开地图实时路况开关**（`SettingsRepository.kt`、`CruiseViewModel.kt`、`MapScreen.kt`、`CruiseScreen.kt`）：持久化 `map_traffic`（默认关闭），在展开浏览地图右下角归中按钮上方新增 `48dp` 圆形轻量路况开关（首页小地图与路线预览始终关闭）。
- **导航 HUD 精修与条件「一键回正」**（`NavHud.kt`、`LaneGuide.kt`）：
  - 顶部转向卡与高对比度嵌入式车道托盘合二为一并上移收紧（`top = 6dp`、图标 `52dp`、距离 `38sp`、路名 `16sp`、车道格 `44 × 46dp`，释放约 `45dp` 中间路网视野）；
  - 放大车速卡与限速牌；底部「退出」改为淡红警示样式 + `SlmDialog` 二次确认；
  - 新增 `shouldShowNavRecenter` 显隐规则（`navDetached && !fullView`），在拖图/缩放脱离跟随时浮现右下角「回正」胶囊，补 `NavHudFormatTest`（+1 条）。
- **总览高度防漂移、拖图竞态修复与「导航视角高度」4 档设置**（`NavCameraConfig.kt`、`MapSceneController.kt`、`BaiduNavSource.kt`、`MapScreen.kt`、`SettingsScreen.kt`、`SettingsActivity.kt`）：
  - `BaiduNavSource` 将 250ms 延迟闭包改为可取消句柄 `pendingPostExitPin`，用户触屏/拖图（`onUserNavGestureStarted()`）立即取消，且执行前校验 `shouldApplyPostExitPin`（要求 C++ `isNavBrowseStatus() == false`），绝不覆盖活跃拖图态；
  - `MapScreen` 通过 `ensureNavBrowseUnlocked` 同步核对 C++ 真实 `isNavBrowseStatus()` 消除状态撕裂；通过 `shouldCaptureDrivingPose` 禁止脱离态覆盖行车快照；统一手动「回正」与 6 秒自动回正共享平滑 3D 滑行至 `resolveReturnZoom`；
  - 设置页「显示」区新增持久化「导航视角高度」分段选项（**自动** / **高视角 `16.8`** / **标准 `18.2`** / **近景 `20.0`**），`MapSceneController.applyNaviCameraHeight` 对接 `setAutoScale` + `setFixedLevel` 并附 `setLevel` 回读兜底；新增 `NavCameraConfigTest`（6 条）。

### 38.3 验证与真机复测

- **自动化**：JVM **251 / 249 passed / 0 failures / 2 live skipped**；`assembleDebug` + `compileDebugAndroidTestKotlin` 通过。
- **产物**：`dist/Velora-preview-debug.apk`（SHA-256：`AF080B74B54E3968CFF3BE8776E0E3EBCFE93264D796D4BA29512AD75F548FD0`）。
- **真机复测（2026-12-05）**：用户实机复测确认零百历史记录、一键回正、实时路况开关、导航 HUD 精修、总览相机高度稳定与快速拖图流畅度、以及导航视角高度 4 档设置全部**通过验收**。

---

## 39. 导航态提醒对齐主页、HTTP 巡航修复与过点淘汰、主页仪表与胶囊排版精修、Debug 双演示页（2026-12-06，commit `a19f41f`）

### 39.1 专项调研与问题定位结论

1. **百度导航 SDK 9.0.2 电子眼与限速字节码调研**：
   - `IBNaviListener.onCameraInfoChanged` 强校验 `BNaviAuthManager.hasCarCameraInfoPermission()`（`mAp & 4`），当前普通 AK 鉴权 `ap = 0`，回调恒返回 `null`；
   - `IBNaviListener.onSpeedUpdate(speed, speedLimit)` 无权限门控，可稳定提供真实当前道路限速；SDK 无区间测速回调；
   - `BNCameraInfo` 码表实证 `53` 为禁行限行（非测速）；
   - `CruiseService` 在导航态仍持续喂入 `MergedBaiduProvider`（超视距过期时自动由 HTTP 小客车巡航保底），仅 `CruiseViewModel` 以 `!navActive` 隐藏了主页巡航胶囊；`BeepPlayer` 走 `ToneGenerator(STREAM_NOTIFICATION)` 不抢占 AudioFocus，可与百度原生 TTS 共存。
2. **主页巡航演示暴露的两项正式 UI 缺陷**：
   - `CruiseContent` 含 `Modifier.animateContentSize()`（隐式 `clipToBounds()`），将向左外探 `-6dp` 的 `LimitSign` 左边缘垂直切平；
   - 旧竖屏 `CruiseContent` 将主速度计与底部胶囊放入同一竖向 `Column`，多胶囊并发时会把主速度计整体上推侵占右上角微缩地图；旧 200 km/h 满表 + 固定正左限速牌导致 84/80 超速时红弧尚未越过限速牌；`LaneGuide` 的 `UTURN_COMBO` 采用 `0.54×` 细线双竖干，与其余单主干粗线图标风格割裂。

### 39.2 实际改动（commit `a19f41f`）

- **导航态电子眼、区间测速与超速提醒对齐主页**（`CruiseViewModel.kt`、`NavAlertResolver.kt`、`CruiseScreen.kt`、`NavHud.kt`）：
  - `CruiseViewModel` 新增 `CruiseUiState.navEnforcement: CruiseEnforcementSnapshot`，位置质量 `GOOD` 时向导航态透出 `MergedBaiduProvider` 800m 测速电子眼与区间数据，并新增带 3 秒冷却的 `onNavSevereAlert(active)` 上升沿提示音入口；
  - 新增纯 JVM `NavAlertResolver`（8 条单测），严格执行 `DECISIONS_AND_BOUNDARIES.md §2.7`（`displayRoadLimit` 仅取道路限速，与摄像头限速、区间限速互不填充），统一接入 `OverspeedDetector.classify` 与 `IntervalEngine.averageState`，共用设置页超速阈值与提示音开关；
  - `NavHud` 移除独立 `CameraCapsule`，在 `UnifiedNavGuideCard` 车道托盘下方新增 `60dp` 红底平滑收展第 3 行提醒条 `NavEmbeddedAlertRow`（覆盖单点测速 / 进入区间测速 / 区间测速 / 剩余 ≤500m 切换「区间测速结束」）；左下角重构为 `80dp × ≥72dp` 纯竖向等宽三卡（**当前道路限速 → 区间均速 → 实时车速**）；`SEVERE` 态触发呼吸闪烁（复用 draw-phase `rememberSeverePulseAlpha`）+ `1.035f -> 1f` 轻弹 + 100% 触摸穿透全屏四边红光 `NavSevereEdgeGlow` + `BeepPlayer` 提示音。
- **同链路 HTTP 巡航修复与保守过点淘汰**（`Enums.kt`、`BaiduCruiseProvider.kt`、`PassedCameraTracker.kt`）：
  - `CameraType.SPEED` 移除码值 `53`（补 `BaiduMappersTest`）；
  - `BaiduCruiseProvider` 加 `policyLock` 并在 `clearState()` 与数据世代重置分支补回 `requestPolicy.resetSession()`（保留 `quotaBlockedUntil`），消除隧道/丢星 >5s 恢复空等 30s 刷新窗口；
  - 新增 `PassedCameraTracker`（6 条单测，不淘汰区间 5/9、静止 `<1.5 m/s` 不淘汰、Path A 近距回退 + Path B 后半球连续远离 + 刷新窗口粘性淘汰，补 `BaiduCruiseProviderLifecycleTest` +2 条）。
- **主页巡航仪表与胶囊排版精修**（`SpeedGauge.kt`、`CruiseScreen.kt`、`LaneGuide.kt`、`CameraCapsule.kt`、`TrafficLightCapsule.kt`）：
  - `SpeedGauge` 统一 `SPEED_GAUGE_MAX_KMH = 160f` 与 `speedGaugeAngleDeg` 单一真源（`80 km/h = 180°` 正左）；`GaugeWithSign` 四周预留对称安全余量并按道路限速平滑沿弧动态定位（40 左下 / 80 正左 / 120 左上），彻底消除红环裁切；
  - 竖屏 `CruiseContent` 改为两区独立锚定：主速度计绝对固定不侵占右上角小地图，下方区域改为 `Alignment.BottomCenter` 贴底向上排布，经 `resolveCruiseLowerMetrics` 按空间充裕度三档自适应缩放（`SPACIOUS` / `BALANCED` / `COMPACT` 带明确可读性下限；极端并发下「区间平均圆盘」与「多方向红绿灯」水平并排），新增 `CruiseLayoutMetricsTest`（2 条）；
  - `LaneGuide` 新增 `drawUturnComboPath` 统一「掉头+左转/直行/右转」为单垂直主干分叉 + 全等粗 `w * 0.105f` 线宽。
- **Debug 专属双演示沙盒**（`app/src/debug/` + `app/src/testDebug/`，release 零侵入）：
  - 在设置页隐藏「开发者选项」下新增「导航提醒效果演示」（`NavAlertDemoActivity` + `NavAlertDemoScenario`，8 段 54s，支持拖图验证红光触摸穿透与回正）与「主页巡航胶囊效果演示」（`CruiseDemoActivity` + `CruiseDemoScenario`，10 段含现实极限与极端并发压测、羽化小地图与一键隐藏浮层），补 `NavAlertDemoScenarioTest`（2 条）与 `CruiseDemoScenarioTest`（2 条）。

### 39.3 验证状态（严格区分证据等级）

- **自动化**：JVM **274 / 272 passed / 0 failures / 2 live skipped**（52 suites）；`assembleDebug` 通过。
- **最新调试 APK**：`app/build/outputs/apk/debug/app-debug.apk`（SHA-256：`39AAC2671AC469C51CA011714C12A8EA43E00945584A860DCCB5ED6FF63B7507`，已上传 Google Drive；`dist/Velora-preview-debug.apk` 保持 `b81fd2b` 未覆盖）。
- **真机演示复测（2026-12-06，✅ 已通过）**：通过 Debug 双演示页在真机上逐段验收并认可全部 UI 排版、动效、交互与提示音（含导航顶部内嵌提醒栏、左下角竖向三卡、全屏四边红光穿透、设置页阈值与提示音联动、主页 160 满表动态限速牌无裁切、主速度计固定不侵占地图、左转+掉头单主干等粗图标、底部贴底三档自适应与极端并发并排）。
- **真实道路路测（🟡 代码与单测通过、待真实道路路测验证）**：实车经过单点测速与区间测速路段的 HTTP 巡航电子眼下发、码值 `53` 过滤、隧道/丢星 >5s 恢复即时重查、以及 `PassedCameraTracker` 已驶过本地淘汰效果尚未实车路测，保留为待验证项。

---

## 40. B18 历史审计高危项精准加固（2026-12-06，commit `6ccbf0c`）

### 40.1 实际改动（commit `6ccbf0c`）

1. **SecretStore 瞬时异常保盘与恢复合并（H4）**（`SecretStore.kt`）：
   - 新增 `SecretRecoveryPolicy.isPermanentCorruption` 区分永久加密/keyset 损坏（`AEADBadTagException`/`BadPaddingException`/`InvalidKeyException`/`UnrecoverableKeyException`/`KeyPermanentlyInvalidatedException` 及明确解密/keyset 失效消息，含 `cause` 环保护）与瞬时 Keystore/IPC 异常；瞬时故障只记错并保留磁盘，不再误删用户已保存密钥；
   - 消除启动期重复初始化，并引入 `hydratedFromDisk` + `SecretRecoveryPolicy.mergeDiskIntoInMemory`，确保瞬时失败恢复后首次单字段 `update()` 先从磁盘回填未改动密钥，绝不用空串覆写；`SecretConfig.toString()` 对 4 项凭据统一脱敏。
2. **BaiduNavSource 算路回调异常护栏与 `_state` 原子更新**（`BaiduNavSource.kt`）：
   - 全文件 `plan`/`selectRoute`/`captureRoute`/`startGuide` 全部 read-modify-write 统一为 `_state.update { ... }`；
   - 新增 `runGuardedRouteCallback` 统一守护算路 `handleMessage`（配合 `resultDelivered` 防重复投递 `onResult(false)`）、`scheduleCapture` 延迟重试与 `SelectRouteListener.onSelectComplete`；`captureRoute()` 补充嵌套集合 `filterNotNull()` 空安全保护。
3. **TtsPlayer 离主线程 `prepare()` 与孤儿 WAV 清理（M10/M11）**（`TtsPlayer.kt`）：
   - 新增 `prepareMediaPlayerOffMain` 将 `MediaPlayer()` 创建、唤醒锁设置、`setDataSource` 与同步 `prepare()` 全部移出主线程至 `Dispatchers.IO`；
   - 临时文件改为 `velora-tts-$gen-$seq.wav` 独立序号命名，新增 `TtsCacheCleaner.pruneOrphans` 于首次 IO 阶段清理历史进程遗留孤儿 WAV；`activeFile` 随切播/播完/错误/`stop()` 同步清理；IO→Main 切回与并发 `stop()` 增加 `handedOff` + 锁内世代二次校验，消除协程取消或竞态导致的 `MediaPlayer`/WakeLock/WAV 泄漏。
4. **BaiduHorizonProvider 红绿灯 1Hz 轮询去冻结（H2）**（`BaiduHorizonProvider.kt`）：
   - 新增纯函数 `hasNearbyTrafficLight`，同 path 按实时 `light.offset - position.offset`、跨 path 按实时 GPS BD09 Haversine 距离判定 200m 阈值，并叠加 `LAMP_LIGHT_FRESH_MAX_MS`（20s）、`WS_LIGHT_FRESH_MAX_MS`（30s）、`HORIZON_POS_FRESH_MAX_MS`（5s）新鲜度窗口；在 `onTrafficLightsLocked`/`ensureVersionLocked`/`resetSnapshotLocked`/`pollLamp` 同步维护时间戳，彻底避免 WebSocket 静态 `distanceToPos` 冻结导致驶离路口后持续 1Hz 耗配额。
5. **CruiseUiState 明文密钥脱敏（H5）**（`CruiseViewModel.kt`）：
   - 移除 `CruiseUiState` 中未使用的 `directAk`/`serverSk`/`mimoKey`，仅保留静态图/检索必需的 `mapAk` 并在 `toString()` 中经 `SecretRedaction.mask` 脱敏。
6. **零百加速定位引用计数/停止与 FUSED 判定对齐**（`LocationRepository.kt`、`CruiseService.kt`、`AccelActivity.kt`、`AccelViewModel.kt`）：
   - `LocationRepository` 引入 `LocationOwnerGate`（`acquire`/`release`，`OWNER_SERVICE`/`OWNER_ACCEL`），`CruiseService` 与 `AccelActivity` 独立申请与释放，既保证进出零百不误停后台巡航，又避免独立打开零百后退出造成后台定位泄漏；
   - `AccelViewModel.isUsableAccelSample` 对齐 `LocationQuality.canShowSpeed`：接受携带平台 GNSS 卫星数 ≥4 的 FUSED 样本（解决 Android 12+ 粘性 FUSED 下长期卡“等待 GPS”），同时对显式上报卫星数 <4 的样本（含 `speedFromGnss = true`）与室内无卫星 FUSED/NETWORK/mock 样本一律拒绝。

### 40.2 验证状态

- **自动化**：JVM **304 / 302 passed / 0 failures / 2 live skipped**（59 suites，+7 suites / +30 例：`SecretRecoveryPolicyTest` 6、`RouteCallbackGuardTest` 4、`TtsCacheCleanerTest` 4、`NearbyTrafficLightPollTest` 5、`CruiseUiStateRedactionTest` 2、`LocationOwnerGateTest` 4、`AccelSampleGateTest` 5）；`assembleDebug` 通过。
- **最新调试 APK**：`app/build/outputs/apk/debug/app-debug.apk`（SHA-256：`80F8EB4159FF315B877034AFFF4AC4AAC66F11020742C38EBF12374461D15C3A`；`dist/Velora-preview-debug.apk` 保持 `b81fd2b` 未覆盖）。
- **室内冒烟复测（2026-12-06，✅ 已通过）**：密钥显示正常、导航启停与语音播报正常、零百加速页进出正常；室外 FUSED 零百实测与红绿灯 1Hz 路况退避留待实车路测顺路观察。

---

## 41. B19 冷启动首次展开小地图轻微掉帧优化（2026-12-06，commit `00f59f7`）

### 41.1 根因定位

1. **首要主因（字节码证实）**：原 `MapChromeHost` 在 `LaunchedEffect(live)` 于首次展开第 0 帧调用 `navSource.attach(activity)` → `ensureInit(activity)`；`carnavi:9.0.2` 的 `BaiduNaviManager.init(...)` 在主线程同步创建目录并初始化 `navisdk.framework`/`navcore.model`，随后加载 19 MB `libapp_BaiduNaviApplib.so` 并操作共享 `BNMapController`，且 `initSuccess()` 在 580ms 展开弹簧中段回投主线程执行多处 JNI 与写日志。该路径仅首次执行，二次及之后因 `initStarted == true` 短路，精确吻合“首次展开体感 ~60fps 伴轻微掉帧、二次起流畅”。
2. **冷组合与根部重组放大**：`MapChrome` 在首次展开第 0 帧冷组合 6 张阴影浮卡并解码 `ic_settings` 矢量资源；`CruiseScreen` 根部订阅全量 `CruiseUiState` 并在每次重组时执行无守卫状态栏 `SideEffect`；`MapScreen` 在展开首帧与冷启动期存在 `setTrafficEnabled(false)`、`marker.position` 与 `applyMapTheme`/抓图重复 JNI 调用。

### 41.2 实际改动（commit `00f59f7`）

- **`BaiduNavSource.kt`**：新增零 I/O 的 `bindHost(activity)`，在 `CruiseScreen` 启动时先绑定宿主与生命周期，`attach()` 复用 `bindHost()` + `ensureInit()`。
- **`CruiseScreen.kt`**：
  - 新增 `shouldTriggerNaviInit(mapExpanded, mapSettled, showSearch, navActive)`，将百度导航 SDK 初始化延迟至 580ms 展开弹簧落稳（`mapSettled == true`）后静默执行，抢点搜索/导航则即时触发；
  - 新增 `isMapChromeVisible` / `shouldMountMapChrome`，冷启动空闲 750ms 后以 `layout(0, 0) {}` + `clearAndSetSemantics {}` + `emptyFlow()`（`trafficLight = null`）预热 `MapChrome`（冷启动秒点时立刻挂载不等待；隐藏态零触摸拦截、零绘制与零后台开销），展开切换为纯 GPU `graphicsLayer { alpha }` 淡入，并按 `(viewModel, visible)` 同步刷新 `frozenStatus`；
  - 根部收窄为 6 字段 `CruiseShellSettings`（`distinctUntilChanged()`），稳定传给 `MapTransitionLayer` 的回调；状态栏深浅色改为 `LaunchedEffect(statusBarDark)`；仅在 `navActive` / `showSearch` 子分支局部收集全量 `CruiseUiState`。
- **`MapScreen.kt`**：新增 `lastTrafficApplied`、`lastMarkerTarget` 变更守卫；在 `factory` 与 `onFirstFrameDrawListener` 同步记录 `lastAppliedDarkMap`，消除冷启动期冗余主题重设与额外 `snapshot` 抓图。

### 41.3 验证状态

- **自动化**：JVM **308 / 306 passed / 0 failures / 2 live skipped**（60 suites，新增 `MapExpandPolicyTest` 4 例）；`assembleDebug` 通过。
- **最新调试 APK**：`app/build/outputs/apk/debug/app-debug.apk`（SHA-256：`359BFE4157D898711FFF6C0DC780D019E46121A2146A59B3C7143F94B0A8DB85`；`dist/Velora-preview-debug.apk` 保持 `b81fd2b` 未覆盖）。
- **真机实测（2026-12-06，✅ 已通过）**：冷启动首次点击右上角微缩地图展开动画流畅无卡顿。

---

## 42. v3.0.0（versionCode 38）发版准备与公开 Release 包（2026-12-06）

### 42.1 版本与源码核验

- `app/build.gradle`：`versionName "3.0.0"`、`versionCode 38`（跳过 `2.10.0`）。
- 源码零密钥扫描：扫描全部 335 个 Git 跟踪文件，真实 `baidu.map.ak`/`horizon.ak`/`mimo.api.key` 命中 **0**，个人路径/邮箱命中 **0**。
- Release 隔离确认：`app/src/debug/` 下的 `HorizonDiagActivity`、`NavDiagActivity`、`NavAlertDemoActivity`、`CruiseDemoActivity`、`ProbeActivity` 均未进入 `AndroidManifest.xml` 与 DEX（`diag_class=0`、`probe_class=0`）。

### 42.2 公开发行 Release APK

- 路径：`<工作区>/Velora-v3.0.0-public.apk`（不纳入 Git 提交）
- 版本：`3.0.0 / versionCode 38`（`BUILD_TYPE = release`，`debuggable = false`，`usesCleartextTraffic = false`，`pageSizeCompat = enabled`）
- 大小：`124,083,369` bytes（118.34 MiB）
- SHA-256：`3A8CBCBAFFC632595B0F7B9421EFE176C519FC203576748054586422CC5F7070`
- 签名：`zipalign -P 16` 对齐后经既有 Android Debug 证书签名（SHA-1 `bb2723230a06555df9512fd4f2fe0726cc9fd15e`、SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`），与百度控制台绑定完全一致，`apksigner verify` 通过。
- 凭据口径与二进制扫描：构建期临时清空 `horizon.ak`/`horizon.sk` 并保留 `baidu.map.ak` + `mimo.api.key`，构建后按原始字节恢复 `local.properties` 并校验 SHA-256 完全一致；APK 二进制与 `BuildConfig` 扫描确认 `BAIDU_MAP_AK`（len=32）与 `MIMO_API_KEY`（len=51）存在、`HORIZON_AK` 与 `HORIZON_SK` 均为 `""` 且全包命中数为 **0**。
- `dist/Velora-preview-debug.apk` 未改动；暂未打 `v3.0.0` tag / 未推送 GitHub。
- **正式上线前重打注记（2026-12-06 晚）**：正式创建 GitHub Release `v3.0.0`（tag → `069c57f`）前，按作者决定将公开发行包重打为全内置版（`BAIDU_MAP_AK` + 服务端 `HORIZON_AK` + `MIMO_API_KEY`，仍 `debuggable=false`、16 KB 对齐、无 `HORIZON_SK` 与 Debug 页，体积同为 `124,083,369` bytes），最终上传至 GitHub Release 的 SHA-256 为 `256EFBA87F567FF532C6F2026E151441BDBEA5987EA24D81B4B94BBA443A4BB5`（Git 源码仍保持零密钥）。
