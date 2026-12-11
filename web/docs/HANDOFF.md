# HANDOFF.md — Velora Web 开发交接基线（v0.2.0-dev / M4 + 地图与切页动效已落地）

> 阶段：**v0.2.0-dev（M0–M4 前半段已推 `84ce9e8` 并在公网 HTTPS 跑通 `/api/health`；最新一批「GPU 切页转场 + 纯 GPU 红光 + 1:1 Android 小地图/展开大地图 + 去导航外跳」代码与 60 项 Vitest 单测已完成，待提交推送与手机真机验收）**；对标 Android 基线：**v3.1.1 / versionCode 40（commit `91d5912`）**。
> 目录边界：Web 端文档与代码全部位于 `<工作区>/web/`（含独立 `web/.gitignore`）；**严禁改动任何 Android 现有目录结构与文件**（`app/`、`gradle/`、`build.gradle`、`settings.gradle`、`project-docs/`、`backend/` 等）。
> 原则：**未实车验证一律如实标【未验证】；界面严格极简少字；只改用户确认的范围，范围外问题汇报由用户决策。**

---

## 1. 一句话现状

Web 端（iPhone Safari 优先 / 兼顾 Android 浏览器与 PWA）已完成 **M0–M3、M4 部署模板与公网 HTTPS 首次跑通**，并最新落地了 **高德 JS API 2.0 高分屏底图（同域 `/_AMapService/*` 服务端注入 `jscode`，保留百度 `BMapGL` 回退）、静态双羽化层纯 GPU `translate3d/opacity` 120Hz 展开过渡（零每帧 `mask-image` 重绘）、地图 `touch-action: none`、GPU 推入/弹出切页转场、纯 GPU `SevereEdgeGlow` 红光与顶栏「去导航」外跳**；`web/server`（10/10）与 `web/client`（51/51）合计 **61 项单测全绿**；**本批高德底图与纯 GPU 展开过渡部署后的手机真机验收、iPhone Safari 真机验收及全部实车道路验证均仍处于【未验证】**。

---

## 2. 当前事实快照

| 项 | 值 |
|---|---|
| 所属仓库 / 分支 | 与 Android 同仓 `main` 分支（远端 `origin` = `https://github.com/zouhhx/Velora.git`）；M0–M4 前半段已推 `84ce9e8`，本批地图与动效改动待提交 |
| Web 根目录 | `<工作区>/web/`（已含 `docs/`、`deploy/`、`server/`、`client/`、`.gitignore`） |
| 当前功能范围 | 巡航限速仪表 + 右上角羽化小地图/弹簧展开大地图（`BMapGL` + 无 AK 降级 `MapBackdrop` + 「去导航」一键拉起系统/高德/百度/Apple 地图）+ 零百加速（含复用 Android 10 个预制离线 WAV，默认冰糖）+ 极简设置与密钥页 + 隐藏 7 连点模拟模式 + PWA 封装；**不含内置网页实时导航、不含超速提示音** |
| 联网通道现状（已确认） | 服务端已落地 `/api/health`、`/api/config`（下发高德 Web Key / 可选百度浏览器 AK，绝不暴露安全密钥）、`/_AMapService/*`（服务端注入 `jscode`）、`/api/cruise/detection|refresh` 及预留 `/api/lamp/static|dynamic`、`/ws/horizon`；前端巡航仅启用纯 HTTP 巡航，底图优先走高德 JS API 2.0 |
| 关键优化已落地 | ① Canvas/弹簧动画组件按需启停 rAF；② `SevereEdgeGlow` 纯 GPU `opacity` 呼吸；③ 地图展开改用静态双羽化层纯 GPU `translate3d/opacity`（零每帧 `mask-image` 重绘）+ `touch-action: none`；④ 稳定 key 的 GPU 推入/弹出切页堆栈；⑤ 静态缓存分层 |
| 验证状态 | 【代码确认】`web/server` 与 `web/client` `typecheck` + `build` 零错误，全量零密钥/零个人路径/目录隔离核验通过；【单测确认】61/61 绿（server 10 + client 51）；【真机实测】`8e4f3c8` 已确认统一比例尺与首次展开零空白生效；【未验证】本批高德底图清晰度/手感与纯 GPU 120Hz 展开过渡的真机表现、iPhone Safari 全部真机项与实车路测均未验证 |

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
