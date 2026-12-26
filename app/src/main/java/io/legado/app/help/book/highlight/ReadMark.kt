package io.legado.app.help.book.highlight

import androidx.annotation.Keep
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import splitties.init.appCtx
import java.io.File
import java.util.UUID

/** 阅读YU：选中文字「划线 / 写想法」记录；定位字段与 Bookmark 一致，便于跳回原文。 */
@Keep
data class ReadMark(
    val id: String = UUID.randomUUID().toString(),
    val bookUrl: String = "",
    val chapterIndex: Int = 0,
    val chapterPos: Int = 0,
    val chapterName: String = "",
    val quote: String = "",
    val note: String = "",
    val color: String = "#E08A2E",
    val style: String = "solid",
    /** 阅读YU：划线与想法各自独立记录，"underline" 或 "idea"。旧记录带想法自动归入想法。 */
    val kind: String = "underline",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val effectiveKind: String get() = if (kind == "idea" || (kind != "idea" && note.isNotBlank())) "idea" else "underline"
    val isUnderlineOnly: Boolean get() = effectiveKind == "underline"
    val displayTitle: String get() = quote.take(80).replace('\n', ' ')

    val isNoColor: Boolean get() = isNoColor(color)

    /** 复用高亮引擎在 EPUB 渲染下呈现划线或想法；无色保留透明可点范围以便重新选色。 */
    fun toHighlightRule(): HighlightRule = HighlightRule(
        id = "yu-mark-$id",
        name = if (effectiveKind == "idea") "想法" else "划线",
        keyword = quote,
        // 阅读YU：无色不能停用规则，否则正文不生成标记范围，点不开就无法重新设置颜色。
        enabled = true,
        dayEnabled = true,
        nightEnabled = true,
        global = false,
        bookUrl = bookUrl,
        styleType = if (effectiveKind == "idea") "background" else "underline",
        styleMode = if (effectiveKind == "idea") IDEA_STYLE_MODE else "",
        styleCssText = if (effectiveKind == "idea") {
            // 阅读YU：强制 inline，让整段命中和部分命中都渲染成同样的按行色块；
            // 单独挂在内层 span 上，底色只铺文字行，不吃掉外层规则的外扩图形。
            "display:inline;background-color:${ideaBackground(color)};"
        } else if (isNoColor) {
            "display:inline;text-decoration-line:none;"
        } else buildString {
            append("text-decoration-line:underline;")
            append("text-decoration-style:").append(
                when (style) {
                    "dashed" -> "dashed"
                    "wavy" -> "wavy"
                    "double" -> "double"
                    else -> "solid"
                }
            ).append(';')
            append("text-decoration-color:").append(color).append(';')
            append("text-decoration-thickness:2px;text-underline-offset:3px;")
        }
    )

    companion object {
        /** 阅读YU：想法底色单独分层渲染，不与用户高亮规则的九宫格/外扩图形共用同一个 span。 */
        const val IDEA_STYLE_MODE = "yu-idea-layer"
        /** 阅读YU：选色为「无色」时保留划线/想法记录与目录定位，但正文不显示任何颜色。 */
        const val NO_COLOR = "none"
        fun isNoColor(color: String?): Boolean = color.isNullOrBlank() || color.equals(NO_COLOR, ignoreCase = true)
        val COLORS = listOf("#E08A2E", "#D64545", "#2D8CD6", "#2E9E6B", "#8C5BD6")
        val COLOR_NAMES = listOf("琥珀", "朱红", "湖蓝", "青绿", "紫罗兰")
        val STYLES = listOf("solid", "dashed", "wavy", "double")
        val STYLE_NAMES = listOf("实线", "虚线", "波浪", "双线")

        /** 想法高亮色按所选颜色生成浅色底，非法值回退默认琥珀；无色返回透明以保留点击范围。 */
        fun ideaBackground(hex: String): String = if (isNoColor(hex)) "transparent" else ideaRgba(hex)

        /** 想法高亮色按所选颜色生成浅色底，非法值回退默认琥珀。 */
        fun ideaRgba(hex: String): String {
            val value = hex.takeIf { Regex("#[0-9a-fA-F]{6}").matches(it) } ?: COLORS.first()
            val r = value.substring(1, 3).toInt(16)
            val g = value.substring(3, 5).toInt(16)
            val b = value.substring(5, 7).toInt(16)
            return "rgba($r,$g,$b,.22)"
        }
    }
}

object ReadMarkStore {
    private const val MAX_MARKS_PER_BOOK = 5000
    private val gson = Gson()
    private val rootDir get() = File(appCtx.filesDir, "readMarks")
    private val listType = object : TypeToken<List<ReadMark>>() {}.type

    fun revision(): String {
        val files = rootDir.listFiles().orEmpty()
        return files.size.toString() + ":" + (files.maxOfOrNull { it.lastModified() } ?: 0L)
    }

    private fun fileFor(bookUrl: String): File = File(rootDir,
        HighlightPackageParser.sha256(bookUrl.toByteArray(Charsets.UTF_8)) + ".json")

    @Synchronized
    fun all(bookUrl: String): List<ReadMark> {
        val file = fileFor(bookUrl)
        if (!file.isFile) return emptyList()
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            val parsed = gson.fromJson<List<ReadMark>>(raw, listType) ?: emptyList()
            parsed.filter { it.bookUrl == bookUrl && it.quote.isNotBlank() }
                .map { if (it.kind != "idea" && it.note.isNotBlank()) it.copy(kind = "idea") else it }
        }.getOrDefault(emptyList()).sortedByDescending { it.createdAt }
    }

    @Synchronized
    fun put(mark: ReadMark) {
        require(mark.bookUrl.isNotBlank() && mark.quote.isNotBlank()) { "划线内容不能为空" }
        require(mark.quote.length <= 8192 && mark.note.length <= 16384) { "划线或想法内容过长" }
        val list = all(mark.bookUrl).toMutableList()
        val unchanged = list.firstOrNull { it.id == mark.id }
        if (unchanged != null) {
            list[list.indexOf(unchanged)] = mark.copy(updatedAt = System.currentTimeMillis())
        } else {
            require(list.size < MAX_MARKS_PER_BOOK) { "划线与想法数量超过上限" }
            list.add(0, mark)
        }
        save(mark.bookUrl, list)
    }

    @Synchronized
    fun delete(id: String, bookUrl: String) = save(bookUrl, all(bookUrl).filterNot { it.id == id })

    @Synchronized
    fun clearBook(bookUrl: String) {
        fileFor(bookUrl).delete()
        syncBookHighlightRules(bookUrl, emptyList())
    }

    private fun save(bookUrl: String, marks: List<ReadMark>) {
        rootDir.mkdirs()
        val file = fileFor(bookUrl)
        val temp = File(rootDir, file.name + ".tmp")
        temp.writeText(gson.toJson(marks), Charsets.UTF_8)
        if (file.exists()) file.delete()
        check(temp.renameTo(file)) { "无法保存划线与想法" }
        // 阅读YU：只增量同步当前这本书，避免每次点击「划线/写想法」都全量扫描重写规则库。
        syncBookHighlightRules(bookUrl, marks)
    }

    private var allSynced = false

    /** 阅读YU：首次启动时做一次全量迁移/同步，之后改由单书增量同步。 */
    @Synchronized
    fun ensureSynced() {
        if (!allSynced) syncAllHighlightRules()
    }

    /** 阅读YU：将全部划线与想法同步到高亮引擎，用于首次迁移与备份恢复。 */
    @Synchronized
    fun syncAllHighlightRules() {
        val urls = rootDir.listFiles().orEmpty().filter { it.isFile && it.extension == "json" }
            .mapNotNull { file ->
                runCatching {
                    val parsed = gson.fromJson<List<ReadMark>>(file.readText(Charsets.UTF_8), listType)
                    parsed?.firstOrNull()?.bookUrl
                }.getOrNull()
            }.distinct()
        val rules = urls.flatMap { all(it) }.sortedByDescending { it.createdAt }.map { it.toHighlightRule() }
        runCatching {
            // 122601 曾把 yu-mark-* 写进用户规则库，迁移时清理一次并改由内部规则库承载。
            HighlightRules.store.pruneMarkRules()
            HighlightRules.markStore.replaceMarkRules(rules)
            allSynced = true
        }.onFailure { error ->
            io.legado.app.constant.AppLog.put("同步划线与想法到高亮引擎失败", error)
        }
    }

    /** 阅读YU：只替换当前书的 yu-mark-* 内部规则，其余书不受影响。 */
    @Synchronized
    fun syncBookHighlightRules(bookUrl: String, marks: List<ReadMark>) {
        if (!allSynced) {
            syncAllHighlightRules()
            return
        }
        val rules = marks.filter { it.bookUrl == bookUrl }
            .sortedByDescending { it.createdAt }.map { it.toHighlightRule() }
        runCatching {
            HighlightRules.store.pruneMarkRules()
            HighlightRules.markStore.replaceBookMarkRules(bookUrl, rules)
        }.onFailure { error ->
            io.legado.app.constant.AppLog.put("同步划线与想法到高亮引擎失败", error)
        }
    }

    /** 随 App 备份导出/导入。 */
    @Synchronized
    fun backupTo(target: File) {
        target.mkdirs()
        rootDir.listFiles().orEmpty().filter { it.isFile && it.extension == "json" }.forEach {
            it.copyTo(File(target, it.name), overwrite = true)
        }
    }

    @Synchronized
    fun restoreFrom(source: File) {
        if (!source.isDirectory) return
        rootDir.mkdirs()
        source.listFiles().orEmpty().filter { it.isFile && it.extension == "json" }.forEach {
            runCatching {
                val parsed = gson.fromJson<List<ReadMark>>(it.readText(Charsets.UTF_8), listType) ?: return@runCatching
                parsed.firstOrNull()?.bookUrl?.let { url -> save(url, parsed.filter { m -> m.bookUrl == url }) }
            }
        }
        syncAllHighlightRules()
    }
}
