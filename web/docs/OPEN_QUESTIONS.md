# OPEN_QUESTIONS.md — Velora Web 未决与待观察事项

> 基线：**v0.1.0-plan（2026-12-11）**。
> 本文只记录当前尚未最终拍板或需后续实测/排期决定的事项；已确定决策见 `DECISIONS_AND_BOUNDARIES.md`，平台硬边界见 `BUG_TRACKER.md`。

---

## 1. 当前未决 / 待观察事项

| 编号 | 事项 | 状态 | 要点与关闭条件 |
|---|---|---|---|
| **WQ-01** | HTTP 巡航 `type=1/5/9` 测速/区间电子眼是否稳定携带 `speed_limit` | 🟡 待实测 | 2026-12-10 两次无车请求均命中城市普通道路非测速眼（`type=2/3/10`），未直接目击测速眼样本；按百度文档与历史解析逻辑测速眼携带 `speed_limit`。关闭条件：后续有车路测或用户同意再对已知测速高架发 1 次定向请求确认。 |
| **WQ-02** | iOS Safari `Geolocation` 的 `GOOD` 精度门槛标定 | 🟡 待实测 | Web 无卫星数与来源字段，初步计划以 `accuracy <= 25m`（速度展示另要求 `speed != null && isFinite && >= 0`）作为 `GOOD` 门槛；高架/城市峡谷是否过严或过松需实车校准。关闭条件：实车日志校准后定稿。 |
| **WQ-03** | iOS Safari 未解锁 `AudioContext` 时的极简交互表现 | 🟡 代码已落地，待真机确认 | 已在 M3 `accelVoice.ts` 实现借用户首次点击/触摸静默解锁且不弹提示框；待 M4 在 iPhone Safari 真机直达零百页验证是否需要补充极简状态处理。 |
| **WQ-04** | 服务器部署方式偏好（Caddy + Node 直接运行 vs Docker Compose） | ✅ 已拍板，模板已落地（实机部署【未验证】） | 用户确认：**仅提供 Caddy + Node.js systemd 直接运行模板**（最轻量，不写 Docker Compose）；已在 `web/deploy/` 落地 `Caddyfile.example`、`velora-web.service.example` 与 `DEPLOY.md`，待公网实机部署验证。 |
| **WQ-05** | 未来是否立项第二期「展开地图 + 地点搜索 + 一键拉起原生 App 导航」 | ⏸ 暂缓（第一期不做） | 第一版按方案 A 不接地图、不申请百度浏览器端 AK。若后续有需求，需额外申请免费百度浏览器端 AK（绑定域名 Referer）接入 `BMapGL`，并用服务端 AK 代理 Suggestion/Place/Direction，选完路线一键拉起 Apple / 高德 / 百度原生 App。关闭条件：第一版验收后再由用户决定是否立项。 |
| **WQ-06** | 若未来续费或更换新百度服务端 AK 后的前端通道接入与真机联调 | 🟡 服务端与领域层已预留 | `web/server`（`/ws/horizon`、`/api/lamp/*`）与领域层纯解析/合并均已落地并通过单测；前端当前保持纯 HTTP 巡航（设置页如实标「预留（未启用）」），换新有效 AK 后再补前端 WS/Lamp 客户端并真机联调。 |
| **WQ-07** | Android 与 Web 两端 `README.md` / `project-docs/` 互链时机 | ✅ 已拍板（2026-12-11） | 用户确认：**M4 暂不动根 `README.md` 与 `project-docs/`**（继续保持 100% 隔离在 `web/` 内），待公网部署并用 iPhone 真机验收完成后再补互链。 |
