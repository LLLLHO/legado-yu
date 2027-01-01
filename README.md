<div align="center">

<img src="docs/yu_icon.svg" width="128" height="128" alt="阅读YU 图标">

# 阅读YU

forked from [rimvoid/legado](https://github.com/rimvoid/legado)（阅读 ARC；上游依次为 [Luoyacheng/legado-E](https://github.com/Luoyacheng/legado-E) → [gedoor/legado](https://github.com/gedoor/legado)）

**雨落书页，安静阅读。**

[![版本](https://img.shields.io/badge/version-3.26.123101-3E8FD6?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![平台](https://img.shields.io/badge/platform-Android%208%2B-34A853?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![许可证](https://img.shields.io/badge/license-GPL--3.0-orange?style=flat-square)](LICENSE)
[![上游](https://img.shields.io/badge/forked%20from-rimvoid%2Flegado-blue?style=flat-square)](https://github.com/rimvoid/legado)

</div>

阅读YU 是基于 [阅读 Archive](https://github.com/rimvoid/legado) 的个人定制分支，为外观管理补上搜索能力，并换上「雨落书页」新图标。

应用不内置任何书籍内容。你可以自行添加书源，也可以导入本地 TXT、EPUB 书籍。

---

## 📥 下载与更新

- [GitHub Releases](https://github.com/LLLLHO/legado-yu/releases) — 安装包与更新说明（应用内「检查更新」也读取这里）
- 当前版本：`3.26.123101`，arm64-v8a 与 armeabi-v7a 双架构（包名 `io.legado.app.debug`）
- ⚠️ 本分支签名与原版不同，无法直接覆盖安装；请先导出书架/书源/进度备份，卸载原版后安装。已装 `3.26.122400` 及以上可直接覆盖升级。

## ✨ 本分支相较于ARC改动

### 新增：

| 类别 | 说明 |
| --- | --- |
| 书架 | • 导入.red主题包可识别**轮播图**，提供**书封、书脊、轮播图**三种顶部布局，书封书脊滑动切换，轮播图点击切换；<br>• 书籍新增**全书阅读进度条** |
| 主题 | 主题各板块均可搜索，新增轮播图图集设置 |
| 正文 |  • 新增划线与想法，高亮规则可选日间/夜间启用并跟随模板，导出EPUB页面模板时可带高亮；<br>• EPUB渲染下新增**全文搜索**与**内容编辑**，优化全文搜索页面显示；<br>•高亮规则编辑页大改，可自定义九宫格拉伸，显示效果绝佳，也可导入.red后缀高亮规则  |
| 图标 | 检查更新认本仓库 Release；换上「雨落书页」图标 |
| AI | 我的→关于 可一键关闭AI相关设置（个人喜好） |

<details>
<summary>📷 点击展开：书架布局示意图（书封 / 书脊 / 轮播图）</summary>

<br>

<img src="docs/shelf-layout/shelf-top-layouts.jpg" alt="书架布局示意图：书封 / 书脊 / 轮播图" width="100%">

</details>

### 修复：

- 阅读页换源长按可选“整本换源”或“单章换源”
- 去除书籍详情页打开后整体发灰的半透明遮罩
- 修复导入主题后需改名否则会被覆盖的问题
- 修复夜间模式下应用主题改名时字色看不清的问题

### 🧭 后续待更新

| 标题 | 内容 | 状态 |
| --- | --- | --- |
| **排版方案独立管理** | 把现有的阅读样式升级为可命名的「排版方案」；一套方案同时覆盖原生排版与 EPUB 页面模板，导出主题包时可一并绑定排版。 | ❌ 未完成 |
| **RED 主题提取原生排版包** | 导入 `.red` 主题时读取其中的 `reader_schema`（日间、夜间两套），把配色、背景图、字号行距、缩进、标题样式、页边距等映射为原生排版方案；RED 中绑定的高亮规则与标题样式一并带出，无法映射的字段（页边框、双页等）忽略并提示。 | ❌ 未完成 |
| **应用体积降到 25MB 以下** | 开启代码混淆与资源裁剪（R8 + `shrinkResources`），并收窄 ABI（仅保留 arm64-v8a 或按架构分开出包），目标从当前约 45MB 压到 25MB 以内。 | ❌ 未完成 |


---

## 🔧 跟随上游更新

本仓库是 `rimvoid/legado` 的直接 fork，保留上游完整提交历史：

```bash
git fetch upstream
git rebase upstream/main
```

## 🙏 致谢与许可

- 上游：[rimvoid/legado](https://github.com/rimvoid/legado) · [gedoor/legado](https://github.com/gedoor/legado)
- 沿用上游 **GPL-3.0** 协议，详见 [LICENSE](LICENSE)。

---

## 📌 以下内容同步自上游 [rimvoid/legado](https://github.com/rimvoid/legado) 的最新更新。

### 本轮更新

第十五版新增阅读主题与加载模板，并改善分页、翻页和详情页体验：

- 新增 Minecraft、明日香、诡秘之主、哆啦 A 梦四套内置阅读主题。
- 新增固定画框的滚动模板，四周装饰保持固定，正文在中央阅读框连续滚动；分页模板可单独设置翻页方式。
- 新增独立 EPUB 加载模板，默认「山茶花」，支持预览、复制编辑和导入导出，背景延伸至状态栏并适配日夜模式。
- 页面模板统一管理字体、配色、页眉页脚和布局，隐藏不适用的原生排版设置。
- 修复引号、反引号及段评图片提前跳页引起的大片留白，优化前后页快照、连续翻页与跨章衔接。
- 优化详情页加载、刷新和网页简介，定时任务入口统一放到「更多」菜单。

[查看第十五版完整更新文案](docs/releases/2026-09-24-v15.md) · [更新日志](CHANGELOG.md)

## 功能总览

| 方向 | 主要能力 |
| --- | --- |
| 阅读 | 书源与本地书籍、原生与 EPUB 排版、翻页动画、阅读样式、书签与进度 |
| 书架与详情 | 列表和网格、分组、标签、批量管理、沉浸详情、目录与定时更新 |
| 高亮与模板 | 本地 RED 规则、图案高亮、字体选择、页面 HTML/CSS/JavaScript、横排与竖排 |
| 素材与主题 | 共用图片字体库、日夜主题、背景、高级标题、页眉页脚与气泡 |
| 听书与多媒体 | 系统和网络 TTS、原文跟随、跨应用悬浮控件、漫画与视频入口 |
| AI | 可配置 AI 服务、书源搜索、书籍与章节读取、阅读记录查询及联网工具 |
| 自动化与数据 | 定时任务、缓存、备份恢复、WebDAV、对象存储与容器管理 |
| 网络 | DNS/DoH 选择、按功能分流、域名例外、服务配置与测速 |

[查看详细功能及模式差异](docs/features.md)

## 使用文档

- [页面模板：应用、分享与编写](docs/reader-templates.md)
- [网络与 DNS](docs/doh-network.md)
- [高级标题等视觉资源包](docs/visual-resource-packages.md)
- [段落规则和气泡包导入](docs/online-package-import.md)
- [Web 与 Content Provider API](api.md)
- [上游帮助文档](https://www.yuque.com/legado/wiki)

高亮规则使用本地 `.red` 文件导入。完整图片图案与复杂 CSS 效果使用 EPUB 渲染；普通正文的 EPUB 模式当前不启用段落规则与 `pclick`，原始图片 `click` 和替换净化继续支持。页面模板库提供独立备份。

本版已完成自动化与浏览器检查，尚未完成 Android 真机显示、触控和整机帧率验收。问题反馈请提供版本、渲染模式和复现步骤。

## 开源与致谢

感谢 [gedoor/legado](https://github.com/gedoor/legado)、[Luoyacheng/legado](https://github.com/Luoyacheng/legado) 及上游贡献者。定时任务功能感谢明月的贡献与支持。

项目使用了 Rhino、Jsoup、OkHttp、Glide、Miuix、Paged.js 等开源组件；各组件保留各自许可。项目许可见 [LICENSE](LICENSE)，应用内使用的组件说明见 [开源许可](app/src/main/assets/LICENSE.md)。

历史说明保存在 [2026 年 7 月更新记录](docs/changelog/2026-07.md) 和 [上游历史日志](docs/changelog/upstream-2022.md)。
