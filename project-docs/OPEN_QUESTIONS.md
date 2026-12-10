# OPEN_QUESTIONS.md — 仍未解决 / 待真实道路验证 / 待决策

> 基线：**v3.1.0 / versionCode 39**（发行 tag `v3.1.0` → `4e2e071`，2026-12-10 更新）。
> 本文**只保留真正仍未解决、待真实道路验证或待决策的事项**。
> Q-01～Q-28 的完整历史问题（含已关闭项的原始论证）已冷归档至 **`archive/OPEN_QUESTIONS_2.9.2_TO_2.9.5.md`**；已关闭项在 §2 保留极简索引（编号继续有效，便于交叉引用）。
> 已确认 Bug / 已知限制 / SDK 硬边界在 `BUG_TRACKER.md`；已决策在 `DECISIONS_AND_BOUNDARIES.md`。

---

## 1. 未决 / 待验证 / 待决策（现行）

> 状态：🔴 未定位/未修；🟡 待真实道路或真机验证；❓ 待决策；⏸ 暂缓。

| 编号 | 事项 | 状态 | 要点与关闭条件 |
|---|---|---|---|
| **Q-03** | `docs/VELORA_MAP_SPEC_2.9.2.md` 与当前代码冲突 | ❓ 部分关闭 | 该 spec（**不在 `project-docs/` 范围**）仍写“导航地图红绿灯/只显主路线未启用”“从 `gradle.properties` 读 AK”，与代码事实不符；代码事实优先。关闭条件：更新该 spec 对应段落或明确标注为历史快照。 |
| **Q-09** | 应用名称 / 图标是否落地 | ❓ 未决 | `strings.xml` 仍为 `Velora`；名称、图标属产品事项。关闭条件：用户确认最终名称/图标；**落库不得改 `applicationId`/`namespace`/签名**。 |
| **Q-11** | 旧设备保存的错误 `directAk` 是否影响当前设备 | ❓ 未决（低） | `SettingsRepository` 优先读已保存值再回退 `BuildConfig.HORIZON_AK`；设置页已提供“恢复内置服务端 AK”入口（Q-25）。关闭条件：清数据重测或确认迁移后关闭。 |
| **Q-12** | HTTP 相机刷新节奏与已过摄像头本地淘汰的真实道路效果 | 🟡 待真实道路 | `a19f41f` 已补回丢星/隧道 >5s 恢复时的 `requestPolicy.resetSession()`，并新增保守本地过点淘汰 `PassedCameraTracker`（单测通过）。**待确认**：真实道路上通过后淘汰时机（约 25–40m）、弯道/立交与路口等红灯不误删、隧道恢复即时重查、等红灯/堵车时相机数据是否过期。关闭条件：真实道路实测日志与体验确认。 |
| **Q-13** | 百度 `comapi` 私有 API 的升级策略 | ❓ 未决 | 涉及 `BNMapController.setDayNightMode`/`setNightMode`/`setMap2DLook`/`setLayerMode`/`setCarLogoVisible`、`NavMapManager.handleMapThemeAndScene`/`setNaviMapMode`、`MapController.forceSetMapThemeScene`/`switchDayOrDarkTheme`/`mapStatus`、`BNRouteGuider.setBrowseStatus`。只在 `BaiduMapSDK_Map-Navi:9.0.2` 验证，升级可能失效/崩溃。关闭条件：确定 SDK 升级回归清单/替代公开 API；**无证据不要升级**。 |
| **Q-14** | 2.9.3 `ADD_MAP=true` 实验 / 2.10.0 独立 NavActivity 留档如何处理 | ❓ 未决 | 两者均已回退/留档，不是当前基线。待确认：保留为历史分支/zip 还是清理；**不要误装实验包**。关闭条件：用户决定；清理前确认备份。 |
| **Q-15** | 单测 + Debug 演示沙盒之外的验证策略 | ❓ 未决 | 现状：320 条 JVM 单测（`app/src/test` 312 + `app/src/testDebug` 8）+ `app/src/debug/` 三套真机演示/模拟沙盒（导航提醒 8 段 / 主页胶囊 10 段 / 零百桌面模拟 5 场景 + 5 音色试听）用于快速验收 UI 排版/动效/交互；instrumentation 仅 `NavStartWindowTest`。**单测绿与演示/模拟通过都不替代真实道路上的百度 HTTP 巡航、超视距、SDK 回调、TTS 听感与实车零百路测。** 待确认：是否补充更多 instrumentation/截图回归。 |
| **Q-17** | `MapSceneController.applyNaviZoom()` 死代码是否删除 | ❓ 未决 | v3.0.0 复核：方法仍定义（`MapSceneController.kt:332`）但**无任何生产调用点**；现行路径是 `pinNaviView(fixedZoom)`。关闭条件：删除（先确认无反射/外部调用）或明确保留为实验入口。**不要在没有真机证据时重新接入。** |
| **Q-23 / O02** | 同一 App 会话内长时连续导航卡顿（重启才恢复） | 🔴 未定位、未修 | 现象：第一次流畅 → 退出导航不退 App → 再次导航极卡 → 杀进程恢复。短时二次导航冒烟正常（2.9.4）。可能方向（**未验证，不要当结论**）：百度 guide/native 引擎 `onDestroy` 后仍保留 GL/路线层/会话资源；`MapSceneController` 清理不彻底；监听器/guideView/TTS 生命周期未彻底释放。关闭条件：同机复现并抓内存/GPU/`[SCENE]`/`[GUIDE]` 日志，确认是 native 引擎还是 App 资源泄漏，再决定换宿主/释放策略。 |
| **Q-29**（新） | `RoadData.confidence` 是否加门控 | ❓ 待决策 | `BaiduHorizonProvider` 由 `pos.probability` 产出、`MergedBaiduProvider` 合并，但**全仓无任何读取处** → 低概率绑路仍以 `isValid = true` 照常显示限速/相机。选项：A 加概率阈值门控（低置信度隐藏道路数据）；B 明确记录“不做置信度门控”为刻意取舍。**在决策前不要擅自加门控**（会改变现有显示行为）。 |
| **Q-30**（新） | 搜索附属设施降权的「门」意图判定偏差是否修 | ❓ 待决策 | `SearchRanking.AUXILIARY_INTENT_TOKENS` 含裸字符 `"门"`（`:43`），`:85` 用 `q.contains(it)` → 任何含「门」的查询（厦门/澳门/厦门北站）都会关闭附属设施降权，与 `DECISIONS_AND_BOUNDARIES.md` §2.14 的意图不符。选项：A 移除裸 `"门"` 并补“含门查询”单测；B 改为更精确的意图词（如「东门/西门/…/出入口」）匹配。**修改前需真机回归「昆山南」等已验收场景。** |
| **Q-31**（新） | release 签名流程是否入库 | ❓ 待决策 | v3.0.0 复核：`app/build.gradle` 无 `signingConfigs`（全仓无 `signingConfig`），`assembleRelease` 产出未签名 APK；公开包签名是仓库外独立步骤。选项：A 在仓库外维护签名脚本（保持现状，仓库零密钥）；B 引入 `signingConfigs` 但密钥参数仍走 gitignored 的 `keystore.properties`。**任何方案都不得把 keystore 密码/证书提交进 Git。** |
| **Q-32**（新） | 是否引入 Baseline Profile | ❓ 待决策（可选优化） | v3.0.0 复核：无 `profileinstaller` / `baselineProfile` / macrobenchmark。首次执行的 Compose 代码仍走解释器→JIT。B19 已消除可观测的首次展开掉帧；此项属进一步优化空间（收益/工时待评估）。 |

### 1.1 顺路收集的真实道路项（不阻塞发版）

`VA-C01`（相机采集格式，见 `VA_C01_CAMERA_CAPTURE_FORMAT.md`）、`VA-G01`、`VA-G03`（Horizon `loc.ts` 道路时钟）、`VA-L01`/`VA-L02`（红绿灯时间戳）、`VA-D02`、`VA-F04` —— 均需实车顺路采集日志后再评估，不作为待修 Bug。

---

## 2. 已关闭问题极简索引（Q-01～Q-28）

> 完整论证与原始选项见 `archive/OPEN_QUESTIONS_2.9.2_TO_2.9.5.md`。编号保留以便其它文档交叉引用。

| 编号 | 结论 | 现行落点 |
|---|---|---|
| Q-01 | 2.9.2 已提交为 `main` 基线 `bbdc2a6` / tag `v2.9.2` | `DECISIONS` §8 |
| Q-02 | 2.9.2 真机结论已给出；剩余未验证项已转入现行验证清单 | `BUG_TRACKER` §3 |
| Q-03 | **部分关闭**（spec 未改） | 本文 §1 |
| Q-04 | ✅ 已关闭并真机复测通过（`b81fd2b`）：同宿主 `ensureNavBrowseUnlocked` + `yOffset` 保留 + 条件「回正」 | `DECISIONS` §1.4 |
| Q-05 | ✅ 已关闭（`9db33d5`）：全局外观模式 + 导航夜间防眩目；**待真机白天/夜间实测** | `DECISIONS` §12.2 / `BUG_TRACKER` §3.3 |
| Q-06 | ✅ 已关闭（接受现状）：导航地图无原生红绿灯 | `DECISIONS` §3 |
| Q-07 | ✅ 已关闭（SDK 硬边界）：`setIsOnlyDisplayMainRoute` 缺 JNI | `DECISIONS` §3 / §11.2 |
| Q-08 | ✅ 已关闭：车信商业收费，不采购 | `DECISIONS` §2.6 |
| Q-09 | **未决** | 本文 §1 |
| Q-10 | ✅ 已关闭/暂缓：个性化地图未排期 | `DECISIONS` §6 |
| Q-11 | **未决（低）** | 本文 §1 |
| Q-12 | **待真实道路** | 本文 §1 |
| Q-13 | **未决** | 本文 §1 |
| Q-14 | **未决** | 本文 §1 |
| Q-15 | **未决**（验证策略） | 本文 §1 |
| Q-16 | ✅ 已被 v3.0.0 / v3.1.0 取代：公开发行包已记录 SHA-256/大小/签名核验 | `IMPLEMENTATION_STATUS` §2 |
| Q-17 | **未决**（死代码） | 本文 §1 |
| Q-18 | ✅ 已关闭：跨城搜索用户确认可用；排序问题转 Q-21 | `BUG_TRACKER` §5 |
| Q-19 | ✅ 已关闭（接受现状）：导航 HUD 红绿灯倒计时细节不再作为待修项 | `DECISIONS` §3 |
| Q-20 | ✅ 已关闭：2.9.2 已合入 `main` | `DECISIONS` §8 |
| Q-21 | ✅ 已关闭并真机验收（`e2106a9`）：双链路检索 + 双模式排序 + 子 POI 芯片 | `DECISIONS` §2.14 |
| Q-22 | ✅ 已失效：2.9.2 冻结期前提已被 B1–B19 授权开发与 v3.0.0 发版推翻 | `DECISIONS` §9（已归档） |
| Q-23 | 🔴 **未定位**（= `O02`） | 本文 §1 |
| Q-24 | ✅ 已关闭：区间速度覆盖率 <70% 隐藏平均 | `DECISIONS` §2.9 |
| Q-25 | ✅ 已关闭：保留已保存 AK + 提供“恢复内置”入口 | `DECISIONS` §2.10 |
| Q-26 | ✅ 已关闭：删除网关实现与 22 条测试，保留迁移 | `DECISIONS` §2.11 |
| Q-27 | ✅ 已关闭（`5c8d497` 细化扩展）：固定节点播报 + 双来源 + 5 音色；**待真机听感** | `DECISIONS` §2.12 / `BUG_TRACKER` §3.2 |
| Q-28 | ✅ 已关闭：未报告 accuracy 一律 APPROXIMATE | `DECISIONS` §2.13 |

---

## 3. 明确“无法确认”的信息（现行）

- 真实道路上的 HTTP 巡航电子眼下发、区间测速状态机与 `PassedCameraTracker` 过点淘汰表现（**待实车**）。
- 导航地图原生红绿灯是否曾交付/渲染：真机确认“没有”；是数据未交付还是配置未生效未进一步定位（用户接受现状，不再修）。
- 只显主路线为何未生效：真机确认仍显示备选；未再定位（SDK JNI 缺失，不再修）。
- 长时连续导航卡顿的根因：只确认“重启 App 可恢复”，未定位（见 Q-23）。
- 2.9.3 `ADD_MAP=true` / 2.10.0 独立 NavActivity 的完整实验结果：只有回退记录与留档。
- 多源定位在隧道/地库/高架的真实表现（有单测，无完整真机报告）。
- 车道商务授权的价格/配额/个人可用性（已关闭讨论）。
- 真正的 16 KB 页设备上的 native 功能表现（当前设备 `PAGE_SIZE=4096`，无法验证）。

---

## 4. 证据等级提醒

- **真机演示页 / 室内冒烟 ≠ 真实道路路测**；`BUG_TRACKER.md` §3 逐项标注了证据等级。
- **单测绿 ≠ 功能验收**；`NavStartWindowTest` 是当前唯一 instrumentation 套件。
- 任何“已修复”必须注明版本、日期与验证方式；没有真机证据的只能写“代码完成，未验证”。
