<div align="center">

<img src="docs/yu_icon.svg" width="128" height="128" alt="阅读YU 图标">

# 阅读YU

**【作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！】**

forked from [rimvoid/legado](https://github.com/rimvoid/legado)（阅读 ARC；上游依次为 [Luoyacheng/legado-E](https://github.com/Luoyacheng/legado-E) → [gedoor/legado](https://github.com/gedoor/legado)）

**雨落书页，安静阅读。**

[![版本](https://img.shields.io/badge/version-3.26.122613-3E8FD6?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![平台](https://img.shields.io/badge/platform-Android%208%2B-34A853?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![许可证](https://img.shields.io/badge/license-GPL--3.0-orange?style=flat-square)](LICENSE)
[![上游](https://img.shields.io/badge/forked%20from-rimvoid%2Flegado-blue?style=flat-square)](https://github.com/rimvoid/legado)

</div>

阅读YU 是基于 [阅读 Archive](https://github.com/rimvoid/legado) 的个人定制分支，去掉了干扰阅读的 AI 入口，为外观管理补上搜索能力，并换上「雨落书页」新图标。

应用不内置任何书籍内容。你可以自行添加书源，也可以导入本地 TXT、EPUB 书籍。

> 🧰 **配套网页工具「阅读工具箱」**：[在线使用](https://llllho.github.io/reading-toolkit/) · [GitHub 仓库](https://github.com/LLLLHO/reading-toolkit)
> 做得比较粗糙，但能用，可改字体、制作arc能用的高亮规则、编辑与制作建议阅读模板等。

---

## 📥 下载与更新

- [GitHub Releases](https://github.com/LLLLHO/legado-yu/releases) — 安装包与更新说明（应用内「检查更新」也读取这里）
- 当前版本：`3.26.122613`，arm64-v8a 与 armeabi-v7a 双架构（包名 `io.legado.app.debug`）
- ⚠️ 本分支签名与原版不同，无法直接覆盖安装；请先导出书架/书源/进度备份，卸载原版后安装。已装 `3.26.122400` 及以上可直接覆盖升级。

## ✨ 本分支改动

| 类别 | 说明 |
| --- | --- |
| 🚫 默认隐藏 AI | AI 入口默认全部隐藏，「外观与 AI」改名「外观」；「关于 → 阅读YU → 显示 AI 功能」重启可一键恢复AI功能 |
| 🔍 主题搜索 | 应用主题、界面主题、顶栏、底栏、封面图集均可**搜索**， 修改：导入应用主题后**无需改名**，夜间模式下改名的字色问题|
| ✏️ 划线与想法 | 新增划线与想法，与书签并列，可自选颜色、JSON/MD 导出与备份恢复（原生渲染下划线不可见） |
| 🖌️ 高亮规则 | 新增日/夜启用开关、正则预选，**可绑定模板，导出模板时可选是否导出高亮** |
| 📖 书架与 EPUB阅读页 | 书架新增**全书进度条**；EPUB渲染下新增**全文搜索、编辑内容、单章/整书换源** |
| 🆕 独立更新源与图标 | 检查更新只认本仓库 Release；换上「雨落书页」图标 |

## 📝 最新版本更新内容

<!-- LATEST_RELEASE_START -->
> **v3.26.122613** · 2026-12-27 · [下载 APK](https://github.com/LLLLHO/legado-yu/releases/download/v3.26.122613/legado_app_3.26.122613_326122613.apk) · [全部版本](https://github.com/LLLLHO/legado-yu/releases)

阅读YU 3.26.122613，基于 rimvoid/legado（阅读 Archive v3.26.09242230）。以下为相对原版的全部改动。

**【作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！】**

### 新增
- 「雨落书页」新图标，应用名改为阅读YU。
- 五处主题搜索：顶栏、底栏、封面图集、界面主题、应用主题各自独立搜索，实时过滤、一键清空、日夜标签各自记忆关键词。
- 划线与想法两套独立记录与四标签目录，支持 EPUB 与原生渲染下显示、点击编辑、长按分享、JSON/MD 导出及备份恢复。
- 划线与想法自选颜色，含「无色」与自定义吸管取色；想法底色整段铺色并覆盖高亮规则，不改行距；卡片布局紧凑。
- 高亮规则日间/夜间独立开关、常用正则预选，高级编辑页可绑定阅读模板，兼容 `.red` 规则包。
- 书架「显示阅读进度」开关，全书进度条常显、未读显示 0%，与阅读页全书进度同口径。
- EPUB 渲染模式新增全文搜索与命中定位。
- EPUB 渲染模式右上角 ⋮ 菜单新增「编辑内容」，可打开、保存刷新与重置还原。
- 「关于 → 阅读YU → 显示 AI 功能」一键开关，重启可恢复全部 AI 入口。
- 独立更新源，检查更新只认本仓库正式 Release。

### 优化
- AI 入口默认全部隐藏，「外观与 AI」改名为「外观」。
- 高亮规则列表改为紧凑行，仅保留日间/夜间两个开关。
- 长按换源改为「单章换源 / 整书换源」二选一。
- 发布构建仅含 arm64-v8a 与 armeabi-v7a 双架构，安装包约 44.8 MB。

### 修复
- 主题包导入不再覆盖旧主题、编辑页名称夜间字色、首页封面偶尔残缺。
- 数据库升级兼容旧书与旧备份。

> ⚠️ 安装提醒：签名与原版不同，无法直接覆盖安装；请先导出书架/书源/进度备份，卸载原版后安装本包，已装 3.26.122400 及以上可直接覆盖升级。
<!-- LATEST_RELEASE_END -->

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
