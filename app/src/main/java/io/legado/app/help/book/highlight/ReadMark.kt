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

    /** 复用高亮引擎在原生与 EPUB 渲染下呈现划线或想法。 */
    fun toHighlightRule(): HighlightRule = HighlightRule(
        id = "yu-mark-$id",
        name = if (effectiveKind == "idea") "想法" else "划线",
        keyword = quote,
        enabled = true,
        dayEnabled = true,
        nightEnabled = true,
        styleType = if (effectiveKind == "idea") "background" else "underline",
        styleCssText = if (effectiveKind == "idea") {
            "background-color:rgba(224,138,46,.16);"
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
        val COLORS = listOf("#E08A2E", "#D64545", "#2D8CD6", "#2E9E6B", "#8C5BD6")
        val COLOR_NAMES = listOf("琥珀", "朱红", "湖蓝", "青绿", "紫罗兰")
        val STYLES = listOf("solid", "dashed", "wavy", "double")
        val STYLE_NAMES = listOf("实线", "虚线", "波浪", "双线")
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
        syncAllHighlightRules()
    }

    private fun save(bookUrl: String, marks: List<ReadMark>) {
        rootDir.mkdirs()
        val file = fileFor(bookUrl)
        val temp = File(rootDir, file.name + ".tmp")
        temp.writeText(gson.toJson(marks), Charsets.UTF_8)
        if (file.exists()) file.delete()
        check(temp.renameTo(file)) { "无法保存划线与想法" }
        syncAllHighlightRules()
    }

    /** 阅读YU：将全部划线与想法同步到高亮引擎，EPUB 与原生渲染才显示得出。 */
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
            HighlightRules.store.replaceMarkRules(rules)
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
    }
}
