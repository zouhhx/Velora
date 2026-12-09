# HANDOFF.md — Velora 开发交接基线（v3.0.0 / versionCode 38）

> 版本：`app/build.gradle` = **3.0.0 / versionCode 38**；发行 tag **`v3.0.0` → `069c57f`**（v3.0.0 发版提交，GitHub Release 已上线），基于历史 tag `v2.9.5` / `d589dcd` 累计完成 B9–B19 共 11 批演进；`2.10.0` 按既定规则跳过。
> 产物：公开发布包 `Velora-v3.0.0-public.apk`（已上传 GitHub Release `v3.0.0` 存档，本地已清理，`124,083,369` bytes / 118.34 MiB，SHA-256 `256EFBA87F567FF532C6F2026E151441BDBEA5987EA24D81B4B94BBA443A4BB5`，`debuggable=false`，已内置地图 AK + 服务端 `HORIZON_AK` + MiMo Key 以支持开箱即用，不含 `HORIZON_SK` 与任何 Debug 诊断/演示页，签名 SHA-1 不变，**不纳入 Git**）；本机调试包按需由 `gradlew.bat assembleDebug` 生成（`app/build/outputs/apk/debug/app-debug.apk`，含 `local.properties` 凭据，**不外发**）；`dist/Velora-preview-debug.apk` 仍为 `b81fd2b` 产物未覆盖。
> 自动化：JVM **308 / 306 passed / 0 failures / 2 live skipped**（按源码统计 `@Test`：`app/src/test` 304 + `app/src/testDebug` 4）；`assembleRelease`（含 `lintVitalRelease`）通过；instrumentation 仅 `NavStartWindowTest`（历史 4/4）。
> `dist/` 按 `.gitignore` 不纳入 Git；`archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` **只读不改**。

---

## 1. 一句话现状

v3.0.0 **已正式发版**。在 `v2.9.5` 基础上累计完成：全量四模块 Bug 审计修复、设置页独立原生 Activity 化、全局外观模式与百度导航夜间防眩目、导航路试修复与双来源语音 / MiMo 5 音色、UI/UX 阶段 0–4 系统重构、目的地搜索重构与终点圆点、零百历史记录 / 一键回正 / 实时路况开关 / 导航 HUD 精修 / 总览相机与拖图修复 / 导航视角高度（`b81fd2b`）、导航态提醒对齐主页 + HTTP 巡航修复与过点淘汰 + 主页 160 满表动态限速牌与贴底自适应 + Debug 双演示沙盒（`a19f41f`）、B18 历史审计高危项加固（`6ccbf0c`，室内冒烟通过）、B19 冷启动首次展开小地图掉帧优化（`00f59f7`，真机冷启动实测通过）。
**逐批实施明细已冷归档**至 `archive/IMPLEMENTATION_STATUS_2.9.5_TO_3.0.0.md`（§32–§42）；历史索引见 `IMPLEMENTATION_STATUS.md` §3。

## 2. 当前事实快照

| 项 | 值 |
|---|---|
| 分支 / 发版提交 / tag | `main` / `069c57f`（v3.0.0 发版提交；此后 `main` 推进至 `8daf10c`，含文档整理、Apple 风格展示短片上线与精简 `README.md`，无功能代码变更；`docs/` 下有本地未跟踪短片草稿，不推送） / **`v3.0.0`（38）** |
| 远端 | `origin` = `https://github.com/zouhhx/Velora.git` |
| 历史发行 tag | `v2.9.5`（`d589dcd`，2.9.5 / 37）；`v2.9.4` / `v2.9.3` / `v2.9.2` 保留 |
| 备份分支 | `backup/full-audit-20261203`（本机留存，未合入）；`exp/nav-activity` 已结项归档；旧公开快照分支 `public-main` 已于 2026-12-09 删除 |
| 自动化验证 | JVM **308 / 306 passed / 0 failures / 2 live skipped**；`assembleRelease` 通过 |
| instrumentation | `NavStartWindowTest`（2.9.4 SM-S9210 历史 4/4；UI 重构阶段未重跑） |
| 发布包签名 | 仓库内**无 `signingConfigs`**；公开包签名是仓库外独立步骤（`OPEN_QUESTIONS.md` Q-31） |

## 3. 下一会话待办与待验证清单（TODO）

> **原则：以下各项除已标明“已真机验证”者外，均为“代码 + 单测通过，待真机/真实道路验证”；未拿到真实道路实测结果前不得标记为已路测验收。**
> 完整逐项清单与证据等级见 **`BUG_TRACKER.md` §3**；未决/待决策事项见 **`OPEN_QUESTIONS.md` §1**。

### P0（真实道路 / 路试）

1. **导航态真实道路 HTTP 巡航电子眼 / 区间测速与已驶过淘汰路测**（`a19f41f`）：UI 排版/动效/交互/阈值联动/提示音**已通过 Debug 双演示页真机复测**；真实道路上的 HTTP 巡航下发、`53` 非测速过滤、隧道/丢星 >5s 恢复即时重查、`PassedCameraTracker` 30s 窗口内已过摄像头本地淘汰**仍待真实道路路测**。
2. **导航路试修复与语音模式实测**：真实左右转/丁字路口转向图标与语音不再误报“直行”；起步 600–900m 播报就近百米且 500m 内节点准确；`2cross`/`3cross` 组合车道完整显示、直角分叉箭头自然；静止起步相机/比例尺无突兀跳变；「精简播报」↔「百度原生（详细/简洁/仅警示/静音）」与 5 种 MiMo 音色切换的队列衔接、抢占打断、无残留拼音/音效占位词、退出导航立即停播、锁屏/切后台继续播报。
3. **主题与导航夜间防眩目实测**：三档外观模式即时生效与冷启动恢复；深色模式白天进导航底图变深色；浅色模式夜间（`18:00–06:00` 或改系统时间）进导航自动深色 + 深色 `NavHud` + 浅色状态栏图标、退出恢复浅色；主页/设置/数据服务/零百/搜索/弹窗无白底或低对比度文字。

### P1（真机复测 / 观察）

4. **设置页与原生转场**：地图 ↔ 设置 ↔ 数据服务 / 零百转场流畅不掉帧（**已回退到平台默认转场**）、返回保持滚动位置、「关于 → GitHub」跳转；连点版本号 7 次唤出「开发者选项」（含 4 个 debug 页）、停顿 >3 秒重新计数。
5. **全量 Bug 修复真机复测**：退出导航后底图 POI 与单指拖动是否恢复（`MAP-01`）；导航中单指拖动不跳中且松手自动回正、退出总览正常、无备选气泡；导航闲置 >3 分钟不再因 `BNGlide4` 闪退；零百正常进入不闪退；室外实车顺路收集 `VA-C01`/`VA-G01`/`VA-L01` 道路日志与长时二次导航（`O02`）观察。
6. **发版后维护**：未验证项不得写成已解决；道路项只在实车数据齐备后重启。后续版本号不得使用 `2.10.0`。

## 4. 关键技术边界与禁止事项

- **不要**重建/条件移除 `TextureMapView`（拆 GL 上下文会导致持续白屏；v3.0.0 复核：`MapScreen` 内无 `key(...)`，仅挂载一次）。
- **不要**在 `setMapType(MAP_TYPE_NORMAL)` 后忘记重新调用 `MapSceneController.applyMapTheme`（`BaseMapInner` 会内部重置主题为 `1` 白天；全仓仅 2 处 `setMapType`，均已紧随 `applyMapTheme`）。
- **不要**用 `awaitPointerEvent(PointerEventPass.Final)` 在父容器消费事件防穿透（应使用 `.pointerInput(Unit) {}` 或独立 Activity）。
- **不要**重新接入 `setIsOnlyDisplayMainRoute`（`carnavi:9.0.2` 缺 JNI，全仓无调用点）。
- **不要**移除 `io.reactivex:rxjava:1.3.8` 或 `com.github.bumptech.glide:glide:4.16.0`（百度导航运行时防闪退必需，由 `NaviSdkDependencyTest` 守护）。
- **不要**宣称已启用商业 HD 车道级导航（需 `ak_permission & 262144`，当前 AK 为 `0`）或 SDK 导航态电子眼回调（需 `mAp & 4`，当前 AK 为 `0`）。
- **不要**在首次展开弹簧窗口内触发百度导航 SDK 初始化（`shouldTriggerNaviInit` 门控，见 `DECISIONS_AND_BOUNDARIES.md` §12.11）；注意 `ensureInit()` 仍在主线程同步执行，只是**延后触发**。
- **不要**把调试包（含 `HORIZON_AK`/`MIMO_API_KEY`）外发；**不要**修改 `applicationId`/`namespace`/签名；**不要**运行 `build.ps1` 覆盖 `dist/Velora-preview-debug.apk`；**不要**修改只读文件 `archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md`；**不要**跑在线百度 API 测试。
- **不要**在文档中写入真实密钥、签名密码或个人绝对路径。

## 5. 关键代码入口

- 主题与设计系统：`ui/theme/ThemePolicy.kt`、`Theme.kt`、`Color.kt`、`Motion.kt`（`SlmMotion` + `slmPressable` + `SlmReducedMotionCache`）、`Type.kt`、`Shape.kt`、`Space.kt`；自绘组件 `ui/component/Slm{Switch,Segmented,Dialog,Toast,TopBar}.kt`。规范见 `DESIGN_SYSTEM.md`。
- 设置与原生子页：`ui/screen/SettingsActivity.kt`、`SettingsScreen.kt`、`data/settings/SettingsRepository.kt`、`SecretStore.kt`（`SecretRecoveryPolicy`）、`SecretRedaction.kt`。
- 导航与地图场景：`data/nav/BaiduNavSource.kt`（`bindHost` / `attach` / `shouldTriggerNaviInit` / `runGuardedRouteCallback`）、`MapSceneController.kt`、`NavCameraConfig.kt`、`LaneDrawableMapper.kt`、`domain/engine/NavAlertResolver.kt`、`domain/engine/PassedCameraTracker.kt`、`ui/nav/NavHud.kt`、`ui/nav/NavSearchScreen.kt`、`data/search/SearchRanking.kt`、`SearchHistoryStore.kt`、`ui/screen/MapScreen.kt`、`ui/screen/CruiseScreen.kt`（`CruiseShellSettings` / `MapChrome` 预热）。
- 定位与数据：`data/location/LocationRepository.kt`（`LocationOwnerGate`）、`MultiSourceLocationSource.kt`、`LocationQuality.kt`、`provider/baidu/BaiduCruiseProvider.kt`（`PassedCameraTracker` / `resetSession`）、`BaiduHorizonProvider.kt`（`hasNearbyTrafficLight`）、`MergedBaiduProvider.kt`、`data/map/baidu/LampDynamicClient.kt`。
- 语音播报链路：`data/tts/VoiceConfig.kt`、`NativeTtsDispatcher.kt`、`NavVoiceText.kt`、`NavSpeaker.kt`、`TtsPlayer.kt`（`TtsCacheCleaner`）。
- Debug 专属演示与诊断（`app/src/debug/`）：`diag/NavAlertDemoActivity.kt`、`NavAlertDemoScenario.kt`、`CruiseDemoActivity.kt`、`CruiseDemoScenario.kt`、`HorizonDiagActivity.kt`、`NavDiagActivity.kt`。
- 诊断日志：`diag/nav-trace.log`、`diag/camera-trace.jsonl`、`diag/horizon-diag.log`（设置 →「关于」→ 连点版本号 7 次 →「开发者选项」）。**`nav-trace.log` / `crash.log` 的文件写入仅 debug**；release 保留 `Log.i("VeloraNavTrace", …)` 与 `CrashHandler`，不写磁盘。

## 6. 交接顺序（建议阅读路径）

1. `README.md`（版本、技术栈、构建、证据等级）→ 2. `HANDOFF.md`（本文，待办与边界）→ 3. `BUG_TRACKER.md`（现行限制与待验证）→ 4. `OPEN_QUESTIONS.md`（未决与待决策）→ 5. `DECISIONS_AND_BOUNDARIES.md`（决策与禁止事项）→ 6. `ARCHITECTURE.md` / `PRODUCT_REQUIREMENTS.md` / `DESIGN_SYSTEM.md`（按需）→ 7. `IMPLEMENTATION_STATUS.md` §3 历史索引（需要历史时再进 `archive/`）。
