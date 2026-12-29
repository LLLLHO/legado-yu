<div align="center">

<img src="docs/yu_icon.svg" width="128" height="128" alt="阅读YU 图标">

# 阅读YU

**作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！**

forked from [rimvoid/legado](https://github.com/rimvoid/legado)（阅读 ARC；上游依次为 [Luoyacheng/legado-E](https://github.com/Luoyacheng/legado-E) → [gedoor/legado](https://github.com/gedoor/legado)）

**雨落书页，安静阅读。**

[![版本](https://img.shields.io/badge/version-3.26.122614-3E8FD6?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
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
- 当前版本：`3.26.122614`，arm64-v8a 与 armeabi-v7a 双架构（包名 `io.legado.app.debug`）
- ⚠️ 本分支签名与原版不同，无法直接覆盖安装；请先导出书架/书源/进度备份，卸载原版后安装。已装 `3.26.122400` 及以上可直接覆盖升级。

## ✨ 本分支改动

| 类别 | 说明 |
| --- | --- |
| 🚫 默认隐藏 AI | AI 入口默认全部隐藏，「外观与 AI」改名「外观」；「关于 → 阅读YU → 显示 AI 功能」重启可一键恢复 |
| 🔍 五处主题搜索 | 顶栏、底栏、封面图集、界面主题、应用主题各自实时过滤、一键清空、日夜记忆关键词 |
| ✏️ 划线与想法 | 两套独立记录、四标签目录、自选颜色与「无色」、JSON/MD 导出与备份恢复 |
| 🖌️ 高亮规则 | 保留 ARC 完整样式与九宫格气泡；日/夜独立开关、正则预选、高级编辑页可绑定模板、兼容 `.red` |
| 📖 书架与 EPUB | 全书进度条常显（未读 0%）；EPUB 全文搜索与命中定位、⋮ 编辑内容、单章/整书换源 |
| 🆕 独立更新源与图标 | 检查更新只认本仓库 Release；换上「雨落书页」图标 |

## 📝 最新版本更新内容

<!-- LATEST_RELEASE_START -->
> **v3.26.122614** · 2026-12-29 · [下载 APK](https://github.com/LLLLHO/legado-yu/releases/download/v3.26.122614/legado_app_3.26.122614_326122614.apk) · [全部版本](https://github.com/LLLLHO/legado-yu/releases)

**作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！**
### 新增
「书架头图设置」：应用主题新增第 5 项「书架头图」，与封面图集一样管理，支持创建图集、导入/导出 ZIP、重命名、删除、按名称搜索；日间/夜间主题独立选择与切换。应用主题包完整携带书架头图：日/夜绑定的头图套与「无书架头图」随主题包导出、导入，切换主题包自动应用。
「书架布局」：书架头图展示，网格/列表书架以默认已第一张图为当前头图，圆角跟随面板圆角；同一套内多图在书架页点一下即可切换下一张，书架布局新增头图高度与宽度调节滑杆，100% 宽度与书架卡片外框同宽；
### 优化 / 调整
调整主题搜索框统一复用「我的」设置页搜索框样式；
优化全文搜索结果界面；
去除书籍详情页打开后整体发灰的半透明遮罩。
### 修复
修复编辑主题保存后焦点自动落到搜索框并弹出输入法的问题。

> ⚠️ 安装提醒：签名与原版不同，无法直接覆盖安装。请先导出书架/书源/进度备份，卸载原版后安装本包；已装 3.26.122400 及以上可直接覆盖升级。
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
