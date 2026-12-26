package io.legado.app.help.book.highlight

import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.model.localBook.epubcore.direct.EpubDirectResource
import io.legado.app.model.localBook.epubcore.direct.EpubDirectSession
import io.legado.app.model.localBook.epubcore.layout.EpubCoreLayoutConfig
import splitties.init.appCtx
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale

object HighlightRules {
    const val BACKUP_DIR = "highlightRules"
    private const val MARK_RULES_DIR = "readMarkHighlightRules"
    val store by lazy { HighlightRuleStore(File(appCtx.filesDir, BACKUP_DIR), ReaderAssets.store) }
    /** 阅读YU：划线与想法专用的内部规则库，不出现在「高亮规则」管理页与规则包导出中。 */
    val markStore by lazy { HighlightRuleStore(File(appCtx.filesDir, MARK_RULES_DIR), ReaderAssets.store) }
    /** 高亮与划线共用同一份渲染缓存，划线变化也要让章节重新注入。 */
    fun revision(): String {
        ReadMarkStore.ensureSynced()
        return store.revision() + "|markRules:" + markStore.revision() + "|marks:" + ReadMarkStore.revision()
    }

    /** 渲染时合并用户高亮规则与划线/想法规则；管理页只读 store。 */
    fun active(bookUrl: String, styled: Boolean, night: Boolean = false, templateId: String = ""): List<HighlightRule> {
        ReadMarkStore.ensureSynced()
        return store.active(bookUrl, styled, night, templateId) + markStore.active(bookUrl, styled, night, templateId)
    }

    fun palette(config: EpubCoreLayoutConfig? = null) = HighlightStyle.Palette(
        text = cssColor(config?.textPaint?.color ?: ReadBookConfig.textColor),
        accent = cssColor(ReadBookConfig.textAccentColor),
        background = cssColor(config?.backgroundColor ?: ReadBookConfig.bgMeanColor),
        night = AppConfig.isNightTheme
    )

    /** 阅读YU：EPUB/模板渲染时想法完全跳过高亮规则，改由独立想法层直接着色。 */
    private fun renderingRules(bookUrl: String, styled: Boolean, night: Boolean, templateId: String): List<HighlightRule> =
        active(bookUrl, styled, night, templateId).filterNot { it.styleMode == ReadMark.IDEA_STYLE_MODE }

    fun decorate(html: String, bookUrl: String, styled: Boolean, host: String, config: EpubCoreLayoutConfig): String =
        HighlightDocument.apply(html,
            renderingRules(bookUrl, styled, AppConfig.isNightTheme, config.readerTemplate?.id.orEmpty()),
            palette(config),
            { id -> EpubDirectSession.baseUrl("highlight-asset/" + id, host) },
            ideas = ReadMarkStore.all(bookUrl)
        )

    fun decorateTemplate(html: String, bookUrl: String, host: String, templateId: String = ""): String =
        HighlightDocument.apply(html,
            renderingRules(bookUrl, false, AppConfig.isNightTheme, templateId),
            HighlightStyle.Palette(
                text = "var(--reader-text-color,#222)", accent = "var(--reader-accent,#555)",
                background = "var(--reader-page-background,#fff)"
            ),
            { id -> EpubDirectSession.baseUrl("highlight-asset/" + id, host) },
            ideas = ReadMarkStore.all(bookUrl)
        )

    fun resource(path: String, headOnly: Boolean = false): EpubDirectResource? {
        if (!path.startsWith("highlight-asset/")) return null
        val id = path.removePrefix("highlight-asset/")
        val file = store.assetFile(id) ?: return ReaderAssets.resource(
            io.legado.app.help.reader.ReaderAssetReferences.URL_PREFIX + id, headOnly)
        val prefix = file.inputStream().use { input ->
            val bytes = ByteArray(24)
            val count = input.read(bytes)
            if (count > 0) bytes.copyOf(count) else byteArrayOf()
        }
        val mime = HighlightPackageParser.imageMime(prefix) ?: return null
        return EpubDirectResource(
            mimeType = mime, encoding = null, statusCode = 200, reasonPhrase = "OK",
            headers = mapOf("Content-Length" to file.length().toString(), "Cache-Control" to "private, max-age=31536000",
                "Access-Control-Allow-Origin" to "*"),
            stream = if (headOnly) ByteArrayInputStream(byteArrayOf()) else file.inputStream()
        )
    }

    private fun cssColor(value: Int): String = String.format(Locale.ROOT, "rgba(%d,%d,%d,%.3f)",
        value ushr 16 and 255, value ushr 8 and 255, value and 255, (value ushr 24 and 255) / 255.0)
}
