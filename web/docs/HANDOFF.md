# HANDOFF.md — Velora Web 开发交接基线（v0.1.0-dev / M4 前半段完成）

> 阶段：**v0.1.0-dev（M0–M3 全部代码、55 项 Vitest 单测与桌面浏览器模拟验收完成，M4 前半段 `web/deploy/` 模板与零密钥/隔离/构建复验已完成；`web/` 全部改动目前位于工作区尚未提交 Git）**；对标 Android 基线：**v3.1.1 / versionCode 40（commit `91d5912`）**。
> 目录边界：Web 端文档与代码全部位于 `<工作区>/web/`（含独立 `web/.gitignore`）；**严禁改动任何 Android 现有目录结构与文件**（`app/`、`gradle/`、`build.gradle`、`settings.gradle`、`project-docs/`、`backend/` 等）。
> 原则：**未实车验证一律如实标【未验证】；界面严格极简少字；只改用户确认的范围，范围外问题汇报由用户决策。**

---

## 1. 一句话现状

Web 端（iPhone Safari / PWA）已完成 **M0（知识库建档）、M1（同域薄代理 + 核心纯逻辑 1:1 移植与单测）、M2（极简巡航主界面 + 隐藏 7 连点 10 段巡航模拟模式）、M3（按需 rAF 省电优化 + 静态缓存分层 + 零百加速与 5 套离线 WAV 语音 + 完整设置/数据服务密钥页 + PWA Manifest/SW 封装）** 及 **M4 前半段（`web/deploy/` Caddy + Node.js systemd 轻量模板、全量零密钥/零个人路径/目录隔离核验与构建单测复验）**；`web/server`（8/8）与 `web/client`（47/47）合计 55 项单测全绿、桌面浏览器 `390×844` 竖屏模拟验收全部通过；**公网 HTTPS 部署、iPhone Safari 真机模拟验收与实车道路验证均尚未进行【未验证】**，下一节点为 **M4 后半段（用户确认后提交 `web/`、公网 HTTPS 上线与 iPhone 真机模拟验收）**。

---

## 2. 当前事实快照

| 项 | 值 |
|---|---|
| 所属仓库 / 分支 | 与 Android 同仓 `main` 分支（远端 `origin` = `https://github.com/zouhhx/Velora.git`）；`web/` 尚未 commit |
| Web 根目录 | `<工作区>/web/`（已含 `docs/`、`deploy/`、`server/`、`client/`、`.gitignore`） |
| 第一版范围（方案 A） | 巡航限速仪表 + 零百加速（含复用 Android 10 个预制离线 WAV，默认冰糖）+ 极简设置与数据服务密钥页 + 隐藏 7 连点模拟模式 + PWA 封装；**不含地图、不含内置导航、不含超速提示音** |
| 联网通道现状（已确认） | 服务端已落地 `/api/health`、`/api/cruise/detection|refresh` 及预留 `/api/lamp/static|dynamic`、`/ws/horizon`；领域层已落地全套纯解析与 `RoadDataMerger`；因超视距与红绿灯试用已过期，前端 `WebCruiseProvider` 当前**仅启用纯 HTTP 巡航**，设置页「服务状态」对超视距/红绿灯如实标「预留（未启用）」 |
| 关键优化已落地 | ① 5 个 Canvas/弹簧动画组件统一改为**按需启停 rAF**（静止与非严重超速 0 CPU/GPU）；② 静态缓存分层（`.html`/`sw.js`/`manifest.webmanifest` 为 `no-cache`，仅 `/assets/*` 为 `immutable`，其余无哈希静态资源 `max-age=86400`） |
| 验证状态 | 【代码确认】`web/server` `typecheck` + `build`、`web/client` `typecheck` + `build` 零错误；`web/deploy/` 模板已落地且全量零密钥/零个人路径/目录隔离核验通过；【单测确认】55/55 绿（server 8 + client 47）；【桌面模拟确认】390×844 竖屏巡航 10 段、零百 5 场景、离线 WAV、历史展开/单删弹窗、AK 覆盖/恢复、深浅色与 PWA 资产均通过；【未验证】公网 HTTPS 部署、iPhone Safari/PWA 真机与实车路测全部未验证 |

---

## 3. 下一阶段待办（M4 后半段）

1. **M4 已拍板约束（2026-12-11 用户确认）**：
   - **WQ-04 部署模板**：仅提供 **Caddy + Node.js systemd 直接运行模板**（最轻量，不建 Docker Compose）——已落地 `web/deploy/`（公网实测【未验证】）；
   - **WQ-07 根文档互链**：M4 **暂不动根 `README.md` 与 `project-docs/`**（保持 100% 隔离在 `web/` 内），待公网部署并用 iPhone 真机验收完成后再补互链。
2. **M4 剩余待办**：
   - 经用户确认后执行 `web/` 的 Git 提交（仅提交 `web/`，不触碰工作区外其他文件）；
   - 协助在用户公网 HTTPS 服务器按 `web/deploy/DEPLOY.md` 上线，并用 iPhone Safari / 主屏幕 PWA 完成 `BUG_TRACKER.md` §2.1 真机模拟验收（`WEB-V01`~`WEB-V05`），随后回写 `web/docs/` 证据状态（实车项 `WEB-R01`~`WEB-R05` 在有车前一律维持【未验证】）。

---

## 4. 关键技术边界与禁止事项

- **不要**改动任何 Android 目录结构、Gradle 配置或 `app/` 源码（含根 `.gitignore`）。
- **不要**在 Git 源码或文档中写入任何真实 AK、MiMo Key、密码或个人绝对路径。
- **不要**让浏览器前端直接 `fetch` 百度服务端接口（必须走同域 `web/server` 代理）。
- **不要**发明 Android 端不存在的功能，不要在界面堆砌说明小字、新手引导弹窗或冗长提示文案。
- **不要**加回「超速提示音」开关或蜂鸣提示音（Web 端声音仅保留零百离线 WAV 语音）。
- **不要**让道路限速参与超速标红/闪烁判定（警示唯一依据活跃电子眼/区间自身限速，绝不回退道路限速）。
- **不要**把单测通过或桌面浏览器模拟验收写成「已真机验证」或「已实车验证」。

---

## 5. 交接阅读顺序

1. `HANDOFF.md`（本文，当前快照与 M4 待办）→ 2. `IMPLEMENTATION_STATUS.md`（M0–M3 逐批次实际改动与证据等级）→ 3. `ARCHITECTURE.md`（实际目录、缓存策略、通道现状与映射）→ 4. `DECISIONS_AND_BOUNDARIES.md` & `PRODUCT_REQUIREMENTS.md`（红线与功能边界）→ 5. `BUG_TRACKER.md` & `OPEN_QUESTIONS.md`（待真机/实车验证项与 M4 待决项）。
