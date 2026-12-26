<div align="center">

<img src="docs/yu_icon.svg" width="128" height="128" alt="阅读YU 图标">

# 阅读YU

**作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！**

forked from [rimvoid/legado](https://github.com/rimvoid/legado)（阅读 ARC；上游依次为 [Luoyacheng/legado-E](https://github.com/Luoyacheng/legado-E) → [gedoor/legado](https://github.com/gedoor/legado)）

**雨落书页，安静阅读。**

[![版本](https://img.shields.io/badge/version-3.26.122601-3E8FD6?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![平台](https://img.shields.io/badge/platform-Android%208%2B-34A853?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![许可证](https://img.shields.io/badge/license-GPL--3.0-orange?style=flat-square)](LICENSE)
[![上游](https://img.shields.io/badge/forked%20from-rimvoid%2Flegado-blue?style=flat-square)](https://github.com/rimvoid/legado)

</div>

阅读YU（阅读 3.0 / 开源阅读 Legado 定制版）是基于 [阅读 Archive](https://github.com/rimvoid/legado)（源自 [Legado](https://github.com/gedoor/legado)）的个人定制分支，去掉了干扰阅读的 AI 入口，为外观管理补上搜索能力，并换上「雨落书页」新图标。

应用不内置任何书籍内容。你可以自行添加书源，也可以导入本地 TXT、EPUB 书籍。

> 🧰 **配套网页工具「阅读工具箱」**：[在线使用](https://llllho.github.io/reading-toolkit/) · [GitHub 仓库](https://github.com/LLLLHO/reading-toolkit)
做得比较粗糙，但能用，可改字体、制作arc能用的高亮规则、编辑与制作建议阅读模板等。

---

## ✨ 本分支改动

| 类别 | 说明 |
| --- | --- |
| 🔍 **五处主题搜索** | 顶栏、底栏、封面图集、界面主题、应用主题各自拥有独立搜索框，按名称实时过滤、不区分大小写，支持一键清空与「没有匹配的项目」提示；白天/夜间标签各自记住关键词 |
| 🚫 **默认隐藏 AI** | 设置页 AI 配置、底部导航 AI 标签、AI 聊天/图片/世界书、阅读页 AI 按钮与 AI 朗读多角色/智能配乐等入口默认全部隐藏；「外观与 AI」改名为「外观」 |
| 🔁 **AI 一键开关** | 想用回 AI？在「关于 → 阅读YU → 显示 AI 功能」打开开关并重启应用，所有 AI 入口即恢复；关闭并重启再次隐藏 |
| 🖌️ **高亮规则增强** | 保留原版阅读 Archive 的完整高亮样式与九宫格气泡效果，每条规则可单独勾选「日间启用 / 夜间启用」（默认全天启用，样式只有一套），还能绑定阅读模板随模板导出，完整兼容 `.red` 规则包；编辑页匹配框底部附常用正则预选 |
| 📖 **阅读体验修复** | EPUB 渲染下恢复全文搜索与命中定位，长按换源弹出「单章换源 / 整书换源」；修复主题包导入覆盖、夜间名称字色、首页封面残缺三处问题 |
| 🎨 **雨落书页图标** | 蓝色圆角底 + 白色展开书页 + 三滴雨，呼应「YU = 雨」，适配圆形与圆角图标遮罩 |
| 🆕 **独立更新源** | 「检查更新」指向本仓库的 Release，不再误报上游 9.24 旧包 |

---

## 📝 最新版本更新内容

<!-- LATEST_RELEASE_START -->
> **v3.26.122601** · 2026-12-25 · [下载 APK](https://github.com/LLLLHO/legado-yu/releases/download/v3.26.122601/legado_app_3.26.122601_326122601.apk) · [全部版本](https://github.com/LLLLHO/legado-yu/releases)

**作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！**

**【BUG多，别下！！】**
【本版修复】
- 修复：EPUB 渲染下新建的划线与想法看不到 —— 保存划线/想法后自动同步为高亮规则进入渲染引擎，此前已保存的旧记录打开章节时也会自动补齐；删除与备份恢复同步生效
- 修复：阅读页右上角 ⋮ 菜单里缺少「高级标题管理」—— 现已在 ⋮ 菜单「高亮规则」下方直接加入，日间/夜间、EPUB 与原生渲染下均可打开
- 修正：README 中「阅读工具箱」在线使用地址改为 https://llllho.github.io/reading-toolkit/
【122600 起继承的全部功能】
- 回退：高亮规则板块恢复原版阅读 Archive 实现，还原百分比九宫格气泡与 border-image-width:auto、原版编辑页与管理页；原生渲染的图片高亮回到原版状态，不再额外绘制
- 新增：每条高亮规则可选「日间启用 / 夜间启用」（默认全天启用，样式仍为一套）；规则可绑定阅读模板，模板导出时可选「带高亮 / 不带高亮」
- 新增：高亮编辑页「匹配内容」输入框底部加入四个常用正则预选（“...”、《...》、【...】、「...」），不会写正则也能轻松新建
- 拆分：划线与想法改为两套独立记录，目录/书签页拆成「目录 / 书签 / 划线 / 想法」四标签；每条长按可分享，沿用正文选区的摘录分享模板；右上角 ⋮ 可导出划线/想法的 JSON 与 MD，随备份一起导出恢复
- 显示：EPUB 与原生渲染下划线保存后立即显示；原生渲染按实线/虚线/波浪/双线与自选颜色绘制下划线；点击划线文字弹出想法（含整段划线）
- 新增：书架布局设置增加「显示阅读进度」开关（默认开），网格封面底部细进度条、列表细条 + 百分比，未读隐藏
- 新增：阅读页右上角 ⋮ 的「更多设置」中也可进入「高级标题管理」
- 兼容：高亮规则索引兼容旧版 v2 格式并自动规范化回 v1，文件损坏时自动备份原文件不闪退
【此前已稳定的基础改动】
- 五处主题搜索（顶栏、底栏、封面图集、界面主题、应用主题），实时过滤、一键清空、日夜标签各自记忆关键词
- AI 默认隐藏并保留一键开关：关于 → 阅读YU → 显示 AI 功能，重启生效；「外观与 AI」改名为「外观」
- EPUB 渲染下恢复全文搜索与命中定位；长按换源弹出「单章换源 / 整书换源」
- 修复主题包导入覆盖、编辑页夜间名称字色、首页封面偶尔残缺三处问题
- 独立更新源：检查更新只认 LLLLHO/legado-yu 的正式 Release，不再误报上游旧包
- 换上「雨落书页」新图标（YU = 雨）
- 安装包约 44.9 MB：非调试发布构建，仅 arm64-v8a 与 armeabi-v7a 双架构，功能、界面、包名与签名不变
配套网页工具「阅读工具箱」（不是 APK，打开链接即用）：https://llllho.github.io/reading-toolkit/ ，可制作 ARC 高亮与页面模板，导出的 readerTemplate.json 等模板文件可直接导入阅读YU。

> ⚠️ 安装提醒：签名与原版不同，无法直接覆盖安装。请先导出书架/书源/进度备份，卸载原版后安装本包；已装 3.26.122400 及以上版本可直接覆盖升级。
<!-- LATEST_RELEASE_END -->

---

## 📥 下载与更新

- **[GitHub Releases](https://github.com/LLLLHO/legado-yu/releases)** — 安装包与更新说明（应用内「检查更新」也读取这里）
- **[上游阅读 Archive](https://github.com/rimvoid/legado)** — 原版项目，源码与功能来源

当前版本：`3.26.122601`，提供 arm64-v8a 与 armeabi-v7a 双架构安装包。

> ⚠️ **安装前必读**：本分支签名与原版不同，**无法直接覆盖安装**。请先在原版 App 内导出一次完整备份（书架、书源、阅读进度），卸载原版后安装阅读YU，再导入备份即可无缝衔接。

---

## 🔧 跟随上游更新

本仓库保留了上游完整提交历史，并额外配置 `upstream` 指向 `rimvoid/legado`：

```bash
git fetch upstream
git rebase upstream/main
# 如出现冲突，只改对应文件后 git add <文件> && git rebase --continue
```

本分支改动以「新增组件 + 界面隐藏」为主，冲突面很小；每个功能独立成 commit，便于精准合并。

---

## 🙏 致谢与许可

- 上游：[rimvoid/legado](https://github.com/rimvoid/legado) · [gedoor/legado](https://github.com/gedoor/legado)
- 本项目沿用上游 **GPL-3.0** 协议，详见 [LICENSE](LICENSE)。
