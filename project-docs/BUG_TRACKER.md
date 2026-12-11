# BUG_TRACKER.md — 现行已知限制、SDK 硬边界与待验证项

> 基线：**v3.1.1 / versionCode 40**（发行 tag `v3.1.1`，2026-12-11 更新）。
> 本文**只保留当前仍生效的已知限制、SDK/商务硬边界、以及待真机/真实道路验证项**。
> 已修复并已验证的历史条目、2.9.2 时代正文与冻结期结论已冷归档至 **`archive/BUG_TRACKER_2.9.2_TO_2.9.5.md`**（完整保留，含编号历史）。
> 状态：✅ 真机/单测确认（必注明验证方式）；🟡 代码已改/已实现、待真机或**真实道路路测**；⛔ 外部阻塞；❌ 未修/已知缺口；ℹ️ 非 Bug/架构边界；❓ 待确认；⏸ 暂缓。

---

## 0. 编号约定（消除历史冲突，2026-12-07 起生效）

2.9.2 时代同一编号曾被用于两件事，现已**废弃旧义**：

| 编号 | 现行唯一含义 | 旧义（已废弃，仅存在于归档） |
|---|---|---|
| `MAP-01` | 退出导航后底图 POI / 单指拖动恢复 | ~~跨城搜索能力~~ → 现归 `SEARCH` 组 |
| `MAP-04` | 导航中只显主路线（SDK JNI 缺失） | ~~搜索排序/精准度~~ → 现为 `SEARCH-01` |
| `SEARCH-01` | 目的地搜索排序 / 子 POI / 交互 | — |
| `O02` | 同进程长时连续导航性能（未定位） | 旧称 `NAV-09` |

---

## 1. SDK / 商务硬边界（⛔ / ℹ️，不可按 Bug 处理）

| 项 | 状态 | 事实与证据 |
|---|---|---|
| **MAP-04 导航中只显主路线** | ⛔ SDK 硬边界 | `BNRouteGuider.setIsOnlyDisplayMainRoute` 的 Java 方法存在，但 `carnavi:9.0.2` 的 .so 未实现 JNI，真机抛 `UnsatisfiedLinkError`；调用已移除，改以 `setMultiRouteEnable(false)` + 气泡层清理抑制备选气泡。**不要再重新接入。** |
| **NAV-18 商业高精车道级导航（HD Navi）** | ⛔ 商务权限边界 | 字节码证实 `IBNProfessionalNaviSetting.enableHdNavi(true)` 强校验 `BNaviAuthManager.hasHdNaviPermission()`（位掩码 `mAkPermission & 262144`）；当前普通 AK 鉴权回包 `ak_permission = 0`。已改用免费的「导航视角高度 → 近景 `20.0`」（`setFixedLevel`）触发标准矢量底图沥青路面与地面车道线。**不得在 UI 命名上误导为“车道级导航开关”。** |
| **导航态 SDK 电子眼回调** | ⛔ 商务权限边界 | `carnavi:9.0.2` 的 `IBNaviListener.onCameraInfoChanged` 强校验 `hasCarCameraInfoPermission()`（`mAp & 4`），当前 AK 为 `0` 恒返回 `null`；`onSpeedUpdate` 无门控可下发道路限速；SDK 无区间测速回调。故导航态电子眼/区间改由巡航链路透出（见 `DECISIONS_AND_BOUNDARIES.md` §12.8）。 |
| **CRUISE-02 巡航车道不显示** | ⛔ 关闭/不采购 | 巡航车道依赖百度车信 `lane_arrow`；百度明确为商业收费/授权能力，用户已决定不再讨论、不采购。**不是解析漏读，也不要写成“等待技术修复”。** 导航态 drawable 车道不受影响。 |
| **导航地图原生红绿灯** | ℹ️ 用户接受现状 | `setMapTrafficLightEnable(true)` 仍保留，但真机确认地图无原生红绿灯灯态/倒计时；HUD 灯是独立链路。不作为承诺，也不要再写成待修 Bug。 |
| **16 KB 页大小** | ℹ️ 兼容模式，非真正修复 | 6 个 arm64 原生库中 5 个已 16 KB 对齐，唯一不达标是百度导航库 `libapp_BaiduNaviApplib.so`（`0x1000`）。现用 `compileSdk 36` + `android:pageSizeCompat="enabled"` 让 Android 16 以兼容模式运行并抑制启动对话框；`targetSdk` 仍 34。真正修复需百度提供 16 KB 对齐版本。校验工具 `tools/check_16kb_alignment.py <apk>`，升级百度 SDK 后必须重跑。 |
| **ENG-02 APK 含密钥** | ℹ️ 已知安全事实 | 调试包 `BuildConfig` 内含 `local.properties` 凭据且 `debuggable=true`，**不能外发**；v3.0.0 公开发布包（`debuggable=false`）按作者发版决策内置地图 AK + 服务端 `HORIZON_AK` + MiMo Key 以支持开箱即用（不含 `HORIZON_SK` 与 Debug 页，见 `IMPLEMENTATION_STATUS.md` §2），Git 源码仓库仍严格保持零密钥。 |
| **个性化地图** | ⏸ 未排期 | 用户认可当前地图样式；`.sty` 不影响主页静态图，公开使用需审核/不能沿用标准审图号。不要自行开始重绘实验。 |

---

## 2. 已知缺口 / 未定位问题

| 项 | 状态 | 说明 |
|---|---|---|
| **O02 同进程长时连续导航卡顿** | ❌ 未定位、未修 | 现象：退出导航但不退 App，再次搜索新目的地进入导航会极卡，杀进程后恢复。短时二次导航冒烟正常（2.9.4）。可能方向（**未验证，不要当结论**）：百度 guide/native 引擎 `onDestroy` 后仍保留 GL/路线层/会话资源；`MapSceneController` 清理不彻底；监听器/guideView/TTS 生命周期未彻底释放。需真机 profiler/内存/GPU/`[SCENE]` 日志才能定位。 |
| **ENG-05 2.9.2 开发日志与代码冲突** | ❌ 文档一致性问题 | `docs/VELORA_MAP_SPEC_2.9.2.md`（**不在本次整理范围**）仍写“导航地图红绿灯/只显主路线未启用”“`gradle.properties` 读 AK”，与代码事实不符；代码事实优先，该 spec 未改。见 `OPEN_QUESTIONS.md` Q-03。 |

---

## 3. 待真机 / 待真实道路验证（🟡）

> **原则：以下各项均为“代码 + 单测通过”，未拿到真机/真实道路实测结果前不得标记为已验证。**
> 「真机演示/室内冒烟」与「真实道路路测」是不同证据等级，不得互相替代。

### 3.1 真实道路路测（P0）

| 项 | 状态 | 待验证内容 |
|---|---|---|
| **NAV-19 导航态电子眼 / 区间测速 / 超速提醒**（`a19f41f` / v3.1.1 口径统一） | ✅ UI/动效/交互（Debug 演示页真机复测）+ 单测 / 🟡 真实道路【未验证】 | 真实道路上 `MergedBaiduProvider` 的 HTTP 巡航下发、顶部内嵌提醒栏、左下角竖向三卡、仅以电子眼/区间自身限速触发的标红与 `SEVERE` 全屏四边红光闪烁、共享阈值联动（超速提示音已于 v3.1.1 移除） |
| **CRUISE-06 HTTP 巡航：码值 53 / 丢星重置 / 过点淘汰**（`a19f41f`） | 🟡 | 实车经过单点测速与区间测速路段：确认 `53` 非测速过滤、丢星/隧道 >5s 恢复即时重查（不再空等 30s）、`PassedCameraTracker` 通过后约 25–40m 自动淘汰且路口等红灯不误删、不淘汰区间起终点（`rawType 5/9`） |
| **CRUISE-03 区间测速** | 🟡 | 跨 link、终点缺失、60s cooldown、70% 速度覆盖率隐藏平均圆盘 |
| **CRUISE-04 电子眼 800m / 提示与警示分离 / 巡航全屏红光 / 纯 HTTP 降级**（v3.1.1） | ✅ 真机演示 + 单测 / 🟡 真实道路【未验证】 | 800m 逐段验证；道路限速仅展示、警示唯一依据电子眼/区间自身限速（不回退道路限速）、巡航 `SEVERE` 全屏四边红光闪烁（已真机演示确认）、以及超视距过期降级纯 HTTP 巡航实车表现均为【未验证】 |
| **CRUISE-05 HTTP 巡航 `lane_info` / 区间中点 / 残留 `cameraSpeedLimit` / 配额 302** | 🟡 | `287d06b`/`c33ea81` 代码 + 单测通过，待真机 |
| **CRUISE-01 巡航红绿灯稳定性** | 🟡 | 倒计时是否仍抖动、胶囊首次出现距离是否稳定（300m 是上限不是保证） |

### 3.2 导航路试与语音（P0）

| 项 | 状态 | 待验证内容 |
|---|---|---|
| **NAV-14 真实左右转图标/语音误判“直行”**（`5c8d497`） | 🟡 | 字节码已定位根因（运行时 `turnIconName` 为 `turn_*.png`，旧解析器未剥离前缀导致兜底 `STRAIGHT`），已补齐 96 种映射；**待真机路试** |
| **NAV-15 起步 >500m 播报距离失真**（`5c8d497`） | 🟡 | 550–1000m 就近百米四舍五入 + `cue.key` 去重、501–549m 并入 500 桶；**待真机路试** |
| **NAV-16 组合车道丢方向 / 箭头造型**（`5c8d497`） | 🟡 | `2cross`/`3cross` 解码与 `!isGray` 推荐态、丁字路口直角分叉箭头；**待真机路试** |
| **NAV-13 进导航视角/比例尺顿挫跳变**（`5c8d497`） | 🟡 | 移除启动期冗余相机写入与重复主题刷新后的静止起步观感 |
| **TTS-01 导航语音双来源 / 百度原生 4 档 / MiMo 5 音色** | ✅(室内冒烟+单测) / 🟡(听感) | 「精简播报」↔「百度原生（详细/简洁/仅警示/静音）」与 5 音色切换：队列衔接无截断、抢占打断自然、无残留拼音/音效占位词、退出导航立即停播；锁屏/切后台继续播报 |

### 3.3 主题 / 设置 / 地图（P0–P1）

| 项 | 状态 | 待验证内容 |
|---|---|---|
| **THEME-01 导航深色模式无效**（`9db33d5`） | 🟡 | 字节码已定位根因并全链路修复（`BMThemeMode 21/1` + `switchDayOrDarkTheme` + 官方 `setDayNightMode` + `setMapType` 后重应用）；**待真机白天/夜间实测** |
| **THEME-02 零百页/弹窗/开始导航按钮深色异常**（`9db33d5`） | 🟡 | 深色模式下无白底、无低对比度文字；冷启动恢复上次外观模式 |
| **MAP-01 退出导航后底图 POI / 单指拖动恢复**（`09d23d3`） | 🟡 | 已改浏览态参数 `0`（`handleMapThemeAndScene(0,0)`/`setNaviMapMode(0)`/`removeNaviMapListener()` + `forceSetMapThemeScene(theme,0)`）；**待真机复验**。绿边/路线/原生气泡已在 2.9.4 验证；`09d23d3` 另补导航期 `setMultiRouteEnable(false)` 与气泡层清理（待复验）。**仍严禁重建 `TextureMapView`。** |
| **NAV-10 导航闲置 2–3 分钟闪退（`BNGlide4`）**（`09d23d3`） | 🟡 | 真机已定位根因（缺 `glide:4.16.0` → `RGFullViewBtn` 抛 `NoClassDefFoundError` → `System.exit(10)`），已补依赖与 `NaviSdkDependencyTest`；**待真机复验** |
| **UI-01 设置页触摸/穿透/零百闪退/返回滚回顶部** | 🟡 | `287d06b`/`0b18a2c`/`c6b614b` 代码已改；平台默认转场与设置页跟手度已真机复测通过（`a4f4f9f`），其余待复验 |
| **UI-02 设置页/数据服务页转场掉帧**（`c6b614b`） | ✅/🟡 | 已改独立原生 Activity；跟手度已真机通过，GitHub 链接跳转待复验 |
| **MAP-05 退出后立即再导航** | ✅/🟡 | 2.9.4 短时冒烟已验；长时连续导航见 §2 `O02` |
| **F10 / F01 / G03** | 🟡 | 2.9.4 正常路径装机通过；极窄后台窗口、320ms 边界与真实道路 `loc.ts` 时钟假设顺路观察 |
| **LOC-01 定位多源/三级** | 🟡 | `6ccbf0c` 补齐 `LocationOwnerGate` 共享生命周期；2.9.4 正常路径冒烟通过，室内/高架/隧道极端场景未测 |
| **零百实车 0–100 精度与语音/终点容差**（v3.1.0） | ✅(真机模拟) / 🟡(实车未验证) | 极简 UI、自动待命、本地 MiMo 离线 60/100 语音试听（默认冰糖）、低速误触静默重置与历史单删二次确认已通过真机 Debug 桌面模拟验收（2026-12-10）；**因当前无车，真实道路 1 Hz 0–100 精度、100 km/h 听语音后松油门/电车动能回收与 `12 km/h` 终点容差匹配、实车振动下加速度计误触率及车载蓝牙闲置唤醒播报均为【未验证】，待有车后实车路测** |
| **主页仪表与胶囊排版实车联调**（`a19f41f`） | ✅(演示页) / 🟡(实车) | 160 满表动态限速牌无裁切、主表锚定、贴底三档自适应已在 Debug 演示页真机复测；实车道路动态联调待路测 |
| **CORE-01 并发 / `SecretStore` / FGS / TTS / `NavTrace`** | ✅(室内冒烟+单测) / 🟡(长时/室外) | B18（`6ccbf0c`）已完成瞬时异常保盘、算路回调护栏、`_state` 原子更新、`TtsPlayer` 离主线程 `prepare()` 与孤儿 WAV 清理、红绿灯 1Hz 去冻结、`CruiseUiState` 脱敏、零百定位引用计数；长时与室外待路测 |

---

## 4. 文档与代码一致性复核（2026-12-07，只读复核，未改代码）

> 以下为本次文档整理时对照 v3.0.0 源码逐条核验发现的**技术债 / 文档偏差**，均**未修改代码**，仅登记以免下次误判。

| 项 | 状态 | 事实 |
|---|---|---|
| **搜索附属设施降权的「门」意图判定** | ❌ 与 `DECISIONS_AND_BOUNDARIES.md` §2.14 描述的意图不符 | `data/search/SearchRanking.kt:43` 的 `AUXILIARY_INTENT_TOKENS` 含**裸字符 `"门"`**，而 `:85` 用 `q.contains(it)` 判定 → **任何含「门」的查询**（如「厦门」「澳门」「厦门北站」）都会被当作“用户明确要门/出入口”，从而**完全关闭附属设施降权**，外围停车场可重新压过主实体。现有单测以「中山门」「天安门」作为**名称**覆盖，未覆盖含「门」的**查询**。 |
| **`RoadData.confidence` 无消费点** | ❓ 待决策 | `BaiduHorizonProvider.kt:602` 由 `pos.probability` 产出、`MergedBaiduProvider.kt:50-55` 合并，但全仓**无任何读取处** → 低概率绑路仍以 `isValid = true` 照常显示限速/相机。需决策：加概率门控，或明确记录「不做置信度门控」是刻意取舍。 |
| **ENG-04 `MapSceneController.applyNaviZoom()` 死代码** | ❓ 技术债 | `MapSceneController.kt:332` 仍存在但无生产调用点；**不要在没有真机证据时重新接入**。 |
| **`LimitTransitionDetector` 未实例化** | ℹ️ 死代码 | `domain/engine/LimitTransitionDetector.kt` 全仓仅有自身声明，无调用方。 |
| **`JsonlDebugLogger` 未接线** | ℹ️ 未接线 | `BaiduCruiseProvider` 仅保留可空 `logger` 形参（`:41`），`main` 中从未构造；`ARCHITECTURE.md` 已标注为“可选”。 |
| **`AppGraph.useRemote()` 已不存在** | ℹ️ 文档已更正 | 网关实现已按 Q-26 决策 A 删除，`DECISIONS_AND_BOUNDARIES.md` 现行版已不再声称其存在。 |
| **无 Baseline Profile / `profileinstaller`** | ℹ️ 可选优化（未做） | v3.0.0 复核：任何 gradle 文件中均无 `profileinstaller` / `baselineProfile`，也无 macrobenchmark 模块。首次执行的 Compose 组合/布局/绘制代码仍走解释器→JIT。B19（`00f59f7`）已通过延后导航初始化 + `MapChrome` 预热消除可观测的首次展开掉帧，此项属进一步优化空间。 |
| **release 签名不在仓库内** | ℹ️ 工程事实 | `app/build.gradle` 无 `signingConfigs`（全仓无 `signingConfig` 字符串），`assembleRelease` 产出未签名 APK；公开包签名是仓库外独立步骤。改动构建配置时不要假定 `gradlew assembleRelease` 可直接产出可分发包。 |
| **单测基线 332 与源码一致** | ✅ 已核实 | 按源码统计 `@Test` 方法：`app/src/test` **324** + `app/src/testDebug` **8** = **332**，2026-12-11 v3.1.1 实跑 330 passed / 0 failures / 2 live skipped。 |

---

## 5. 已修复并已验证的历史（索引）

以下条目**已修复且有验证证据**，正文已冷归档至 `archive/BUG_TRACKER_2.9.2_TO_2.9.5.md` §0.1（含提交、日期与验证方式）：`NAV-11`（导航中单指拖动 `yOffset` + 总览退出竞态，`b81fd2b` 真机复测通过）、`NAV-12`（导航 HUD 重叠，`5c8d497`+`b81fd2b` 真机通过）、`NAV-17`（总览↔跟随高度漂移，`b81fd2b` 真机通过）、`SEARCH-01`（地标缩写霸榜，`e2106a9` 真机验收）、`SEARCH-02`（路线终点圆点，`e2106a9` 真机验收）、`UI-03`（主页限速牌裁切/胶囊顶起/车道双干，`a19f41f` 演示页真机通过）、`UI-04`（冷启动首次展开小地图掉帧，B19 `00f59f7` 真机冷启动实测通过）、`F02`（真实导航/演示互斥）、HTTP 302 静止节流与 `[AUTH]` 脱敏（单测确认）、`exp/nav-activity` 实验结项（失败归档，结论：独立 NavActivity 方向禁止重蹈）。
