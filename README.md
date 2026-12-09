<div align="center">

# Velora

极简 Android 巡航限速与导航仪表。

`v3.0.0` · `Android 8.0+` · `arm64-v8a`

<br>

### [▶ 观看在线演示](https://zouhhx.github.io/Velora/)

<sub>宽屏产品短片，请使用电脑浏览器观看 · 手机端可看 <a href="https://zouhhx.github.io/Velora/interactive.html">交互版演示</a></sub>

<br>

[下载 APK](https://github.com/zouhhx/Velora/releases) · [开发文档](project-docs/)

</div>

---

平时开车不想一直开着吵闹的导航，只想看清当前限速、测速拍照、区间均速和路口红绿灯；真要认路时，点右上角微缩地图直接搜地点开导航。所有道路与测速数据来自百度地图开放平台真实接口。

- **巡航**：当前道路限速、前方测速拍照（无测速不打扰，有测速按 `<10%` 变红、`>10%` 变红闪烁）、区间均速、红绿灯倒计时。
- **导航**：地点搜索与子入口选择、路线预览、车道与测速融合提醒、严重超速四边红光、单指拖图与回正、MiMo 语音播报。
- **零百**：内置于设置页，纯 GPS 测 0–100 km/h，支持加速度计辅助起步。

## 使用与构建

- **直接安装**：在 [Releases](https://github.com/zouhhx/Velora/releases) 下载 `v3.0.0` 公开包即可使用（已内置地图 AK、服务端超视距 AK 与 MiMo Key）。
- **密钥到期**：百度超视距巡航与红绿灯为 15 天试用，过期后进 **地图页右上角设置 → 数据服务与密钥** 更换自己的服务端 AK（[百度控制台申请图解](docs/BAIDU_AK_GUIDE.md)）。
- **源码编译**：复制 `local.properties.example` 为 `local.properties` 填入密钥，运行 `.\gradlew.bat assembleDebug`（公开包包名 `com.zouhu.speedlimit`，SHA-1 `BB:27:23:23:0A:06:55:5D:F9:51:2F:D4:F2:FE:07:26:CC:9F:D1:5E`）。

---

<sub>Kotlin 2.2 · Jetpack Compose · Baidu Map/Nav SDK 9.0.2 · OkHttp · EncryptedSharedPreferences</sub>

<br>

写在结尾：做这个软件的原因是我喜欢开快车而且经常开车超速被拍，开着导航确实就有测速拍照提醒但是因为我不喜欢开着导航听它废话，所以想自己做一个只提醒超速的软件出来，在让gpt调研国内三家地图平台的开放平台之后发现百度给的权限能够满需我的需求，我这个想法是切实可行，所以开始做了这么个软件。做的过程蛮曲折的，最开始的主开发模型是ds和qwen4max，后来半成品的时候bug太多，ds根本修不好，就引入了kimi k3.1pro来view代码找漏洞，然后最后出个清单让ds对着修，但ds能力还是不够，还是有很多问题修不好。后来又开了Google的pro会员，可以用上了neon，让neon审了一遍代码之后很多问题彻底水落石出了，也成功修好了(御三家还是强啊)。另外ui花了挺多时间调的，因为我想要的就是极简和流畅的动画，所以会发现整个软件的整体ui设计极其克制，我发现ai做的ui都会加进去很多文字注释，好像都形成一种独特的风格了，现在看软件和web一眼就能感觉出这是不是ai写的。其实ai写是这个时代必要的了，给想法就能实现谁不喜欢呢。但就是因为门槛低了所以会出现很多粗制滥造的软件和web。廉价的ui，千篇一律的风格，或许在这个ai时代，看似ai把人与人距离和门槛拉近了，其实是把人越拉越远了，会用且能用好ai和用不好ai，这两种人群的差距会越来越大了。
