# HANDOFF.md — Velora 2.9.2 当前交接

> 交接时间：2026-11-20 09:00（原 2026-11-19 19:25；本次补入 B1–B3 实施状态）
> 版本：**2.9.2 / 34**（post-2.9.2 批次未发版）
> 分支：`main`；tag `v2.9.2`；2.9.2 代码基线 commit `bbdc2a6`；无 remote。
> 阅读顺序建议：`README` → `PRODUCT_REQUIREMENTS` → `ARCHITECTURE` → `DECISIONS_AND_BOUNDARIES` → `BUG_TRACKER` → `OPEN_QUESTIONS` → `DEVELOPMENT_HISTORY` → 本文件。

---

## 1. 一句话现状

Velora 2.9.2 的地图/导航代码基线已完整，但 **2026-11-19 真机结论显示：导航退出残留、默认比例尺、导航红绿灯、只显主路线仍失败；第二次导航极卡、需重启 App；HUD 尺寸和跨城搜索通过；搜索排序发现新问题**。这些 2.9.2 导航显示项仍冻结、不修。
另一方面，四轮审查形成的 59 条 VA 已从 2026-11-19 起分批修复：**B1–B4 已提交 33 项“代码已修改，等待验证”，6 项部分解决，3 项已验证（M01/M03/F08），5 项按设备/道路条件暂缓（C01/M02/O01/O02/O03）**；SM-S9210 已完成 4 条 instrumentation 与室内导航/地图验收。当前 HEAD `6146e14`，工作区干净；B4 已完成 C01 采集器、N05–N08、P04/P05、M03、S01、L02/L03、F09、F11、F07、F03、N04、F08、Q24–Q28、Q21；2.9.3(35) 候选，室内验收进行中。M02 暂缓。下一批候选见实施记录 §8。

## 2. 当前 Git / 构建事实

| 项 | 值 |
|---|---|
| 分支 | `main` |
| 基线 tag | `v2.9.2` |
| 2.9.2 代码基线 commit | `bbdc2a6` |
| 当前 HEAD | `6146e14`（2.9.3 候选；地图模式/配额修复） |
| 日志安全 | `[AUTH]` 已脱敏 ak/sk/token/uid；旧日志仍含明文，需删除并轮换 HORIZON AK/SK |
| 16 KB 兼容 | 2.9.2/2.9.3 库相同；非调试包 `pageSizeCompat` 已复验不弹框，调试包仍显示开发者警告；设备 PAGE_SIZE=4096，真正 16 KB 未测 |
| Lint | `lintDebug` 0 errors；3 条已知 `Aligned16KB` warning 保留监控 |
| 工作区 | 干净；无暂存、无未跟踪、无 stash |
| remote | 无 |
| `dist` APK | `dist/Velora-preview-debug.apk`，2.9.2/34，约 121MB；**不含 B1–B3**；MD5 `7ff14ca15dc3084948fbe42ec0db9360` |
| 含 B3 的构建 | `app/build/outputs/apk/debug/app-debug.apk`（2026-11-19 23:01） |
| 单测 | **151 / 0 失败 / 2 live skipped**；instrumentation 4/4（SM-S9210） |
| 备份 | 旧 `backups/` 已清理；2.9.2 以 git 基线 `bbdc2a6` / tag `v2.9.2` 为准 |

**当前唯一有效基线是 `main` / tag `v2.9.2`（2.9.2 代码基线 `bbdc2a6`）。** 不要回退到 2.8/2.7，也不要用旧 feature 分支。

## 3. 已经能确认的（相对可靠）

- 地图是百度 SDK 原生底图，不是自研地图；`TextureMapView` 是唯一常驻地图视图。
- 2.3.8 红绿灯三色 + 倒计时曾获用户真机确认；2.3.9 之后改为服务端 timestamp/前向轨迹，**稳定性未真机**。
- `LampDynamicClient` 的 B 方案（static + dynamic）已在代码中；不依赖 `probe_lamp`/鹰眼。
- 导航崩溃根因已定位：`carnavi:9.0.2` 缺 RxJava 1.x，`RGBottomSheet` 触发 `NoClassDefFoundError`，SDK handler 吞栈后 `System.exit(10)`；已加 `io.reactivex:rxjava:1.3.8` + `NaviSdkDependencyTest`。
- 2.9.0 车道组合方向映射已修为纯函数 + 5 条单测（左+右、直+左+右等）。
- 2.8.0 定位多源/三级可用性已提交（HEAD 所在版本）；有 `LocationQuality` 单测。
- 当前 151 单测全绿；instrumentation 4/4 已真机通过；导航/语音/路测仍未覆盖。
- post-2.9.2 批次（`930784b`、`5290ed6`、`a33f1e7`、`57452d5`）已修 D01/D03/I01/I02/I04/I05/P01–P03/F01/F02/F05/F06/N01–N03/N09/M01/M04；全部仍标“代码已修改，等待验证”。详见 `POST_2.9.2_IMPLEMENTATION_STATUS.md`。

## 4. 2.9.2 真机结论（2026-11-19）

| 项 | 结果 | 状态 |
|---|---|---|
| 退出导航残留 | 仍存在 | ❌ 失败 |
| 导航默认比例尺 | 仍不对、太大、无法显示车道级 | ❌ 失败 |
| 导航红绿灯 | 仍不行；地图没有原生红绿灯 | ❌ 失败；ℹ️ 用户接受“无原生红绿灯”现状 |
| 只显主路线 | 仍显示备选路线 | ❌ 失败 |
| HUD 尺寸 | 基本合适 | ✅ 通过 |
| 跨城搜索 | 可以 | ✅ 通过 |
| 搜索排序/精准度 | 健身房 1km 排到几百 km 外；充电 2.3km 在 1.1km 前 | ❌ 新问题 |
| 连续第二次导航 | 第一次流畅；退出导航但不退 App，再次导航极卡；重启 App 恢复 | ❌ 新问题（NAV-09） |
| 2.3.9 红绿灯稳定性 | 本轮未给新结论 | ❓ 未覆盖 |
| 区间/800m | 本轮未给新结论 | ❓ 未覆盖 |
| 导航日夜/定位三级 | 本轮未给新结论 | ❓ 未覆盖 |

> 用户表示导航“怎么优化都做不好，有点要放弃”。这是情绪/信心表达，**不是正式删除导航或回退 A 的决议**。该轮之后确定的是“2.9.2 导航显示项不修补、只报告”；post-2.9.2 审查修复已另行授权（B1–B3 已提交），两条线的范围不要混。

## 5. 当前已关闭/暂缓

- **车信车道**：百度明确商业收费；用户不再讨论、不采购。巡航车道保持缺失。
- **个性化地图**：未排期；用户认可当前样式；不要开始重绘/`.sty` 实验。
- **导航地图原生红绿灯**：用户接受“没有”的现状，不再要求修复。
- **导航单指拖动**：当前架构限制，不修；独立 NavActivity 需重新立项。

## 6. 已知限制/风险

- **导航中单指拖动不可用**：当前 `ADD_MAP=false` + 外部地图架构的 SDK 边界；双指可用。不修；独立 NavActivity 需单独立项。
- **2.9.2 已提交/无 remote**：`main` / tag `v2.9.2`、代码基线 `bbdc2a6`；后续模型可直接读 git。
- **旧文档已归档**：`docs/legacy/2026-11-19/`，不要作为当前依据。
- **2.9.2 源码快照**：`D:/1/archive/Velora-2.9.2-source.zip`（来自 tag `v2.9.2`，不含密钥）。
- **2.10.0 实验源码**：`D:/1/archive/Velora-2.10.0-navactivity/`，实验性、已弃用、不用于后续开发。
- **零百加速旧项目**：`D:/1/archive/SpeedMeter-accel-zero100/`，已过期、目前不需要。
- **2.9.2 日志与代码冲突**：导航原生红绿灯/只显主路线/`gradle.properties` 三处；代码优先，见 OPEN_QUESTIONS。
- **旧 `directAk`**：DataStore 可能保存旧 AK；Q-25 已保留旧值并增加“重置巡航 AK 为内置”入口，待真机验证切源。
- **APK 密钥**：BuildConfig 含 HORIZON_AK/MiMo key；不能外发。
- **搜索排序**：Q-21/O04 已改为相关度分层 + 层内距离，待真机回放“健身房/充电”。
- **第二次导航卡顿**：同一 App 会话内退出后再导航会严重卡顿，重启 App 恢复；疑似 native 引擎/路线/GL 资源未彻底释放，未定位、未修。

### 日志采集边界（2026-11-21）

- 正常主页启动即记录，**不需要打开诊断界面**。
- `nav-trace.log`：`MainActivity.onCreate` 起写，debug/release 都写。
- `camera-trace.jsonl`：仅 debug，巡航开始后写 HTTP/GPS，8 MB 轮转。
- `horizon-diag.log`：仅“超视距路测诊断”页面打开时写，退出即停。
- “导航诊断/导出日志”只读取/打包，不启动记录。

### 地图恢复验收

- 新增 `MAP_RESTORE_ACCEPTANCE.md`，覆盖退出后底图/POI/手势、叠加层清理、主页/小地图同步、立即重进、连续 3 次；MAP-02/MAP-05 已验证，MAP-04 因 SDK 关闭。
- 代码加固 `93ce6f2` + `32ac15f` + `6146e14`：clearRouteLayer/POPUP 层清理、POI/交通恢复、`setNaviMapMode(NORMAL)`/`handleMapThemeAndScene(1)`/`resetMapOverlays`、MapView showMapPoi、stop 清路线 tab、reset 加 navActive 守卫。
- `onlyMainRoute` 已定性：`carnavi:9.0.2` 的 .so 未实现 JNI，真机 `UnsatisfiedLinkError`；调用已移除，MAP-04 关闭，接受现状。

## 7. 建议的下一步（分两条线）

**A. 2.9.2 导航显示项（仍冻结，不修）**

1. 未来若重启：先重新立项，按“退出→比例尺→红绿灯/备选→搜索排序”顺序；不要在当前架构上继续打补丁。
2. 搜索排序重启前先定距离/相关度策略，再改 `NavSearchScreen`。
3. 车道/个性化地图已关闭/暂缓，不排期。

**B. post-2.9.2 审查修复（已授权，按 B4 路线推进）**

1. `VA-C01`：先完成原始 `camera_list` 采集格式与数据，再决定前向过滤；没有证据不写规则。
2. `VA-F01/F02`：补 320ms 窗口的真实时序验证。
3. `VA-N05–N08`：算路归属、回调线程边界、宿主 detach、TTS 取消。
4. `VA-P04/P05`、`VA-M02/M03`、`VA-S01`：按证据充分度推进。
5. `VA-I03`、`VA-O04` 保持等待产品决策。

## 8. 绝对不要做

- **不要修 2.9.2 冻结项**：退出残留、默认比例尺、导航红绿灯、只显主路线、搜索排序，未经用户重新授权不要动。
- 不要改 `applicationId`/`namespace`/签名（百度 AK 失效）。
- 不要重建/条件移除 `TextureMapView`（2.9.1 白屏）。
- 不要用 `BNMapController.setLevel` 当地图 zoom（2.6.3 教训）。
- 不要在没有真机证据时移除 RxJava、`NavTrace.arm()`、`guarded()`。
- 不要把 2.9.3/2.10.0 实验包当当前版本；不要安装/合并。
- 不要在没有用户授权时改应用名/图标/地图样式。
- 不要用“151 单测绿”代替真机验收；F01/F02 的 instrumentation 已 4/4 通过，但完整点按流程未自动化，仍为“部分解决”。

## 9. 快速定位代码

| 想改 | 看 |
|---|---|
| 巡航状态/门控 | `ui/CruiseViewModel.kt` |
| 地图/相机/路线 fit | `ui/screen/MapScreen.kt` |
| 主界面/导航宿主 | `ui/screen/CruiseScreen.kt` |
| 导航生命周期/回调 | `data/nav/BaiduNavSource.kt` |
| 共享地图引擎/场景/日夜 | `data/nav/MapSceneController.kt` |
| 导航 HUD/车道图形 | `ui/nav/NavHud.kt` |
| 搜索 | `ui/nav/NavSearchScreen.kt` |
| 超视距/红绿灯/相机 | `provider/baidu/BaiduHorizonProvider.kt`、`BaiduCruiseProvider.kt`、`MergedBaiduProvider.kt` |
| 定位 | `data/location/*` |
| 设置 | `data/settings/SettingsRepository.kt`、`ui/screen/SettingsScreen.kt` |
| 构建/密钥 | `app/build.gradle`、`local.properties`（gitignored） |
| 地图开发日志 | `docs/VELORA_MAP_SPEC_2.9.2.md`（有冲突，见 OPEN_QUESTIONS） |

## 10. 文档维护规则

- 新事实先写 `BUG_TRACKER`/`OPEN_QUESTIONS`，再改 `HANDOFF`；不要把推测写成事实。
- 每次版本变化更新 README 的版本表、HANDOFF 的 Git 状态、DEVELOPMENT_HISTORY 的版本行。
- 已修复项必须带：版本、验证方式（真机/单测）、日期/日志；否则只能写“代码完成，未验证”。
- 本目录是 2.9.2 的知识库；根目录旧文档是历史快照，不要混用。
