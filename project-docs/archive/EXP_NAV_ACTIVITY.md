# EXP_NAV_ACTIVITY.md — B 方案独立 NavActivity 空壳实验

> 分支：`exp/nav-activity`（基于 `main` / v2.9.4，HEAD `5017528`）。
> 状态：**已结项（2026-11-29）— 架构硬边界导致失败；NavActivity 实验代码已清理，不合并主线。**
> 审计总报告 `VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` 保持只读。
>
> **最终结论：即使补上 `externalLocation(true)`，百度原生 MapView 依然不工作；退出时即使调用 `restoreCruiseScene`，主屏 `TextureMapView` 依然无法恢复样式 A。未来禁止在这个方向（共享 native engine + 独立 NavActivity + 不重建 TextureMapView）重蹈覆辙。**
>
> 唯一有效产出已提纯到 `main`：定位数据流稳定化 + 速度计 `AnimatedVisibility` 动效；`SpeedGauge` 布局/字号/字重/颜色未改。

## 1. 本轮只验证什么

1. 独立 `NavActivity` 内，百度 9.0.2 自带导航地图是否支持**单指拖动**（`NAV-01`）。
2. 退出 `NavActivity` 回到 `MainActivity` 地图页后，底图 **POI 与单指拖动是否 100% 完好**（`MAP-01`）。
3. 连续进出导航 **3 次**，是否卡顿、白屏、无图或闪退（`O02` / 2.10.0 旧风险）。

## 2. 本轮刻意不做

- 不迁 `NavHud`、自定义 TTS、路线对比、电子眼/红绿灯自定义胶囊；
- 不写主屏 `TextureMapView` 的相机/图层；退出时只通过 `MapSceneController` 清共享引擎的路线/场景，不重建主屏地图；
- 不重建、不销毁主屏 `TextureMapView`；
- 不把 guide view 藏在主屏地图下面，也不设置 `isClickable/isFocusable=false`；
- 不做自动化在线 API 探测。真人点一次导航会产生正常的百度算路请求。

## 3. 代码入口

- `ui/nav/NavActivity.kt`：独立 Activity，`ADD_MAP=true`，只托管 SDK guide view；`onStart/onResume` 前要求宿主 RESUMED 且视图已布局；`onDestroy` 做 `onPause → onStop → onDestroy(false)` 并移除 guide view。
- `ui/screen/CruiseScreen.kt`：`MapChromeHost` 在路线就绪后启动 `NavActivity`；返回时清掉主屏预览路线。原 `BaiduNavSource.startGuide()`（`ADD_MAP=false`）保留但本实验不走。
- `AndroidManifest.xml`：注册 `.ui.nav.NavActivity`，`exported=false`。

## 4. 安装与进出

```powershell
adb install -r <工作区>\Velora-exp-nav.apk
```

1. 打开 Velora，进入完整地图页（右上角迷你地图）。
2. 搜索目的地 → 选中 → 等路线预览出现。
3. 点「开始导航」→ 应进入一个**独立全屏导航页**，只有百度原生导航 UI/地图。
4. 在导航页内单指拖地图；再双指缩放/旋转。
5. 按系统返回键退出导航 → 回到主屏地图页。
6. 在主屏地图页检查：底图 POI 是否正常、单指拖动是否正常、是否仍是 3D/导航配色/残留路线。
7. 重复 2–6 共 3 次，记录每次是否卡顿、白屏、无图或闪退。

## 5. 判定口径

| 指标 | 通过 | 失败信号 |
|---|---|---|
| 导航中单指拖动 | 单指可平移；松手后 SDK 自行回正/跟随 | 单指无反应，仅双指有效 |
| 退出后主屏地图 | POI 正常、单指可拖、2D 浅色、无导航路线/图钉 | 仍 3D/导航配色、无 POI、单指拖不动、路线残留 |
| 连续 3 次 | 每次都能进入、绘制、退出；无明显卡顿/闪退 | 第二次/第三次白屏、无图、严重卡顿、native 崩溃 |

> 如果第一次退出后主屏地图就仍是导航场景，说明“独立 Activity 隔离”没有解决 `MAP-01`，不要进入第二阶段；先强制停止 App 恢复，再导出日志。

## 6. 日志

- 关键 tag：`[EXP]`（空壳生命周期）、`[GESTURE]`（单指触摸/滚动开关）、`[MAPVIEW]`（create/destroy）、`[SCENE]`（如出现）。
- 退出后可在设置 → 诊断 → 导航诊断/导出日志导出 `nav-trace.log`；或 adb 拉取应用 `files/diag/nav-trace.log`。
- 记录每次进出时间点、是否白屏/无图/卡顿、是否 native 闪退。

## 7. 构建与产物（2026-11-29 修复后）

- JVM：**193 / 0 failures / 2 skipped**（首轮 188 + 5 条定位质量/合成速度测试）。
- `lintDebug`：**0 errors**。
- `assembleDebug`：成功。
- 实验包：`<工作区>/Velora-exp-nav.apk`；127,485,066 bytes（121.58 MiB）；SHA-256 `5f92eae71f06690cf2b98d6dd8eccc2f779ceae441300a73d0102136cc53810d`。
- 签名：Android Debug 证书 SHA-256 `18fcfbb0c08687a5f5995d56c5a97dfa67d8e2d58005d1d142cb50c3029f31bd`；`dist/Velora-preview-debug.apk` 未覆盖（仍为 `e0b34d1e…`）。

## 8. 下一阶段门槛

只有三项真机指标全部通过，才讨论把自定义 HUD/语音/路线选择逐步迁入 `NavActivity`。任何一项失败，先保留空壳日志，不进入正式迁移。

## 9. 2026-11-29 首轮真机回归与修复

### 9.1 真机发现

1. `NavActivity` 的 HUD/路牌/车道正常，但上屏地图停在北京市，手动拖到当前位置也没有路线绘制。
2. 退出 `NavActivity` 后主屏没有回到样式 A，而是样式 B，并叠加了刚刚导航的路线；单指拖动仍不可用。
3. 室内静置时速度计提前出现，并显示 2/3/5 km/h 漂移；用户同时感觉“0”字重变粗、仪表出现动画生硬。

### 9.2 根因

- **地图卡北京**：`ADD_MAP=true` 时 guide 使用百度 outer navi `MapView`。首轮只把 guide view 加进 `FrameLayout`，没有检查/挂载 `getMapManager().getMapView()`；更关键的是 `setMyLocationData` 之前没有调用 `BaiduNaviManagerFactory.getBaiduNaviManager().externalLocation(true)`，SDK 的 `l.j()` 为 false，所有定位喂入都被 `not use extra loc` 丢弃。HUD 回调正常，但地图相机/车标停在 SDK 默认北京，路线在视野外。
- **退出污染**：native 地图引擎是进程级共享的。`MapSceneController` 调的是导航引擎 `BNMapController`/`NavMapManager`，能清掉全局路线层，但控制不了主屏 `TextureMapView`（map SDK view）的 POI/2D/手势 scene。独立 Activity 只隔离了 view/window，没有隔离 native engine；所以路线能抹掉，样式 B 仍在。`MapScreen` 的 `setMapType/showMapPoi/setMapStatus` 返回成功也不足以恢复。`MAP-01` 未解决。
- **室内假速度**：`LocationQuality` 只按 `GPS/FUSED + accuracy + speedAccuracy` 放行速度，FUSED 在室内可给出 2–5 km/h 的融合速度；另外 `getLastKnownLocation` 的缓存 seed 带着原始 speed，App 刚启动时仍可能落在 3 s 速度窗口内。
- **字体/动画**：`SpeedGauge` 代码未改（仍是 `FontWeight.Light`），首轮调用点仍是 `if (state.showSpeed)`，本身没有入场动画。首轮问题是 `showSpeed` 在室内被错误置 true，仪表以 0 km/h 从启动就存在，视觉上像“字重变粗、动画消失”。二轮获用户特批，仅在调用点外包 `AnimatedVisibility` 加淡入/缩放/淡出，未改布局、字号、字重、颜色。

### 9.3 本轮修复

- `GpsSample` 增加 `satelliteCount/hasSatelliteCount`；`MultiSourceLocationSource` 从 `Location.extras["satellites"]` 读取，并给缓存 seed 去掉 speed。
- `LocationQuality.canShowSpeed`：FUSED 没有卫星信息一律不显示速度；有卫星信息时少于 4 颗也不显示；GPS 没有 extras 时保留旧兼容。
- `MultiSourceLocationSource.emitBest`：不再在 FUSED/GPS 之间来回切换整个样本（这是 UI 频繁重组/卡顿的来源）；保持稳定位置样本，只把 GPS 的 speed 字段合成进 FUSED 样本，并标记 `speedFromGnss`。
- `LocationRepository`：`accuracyM` 按 5m 量化；`ageMs` 单独变化不再发布新 status，避免 1–2 Hz 的无效下游 combine。
- `NavActivity`：检查 `getMapManager().getMapView()` 是否在宿主内，不在则放到 host 索引 0（guide HUD 下方）；**先调用 `BaiduNaviManagerFactory.getBaiduNaviManager().externalLocation(true)`**，否则 `setMyLocationData` 因 `l.j()==false` 直接丢弃。随后把 `LocationRepository` 的有效 fix 通过 `setMyLocationData`（WGS84）喂给导航地图，并在首个有效 fix 时用 `BNMapStatus`（BD09）把相机拉出北京；退出时 `externalLocation(false)`。
- `NavActivity.onDestroy`：`restoreCruiseScene("exp-pre-destroy")` → guide 销毁 → `detach(host)` → `restoreCruiseScene("exp-post-destroy")` → `NavSceneRevision.bump()`。**这只能清路线/导航叠加，不能把主屏 TextureMapView 的 POI/2D/手势 scene 复位成样式 A；样式 B 仍会保留，`MAP-01` 未解决。**
- `NavSceneRevision` 抽为进程级 StateFlow，`BaiduNavSource.stop()` 与实验 Activity 共用同一条复位信号。
- 前端唯一获授权改动：`CruiseContent` 的 `GaugeWithSign` 外包 `AnimatedVisibility`，使用与右上角小地图同源的 `fadeIn(434ms)+scaleIn(620ms, 0.98)` / `fadeOut(300ms)+scaleOut(420ms)`；`SpeedGauge` 布局、字号、字重、颜色未改。

### 9.4 复测重点

- 进导航后看 `[EXP] naviMap attached=... inHost=... parent=...`、`[EXP] map +2s lat/lng/level`、`[EXP] first navi fix ...`；地图应离开北京并出现路线。
- 退出后看 `[SCENE] restore(exp-pre-destroy)` / `restore(exp-post-destroy)`，再检查主屏是否回到样式 A、路线是否消失、单指是否恢复。
- 若路线消失但 POI/单指仍不恢复，说明 `MAP-01` 的 SDK 边界仍在；本轮不能宣称隔离成功。
- 室内静置：速度计应保持隐藏；若仍出现，导出 `nav-trace.log` 并记录定位来源/卫星数。

### 9.5 结论（2026-11-29 真机复测）

- **独立 `NavActivity` 只隔离了 view/window，没有隔离百度 native 地图引擎。** 退出后主屏仍是样式 B；`MAP-01` 没有解决。
- `MapSceneController` 是导航引擎 API；它能清全局路线层（所以路线消失），但控制不了主屏 `TextureMapView` 的 POI/2D/手势 scene。`MapScreen` 的 map SDK 复位调用返回成功也不足以恢复。**不再把“清路线”写成“场景已复位”。**
- 当前约束（不重建 `TextureMapView`、不改包名/签名、不换导航 SDK）下，B 方案无法解决 `MAP-01`。真要解决只能重新立项：独立进程隔离导航引擎、换导航实现，或接受重建地图的风险（当前明确禁止）。
- 本轮保留 `NavActivity` 空壳仅用于验证“地图卡北京”与 `externalLocation` 链路；不再把它当作 `MAP-01` 的修复方案。

## 10. 结项归档（2026-11-29）

- **结论：B 方案失败，`MAP-01` 仍是架构硬边界。**
- 已确认 `externalLocation(true)` 后，百度原生 MapView 依然不工作；`[EXP]` 日志链路无法改变 guide 地图与主屏 `TextureMapView` 共用 native engine 的事实。
- 已确认退出时 `restoreCruiseScene` 只能清全局路线/导航叠加，不能把主屏 `TextureMapView` 的 POI/2D/手势 scene 恢复成样式 A。
- **未来禁止**：在“不重建 `TextureMapView` + 共享 native engine”的前提下，再次尝试用独立 `NavActivity`、`externalLocation`、`restoreCruiseScene` 或延迟清理来修 `MAP-01`。如要重启，必须重新立项“独立进程隔离”或“换导航实现”，并重新验收。
- `exp/nav-activity` 分支不再合并；NavActivity 相关实验代码从分支 tip 清理，保留本归档文档与失败记录。
- 有效代码已提纯到 `main`：`emitBest` 稳定样本 + GPS 速度合成、`accuracyM` 5m 量化、`ageMs` 不单独发布 status、速度计 `AnimatedVisibility` 动效。`SpeedGauge` 布局/字号/字重/颜色未改。
