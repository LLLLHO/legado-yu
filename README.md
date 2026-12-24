<div align="center">

<img src="docs/yu_icon.svg" width="128" height="128" alt="阅读YU 图标">

# 阅读 YU

**雨落书页，安静阅读。**

[![版本](https://img.shields.io/badge/version-3.26.122410-3E8FD6?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![平台](https://img.shields.io/badge/platform-Android%208%2B-34A853?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
[![许可证](https://img.shields.io/badge/license-GPL--3.0-orange?style=flat-square)](LICENSE)
[![上游](https://img.shields.io/badge/forked%20from-rimvoid%2Flegado-blue?style=flat-square)](https://github.com/rimvoid/legado)

</div>

阅读 YU 是基于 [阅读 Archive](https://github.com/rimvoid/legado)（源自 [Legado](https://github.com/gedoor/legado)）的个人定制分支，去掉了干扰阅读的 AI 入口，为外观管理补上搜索能力，并换上「雨落书页」新图标。

应用不内置任何书籍内容。你可以自行添加书源，也可以导入本地 TXT、EPUB 书籍。

---

## 📝 最新版本更新内容

<!-- LATEST_RELEASE_START -->
> **v3.26.122410** · 2026-12-24 · [下载 APK](https://github.com/LLLLHO/legado-yu/releases/download/v3.26.122410/legado_app_3.26.122410_326122410.apk) · [全部版本](https://github.com/LLLLHO/legado-yu/releases)

- 新增：EPUB 渲染模式下恢复全文搜索，搜索结果可定位到命中词所在页（支持正则结果）
- 新增：阅读页换源图标长按改为弹出「单章换源 / 整书换源」二选一菜单，与旧版逻辑一致
- 新增：高亮规则支持日间/夜间独立颜色与夜间专用 CSS、夜间专用背景图，编辑页可切换日夜实时预览
- 新增：高亮规则可绑定页面模板（新建默认绑定当前模板，留空为全局生效），规则与模板一起生效
- 新增：高亮图片拉伸方式可选「自动 / 整图拉伸 / 九宫格 / 平铺 / 原尺寸」与自定义九宫格切角
- 修复：九宫格按原图像素固定切片并显式声明 border-image-width，解决与 .red 规则图片拉伸比例不一致的问题
- 兼容：完全保留 .red 规则包导入导出，新增字段随 .red 一起打包，旧规则不受影响

> ⚠️ 安装提醒：签名与原版不同，无法直接覆盖安装。请先导出书架/书源/进度备份，卸载原版后安装本包，再导入备份。
<!-- LATEST_RELEASE_END -->

---

## ✨ 本分支改动

| 类别 | 说明 |
| --- | --- |
| 🔍 **五处主题搜索** | 顶栏、底栏、封面图集、界面主题、应用主题各自拥有独立搜索框，按名称实时过滤、不区分大小写，支持一键清空与「没有匹配的项目」提示；白天/夜间标签各自记住关键词 |
| 🚫 **默认隐藏 AI** | 设置页 AI 配置、底部导航 AI 标签、AI 聊天/图片/世界书、阅读页 AI 按钮与 AI 朗读多角色/智能配乐等入口默认全部隐藏；「外观与 AI」改名为「外观」 |
| 🔁 **AI 一键开关** | 想用回 AI？在「关于 → 阅读YU → 显示 AI 功能」打开开关并重启应用，所有 AI 入口即恢复；关闭并重启再次隐藏 |
| 🖌️ **高亮规则增强** | 日间/夜间独立配色与背景图、规则随页面模板生效、图片拉伸方式可选，完整兼容 `.red` 规则包 |
| 📖 **阅读体验修复** | EPUB 渲染下恢复全文搜索与命中定位，长按换源弹出「单章换源 / 整书换源」；修复主题包导入覆盖、夜间名称字色、首页封面残缺三处问题 |
| 🎨 **雨落书页图标** | 蓝色圆角底 + 白色展开书页 + 三滴雨，呼应「YU = 雨」，适配圆形与圆角图标遮罩 |
| 🆕 **独立更新源** | 「检查更新」指向本仓库的 Release，不再误报上游 9.24 旧包 |

---

## 📥 下载与更新

- **[GitHub Releases](https://github.com/LLLLHO/legado-yu/releases)** — 安装包与更新说明（应用内「检查更新」也读取这里）
- **[上游阅读 Archive](https://github.com/rimvoid/legado)** — 原版项目，源码与功能来源

当前版本：`3.26.122410`，提供 arm64-v8a 安装包。

> ⚠️ **安装前必读**：本分支签名与原版不同，**无法直接覆盖安装**。请先在原版 App 内导出一次完整备份（书架、书源、阅读进度），卸载原版后安装阅读 YU，再导入备份即可无缝衔接。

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
