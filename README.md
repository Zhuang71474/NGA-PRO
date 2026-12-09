# NGA玩家社区PRO

基于开源项目 [ymback/NGA-CLIENT-VER-OPEN-SOURCE](https://github.com/ymback/NGA-CLIENT-VER-OPEN-SOURCE) 协议与资源深度重构的现代原生 Android NGA 客户端（Kotlin + Jetpack Compose + Material 3），专为 **Android 15 / 144Hz OLED 旗舰机（如 iQOO 13）** 优化。

## 核心亮点
- **1:1 还原官方正式版 UI（零广告纯净版）**：深炭黑顶栏 + 经典暖黄羊皮纸底色 + 琥珀金点缀，彻底去除开屏广告、信息流广告与楼层间广告。
- **原生 144Hz 丝滑阅读**：自研纯 Kotlin UBB 解析器与 Compose 原生楼层渲染，内置全套 AC 娘 / A2 / 企鹅 / 潘斯特 / 大头表情包与确定性 `[dice]` 骰子计算。
- **完整社区闭环**：内置 WebView 登录（自动捕获 Cookie）+ 手动 Cookie 导入 + 多账号切换；发新帖、引用回复、楼中贴条、系统相册直传附件、赞/踩、收藏、站内通知。
- **PRO 增强特性**：
  - **纯黑 AMOLED 护眼模式**一键切换（适配 OLED 屏）
  - **关键词屏蔽 & 用户黑名单**（帖子列表与楼层双过滤，支持临时展开）
  - **AI 长帖智能总结**（支持自定义 OpenAI 兼容接口：DeepSeek / 通义千问 / 内网大模型）
  - **高清多图画廊**（双指缩放 + 一键保存原图至相册）

## 本地编译
需要 JDK 17 与 Android SDK 35：
```bash
./gradlew testDebugUnitTest assembleRelease
```

## 开源协议
本项目沿用上游开源仓库的 **GNU General Public License v2.0 (GPL-2.0)** 协议，详见 [LICENSE](LICENSE)。
