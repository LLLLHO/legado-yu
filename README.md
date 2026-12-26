<div align="center">

<img src="docs/yu_icon.svg" width="128" height="128" alt="阅读YU 图标">

# 阅读YU

**作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！**

forked from [rimvoid/legado](https://github.com/rimvoid/legado)（阅读 ARC；上游依次为 [Luoyacheng/legado-E](https://github.com/Luoyacheng/legado-E) → [gedoor/legado](https://github.com/gedoor/legado)）

**雨落书页，安静阅读。**

[![版本](https://img.shields.io/badge/version-3.26.122613-3E8FD6?style=flat-square)](https://github.com/LLLLHO/legado-yu/releases)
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
| 🖌️ **高亮规则增强** | 保留原版阅读 Archive 的完整高亮样式与九宫格气泡效果，规则列表可直接切换「日间启用 / 夜间启用」（默认全天启用，样式只有一套）；高级编辑页可绑定阅读模板，完整兼容 `.red` 规则包；编辑页匹配框底部附常用正则预选 |
| 📖 **阅读体验修复** | EPUB 渲染下恢复全文搜索与命中定位，长按换源弹出「单章换源 / 整书换源」；修复主题包导入覆盖、夜间名称字色、首页封面残缺三处问题 |
| 🎨 **雨落书页图标** | 蓝色圆角底 + 白色展开书页 + 三滴雨，呼应「YU = 雨」，适配圆形与圆角图标遮罩 |
| 🆕 **独立更新源** | 「检查更新」指向本仓库的 Release，不再误报上游 9.24 旧包 |

---

## 📝 最新版本更新内容

<!-- LATEST_RELEASE_START -->
> **v3.26.122613** · 2026-12-26 · [下载 APK](https://github.com/LLLLHO/legado-yu/releases/download/v3.26.122613/legado_app_3.26.122613_326122613.apk) · [全部版本](https://github.com/LLLLHO/legado-yu/releases)

**作者肘击AI跟随自己喜好做着玩的，可能bug很多！！！**
【本版修复】
- 修复：EPUB 渲染下点击划线与想法打不开弹窗 —— 点击监听全局注册并改用动态 token，模板桥白名单补 `readMark`，点击可正常重新选色、编辑
- 修复：想法高亮被高亮规则吞掉 —— 想法底色改为整段覆盖规则，规则命中的文字内套独立想法 span，只铺文字行底色、不改行高
- 修复：划线/想法污染高亮规则列表、点击略卡 —— 不再写入用户规则库，改为单书增量同步；删除与备份恢复同步生效
- 修复：原生排版下想法底色不显示 —— 直接按记录的字面量匹配绘制，绕开规则同步（原生划线按当前约定仍不显示）
- 修复：选「无色」后那段文字点不开、自定义颜色不生效及点击自定义颜色崩溃 —— 无色保留透明可点范围但不绘制；取色回调绑定当前弹窗并修正 FragmentManager 归属
- 修复：EPUB 渲染高级标题关不掉、章名堆字与模板报错 —— 移除 EPUB 渲染高级标题相关的全部注入、菜单入口、模板导出携带项与 lottie 资源，仅保留原生排版的高级标题
- 修复：EPUB 渲染下右上角 ⋮ 菜单缺少「编辑内容」—— 已补上，打开、保存刷新、重置还原均可用
- 修复：高亮规则列表卡片过高 —— 改为紧凑行，只保留「日间 / 夜间」两个独立开关，移除「随模板」按钮
【本版新增 / 调整】
- 新增：划线与想法选色增加「无色」（保留记录与目录定位，正文不绘制）和自定义颜色，自定义入口换成吸管图标
- 调整：目录/书签页「划线 / 想法」卡片更紧凑 —— 颜色圆点与章名同行，想法原文斜体并加分割线，原文最多两行省略
- 调整：高亮规则列表可直接切换「日间 / 夜间」启用状态（高级编辑页的模板绑定保留）
- 调整：书架阅读进度条与阅读页全书进度同口径，未读时也显示 0%

> ⚠️ 安装提醒：签名与原版不同，无法直接覆盖安装。请先导出书架/书源/进度备份，卸载原版后安装本包；已装 3.26.122400 及以上版本可直接覆盖升级。
<!-- LATEST_RELEASE_END -->

---

## 📥 下载与更新

- **[GitHub Releases](https://github.com/LLLLHO/legado-yu/releases)** — 安装包与更新说明（应用内「检查更新」也读取这里）
- **[上游阅读 Archive](https://github.com/rimvoid/legado)** — 原版项目，源码与功能来源

当前版本：`3.26.122613`，提供 arm64-v8a 与 armeabi-v7a 双架构安装包。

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
