# IMPLEMENTATION_STATUS.md — v3.0.0+ 实施记录与历史索引

> 基线：**v3.0.0 / versionCode 38**（发行 tag `v3.0.0` → `069c57f`，2026-12-06）。
> 本文只记录 **v3.0.0 及之后** 的实施；v2.9.2 → v3.0.0 的全部历史明细已冷归档（见 §3 历史索引）。
> 纪律：**代码修改不等于问题解决；未执行的测试不记为通过。**

---

## 1. 状态口径（沿用，勿改语义）

`尚未开始` / `正在处理` / `代码已修改，等待验证` / `已验证解决` / `部分解决` / `等待产品决策` / `等待设备或真实道路验证` / `暂缓处理` / `不再适用/已撤回` / `回归`

- “代码已修改，等待验证”= 有实际代码变更但无真机/道路验收，**不得写成已解决**。
- “部分解决”= 只覆盖部分触发路径，剩余路径仍保留在原记录中。
- 证据等级见 `README.md` §8（【代码确认】/【单测确认】/【真机确认】/【未验证】/【阻塞】/【历史】）。

---

## 2. v3.0.0 基线事实

| 项 | 值 |
|---|---|
| 版本 | `versionName "3.0.0"` / `versionCode 38`（`2.10.0` 按既定规则跳过） |
| 发行 tag | `v3.0.0` → `069c57f`（v3.0.0 发版提交）；历史 tag `v2.9.5`（`d589dcd`）/`v2.9.4`/`v2.9.3`/`v2.9.2` 保留 |
| 远端 | `origin` = `https://github.com/zouhhx/Velora.git`（GitHub Release 已上线） |
| 自动化基线 | JVM **308 / 306 passed / 0 failures / 2 live skipped**（60 suites，含 `testDebug`）；`assembleRelease`（含 `lintVitalRelease`）通过；instrumentation 4/4 为 2.9.4 历史记录。**本次文档整理未重跑任何测试**，该数字沿用 2026-12-06 记录值 |
| 公开发行包 | `Velora-v3.0.0-public.apk`（已上传 GitHub Release `v3.0.0` 存档，本地已清理，`124,083,369` bytes / 118.34 MiB，SHA-256 `256EFBA87F567FF532C6F2026E151441BDBEA5987EA24D81B4B94BBA443A4BB5`，`debuggable=false`，已按发版决策内置地图 AK + 服务端 `HORIZON_AK` + MiMo Key 以支持开箱即用，**不含** `HORIZON_SK` 与任何 Debug 诊断/演示页，签名 SHA-1 不变；不纳入 Git，Git 源码保持零密钥） |
| 本机调试包 | 按需经 `gradlew.bat assembleDebug` 本地构建（含 `local.properties` 凭据，**不外发**）；`dist/Velora-preview-debug.apk` 仍为 `b81fd2b` 产物未覆盖 |
| 备份分支 | `backup/full-audit-20261203`（本机留存，未合入）；`exp/nav-activity` 已结项归档；旧公开快照分支 `public-main` 已于 2026-12-09 删除 |

### 2.1 v3.0.0 由哪些批次组成（摘要，明细见归档）

| 批次 | 提交 | 一句话 | 归档位置 |
|---|---|---|---|
| B17 | `a19f41f` | 导航态电子眼/区间/超速提醒对齐主页（`NavAlertResolver`）、HTTP 巡航码值 53 与丢星重置修复、`PassedCameraTracker` 过点淘汰、主页 160 满表动态限速牌与贴底三档排版、Debug 双演示沙盒 | `archive/IMPLEMENTATION_STATUS_2.9.5_TO_3.0.0.md` §39 |
| B18 | `6ccbf0c` | 历史审计高危项加固：`SecretStore` 瞬时异常保盘、算路回调异常护栏 + `_state` 原子更新、`TtsPlayer` 离主线程 `prepare()` 与孤儿 WAV 清理、Horizon 红绿灯 1Hz 轮询去冻结、`CruiseUiState` 脱敏、零百定位引用计数与 FUSED 卫星数对齐 | 同上 §40 |
| B19 | `00f59f7` | 冷启动首次展开小地图掉帧优化：`bindHost` 零 I/O 绑定 + `shouldTriggerNaviInit` 延后 `BaiduNaviManager.init()`、`MapChrome` 空闲离布局预热、根部 6 字段 `CruiseShellSettings` 遥测隔离、展开首帧冗余 JNI 守卫 | 同上 §41 |
| 发版 | `ee7e347` / `069c57f` | 版本号 3.0.0/38、源码零密钥核验、公开 Release 包构建与安全核验、v3.0.0 展示页与根 `README.md` 更新 | 同上 §42 |

---

## 3. 历史索引（冷归档，按需翻查）

| 想查什么 | 去哪里 |
|---|---|
| v2.9.2 原始全量技术审计（**只读原件，禁止修改**） | `archive/VELORA_TECHNICAL_AUDIT_MASTER_REPORT_2.9.2.md` |
| v2.9.2 → v2.9.5 封版前实施详情（B1–B8、§3–§31） | `archive/IMPLEMENTATION_STATUS_2.9.2_TO_2.9.5.md` |
| v2.9.5 → v3.0.0 累计实施明细（B9–B19、§32–§42，含批次总览表） | `archive/IMPLEMENTATION_STATUS_2.9.5_TO_3.0.0.md` |
| UI 重构阶段 0–4 施工总纲与逐阶段交接日志 | `archive/UI_REFACTOR_PLAN.md`（现行规范见 `DESIGN_SYSTEM.md`） |
| 独立 NavActivity 实验失败结项 | `archive/EXP_NAV_ACTIVITY.md` |
| 2.9.3/2.9.4 地图恢复专项验收 | `archive/MAP_RESTORE_ACCEPTANCE.md` |
| 早期版本演进与失败尝试 | `archive/DEVELOPMENT_HISTORY.md` |
| 2.9.2 时代 Bug 正文 / 冻结期结论 / 编号历史 | `archive/BUG_TRACKER_2.9.2_TO_2.9.5.md` |
| Q-01～Q-28 全部历史问题（含已关闭项论证） | `archive/OPEN_QUESTIONS_2.9.2_TO_2.9.5.md` |
| 已被推翻的历史阶段性决策（如 2.9.2 冻结期规则） | `archive/DECISIONS_2.9.2_TO_2.9.5.md` |

---

## 4. v3.0.0+ 实施记录

> 新批次在此追加，格式沿用归档文件的「背景 / 实际改动 / 验证状态（严格区分证据等级）」三段式。
> 记录时必须写明：提交 hash、日期、涉及符号、**证据等级**（单测 / 室内冒烟 / 真机演示 / 真实道路路测），以及未验证项的去向（`BUG_TRACKER.md` 或 `OPEN_QUESTIONS.md`）。

### 4.1 待办（截至 2026-12-09）

- 无新增实施批次；v3.0.0 已发版。
- `main` 在发版提交 `069c57f` 之后仅含文档整理（`project-docs/` 瘦身与冷热归档）、Apple 风格产品短片上线（`docs/index.html`，旧交互演示归档至 `docs/interactive.html`）、新增 `docs/BAIDU_AK_GUIDE.md` 与根 `README.md` 精简（`c78ac71` / `8daf10c`），**无功能代码变更**。
- 未决与待真实道路验证项统一维护在 `OPEN_QUESTIONS.md`（未决/待验证）与 `BUG_TRACKER.md`（已知限制 / SDK 硬边界 / 待路测）。
- 发版后待办见 `HANDOFF.md` §3。
