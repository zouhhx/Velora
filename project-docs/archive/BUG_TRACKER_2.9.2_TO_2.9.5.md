# BUG_TRACKER.md — 已知问题、限制与验证状态

> **【冷归档 · 2026-12-07】** 本文件是 2026-12-06 版 `BUG_TRACKER.md` 的**完整快照**，保留 v2.9.2 时代的历史编号正文、冻结期结论与已被后续版本推翻的旧判断，仅作历史查阅。
> 现行已知限制 / SDK 硬边界 / 待真实道路路测项见主目录 **`../BUG_TRACKER.md`**（编号含义冲突已在现行版消除）。
> 归档方式：逐字复制，未做任何内容改动。

> 基线：**v3.0.0 / versionCode 38** 发版准备（2026-12-06，代码演进至 `00f59f7`）。
> 状态：✅ 真机/单测确认（必注明验证方式）；🟡 代码已改/已实现、待真机或真实道路路测；⛔ 外部阻塞；❌ 未修/已知缺口；ℹ️ 非 Bug/架构边界；❓ 待确认。
## 0.1 当前权威状态（2026-12-06，v3.0.0 / 38）

> 本表优先于下方 2.9.2 历史条目；旧状态只作历史记录。与 `POST_2.9.2_IMPLEMENTATION_STATUS.md` §33–§42 及 `archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` §11/§16/§18 一致。

| 项 | 当前状态 |
|---|---|
| MAP-01 退出后 POI/单指拖动（地图恢复验收） | 🟡 **代码已改、待真机复验（`09d23d3`）**：发现旧代码误传专业导航态 `1` 而非浏览态 `0`，已改 `handleMapThemeAndScene(0,0)`/`setNaviMapMode(0)`/`removeNaviMapListener()` + `forceSetMapThemeScene(theme,0)`；不重建 `TextureMapView` |
| MAP-02 退出后绿边/路线/原生气泡 | ✅ **2.9.4 已真机验证**；`09d23d3` 另补导航期间 `setMultiRouteEnable(false)` 与气泡层清理（待复验） |
| MAP-04 导航中只显主路线（地图恢复验收） | ⛔ **SDK 硬边界**：`carnavi:9.0.2` 缺 `setIsOnlyDisplayMainRoute` JNI；调用已移除 |
| MAP-05 退出后立即再导航 | ✅ **2.9.4 短时冒烟已验**；长时连续导航仍为 `O02` 未定项 |
| NAV-10 导航闲置 2–3 分钟闪退（`BNGlide4`） | 🟡 **真机定位根因，代码已修、待真机复验（`09d23d3`）**：缺 `com.bumptech.glide:glide:4.16.0` 导致 `RGFullViewBtn` 抛 `NoClassDefFoundError` → `System.exit(10)`；已补依赖与 `NaviSdkDependencyTest` |
| NAV-11 导航中单指拖动车标瞬移跳中 & 取消总览后概率无法拖图 | ✅ **已真机复测通过（`09d23d3` + `b81fd2b`，2026-12-05）**：`MapController.mapStatus` 保留 `yOffset` 平移；`finishExitFullViewHandover()` 250ms 延迟闭包改为可取消句柄并校验 `isNavBrowseStatus()`，触屏经 `ensureNavBrowseUnlocked` 同步真实 C++ 状态，彻底消除总览退出后状态撕裂拖不动问题 |
| NAV-12 导航页左下角车速卡与 ETA 胶囊压边重叠 & 顶部卡片占比偏大 | ✅ **已真机复测通过（`5c8d497` + `b81fd2b`，2026-12-05）**：重构底部叠放间距；顶部转向卡与嵌入式高对比车道合并并紧凑上移释放约 `45dp` 视野；退出改淡红警示 + `SlmDialog` 二次确认；脱离跟随条件显示「回正」胶囊 |
| NAV-17 同一位置反复「总览 ↔ 跟随」相机高度漂移不定 | ✅ **已真机复测通过（`b81fd2b`，2026-12-05）**：日志与 `RGStateCar3D` 字节码查明系脱离态覆盖 `savedNativeDrivingStatus`、6 秒自动回正未复位缩放与 SDK `fLevel=-1f` 叠加所致；通过 `NavCameraConfig` 防快照污染、统一滑行回正及「导航视角高度」4 档设置彻底解决（+6 单测） |
| NAV-18 百度商务高精车道级导航（HD Navi）不可启用 | ⛔ **SDK 商务权限边界（2026-12-05 字节码证实）**：`enableHdNavi` 校验 `ak_permission & 262144`（当前 AK 为 `0`）；已改用免费的「导航视角高度 → 近景 (`20.0`)」调用 `setFixedLevel` 触发标准矢量底图沥青路面与地面车道线渲染（`b81fd2b` 已真机通过） |
| NAV-19 导航态无电子眼/区间测速及超速提醒未对齐主页 | ✅(UI/交互真机演示复测) / 🟡(真实道路待路测)（`a19f41f`，2026-12-06）：字节码证实 `onCameraInfoChanged` 需 `mAp & 4`（当前 AK 为 `0`）；已打通 `MergedBaiduProvider` 800m 电子眼/区间至 `NavAlertResolver`（+8 单测）与 `NavHud`（顶部内嵌提醒栏 + 左下角竖向三卡 + 触摸穿透全屏四边红光 + 共享阈值/提示音）。UI 排版/动效/交互已通过 Debug 演示页真机复测；真实道路 HTTP 巡航链路**待真实道路路测验证** |
| CRUISE-06 HTTP 巡航码值 53 误标测速、丢星恢复空等 30s 及已过电子眼 30s 窗口残留 | 🟡 **代码与单测通过、待真实道路路测验证（`a19f41f`，2026-12-06）**：`Enums` 移除 `53`；`BaiduCruiseProvider` 补回 `requestPolicy.resetSession()`；新增 `PassedCameraTracker` 保守本地过点淘汰（+9 单测），尚未实车经过测速点验证 |
| UI-03 主页左侧限速牌圆环裁切、多胶囊顶起主表侵占小地图、组合车道细线双干与底部悬空 | ✅ **已通过真机演示复测（`a19f41f`，2026-12-06）**：`GaugeWithSign` 补对称安全边距并改为 160 满表动态沿弧定位；竖屏主 `SpeedGauge` 固定锚定不动；`LaneGuide` 统一 `UTURN_COMBO` 单主干全等粗线宽；底部胶囊改为贴底三档自适应缩放（极端并发下区间均速与多方向红绿灯并排，+2 单测） |
| UI-04 冷启动后首次展开右上角小地图轻微掉帧（体感 ~60fps，二次起流畅） | ✅ **已通过真机冷启动实测（B19 `00f59f7`，2026-12-06）**：`BaiduNavSource` 拆分零 I/O `bindHost` 并将 `BaiduNaviManager.init()` 延后至展开弹簧落稳后触发；首页空闲 750ms 后离布局预热 `MapChrome`；`CruiseScreen` 根部收窄至 6 字段 `CruiseShellSettings` 并收敛状态栏 IPC；`MapScreen` 增补 `setTrafficEnabled`/`marker.position`/`lastAppliedDarkMap` 冗余 JNI 守卫（+4 单测） |
| NAV-13 进导航后视角/比例尺顿挫跳变 | 🟡 **代码已改、待真机复验（`5c8d497`）**：移除启动期冗余相机写入与重复主题刷新，将 `setAutoScale(true, 0)` 与 `setInterruptOverviewAutoZoom(true)` 前置到 `onCreate` 前配置 |
| NAV-14 真实左右转图标与语音同时误判“直行” | 🟡 **字节码定位根因，代码 + 单测通过、待真机路试（`5c8d497`）**：`carnavi:9.0.2` 运行时 `turnIconName` 为 `turn_*.png`，旧解析器未剥离 `turn_`/`.png` 导致兜底 `STRAIGHT`；已补齐全部 96 种映射 |
| NAV-15 起步 >500m 播报距离失真（600m 误报 1000m） | 🟡 **代码 + 单测通过、待真机路试（`5c8d497`）**：`NavVoiceText` 550–1000m 改就近百米四舍五入并按 `cue.key` 去重，501–549m 并入 500 桶；500m 内节点不变 |
| NAV-16 “直行+左转”等组合车道丢方向 & 箭头造型生硬 | 🟡 **字节码定位根因，代码 + 单测通过、待真机路试（`5c8d497`）**：`LaneDrawableMapper` 补 `2cross`/`3cross` 解码与 `!isGray` 推荐态；`NavHud` 重绘圆角直角分叉与各向矢量箭头 |
| TTS-01 导航语音双来源、百度原生 4 档与 MiMo 音色 | 🟡 **代码 + 单测通过、待真机实测（`5c8d497`）**：接入 `IBNOuterTTSPlayerCallback`、`BaiduTtsTextSanitizer`、`NativeTtsDispatcher`、`TtsPlayer.speakAndWait` 与 5 种 MiMo-V2.5-TTS 音色；见 POST §36.3 |
| SEARCH-01 地标缩写（如“昆山南”）被外围停车场霸榜前三 & 联想缺地址/子POI | ✅ **已真机验收通过（`e2106a9`，2026-12-05）**：补齐 `SuggestionSearch` 的 `city + location` 与字段映射，拆分联想/正式搜索链路，`SearchRanking` 区分特定地名（保留百度顺位 + 降权未请求附属设施）与泛品类（距离优先），新增列表与预览子 POI 芯片与 `naviLocation` 落点（+8 单测） |
| SEARCH-02 路线预览蓝色路线终点直接截断、无收尾圆点 | ✅ **已真机验收通过（`e2106a9`，2026-12-05）**：`MapScreen` 在 `routePts.last()` 新增与起点蓝点呼应的红色 `destinationDot`（`zIndex(11)`），随子 POI / 方案重算同步更新 |
| THEME-01 导航深色模式无效（始终白底） | 🟡 **字节码定位根因，代码已修、待真机复验（`9db33d5`）**：旧代码未切换自建 `TextureMapView` 的 `BMThemeMode.MapThemeModeDark (21)`/`switchDayOrDarkTheme`，未调官方 `getProfessionalNaviSettingManager().setDayNightMode`，且 `setMapType(MAP_TYPE_NORMAL)` 会重置主题为 `1`；已全链路修复并新增 `ThemePolicy` + 6 JVM 单测 |
| THEME-02 零百页/弹窗/开始导航按钮深色异常 | 🟡 **代码已改、待真机复验（`9db33d5`）**：移除 `AccelActivity` 硬编码 `darkTheme = false`，补齐 `Theme.kt` M3 深色容器色，修正 `NavSearchScreen`「开始导航」按钮文字为 `Color.White` |
| UI-01 设置页触摸失效 / 穿透 / 零百打开闪退 / 返回滚回顶部 | 🟡 **代码已改、待真机复验（`287d06b`/`0b18a2c`/`c6b614b`）**：修复 `AccelViewModel` `init` 前属性声明顺序 NPE；改用 `.pointerInput(Unit) {}` 并最终升级为独立 `SettingsActivity`/`DataServicesActivity`，原生返回栈保持滚动位置 |
| UI-02 设置页与数据服务页转场卡顿掉帧 | 🟡 **代码已改、待真机复验（`c6b614b`）**：原 Compose 浮层在实时 OpenGL `TextureMapView` 离屏层上冷组合；改为独立原生 `SettingsActivity`/`DataServicesActivity`，并异步缓存 `AppSigningInfo.sha1` 与缓存 `SettingsRepository.latest` |
| CRUISE-05 HTTP 巡航 `lane_info`/区间中点/残留 `cameraSpeedLimit`/配额 302 | 🟡 **代码 + JVM 单测通过、待真机（`287d06b`/`c33ea81`）**：已补 `BaiduMappersTest`/`IntervalTrackerTest`/`ServiceFailurePolicyTest`/`CruiseRequestPolicyTest` |
| CORE-01 并发/SecretStore 自愈/FGS/TTS 泄漏/`NavTrace` 线程安全 | ✅(室内冒烟+单测) / 🟡(长时/室外待路测)（`d62a4a2`/`2bf7921` + B18 `6ccbf0c`）：B18 进一步完成 `SecretStore` 瞬时异常保盘与恢复合并（H4）、`BaiduNavSource` 算路回调护栏与 `_state` 原子更新、`TtsPlayer` 离主线程 `prepare()` 与孤儿 WAV 清理（M10/M11）、`BaiduHorizonProvider` 红绿灯 1Hz 去冻结（H2）、`CruiseUiState` 明文密钥脱敏（H5）及零百定位引用计数与 FUSED 卫星数对齐（+30 单测，2026-12-06 室内冒烟通过） |
| F10 / F01 / G03 | 🟡 代码 + JVM；2.9.4 正常路径装机通过，极端窄窗与道路时钟假设顺路观察 |
| F02 真实导航/演示互斥 | ✅ 演示入口已移除；真实导航启动与退出门控保留 |
| HTTP 302 静止节流 & `[AUTH]` 脱敏 | ✅ `CruiseRequestPolicy` + 掩码日志（单测确认）；旧历史日志仍需按需轮换凭据 |

> 本文件下方 `NAV-xx`/`MAP-xx` 是 2.9.2 时代的历史编号；其中 `MAP-01`（跨城搜索）与 `archive/MAP_RESTORE_ACCEPTANCE.md` 的 `MAP-01`（地图恢复）不是同一项，阅读时以本表和归档 MAP 组为准。

## 0.2 exp/nav-activity 实验结项（2026-11-29，已失败归档）

> 实验分支已归档，NavActivity 实验代码不合并；有效代码已提纯到 `main`。详细根因/修复见 `archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` §29/§30 与 `archive/EXP_NAV_ACTIVITY.md` §9/§10。

**正式结论：已结项 — 架构硬边界导致失败。即使补上 `externalLocation(true)`，百度原生 MapView 依然不工作；退出时即使调用 `restoreCruiseScene`，主屏 `TextureMapView` 依然无法恢复样式 A。未来禁止在该方向重蹈覆辙。**

| 项 | 状态 | 根因/修复 |
|---|---|---|
| LOC-EXP-01 室内无 GPS 提前显示速度计、2/3/5 km/h 漂移 | ✅ 有效代码已提纯到 main，待真机 | FUSED 速度没有卫星证明；缓存 seed 带 speed。已加 `satelliteCount` 门槛、缓存 seed 去 speed、稳定位置样本 + 合成 GPS 速度 |
| UI-EXP-02 定位流频繁跳变导致 UI 重组/卡顿 | ✅ 有效代码已提纯到 main，待真机 | `emitBest` 在 FUSED/GPS 间切整个样本、status 每 500ms 因 ageMs 发布。已改为稳定位置样本、`accuracyM` 5m 量化、age-only 不发布 status |
| MAP-EXP-01 NavActivity 地图卡北京、HUD 正常但无路线 | ❌ 实验失败，已归档 | 已补 `externalLocation(true)`、挂载、WGS84 喂点、BD09 首次相机；真机地图仍在北京市。guide 原生 MapView 与主屏共享 native engine，独立 Activity 无法改变 |
| MAP-EXP-02 退出 NavActivity 后样式 B + 叠加导航路线 | ❌ 实验失败，已归档 | 独立 Activity 只隔离 view/window，不隔离 native engine。`restoreCruiseScene` 只能清全局路线层，控制不了主屏 `TextureMapView` 的 POI/2D/手势 scene；真机仍为 B |
| UI-EXP-01 “0”字重变粗、仪表出现动画生硬 | ✅ 有效代码已提纯到 main，待真机 | `SpeedGauge` 仍是 `FontWeight.Light`；室内 `showSpeed` 误开导致 0 从启动就存在。仅在调用点外包 `AnimatedVisibility` 淡入/缩放/淡出，布局/字号/字重未改 |
| MAP-01 POI/单指拖动 | ⛔ SDK 边界，B 方案失败 | 真机确认退出仍 B；未来禁止用独立 NavActivity/externalLocation/restoreCruiseScene 修 `MAP-01`，不要重建 `TextureMapView` |

> **“代码存在”不等于“已修复”；没有真机证据的一律不写 ✅。**
>
> **2026-11-19 用户 2.9.2 真机结论：当前进入“冻结修补、只做报告”阶段。** 退出残留、默认比例尺、导航红绿灯、只显主路线仍失败；第二次导航极卡；HUD 尺寸/跨城搜索通过；搜索排序发现新问题；车信确认商业收费、不再讨论；个性化地图未排期、用户认可当前样式。详见 §0。

---

## 0. 2.9.2 真机结论（2026-11-19，历史）

| 项 | 结果 | 状态 |
|---|---|---|
| 退出导航残留 | 仍存在 | ❌ 未修 |
| 导航默认比例尺 | 仍不对，太大，无法显示车道级 | ❌ 未修 |
| 导航红绿灯 | 仍不行；地图没有原生红绿灯 | ❌ 未达成；ℹ️ 用户接受“无原生红绿灯”现状 |
| 只显主路线 | 仍不行 | ❌ 未修 |
| HUD 尺寸 | 基本合适 | ✅ 用户确认 |
| 跨城搜索 | 可以 | ✅ 用户确认 |
| 搜索排序/精准度 | 健身房 1km 结果排到几百 km 外；充电 2.3km 在 1.1km 前 | ❌ 新确认问题（MAP-04） |
| 第二次导航性能 | 第一次流畅；退出导航但不退 App，再搜索新目的地导航会极卡，重启 App 恢复 | ❌ 新确认问题（NAV-09） |
| 巡航车道/车信 | 百度明确商业收费；不再讨论 | ⛔ 关闭/不采购 |
| 个性化地图 | 未排期；用户认可当前样式 | ⏸ 暂缓 |

> 用户同时表示：导航怎么优化都做不好，**有点想放弃**。这不是正式“删除导航”的产品决议；当前明确的是**暂不修补**，保留现状，先做文档/交接。

---

## 1. 导航（已冻结修补；保留记录）

### NAV-01 导航中单指拖动地图无效

- 现象：导航中双指缩放/旋转正常，单指平移无反应。
- 复现：展开地图 → 搜索 → 开始导航 → 单指拖地图。
- 影响：导航中不能自由看周边；但可通过「总览」或退出后浏览。
- 定性：**当前架构的 SDK 能力边界**，不是开关写错。`ADD_MAP=false` + 外部 `TextureMapView` 时，导航引擎独占相机/平移；触摸确实到达地图（双指有效），`isScrollGesturesEnabled` 也确认开启，程序化 `setMapStatus` 也会被覆盖。
- 证据：`MapScreen`/`BaiduNavSource`；2.9.2 文档 §7.1；2.9.3 实验（ADD_MAP=true）证明独立 SDK 地图可拖，但 2.9.3/2.10.0 已回退/留档。
- 状态：ℹ️ 接受为限制；**不要列为待修 Bug**，除非重新立项“独立导航页”。

### NAV-02 退出导航后路线/图钉/配色/比例尺残留

- 现象：退出导航返回地图/首页，仍显示导航配色、目的地图钉、路线/备选线、导航比例尺。
- 复现：开始导航 → 退出（含 SDK 自己结束引导的情况）。
- 根因（2.9.2 判断）：旧 `stop()` 把整段清理包在 `if (manager != null)` 里；`guideManager` 已 null 时整段跳过。
- 2.9.2 处理：
  - `stop()` 的 `post-destroy` 清理 + `sceneRevision++` **无条件执行**；
  - `restoreCruiseScene` 清 `setLayerMode(BROWSE_MAP)`、`showLayer(ROUTE,false)`、终点图钉、车标、2D、浅色；
  - 600ms 后 `verify` 再清一次。
- 证据：`BaiduNavSource.stop()`、`MapSceneController.restoreCruiseScene()`；2.9.2 文档 §7.2。
- 状态：**部分闭环（2.9.3/2.9.4）**：绿边/路线/原生气泡已清；底图 POI 与单指拖动仍为 SDK 边界（MAP-01）。

### NAV-03 2.9.1 退出后白屏

- 现象：退出导航后地图持续白屏，只能重启进程。
- 根因：2.9.1 为清残留，在退出 0.9s 后重建 `TextureMapView`；销毁视图拆掉共享 GL 上下文，新视图拿不到帧。
- 2.9.2 处理：**回滚重建**，恢复“同一个地图视图始终存在”。
- 证据：2.9.2 文档 §7.3；`MapScreen` 当前无 `mapGeneration`/重建 effect。
- 状态：✅ 代码已回滚/构建通过；2.9.2 **未真机**复验（但白屏回归的机制已明确）。

### NAV-04 导航默认比例尺“先对后缩”、车标贴底

- 现象：进导航瞬间比例尺正确，约 1s 后缩小；车标在屏幕底部。
- 根因（较可能）：`BNMapController.setLevel(18f)` 是导航档位，不是地图 zoom；按 zoom 直觉传 18 反而推远。
- 2.9.2 处理：删除 start 中的 `setLevel`；onStart 后 1.2s 用地图 SDK `newLatLngZoom(target,17.5f)`，3.7s 打日志。
- 证据：`MapScreen` 导航相机 effect；`MapSceneController.applyNaviZoom()` 未被调用。
- 状态：ℹ️ **接受为已知边界**：2.9.4 未再调整比例尺；不列为待修 Bug。

### NAV-05 导航地图原生红绿灯没有灯态/倒计时

- 现象：导航中地图上的红绿灯可能只有图标/没有灯态/没有倒计时；HUD 胶囊可能为空。
- 代码事实（2.9.2）：
  - `BaiduNavSource.startGuide()` 调用 `applyNaviDisplaySettings(true)`；
  - 该方法调用 `BaiduNaviManagerFactory.getProfessionalNaviSettingManager().setMapTrafficLightEnable(true)`；
  - stop 时置 false；
  - `TrafficLightListener` 驱动 `NavHud` 的 `TrafficLightCapsule`。
- **与开发日志冲突**：2.9.2 文档 §6/§7.5 说 `setMapTrafficLightEnable` “从未调用/未启用”；当前代码已调用。
- 状态：ℹ️ **接受**：地图无原生红绿灯；HUD 灯独立链。2.9.4 不再要求修复。
- 不要写成“百度不提供”，也不要写“已解决”；这是**用户接受现状**，不是功能修好。

### NAV-06 导航中仍显示备选路线

- 历史代码事实：2.9.2 曾在 `applyNaviDisplaySettings(true)` 调用 `setIsOnlyDisplayMainRoute(true)`；2.9.4 已因 JNI 缺失移除。
- 2.9.2 文档 §6/§7.6 说“未启用”，与代码冲突。
- 状态：⛔ **SDK 硬边界**：`carnavi:9.0.2` 未实现 `setIsOnlyDisplayMainRoute` JNI；调用已移除，接受现状。

### NAV-07 车道组合方向图标错误

- 历史：2.6.2 的组合方向映射把「左+右」画成「直行+右转」，其他组合一律直行。
- 2.9.0 修复：`laneGlyphFor()` 纯函数 + `LaneGlyph` 枚举；5 条单测锁定；几何/尺寸也做了修正。
- 证据：`NavHud.kt` 的 `laneGlyphFor`/`LaneGlyph`；`LaneGlyphTest`；2.9.2 文档 §7.7。
- 状态：✅ 单测确认映射；🟡 真机视觉未复验。

### NAV-08 导航 HUD 尺寸/布局

- 2.9.2 代码：转向图标 56dp、距离 40sp、车道盒 46×54dp/图标 32dp、速度 34sp、ETA 19/13sp、总览/退出 14sp；转向卡与车道行改为同一 Column 动态排列，避免固定 top 被压。
- 证据：`NavHud.kt`；2.9.2 文档 §5/§9。
- 状态：✅ **2026-11-19 用户确认“基本合适”**；不再调整。

### NAV-09 同一 App 会话内第二次导航严重卡顿

- 现象（2026-11-19 用户真机，2.9.2）：
  1. 第一次导航流畅；
  2. 退出导航，但**不退出 App**；
  3. 直接搜索新目的地、再次进入导航 → 特别特别卡，几乎不可用；
  4. 杀掉 App/重启后再导航 → 恢复正常。
- 影响：连续导航基本不可用；用户需要重启 App 规避。
- 当前状态：🟡 **短时二次导航冒烟正常（2.9.4）；长时连续导航卡顿仍未定位、未修（O02）**。
- 已确认边界：
  - 不是“第一次进入导航”的启动崩溃/缺依赖问题；第一次正常；
  - 可能与 NAV-02（退出残留/引擎未复位）同源，但**未证实**；
  - 重启 App 恢复，说明与**进程内导航/地图/GL/路线资源未彻底释放或二次会话复用**有关，而不是路线数据/搜索本身。
- 可能方向（未验证，不要当结论）：
  - 百度导航 guide/native 引擎 `onDestroy` 后仍保留 GL/路线层/会话资源，第二次 `onCreate` 复用半释放上下文；
  - `MapSceneController` 的路线/图层清理不完整，导致第二次导航叠加残留图层；
  - `NavHud`/`TtsPlayer`/监听器/guideView 生命周期未彻底释放（`TtsPlayer` 在 `MapChromeHost` 用 `remember` 持有，导航结束不 release）；
  - 搜索预览 `TextureMapView` 与常驻地图/导航引擎的二次会话时序。
- 不要写成“性能优化”就完事；这是可复现的功能级 Bug，需真机 profiler/内存/GPU/`[SCENE]` 日志才能定位。当前只记录。

## 2. 巡航/红绿灯/区间

### CRUISE-01 巡航红绿灯倒计时跳动/胶囊时机

- 2.3.8：红/黄/绿 + 倒计时用户真机确认显示。
- 2.3.9：倒计时改用百度 `timestamp`；`static_lamp_search` 发当前+前向轨迹点；空结果清灯。
- 2.9.2：`TrafficLightCapsule` 灯点/字号放大（9/13dp、14.5/18sp）。
- 状态：✅ 2.3.8 显示；🟡 2.3.9/2.9.2 稳定性/时机/视觉未真机。
- 限制：300m 是上限；`static_lamp_search` 不是 2km 前向探路，首次出现距离不保证。

### CRUISE-02 巡航车道不显示

- 现象：巡航底部没有车道胶囊。
- 根因：超视距 WS 不下发 `lane_arrow`；HTTP 巡航 `lane_info=0`；百度车信为授权/商务能力。
- 证据：历史日志 + 百度工单回复（“授权内用户/商务”）；`BaiduHorizonProvider`/`BaiduCruiseProvider` 无可用车道数据。
- 状态：⛔ **关闭/不采购**：百度明确商业收费，用户不再讨论；未改解析、未标记已修复。导航态 drawable 车道不受影响。

### CRUISE-03 区间测速

- 2.3.8 新增 `IntervalTracker`：起点 rawType=5、终点 rawType=9；APPROACH/INSIDE/NONE；平均速/剩余距离/60s cooldown；6 项单测。
- 状态：🟡 代码完成，未真机；跨 link、终点缺失、cooldown 需路测。

### CRUISE-04 电子眼 800m/无电子眼语义

- 800m 门控：`CAMERA_ALERT_RANGE_M=800`；区间 INSIDE 强制显示。
- 无电子眼不标红：`OverspeedDetector` 返回 NORMAL；用户已确认。
- 状态：🟡 800m 未真机逐段验证；无电子眼语义已确认。

## 3. 搜索/地图/定位

### MAP-01 跨城搜索能力

- 2.9.2 `NavSearchScreen` 改为 nearby + nationwide suggestion 并行合并，30 条上限、2.5s 超时、seq 丢弃过期。
- 状态：✅ **2026-11-19 用户确认跨城搜索可以**；但排序/精准度问题另见 MAP-04。

### MAP-02 路线预览比例尺

- 2.9.2 `MapScreen` 用 `newLatLngBounds(bounds, fitW, fitH)`，fitW/H=view 尺寸-28dp×2，记录 `[FIT] applied/zoom`。
- 状态：🟡 代码完成，未真机；看 18km 路线 zoom 是否约 13–14、切路线是否不再“越来越近”。

### MAP-03 导航中单指拖动

见 NAV-01；不重复。

### LOC-01 定位多源/三级

- 2.8.0：fused/gps/network，tier→accuracy→recency，sticky；`LocationQuality` 有单测。
- 状态：🟡 2.8.0 已提交；2.9.2 未真机复验 indoor/高架/隧道。

### MAP-04 搜索排序/精准度

- 现象（2026-11-19 真机）：
  1. 搜“健身房”，1km 内的目标没有排在前面，几百公里外另一个城市的健身房排在前面，要拉到列表底部才看到近的；
  2. 搜“充电”，2.3km 的结果排在 1.1km 的结果之前；对“充电”这种目的地类型高度相关、范围很广的关键词，用户预期**距离优先于泛相关度**。
- 当前实现：`NavSearchScreen` 将 nearby（距离升序）与 nationwide suggestion 合并；本地噪声时全国结果置顶；合并上限 30。代码的具体排序权重需在修复时再核对。
- 影响：跨城能力可用，但“附近优先”的产品预期不成立；驾驶场景下会误导用户选远处地点。
- 状态：✅ **已真机验收通过（2026-12-05，`e2106a9`）**：双模式排序（地标缩写尊重百度顺位并降权未请求附属子点、泛品类距离优先）+ 子 POI 芯片 + 18 条搜索单测。

## 4. 工程/配置/安全

### ENG-01 版本控制/基线

- 当前分支 `main`（**v3.0.0 / 38 发版准备**，功能代码至 `00f59f7`）；历史发行 tag `v2.9.5`（`d589dcd`）/`v2.9.4`/`v2.9.3`/`v2.9.2`；本机另有 `backup/full-audit-20261203`。
- 状态：✅ 2.9.2 起已纳入规范 Git 提交（历史未提交风险已消除）。

### ENG-02 APK 含密钥

- `BuildConfig.HORIZON_AK` / `MIMO_API_KEY` 来自 `local.properties`，会进 APK。
- 状态：ℹ️ 已知安全事实；APK 不能外发。

### ENG-03 旧 `directAk` 可能覆盖新默认

- `SettingsRepository` 的 `directAk` 优先读 noBackup 的已保存值，再回退 `BuildConfig.HORIZON_AK`；设置页已无 AK 输入。
- 状态：✅ **已补重置入口（Q-25/E03）**：设置→关于“重置巡航 AK 为内置”；旧设备切源待日常观察。

### ENG-04 `MapSceneController.applyNaviZoom()` 未被调用

- 该方法仍存在，但 start 不再调用；当前使用 `MapScreen` 的 `newLatLngZoom(17.5)`。
- 状态：❓ 技术债/死代码；不要在没有真机证据时重新接入。

### ENG-05 2.9.2 日志与代码冲突

- 日志 §6/§7.5/§7.6 说导航地图红绿灯/只显主路线“未启用”；当前代码已调用两者。
- 状态：❌ 文档一致性问题；已在 OPEN_QUESTIONS 记录。代码事实优先，效果待真机。

## 5. 已确认不是问题 / 已回退

- 2.9.1 地图重建：已回滚，见 NAV-03。
- 2.9.3 `ADD_MAP=true` 最小验证：五类问题，已作废/留档；不是当前基线。
- 2.10.0 独立 `NavActivity`：已回退/留档；不是当前基线。
- “导航闪退无栈”的根因：RxJava 1.x 缺失；2.4.1 已修，`NaviSdkDependencyTest` 守护。不要把 `add_map`/SUCCESS 时序重新当根因。
- 车道 drawable 映射：2.9.0 已用纯函数+单测修正；不是“当前未修”。

## 6. 冻结前的验收顺序（仅历史参考）

1. 退出导航复位（NAV-02）与白屏（NAV-03）；
2. 默认比例尺/车标（NAV-04）；
3. 导航原生红绿灯/备选路线（NAV-05/06）——同时确认是否重复/副作用；
4. 2.3.9 红绿灯倒计时/胶囊（CRUISE-01）；
5. 区间/800m（CRUISE-03/04）；
6. 搜索排序/路线 fit（MAP-04/02）；
7. 定位三级（LOC-01）。

> 2026-11-19 起用户明确不修补 Bug；以上顺序只说明当时的验证计划，不代表现在要继续修。
