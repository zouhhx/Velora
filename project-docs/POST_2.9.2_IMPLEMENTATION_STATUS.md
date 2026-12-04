# POST_2.9.2_IMPLEMENTATION_STATUS.md

> 从 **v2.9.2** 起的长期累计实施记录。不是 v2.9.3 专属文件，后续版本继续在本文件追加，不重建、不清空。
>
> 代码基准：起始 `main` / `v2.9.2` HEAD `6cbbb45`，应用代码基线 `bbdc2a6`，`versionCode=34`。
>
> 问题基准：[`archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`](archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md)（只读）。通过 `VA-*` 编号逐一对应。
>
> 历史归档：v2.9.2 至 v2.9.5 封版前的实施详情（原 §3–§31）已完整归档至 [`archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md`](archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md)；本文件保留 §1 状态口径、§2 全量批次总览（B1–B12）及自 v2.9.5 起的最新记录（§32 起）。
>
> 最近更新：**2026-12-04（`main` HEAD `9db33d5`，在 `v2.9.5` 基础上累计完成四模块全量 Bug 审计分批合并、设置页重构与独立 Activity 化、全局外观模式与百度导航夜间防眩目改造，见 §32–§35）**。**代码修改不等于问题解决；未执行的测试不记为通过。**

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
| B12 | `9db33d5`（`main` 当前 HEAD，2026-12-04） | 百度 Map-Navi 9.0.2 日夜机制字节码排查；设置页改为全局「外观模式」（跟随系统/浅色/深色）+ 导航夜间防眩目联动；修复 `TextureMapView` 底图主题控制链、零百页与核心 UI 深色适配 | JVM `210/0/2`（含新增 6 条 `ThemePolicyTest`）；lint 0 errors；`assembleDebug` 成功 | 待真机复测 |


> **历史详情索引**：§3–§31（B1–B8、v2.9.2–v2.9.5）已移至 [rchive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md](archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md)。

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
- 阶段产物：`D:/1/Velora-batch4-final-debug.apk`（SHA-256：`945BB7B9...`，`dist/Velora-preview-debug.apk` 未覆盖）。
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
- 产物：`D:/1/Velora-settings-ui-debug.apk`（SHA-256：`7A03EF8C0858E7ACE082686A0ECEAC7070FE8C27A35868CD1CAC4FB2234B6B9F`，并已上传 Google Drive `1XvW_WRK855R27m3OkSP1TFRsAMdfYlY6`）。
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
- **最新测试包**：`D:/1/Velora-theme-night-nav-debug.apk`（SHA-256：`A1B0B4BBC720D2874C86006D02BD89503D5DA0701A6FFD40BCC9EFF3B9BCEDC2`；`dist/Velora-preview-debug.apk` 未覆盖）。
- **待真机验证清单（以下均属“代码已改，待真机”，尚未签收）**：
  1. **外观模式切换与冷启动恢复**：设置页切换 `深色模式` / `浅色模式` / `跟随系统` 立即生效；杀进程重启后保持上次选择；主页/设置页/数据服务页/零百加速页/搜索页/弹窗无硬编码白底或低对比度文字。
  2. **深色模式白天导航**：白天切 `深色模式` 进入导航，确认百度底图真正呈深色底板（不再白底），退出导航后巡航地图保持深色。
  3. **浅色/浅色系统夜间防眩目**：将手机时间设为 18:00–06:00（或夜间实测），在 `浅色模式` 下软件与巡航地图保持浅色；进入导航自动切深色底图 + 深色 `NavHud` + 浅色状态栏图标；退出导航立即恢复浅色。
  4. **独立 Activity 转场流畅度**：地图 ↔ 设置 ↔ 数据服务 / 零百加速 / 诊断页均与原生转场一致且不掉帧，返回设置页保持滚动位置。
  5. **全量修复回归**：退出导航后底图 POI 与单指拖动恢复、导航中单指拖动不瞬移跳中、无备选气泡、导航闲置 >3 分钟不闪退、HTTP 巡航车道与区间平均圆盘、设置页 GitHub 链接跳转。
