# HANDOFF.md — Velora 开发交接基线（v3.0.0 / versionCode 38）

> 版本号：`app/build.gradle` 已升级为 **3.0.0 / versionCode 38**（即将打发行 tag `v3.0.0`，基于历史 tag `v2.9.5` / `d589dcd` 累计完成 B9–B19 共 11 批演进；`2.10.0` 按既定规则跳过）。
> 产物：公开 Release 发行包 `D:/1/Velora-v3.0.0-public.apk`（`124,083,369` bytes / 118.34 MiB，SHA-256：`3A8CBCBAFFC632595B0F7B9421EFE176C519FC203576748054586422CC5F7070`，`debuggable=false`，仅预填 `baidu.map.ak` + `mimo.api.key`，不含 `HORIZON_AK`/`HORIZON_SK` 与任何 Debug 诊断/演示页）；本机最新调试包 `app/build/outputs/apk/debug/app-debug.apk`（含 `local.properties` 凭据，**不外发**）；`dist/Velora-preview-debug.apk` 保持 `b81fd2b` 未覆盖；历史公开发行包 `D:/1/Velora-v2.9.5-public.apk` 留存。
> 自动化：JVM **308 / 306 passed / 0 failures / 2 live skipped**（60 suites，含 `testDebug`）；`assembleRelease`（含 `lintVitalRelease`）通过；instrumentation 4/4（SM-S9210 历史记录）。
> `dist/` 按 `.gitignore` 不纳入 Git；`archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 保持只读不改；v2.9.2–v2.9.5 历史文档已冷归档至 `project-docs/archive/`。

---

## 0. UI 重构阶段 0–4 已完成（2026-12-04，最新）

完整计划、逐项核验与每阶段交接日志见 **`project-docs/UI_REFACTOR_PLAN.md`**（52 KB，权威来源）。

| 阶段 | 内容 | 状态 |
|---|---|---|
| 阶段 0 | 安全红线与数据正确性止血（伪造限速牌、限速 0、摄像头类型误标、路线整数除法、`blur` API 31 门控、搜索页 insets、调试文案、`pendingStart` 提升） | ✅ |
| 阶段 1 | Compose BOM `2024.06.00` → `2025.12.00`（Compose 1.10 / M3 1.4）；Inter 字体 6 字重；`SlmTypography` 8 档；`SlmMotion` 弹簧真源；`slmPressable`；`SlmRadius`/`SlmSpace`/`slmFloatingCard`；`SlmTopBar` | ✅ |
| 阶段 2 | 双表盘物理弹簧 + 0 重组预警；地图可打断弹簧 + Flow 替换轮询；120fps 渲染管线；`safeDrawing` 内边距；胶囊平滑让位 | ✅ |
| 阶段 3 | 导航状态机无缝过渡（保留 320ms 百度双地图安全窗口）；搜索/路线/车道合并；`MapChrome` 顶栏统一；红绿灯色觉友好；总览↔跟随双向镜像滑行 | ✅ |
| 阶段 4 | 设置页/加速页/限速牌 Material 割裂收口；`configChanges` 补 `fontScale\|locale`；权限引导；服务建议动作；无障碍语义；动态文本溢出保护 | ✅ |
| 阶段 4 收尾 | 设置页进入延迟消除；诊断入口隐藏化；`NavTrace` 文件写入门控 | ✅ |

**阶段 4 关键新增符号**：`ui/component/SlmSwitch.kt`、`SlmSegmented.kt`、`SlmDialog.kt`、`SlmToast.kt`；`ui/theme/Motion.kt` 的 `SlmReducedMotionCache`；`feature/accel/AccelStatusKind`；`ui/theme/Color.kt` 的 `signInk`；`app/src/test/.../ui/screen/ServiceStatusTextTest.kt`（+10 例）。

**阶段 4 真机复测修复（两轮）**：
1. 自绘页面转场（`res/anim/slm_page_*.xml`）**已整体删除** —— enter/exit 两侧都带 `<alpha>` 导致两页同时半透明、退出叠影；恢复平台默认转场。**教训见 `DECISIONS_AND_BOUNDARIES.md` §12.4**。
2. 语音配置展开/收起**改为 `expandVertically`/`shrinkVertically` + fade 同步**（原内层 `animateContentSize` 与纯 fade 的 `AnimatedVisibility` 打架，展开先跳高度留白、收起先淡出留空档）。这是对阶段 2 `S2-7`「去掉子项 `expandVertically`」决策的**局部偏离**，理由与范围见 `UI_REFACTOR_PLAN.md` 阶段 4 收尾条目。

---

## 1. 一句话现状

在 `v2.9.5`（`d589dcd`）基础上，本阶段依次完成了 **全量四模块 Bug 审计修复（6 批）**、**设置页简洁重构与独立原生 Activity 化**、**全局外观模式与百度导航夜间防眩目联动**、**导航路试问题集中修复与导航语音双来源 / 百度原生 4 档 / MiMo-V2.5-TTS 5 音色扩展**、**UI/UX 阶段 0–4 与动效性能系统性重构**（`a4f4f9f`）、**导航目的地搜索全面重构与路线预览终点圆点标记**（`e2106a9`）、**零百历史记录 / 一键回正 / 实时路况开关 / 导航 HUD 精修 / 总览相机与拖图修复 / 导航视角高度设置**（`b81fd2b`）、**导航态电子眼/区间测速/超速提醒对齐主页、HTTP 巡航缺陷修复与过点淘汰、主页 160 满表动态限速牌与三档贴底自适应排版、Debug 专属导航/巡航双演示页**（`a19f41f`）、**B18 历史审计高危项精准加固**（`6ccbf0c`，室内冒烟复测通过），以及最新一轮 **B19 冷启动首次展开右上角小地图轻微掉帧优化**（`00f59f7`，真机冷启动首次展开实测流畅无卡顿通过）。全部代码已合入 `main`（`00f59f7`），自动化测试 308 条（306 通过 / 2 真网跳过 / 0 失败）。

## 2. 当前事实快照

| 项 | 值 |
|---|---|
| 当前分支 / 发版状态 | `main` / **v3.0.0（versionCode 38）发版收尾就绪**（最新功能提交 `00f59f7`，待 HTML 展示页与 README 更新后打 `v3.0.0` tag 推送） |
| 历史发行 tag | `v2.9.5`（`d589dcd`，2.9.5 / 37）；`v2.9.4` / `v2.9.3` / `v2.9.2` 保留 |
| 备份分支 | `backup/full-audit-20261203`（本机留存，未合入） |
| 公开发行 Release APK | `D:/1/Velora-v3.0.0-public.apk`（SHA-256 `3A8CBCBA...7070`，118.34 MiB，`debuggable=false`，仅预填地图 AK + MiMo Key，零服务端 AK/SK，签名 SHA-1 不变） |
| 自动化验证 | JVM **308 / 306 passed / 0 failures / 2 live skipped**（60 suites）；`assembleRelease` 通过 |
| instrumentation | 4/4（2.9.4 SM-S9210 历史记录；UI 重构阶段未重跑） |

## 3. 自 `v2.9.5` 以来核心改动总览（详见 POST §32–§41）

1. **README 完善与历史脱敏**（`3f18d96`..`7c0fa00`）：完善根目录 `README.md`，脱敏身份信息并记录 Git 历史重写。
2. **全量四模块 Bug 审计与 6 批修复**（`09d23d3`..`0b18a2c`）：
   - `09d23d3`：补齐 `glide:4.16.0` 修复 `BNGlide4` 导航闲置 2–3 分钟崩溃；修正退出导航恢复参数为 `0`（浏览态）并复位 `TextureMapView` 控制器；改用 `BNRouteGuider.setBrowseStatus` + `MapController.mapStatus` 保留 `yOffset` 修复单指拖动跳变；隐藏备选气泡、修复总览恢复及转向/车道/播报映射。
   - `287d06b` / `c33ea81`：解析 HTTP `api_cruise` `lane_info`、修复区间平均圆盘限速与中点退出/长度、清理残留 `cameraSpeedLimit`、补齐配额 302 分类。
   - `d62a4a2` / `2bf7921`：`NavTrace` 线程安全、`TtsPlayer` 防泄漏、搜索查询隔离、`NavHud` 状态标签；超视距/红绿灯/定位并发加固、`SecretStore` 损坏自愈与备份排除、`CruiseService` Android 14+ FGS、`MainActivity`/`AppGraph`/`BeepPlayer` 加固。
   - `0b18a2c`：修复 `AccelViewModel` 初始化顺序 NPE 及计时/存储；门控闲置闪烁动画、修复竖屏重叠/大字号裁切与设置页触摸穿透。
3. **设置页简洁化与原生 Activity 化**（`1e35c78`..`c6b614b`）：精简去掉冗余小字与注释，底部「关于」加入 GitHub 链接（`https://github.com/zouhhx/Velora`）；将设置页与数据服务页拆为独立 `SettingsActivity` / `DataServicesActivity`（`Theme.SpeedLimitMeter.Page`），消除 OpenGL 底图离屏合成引起的转场卡顿掉帧；缓存 `SettingsRepository.latest` 与异步缓存 `AppSigningInfo.sha1`。
4. **全局外观模式 + 百度导航夜间防眩目**（`9db33d5`）：
   - 字节码查明旧版导航夜间失效根因：`ADD_MAP=false` 下必须直接对自建 `TextureMapView` 调 `BaiduMap.setMapThemeMode(BMThemeMode.MapThemeModeDark/Default)`（主题 ID `21`/`1`）+ `MapController.switchDayOrDarkTheme`，并在 `setMapType(MAP_TYPE_NORMAL)` 之后重新应用；导航侧须走官方 `getProfessionalNaviSettingManager().setDayNightMode(AUTO=1 / DAY=2 / NIGHT=3, 0)` + `BNMapController.setNightMode`。
   - 落地 `ThemePolicy`（+6 条单测）：设置页改为全局「外观模式」（跟随系统 / 浅色模式 / 深色模式）；深色模式全天锁暗；浅色模式及浅色系统进入导航时自动开启夜间防眩目（SDK `onDayNightChanged` 优先、`18:00–06:00` 兜底），退出导航即恢复浅色；`MainActivity`/`SettingsActivity`/`DataServicesActivity`/`AccelActivity`/`Theme.kt`/`NavSearchScreen` 全部完成深色适配。
5. **导航路试修复与语音播报双来源 / MiMo 多音色扩展**（`5c8d497`）：
   - **导航 HUD 重叠与起步视角跳变修复**：重构 `NavHud` 底部叠放排版彻底消除车速卡与 ETA 胶囊压边重叠（**已真机验证解决**），补充 `NavHudFormatTest`（+3 条）；移除启动阶段多余相机写入、`setAutoScale` 滞后设置与重复主题刷新，减轻起导航视角跳变。
   - **转向解析、车道解码、矢量箭头与 >500m 播报修复**：`parseNavManeuver` 补全全部 96 种 `carnavi:9.0.2` 运行时 `turn_*.png` 文件名映射（彻底解决真实左右转误报“直行”）；`LaneDrawableMapper` 解码 `2cross_turn_left`/`2cross_turn_right`/`3cross*` 复合车道并按 `!isGray` 判推荐态；`NavHud` 重绘圆角直角分叉与各向车道/转向箭头；`NavVoiceText` 550–1000m 按最近百米四舍五入且按 `cue.key` 去重（500/300/100/50m 节点不变）。
   - **导航语音双来源、百度原生 4 档与 MiMo-V2.5-TTS 音色**：设置页「导航语音播报」开启后平滑展开「播报内容」（`精简播报` / `百度原生`）、「播报档位」（`详细`/`简洁`/`仅警示`/`静音`，映射 `IBNOuterSettingParams.VoiceMode`）与「播报音色」（`默认`/`冰糖`/`茉莉`/`苏打`/`白桦`）；接入 `IBNOuterTTSPlayerCallback`（含 `getTTSState()` 与 `setTTSPlayStatus`）+ `BaiduTtsTextSanitizer`（剥离小写多音字拼音、转译音效占位词）+ `NativeTtsDispatcher`（有界顺序队列、`preempt` 打断、8s 过期丢弃、4s 去重）+ `TtsPlayer.speakAndWait()`；补 `VoiceConfigTest`（+4）、`NativeTtsDispatcherTest`（+3）。
6. **UI/UX 与动效阶段 0–4 系统重构**（`d0283f6`..`a4f4f9f`）：详见 §0 与 `project-docs/UI_REFACTOR_PLAN.md`。
7. **导航目的地搜索重构与路线预览终点圆点标记（✅ 已真机验收通过）**（`e2106a9`）：
   - 字节码核查 `BaiduMapSDK_Search:9.0.0`：确认 `PoiNearbySearchOption.sortType` 在 9.0.0 请求组装中未被读取、`SuggestionSearchOption` 支持 `city + location + citylimit(false)` 综合排序且返回 `address`/`tag`/`poiChildrenInfoList`（其中 Sug 子点无 `location`，`PoiSearch(scope=2, extendChildPoi=true)` 返回精确子点坐标与 `naviLocation`）。
   - 重构 `NavSearchScreen` 与 `SearchRanking`：区分打字防抖联想（带 `city + location`）与点击搜索（`PoiCitySearch scope=2` / 泛品类 `PoiNearbySearch`）；特定地名/缩写（如「昆山南」）保留百度综合顺位并降权未请求的外围停车场/出入口，泛品类词（「健身房」「充电」等）维持相关度分层 + 距离优先；列表与路线预览页新增子 POI 芯片（支持无坐标子点按需 `searchPoiDetail` 解析）、可点击修改的预览顶栏、返回优先回列表、自动聚焦、单条删除与实时历史距离；`BaiduNavSource.plan` 改用 `naviLocation` 与真实终点名；`MapScreen` 在路线预览终点补齐与起点呼应的红色 `destinationDot` 收尾圆点（+8 条单测）。
8. **零百历史记录、一键回正、实时路况开关、导航 HUD 精修、总览相机与拖图修复、导航视角高度设置（✅ 已真机复测通过）**（`b81fd2b`）：
   - **零百历史记录**（`AccelViewModel` / `AccelScreen` / `SlmDialog`）：基于本地 `velora_accel.db` 新增历史记录弹窗/面板（最佳与历次成绩、时间、信号质量、点击单条平滑展开 0–60 与 10 km/h 分段明细、单条删除与一键清空确认），补 `AccelHistoryFormatterTest`（+4 条）。
   - **展开地图实时路况轻量开关**（`SettingsRepository` / `CruiseViewModel` / `MapScreen` / `CruiseScreen`）：默认关闭（持久化 `map_traffic`），仅在展开浏览地图的右下角归中按钮上方提供独立 `48dp` 圆形路况开关（首页小地图与预览不显示）。
   - **导航 HUD 精修与条件「一键回正」**（`NavHud` / `LaneGuide` / `MapScreen`）：顶部转向卡与嵌入式高对比车道托盘合并为全宽一体化卡片并上移收紧（释放约 `45dp` 中间道路视野）；放大车速卡与限速牌；底部「退出」改为淡红警示样式并配 `SlmDialog` 二次确认；拖图/缩放脱离跟随时右下角条件浮现「回正」胶囊（正常跟随与总览态隐藏），补 `NavHudFormatTest`（+1 条）。
   - **总览相机高度稳定与拖图失灵竞态彻底修复 + 「导航视角高度」4 档设置**（`NavCameraConfig` / `MapSceneController` / `BaiduNavSource` / `MapScreen` / `SettingsScreen`）：
     - 字节码查明：百度商务级高精车道导航（`enableHdNavi`）需 `ak_permission & 262144`（当前普通 AK 为 `0`，不可调用），但标准矢量底图在 `zoom >= 19.5~20.5` 原生渲染沥青路面与地面车道线，且免费提供 `setFixedLevelEnable`/`setFixedLevel`；`RGStateCar3D.onActionMapStatus` 退出总览设 `fLevel = -1.0f` 沿用当前缩放。
     - 修复 `finishExitFullViewHandover()` 250ms 延迟闭包无条件重写 `setBrowseStatus(false)` 导致与用户拖图撕裂的竞态（改为可取消句柄 + 校验 C++ 真实 `isNavBrowseStatus()`）；修复脱离态覆盖 `savedNativeDrivingStatus` 污染快照及 6 秒自动回正不复位缩放的问题。
     - 设置页「显示」区新增持久化「导航视角高度」4 档分段切换（**自动** / **高视角 `16.8`** / **标准 `18.2`** / **近景 `20.0`**），补 `NavCameraConfigTest`（+6 条，全量 251 条）。
9. **导航态电子眼/区间测速/超速提醒对齐主页、HTTP 巡航缺陷修复与过点淘汰、主页仪表与胶囊排版精修、Debug 双演示页**（`a19f41f`，2026-12-06）：
   - **导航态接入巡航电子眼与区间数据（UI/动效/交互 ✅ 真机演示复测通过；真实道路 HTTP 巡航链路 🟡 代码与单测通过、待真实道路路测验证）**：`CruiseViewModel` 向导航态透出 `MergedBaiduProvider`（超视距优先 + HTTP 自动保底）的 800m 测速电子眼与区间数据，由 `NavAlertResolver`（+8 单测）严格按 §2.7 三分限速并统一走 `OverspeedDetector` / `IntervalEngine` 与共享阈值/提示音；`NavHud` 顶部一体化卡新增第 3 行 `60dp` 红底内嵌提醒栏，左下角重构为等宽 `80dp` 竖向三卡（**当前道路限速 → 区间均速 → 实时车速**），`SEVERE` 态触发呼吸闪烁 + 轻弹 + 100% 触摸穿透全屏四边红光 `NavSevereEdgeGlow` + 蜂鸣提示音。
   - **同链路 HTTP 巡航修复（🟡 代码与单测通过、待真实道路路测验证）**：`Enums.kt` 将 `53`（禁行限行）移出 `CameraType.SPEED`；`BaiduCruiseProvider` 在 `clearState()` 与世代重置分支补回 `requestPolicy.resetSession()` 解决丢星/隧道 >5s 恢复空等 30s；新增保守本地过点淘汰 `PassedCameraTracker`（+6 单测 + `BaiduCruiseProviderLifecycleTest` +2）。
   - **主页仪表与胶囊排版精修（✅ 真机演示复测通过）**：修复 `LimitSign` 左边缘被 `animateContentSize` 裁切；竖屏主 `SpeedGauge` 固定锚定不动不侵占小地图；统一 160 km/h 满表刻度（80 km/h 正左 `180°`）与限速牌沿弧动态定位（40 左下 / 80 正左 / 120 左上）；统一 `LaneGuide` `UTURN_COMBO` 单主干全等粗线宽；底部胶囊改为贴底向上排布并按 `resolveCruiseLowerMetrics` 三档自适应缩放（极端并发下「区间均速圆盘」与「多方向红绿灯」水平并排，+2 单测）。
   - **Debug 专属双演示沙盒（`app/src/debug/`，release 零侵入）**：隐藏「开发者选项」新增「导航提醒效果演示」（`NavAlertDemoActivity`，8 段）与「主页巡航胶囊效果演示」（`CruiseDemoActivity`，10 段含现实极限/极端并发与羽化小地图），补 `testDebug` 单测（+4 条，全量 274 条）。
10. **B18 历史审计高危项精准加固（✅ 室内冒烟复测通过）**（`6ccbf0c`，2026-12-06）：
   - **密钥存储防误清（H4）**：`SecretStore` 新增 `SecretRecoveryPolicy`（仅确认永久加密/keyset 损坏才重置，瞬时 Keystore/IPC 异常保留磁盘）与 `hydratedFromDisk` 恢复合并，防止瞬时失败恢复后单字段写入覆盖未改动密钥；`SecretConfig.toString()` 全量脱敏（`SecretRecoveryPolicyTest` +6）。
   - **算路回调异常护栏与 `_state` 原子更新**：`BaiduNavSource` 全部 read-modify-write 统一 `_state.update`；提炼 `runGuardedRouteCallback` 守护算路 `handleMessage`（含单次结果投递）、`scheduleCapture` 延迟重试与 `SelectRouteListener`，`captureRoute()` 增补嵌套空安全（`RouteCallbackGuardTest` +4）。
   - **TTS 主线程解耦与临时文件防泄漏（M10/M11）**：`TtsPlayer` 将 `MediaPlayer()` 与 `prepare()` 移出主线程至 `Dispatchers.IO`，改用 `velora-tts-$gen-$seq.wav` 独立序号命名与 `TtsCacheCleaner.pruneOrphans` 首次清理，并在 IO→Main 切回与并发 `stop()` 处补全防泄漏兜底（`TtsCacheCleanerTest` +4）。
   - **红绿灯 1Hz 轮询去冻结（H2）**：`BaiduHorizonProvider` 抽离 `hasNearbyTrafficLight`，按实时 `offset` 差值与 GPS Haversine 距离结合 20s/30s/5s 新鲜度窗口门控 1Hz 轮询（`NearbyTrafficLightPollTest` +5）。
   - **UI 状态脱敏（H5）**：`CruiseUiState` 移除未使用的 `directAk`/`serverSk`/`mimoKey`，`toString()` 经 `SecretRedaction.mask` 脱敏 `mapAk`（`CruiseUiStateRedactionTest` +2）。
   - **零百定位引用计数与 FUSED 判定对齐**：`LocationRepository` 引入 `LocationOwnerGate`（`acquire`/`release`，`CruiseService` 与 `AccelActivity` 独立持有/释放）；`AccelViewModel.isUsableAccelSample` 对齐 `LocationQuality.canShowSpeed`（接受平台 GNSS 卫星数 ≥4 的 FUSED 样本并拒绝卫星数 <4 的弱信号样本，`LocationOwnerGateTest` +4、`AccelSampleGateTest` +5，全量 304 条）。
11. **B19 冷启动首次展开右上角小地图轻微掉帧优化（✅ 真机冷启动实测流畅通过）**（`00f59f7`，2026-12-06）：
   - **移出展开窗的导航 SDK 重初始化**：`BaiduNavSource` 拆分零 I/O 的 `bindHost(activity)`，通过 `shouldTriggerNaviInit` 将 `BaiduNaviManager.init()`（磁盘 `mkdirs` + 19 MB `libapp_BaiduNaviApplib.so` 加载 + `BNMapController` 初始化）延后至 580ms 展开弹簧落稳（`mapSettled == true`）后再触发（抢点「搜索目的地」时即时触发，不阻塞算路）。
   - **首页空闲预热 `MapChrome`**：冷启动 750ms 后以 `layout(0, 0) {}` + `clearAndSetSemantics {}` + `emptyFlow()` 预组合 `MapChrome`（零触摸拦截、零过度绘制、零首页后台开销；冷启动秒点时立刻挂载不等待），展开切换为纯 GPU `graphicsLayer { alpha }` 淡入。
   - **隔离根部 1Hz 遥测重组与冗余 JNI**：`CruiseScreen` 根部改订 6 字段 `CruiseShellSettings`，状态栏深浅色改 `LaunchedEffect(statusBarDark)`；`MapScreen` 为 `setTrafficEnabled`、`marker.position` 与 `lastAppliedDarkMap` 增加变更守卫（`MapExpandPolicyTest` +4，全量 308 条）。

## 4. 下一会话待办与真机实测清单（TODO）

> **原则：以下各项除已标明“已真机验证”者外，目前均为“代码 + 单测通过，待真机/真实道路验证”，未拿到真实道路实测结果前不得标记为已路测验收。**

0. **导航态真实道路 HTTP 巡航电子眼 / 区间测速与已驶过淘汰路测（优先级 P0，`a19f41f`）**：
   - **当前状态**：导航与主页全部 UI 排版、动效、触摸穿透、阈值联动与提示音**已通过 Debug 双演示页真机复测**；真实道路上的 HTTP 巡航下发、`53` 非测速过滤、隧道/丢星 >5s 恢复即时重查、以及 `PassedCameraTracker` 30s 窗口内已过摄像头本地淘汰仍为 **代码与单测通过、待真实道路路测验证**；
   - 实车经过单点测速与区间测速路段，确认顶部内嵌提醒栏、左下角竖向三卡、超速分级反馈、通过后约 25–40m 自动淘汰（路口等红灯不误删）及丢星恢复重查表现。

1. **导航路试修复与语音模式实测（优先级 P0）**：
   - 路试确认真实左右转/丁字路口转向图标与语音不再误报“直行”，起步 600–900m 播报就近百米且 500m 内节点准确；
   - 确认“直行+左转”等 `2cross`/`3cross` 组合车道完整显示，丁字路口左右转直角分叉箭头与各向主箭头视觉自然；
   - 静止起步观察导航相机/比例尺是否仍有突兀跳变；
   - 实测设置页「精简播报」↔「百度原生（详细/简洁/仅警示/静音）」与 5 种 MiMo 音色切换：确认播报队列顺序衔接无截断、抢占打断自然、无残留拼音/音效占位词被读出、退出导航立即停播。
2. **主题与导航夜间防眩目实测（优先级 P0）**：
   - 切换 `深色模式` / `浅色模式` / `跟随系统` 立即生效，杀进程冷启动自动恢复；核对主页、设置、数据服务、零百加速、搜索页、弹窗在深色模式下无白底或低对比度文字。
   - 白天切 `深色模式` 进导航：确认百度底图变为深色底板（不再白底），退出后巡航底图保持深色。
   - 夜间（或改系统时间至 18:00–06:00）在 `浅色模式` 下：软件与巡航地图保持浅色 → 进入导航自动变深色底图 + 深色 `NavHud` + 浅色状态栏图标 → 退出导航恢复浅色。
3. **设置页与原生转场实测（优先级 P0）**：
   - 地图 ↔ 设置 ↔ 数据服务 / 零百加速转场流畅不掉帧、速度手感一致（**2026-12-04 已回退到平台默认转场**，此前自绘版本出现半透明叠影）；返回设置页保持滚动位置；点击「关于 → GitHub」正常跳转 `https://github.com/zouhhx/Velora`。
   - 设置 →「关于」→ **连点版本号 7 次** → 应提示"开发者选项已开启"并出现「开发者选项」区块（含超视距路测诊断 / 导航诊断与日志 / 导航提醒效果演示 / 主页巡航胶囊效果演示）；中途停顿 >3 秒应重新计数。两个诊断 Activity 保持原始 Views 风格，两个演示 Activity 复用正式 Compose 组件（均仅在 `app/src/debug/`）。
   - 从地图页点齿轮进设置页的**启动延迟**已通过两轮优化消除（首轮：`rememberReducedMotion()` 进程级缓存 + `requestHighRefreshRate()` 延后；二轮：`TextureMapView` `onPause/onResume` 从 `ON_PAUSE/ON_RESUME` 移至 `ON_STOP/ON_START` 避开 `GLThreadShareLock.LOCK.wait()` 主线程阻塞 + `SlmSegmented` 移除 `BoxWithConstraints` 子组合 + `slmPressable` 单动画合并 + `SettingsActivity`/`DataServicesActivity` 切换 `ComponentActivity`），**跟手度与地图生命周期已真机复测通过**。
4. **全量 Bug 修复真机复测（优先级 P1）**：
   - 退出导航后底图 POI 与单指拖动是否恢复（复核 `MAP-01`）；
   - 导航中单指拖动不再瞬间跳中且松手后自动回正、退出总览恢复正常、无备选气泡；
   - 导航闲置 >3 分钟确认不再因 `BNGlide4` 闪退；
   - 零百加速正常进入不闪退；室外实车路测按需顺路收集 `VA-C01`/`VA-G01`/`VA-L01` 道路日志与长时二次导航（`O02`）观察。
5. **发版收口（v3.0.0 / versionCode 38）**：
   - 已完成版本号升级（`3.0.0 / 38`，跳过 `2.10.0`）、源码零密钥核验与公开 Release 包 `D:/1/Velora-v3.0.0-public.apk` 构建校验；待 HTML 展示页与根目录 `README.md` 更新后统一打 `v3.0.0` tag 并推送 GitHub。

## 5. 关键技术边界与禁止事项

- **不要**重建/条件移除 `TextureMapView`（拆 GL 上下文会导致持续白屏）。
- **不要**在 `setMapType(MAP_TYPE_NORMAL)` 后忘记重新调用 `MapSceneController.applyMapTheme`（`BaseMapInner` 会内部重置主题为 `1` 白天）。
- **不要**用 `awaitPointerEvent(PointerEventPass.Final)` 在父容器消费事件防穿透（会破坏子控件点击/滚动；应使用 `.pointerInput(Unit) {}` 或独立 Activity）。
- **不要**重新接入 `setIsOnlyDisplayMainRoute`（`carnavi:9.0.2` 缺 JNI）。
- **不要**移除 `io.reactivex:rxjava:1.3.8` 或 `com.github.bumptech.glide:glide:4.16.0`（两者均为百度导航运行时防闪退必需依赖，由 `NaviSdkDependencyTest` 守护）。
- **不要**把调试包（含 `HORIZON_AK`/`MIMO_API_KEY`）外发；**不要**修改 `applicationId`/`namespace`/签名；**不要**运行 `build.ps1` 覆盖 `dist/Velora-preview-debug.apk`；**不要**修改只读文件 `archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`；**不要**跑在线百度 API 测试。

## 6. 关键代码入口

- 主题策略与主题：`ui/theme/ThemePolicy.kt`、`ui/theme/Theme.kt`、`ui/theme/Color.kt`
- 设置与原生子页：`ui/screen/SettingsActivity.kt`、`ui/screen/SettingsScreen.kt`、`data/settings/SettingsRepository.kt`、`data/settings/SecretStore.kt`
- 导航与地图场景：`data/nav/BaiduNavSource.kt`、`data/nav/MapSceneController.kt`、`data/nav/NavCameraConfig.kt`、`data/nav/LaneDrawableMapper.kt`、`domain/engine/NavAlertResolver.kt`、`domain/engine/PassedCameraTracker.kt`、`ui/nav/NavHud.kt`、`ui/nav/NavSearchScreen.kt`、`data/search/SearchRanking.kt`、`data/search/SearchHistoryStore.kt`、`ui/screen/MapScreen.kt`、`ui/screen/CruiseScreen.kt`
- Debug 专属演示与诊断（`app/src/debug/`）：`diag/NavAlertDemoActivity.kt`、`diag/NavAlertDemoScenario.kt`、`diag/CruiseDemoActivity.kt`、`diag/CruiseDemoScenario.kt`、`diag/HorizonDiagActivity.kt`、`diag/NavDiagActivity.kt`
- 语音播报链路：`data/tts/VoiceConfig.kt`、`data/tts/NativeTtsDispatcher.kt`、`data/tts/NavVoiceText.kt`、`data/tts/NavSpeaker.kt`、`data/tts/TtsPlayer.kt`
- 诊断日志：`diag/nav-trace.log`、`diag/camera-trace.jsonl`、`diag/horizon-diag.log`（设置 →「关于」→ 连点版本号 7 次 →「开发者选项」→ 导航诊断与日志）。**`nav-trace.log` / `crash.log` 的文件写入仅 debug**；release 保留 `Log.i("VeloraNavTrace", …)` 与 `CrashHandler`，不写磁盘。
- UI 设计系统（阶段 1 建立，阶段 2–4 全量接入）：`ui/theme/Motion.kt`（`SlmMotion` 弹簧 + `slmPressable` + `SlmReducedMotionCache`）、`ui/theme/Type.kt`（`SlmTypography` 8 档 + `SlmTypeTokens.heroNumber/tabular`）、`ui/theme/Shape.kt`（`SlmRadius.concentric` + `slmFloatingCard`）、`ui/theme/Space.kt`（`SlmSpace`）、`ui/theme/Color.kt`（`hairline`/`hairlineStrong`/`*Dim`/`signInk`）；自绘组件 `ui/component/SlmSwitch.kt`、`SlmSegmented.kt`、`SlmDialog.kt`、`SlmToast.kt`、`SlmTopBar.kt`。
- UI 重构总纲与逐阶段交接日志：`project-docs/UI_REFACTOR_PLAN.md`（**改动 UI 前必读**）。
