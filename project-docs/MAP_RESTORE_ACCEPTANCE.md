# 地图叠加层与导航状态恢复验收（2.9.3）

> 目的：覆盖“退出真实导航后地图/叠加层没有恢复”这一组已知问题。  
> 这组不是新的 VA，也不与 M03 搜索预览清理混为一谈：M03 只覆盖“搜索预览返回”，本清单只认真实 guide 的启动/退出/再启动。
>
> 2026-11-22 更新：已按 `carnavi-9.0.2` 的 javap 证据补 `clearRouteLayer`、POPUP/ROUTE_SPEC/UGC 层清理、POI/交通恢复；`onlyMainRoute` 仍返回 null，未解决，详见 §1.1。

## 1.1 AAR 签名证据（`carnavi-9.0.2.aar` / `javap`）

- `IBNMapManager` 有 `void clearRouteLayer()`；实现 `BNOuterMapViewManager.clearRouteLayer()` 调用 `BNRouteGuider.removeRoute(0)` + `BNMapController.showCarResultLayer(false)`。这是官方路线层清理入口。
- `BNMapController` 有 `boolean clearLayer(int)`、`boolean showLayer(int,boolean)`、`void showTrafficMap(boolean)`、`void setMapPoiScene(boolean)`、`boolean setDayNightMode(int)`。
- `MapParams.Const.LayerType`：POPUP=11、ROUTE_SPEC=13、AVOIDLINE=17、UGC_Popup=31、UGC_ReRoute_Popup=32、ROUTE_UGC=6016；这些是原生气泡/对比层，不是主干路线层 10。
- `IBNRouteGuideManager` / `IBNRoutePlanManager` **没有** clear-route-result / only-main 的公开方法；`BNRouteGuider.setIsOnlyDisplayMainRoute(boolean)` 是内部入口，且返回 boolean（`mGuidanceControl==null` 时为 false），不会返回 null。当前日志的 null 指向 `getInstance()`/调用异常，已加异常日志。

## 1.2 代码检查结论

| 检查点 | 现有实现 | 当前判断 |
|---|---|---|
| 退出后恢复白底 2D | `restoreCruiseScene()` 调 `setMap2DLook(true)`、`setDayNightMode(2)`、关车标/终点/route；新增 `IBNMapManager.clearRouteLayer()`、`showTrafficMap(false)`、`setMapPoiScene(true)`、`showLayer(POI/POI_BKG/BASE_POI,true)`；`MapScreen` 再设 `MAP_TYPE_NORMAL`、`showMapPoi(true)`、`traffic=false`、`overlook/rotate=0` | 代码已补真实清理 API；**待真机截图**。`layerMode=0->0` 本身不是错误：导航期间就是 BROWSE_MAP，路线/气泡是独立 layer |
| 路线/候选/限速/电子眼叠加清理 | `stop()` 重置 `_state=NavUiState()`、清 `routePaths/_routeTabs/_selectedRouteIndex`；restore 调 `clearRouteLayer()` 并逐层 `clearLayer(POPUP/ROUTE_SPEC/AVOIDLINE/UGC_Popup/UGC_ReRoute/ROUTE_UGC)` | 代码已补；退出后仍需看原生气泡是否消失。巡航限速/相机是道路数据，退出后仍显示属正常 |
| 主页与小地图同步 | 主页角标与展开地图共用同一个 `TextureMapView`（`MapTransitionLayer`），不是两套地图 | 架构上不会出现两套状态；仍需视觉确认缩放/2D/路线残留 |
| 导航中只显示主路线 | `applyNaviDisplaySettings(true)` 设置 `setIsOnlyDisplayMainRoute(true)`；`onCreate` 前、`onStart` 后、`selectRoute` 激活态都调用 | **未解决/待证据**：真实日志三次仍 `result=null`，说明 `BNRouteGuider.getInstance()` 或方法本身抛异常，不是“false”。已加异常日志；AAR 中该方法在 `mGuidanceControl==null` 时返回 false，返回 null 只可能来自 `getInstance`/异常。需下一次真机日志定位；不能靠加延迟重试 |
| 退出后立即再导航 | `stop()` 移除 guide view、`sceneRevision++`；`MapScreen` 的 reset effect 新增 `navActive` 守卫，避免旧 reset 把新导航拉回主页视角 | **已修**：旧 reset 不再覆盖新会话；需真机做 2 秒内重进测试 |
| 连续启动/退出污染 | `plan()` 清旧 routes/tabs；`stop()` 清 state/route 会话；600ms verify 由 `guideSession` 保护（N04）；地图 view 一次性 destroy（M01） | 2 次会话已见 create/destroy 1:1；需 3 次以上连续循环 + 截图 |

### 明确不成立的说法

- **“M03 已验证 = 真实导航退出已清理”不成立。** M03 只验证搜索预览返回时 `clearPreviewRoute()`。
- **“N06/N07 代码/单测通过 = 地图视觉已恢复”不成立。** 这两项是回调线程/宿主 detach，不覆盖 GL 场景、图层或相机。
- **“restore 调用存在 = 恢复生效”不成立。** SDK 可能异步重写场景，必须在退出后 0s/2s/下次启动前分别看屏幕。

## 2. 道路验收步骤（一次连续完成）

准备：debug 包、已授权定位；开始前记录时间；每步截图（导航中、退出瞬间、退出后 2 秒、再次进入后）。

### MAP-01 白底 2D 恢复

1. 真实导航进入 3D/导航配色，截图。
2. 点“退出”，立即截图；2 秒后再截图。
3. 通过：地图为白底普通 2D，无倾斜/旋转，无导航配色；日志含
   `restore(pre-destroy|post-destroy|verify) ... map2d=true mapDay=true routeClear=true popup=[...] trafficOff=true poi=true poiLayers=[...]`
   和 `[MAP] reset after nav applied=true`；POI 标注应重新出现，绿色导航路况边线消失。
4. 失败：仍是黑色/3D/导航配色，或 home 与小地图只有一个恢复。

### MAP-02 导航叠加清理

1. 导航中记录：主路线、候选路线、转向卡、限速/电子眼、终点 pin。
2. 退出后检查：主路线/候选线/转向卡/导航限速/电子眼/终点 pin 全部消失。
3. 注意：巡航道路限速、相机、红绿灯可以继续显示，这是 cruise 数据，不是导航 HUD 残留。
4. 通过：截图无导航专属元素；`_state` 已重置（HUD 消失）。

### MAP-03 主页与小地图同步

1. 退出后看主页右上角小地图：白底 2D、无路线、无终点 pin。
2. 展开全屏地图：同样状态；再收起。
3. 通过：两处一致，无一个小地图仍是导航场景。

### MAP-04 候选路线消失

1. 选一个多方案目的地，开始导航；确认 HUD 有候选 tab。
2. 观察地图：只应显示当前主路线，不应同时画多条候选线。
3. 点另一个候选 tab；旧主路线应立即消失，只保留新主路线。
4. 通过：日志 `displaySettings onlyMainRoute=true result=<非 null>`；截图只有一条路线。
5. 失败：`result=null` 或旧候选线仍在，记录日志与截图。

### MAP-05 退出后立即再导航

1. 退出导航，2 秒内重新选目的地并开始。
2. 通过：地图正常绘制（无黑屏/白屏/不加载），新路线可见，旧路线/旧终点不出现。
3. 日志允许出现 `[MAP] reset skipped: nav active`（说明旧 reset 没抢新会话）；必须出现新的 `GUIDE started`。
4. 失败：黑屏/白屏、地图不加载、旧路线残留。

### MAP-06 连续 3 次启动/退出

1. 连续执行 导航→退出→再导航→退出→再导航→退出（可在同一地点反复算路）。
2. 每次退出后截图，检查 MAP-01/02/03；每次进入检查 MAP-04/05。
3. 通过：`[MAPVIEW] create/destroy` 每个 view 1:1；无旧路线、旧终点、旧 3D/夜间场景污染；第 3 次仍能正常绘制。

## 3. 仍需真机确认的点

- `restoreCruiseScene` 的 `post-destroy`/600ms `verify` 之后，SDK 是否还会异步恢复导航场景（当前只有一次 verify）。
- 候选路线是否只有 `LAYER_TYPE_ROUTE` 一层；若 SDK 还有 comparison/alternative 层，`showLayer(ROUTE,false)` 可能不够。
- 主页夜间偏好与 `restore` 固定 `STYLE_MAP_DAY` 的差异是否符合预期（当前主页本身按白底设计）。
- 连续循环中的 native 资源/GL 状态（M02/O02）不是本清单能替代的。

## 4. 验收记录模板

| 项 | 时间 | 截图/日志 | 结果 | 备注 |
|---|---|---|---|---|
| MAP-01 |  |  |  |  |
| MAP-02 |  |  |  |  |
| MAP-03 |  |  |  |  |
| MAP-04 |  |  |  |  |
| MAP-05 |  |  |  |  |
| MAP-06 |  |  |  |  |
