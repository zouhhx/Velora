# 地图叠加层与导航状态恢复验收（v2.9.3/v2.9.4）

> 目的：覆盖“退出真实导航后地图/叠加层没有恢复”这一组已知问题。  
> 这组不是新的 VA，也不与 M03 搜索预览清理混为一谈：M03 只覆盖“搜索预览返回”，本清单只认真实 guide 的启动/退出/再启动。
>
> 2026-11-22 最终状态：MAP-02/MAP-05 已验证；MAP-01 经 9.0.2 复测确认公开复位 API 无法恢复 POI/单指拖动，结项为 SDK 边界；MAP-04 因 JNI 缺失关闭。v2.9.4(36) 为当前稳定基线，不再改本组代码。

## 1.1 AAR 签名证据（`carnavi-9.0.2.aar` / `javap`）

- `IBNMapManager` 有 `void clearRouteLayer()`；实现 `BNOuterMapViewManager.clearRouteLayer()` 调用 `BNRouteGuider.removeRoute(0)` + `BNMapController.showCarResultLayer(false)`。这是官方路线层清理入口。
- `BNMapController` 有 `boolean clearLayer(int)`、`boolean showLayer(int,boolean)`、`void showTrafficMap(boolean)`、`void setMapPoiScene(boolean)`、`boolean setDayNightMode(int)`。
- `MapParams.Const.LayerType`：POPUP=11、ROUTE_SPEC=13、AVOIDLINE=17、UGC_Popup=31、UGC_ReRoute_Popup=32、ROUTE_UGC=6016；这些是原生气泡/对比层，不是主干路线层 10。
- `IBNRouteGuideManager` / `IBNRoutePlanManager` **没有** clear-route-result / only-main 的公开方法；`BNRouteGuider.setIsOnlyDisplayMainRoute(boolean)` 是内部入口，且返回 boolean（`mGuidanceControl==null` 时为 false），不会返回 null。当前日志的 null 指向 `getInstance()`/调用异常，已加异常日志。

## 1.2 代码检查结论

| 检查点 | 现有实现 | 当前判断 |
|---|---|---|
| 退出后恢复底图/POI/手势 | 同上，已调 `setNaviMapMode(NORMAL)`、`handleMapThemeAndScene(1)`、`resetMapOverlays()`、`clearRouteLayer()`、POI/交通层；`MapScreen` 再设 `MAP_TYPE_NORMAL`、`showMapPoi(true)`、`traffic=false` | **已关闭：SDK 边界**。2026-11-22 14:51 三次 restore 均 `mapModeNormal=true themeScene=true overlays=true`，但 POI/单指拖动仍不恢复 |
| 路线/候选/限速/电子眼叠加清理 | `stop()` 重置 `_state=NavUiState()`、清 `routePaths/_routeTabs/_selectedRouteIndex`；restore 调 `clearRouteLayer()` 并逐层 `clearLayer(POPUP/ROUTE_SPEC/AVOIDLINE/UGC_Popup/UGC_ReRoute/ROUTE_UGC)` | **已验证**（2026-11-22）：`routeClear=true popup=[true×6] trafficOff=true`；巡航限速/相机仍显示属正常 |
| 主页与小地图同步 | 主页角标与展开地图共用同一个 `TextureMapView`（`MapTransitionLayer`），不是两套地图 | 架构上不会出现两套状态；仍需视觉确认缩放/2D/路线残留 |
| 导航中只显示主路线 | `setIsOnlyDisplayMainRoute` 已移除 | **关闭：SDK 9.0.2 .so 未实现 JNI**，真机 `UnsatisfiedLinkError`；接受现状，不再验收 |
| 退出后立即再导航 | `stop()` 移除 guide view、`sceneRevision++`；`MapScreen` 的 reset effect 新增 `navActive` 守卫，避免旧 reset 把新导航拉回主页视角 | **已验证（2.9.4 冒烟）**：短时二次导航正常 |
| 连续启动/退出污染 | `plan()` 清旧 routes/tabs；`stop()` 清 state/route 会话；600ms verify 由 `guideSession` 保护（N04）；地图 view 一次性 destroy（M01） | 2 次会话已见 create/destroy 1:1；需 3 次以上连续循环 + 截图 |

### 明确不成立的说法

- **“M03 已验证 = 真实导航退出已清理”不成立。** M03 只验证搜索预览返回时 `clearPreviewRoute()`。
- **“N06/N07 代码/单测通过 = 地图视觉已恢复”不成立。** 这两项是回调线程/宿主 detach，不覆盖 GL 场景、图层或相机。
- **“restore 调用存在 = 恢复生效”不成立。** SDK 可能异步重写场景，必须在退出后 0s/2s/下次启动前分别看屏幕。

## 2. 道路验收步骤（一次连续完成）

准备：debug 包、已授权定位；开始前记录时间；每步截图（导航中、退出瞬间、退出后 2 秒、再次进入后）。

### MAP-01 底图/POI/手势（已结项：SDK 边界）

- 2026-11-22 14:51 复测日志：
  - `restore(pre-destroy/post-destroy/verify) mapModeNormal=true themeScene=true overlays=true routeClear=true popup=[true×6] trafficOff=true poi=true poiLayers=[true×3]`；
  - 退出后 4 次 `[GESTURE] down scrollWas=true forced=true now=true`，但底图无 POI、单指拖动无效。
- 结论：`BaiduMapSDK_Map-Navi:9.0.2` 在 `ADD_MAP=false` 共享引擎下，公开的 mode/scene/overlay 恢复 API 均返回成功但视觉状态不恢复；按总报告 §12.2 不重建 TextureMapView，接受为 SDK 边界。
- 不再执行该项验收，也不再加延迟/重复调用。

### MAP-02 导航叠加清理

1. 导航中记录：主路线、候选路线、转向卡、限速/电子眼、终点 pin。
2. 退出后检查：主路线/候选线/转向卡/导航限速/电子眼/终点 pin 全部消失。
3. 注意：巡航道路限速、相机、红绿灯可以继续显示，这是 cruise 数据，不是导航 HUD 残留。
4. 通过：截图无导航专属元素；`_state` 已重置（HUD 消失）。

### MAP-03 主页与小地图同步

1. 退出后看主页右上角小地图：白底 2D、无路线、无终点 pin。
2. 展开全屏地图：同样状态；再收起。
3. 通过：两处一致，无一个小地图仍是导航场景。

### MAP-04 候选路线消失（已关闭，不再验收）

- 真机已捕获 `UnsatisfiedLinkError: JNIGuidanceInterface.setIsOnlyDisplayMainRoute(long, boolean)`；
- `carnavi:9.0.2` 的 native .so 没有该 JNI 实现，Java 层方法存在但不可用；
- 已移除调用，避免每次启停抛异常；接受 SDK 现状，不再以“单候选线”为验收条件。

### MAP-05 退出后立即再导航

1. 退出导航，2 秒内重新选目的地并开始。
2. 通过：地图正常绘制（无黑屏/白屏/不加载），新路线可见，旧路线/旧终点不出现。
3. 日志允许出现 `[MAP] reset skipped: nav active`（说明旧 reset 没抢新会话）；必须出现新的 `GUIDE started`。
4. 失败：黑屏/白屏、地图不加载、旧路线残留。

### MAP-06 连续 3 次启动/退出

1. 连续执行 导航→退出→再导航→退出→再导航→退出（可在同一地点反复算路）。
2. 每次退出后截图，检查 MAP-02/03（MAP-01 已结项）；每次进入检查 MAP-05。
3. 通过：`[MAPVIEW] create/destroy` 每个 view 1:1；无旧路线、旧终点、旧 3D/夜间场景污染；第 3 次仍能正常绘制。

## 3. 仍需真机确认的点

- `restoreCruiseScene` 的 `post-destroy`/600ms `verify` 之后，SDK 是否还会异步恢复导航场景（当前只有一次 verify）。
- 候选路线是否只有 `LAYER_TYPE_ROUTE` 一层；若 SDK 还有 comparison/alternative 层，`showLayer(ROUTE,false)` 可能不够。
- 主页夜间偏好与 `restore` 固定 `STYLE_MAP_DAY` 的差异是否符合预期（当前主页本身按白底设计）。
- 连续循环中的 native 资源/GL 状态（M02/O02）不是本清单能替代的。

## 4. 验收记录模板

| 项 | 时间 | 截图/日志 | 结果 | 备注 |
|---|---|---|---|---|
| MAP-01 | 已结项（SDK 边界，见 14:51 日志） | — | 不通过视觉，接受 | — |
| MAP-02 | 已验证（`routeClear=true` + `popup=[true×6]` + `trafficOff=true`） | — | 通过 | 2.9.4 冒烟 |
| MAP-03 | 共用 TextureMapView，未单独截图 | — | 历史残余 | — |
| MAP-04 | 已关闭（SDK 9.0.2 无 JNI 实现） | — | — | — |
| MAP-05 | 已验证（短时二次导航正常） | — | 通过 | 2.9.4 冒烟 |
| MAP-06 | 未做 3 次循环 | — | 保留残余 | — |
