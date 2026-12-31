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

> 🧰 **配套网页工具「阅读工具箱」**：[在线使用](https://llllho.github.io/reading-toolkit/) · [GitHub 仓库](https://github.com/LLLLHO/reading-toolkit)
> 做得比较粗糙，但能用，可改字体、制作arc能用的高亮规则、编辑与制作建议阅读模板等。

---

## 📥 下载与更新

- [GitHub Releases](https://github.com/LLLLHO/legado-yu/releases) — 安装包与更新说明（应用内「检查更新」也读取这里）
- 当前版本：`3.26.123101`，arm64-v8a 与 armeabi-v7a 双架构（包名 `io.legado.app.debug`）
- ⚠️ 本分支签名与原版不同，无法直接覆盖安装；请先导出书架/书源/进度备份，卸载原版后安装。已装 `3.26.122400` 及以上可直接覆盖升级。

## ✨ 本分支相较于ARC改动

新增：

| 类别 | 说明 |
| --- | --- |
| 书架布局 | 导入.red主题包可识别**轮播图**，提供**书封、书脊、轮播图**三种顶部布局，书封书脊滑动切换，轮播图点击切换；书籍新增**全书阅读进度条**； |
| 主题 | 主题各板块均可搜索，新增轮播图图集设置 |
| 正文 | 新增划线与想法，高亮规则可选日间/夜间启用，导出EPUB页面模板时可带高亮 |
| 更新图标 | 检查更新认本仓库 Release；换上「雨落书页」图标 |
| AI | 我的→关于 可一键关闭AI相关设置（个人喜好） |

<details>
<summary>📷 点击展开：书架布局示意图（书封 / 书脊 / 轮播图）</summary>

<br>

<img src="docs/shelf-layout/shelf-top-layouts.jpg" alt="书架布局示意图：书封 / 书脊 / 轮播图" width="100%">

</details>

修复：

- 修复EPUB渲染下无法**全文搜索**与**内容编辑**的问题
- 阅读页换源长按可选“整本换源”或“单章换源”
- 去除书籍详情页打开后整体发灰的半透明遮罩
- 修复导入主题后需改名的问题
- 修复夜间模式下应用主题改名字色看不清的问题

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
