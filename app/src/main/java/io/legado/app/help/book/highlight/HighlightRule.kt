package io.legado.app.help.book.highlight

import androidx.annotation.Keep
import java.util.UUID

/** Images are content-addressed files, never base64 fields in the rule index. */
@Keep
data class HighlightRule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val keyword: String = "",
    val isRegex: Boolean = false,
    val isMultiline: Boolean = false,
    val enabled: Boolean = true,
    /** 阅读YU：只控制生效日夜间；样式仍为一套，没有夜间第二套外观。 */
    val dayEnabled: Boolean = true,
    val nightEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val global: Boolean = true,
    val bookUrl: String? = null,
    val sourceBookId: String? = null,
    val titleOnly: Boolean = false,
    val applyToStyledBooks: Boolean = true,
    val groupName: String = "",
    val styleType: String = "textColor",
    val styleColorType: String = "accent",
    val styleMode: String = "",
    val styleCssText: String = "",
    val asset: String? = null,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val importWarning: String = "",
    /** 阅读YU：为空表示适用于全部模板；否则仅随这些模板生效/导出。 */
    val templateIds: List<String>? = null
) {
    /** 阅读YU：列表快捷「随模板」关闭时的占位标识，不绑定任何真实模板。 */
    val followsTemplates: Boolean
        get() = templateIds.isNullOrEmpty() || templateIds != listOf(NO_TEMPLATE)

    fun displayName(): String = name.ifBlank { keyword.take(60).ifBlank { "标题高亮" } }
    fun activeIn(night: Boolean): Boolean = enabled && (if (night) nightEnabled else dayEnabled)
    fun appliesTo(url: String, styled: Boolean, templateId: String = "", night: Boolean = false): Boolean =
        activeIn(night) && (global || bookUrl == url) && (!styled || applyToStyledBooks) &&
            (templateIds.isNullOrEmpty() || templateId.isEmpty() || templateId in templateIds)
    fun dayNightLabel(): String = when {
        !enabled -> "已停用"
        dayEnabled && nightEnabled -> "日间 + 夜间"
        dayEnabled -> "仅日间"
        nightEnabled -> "仅夜间"
        else -> "日夜均未启用"
    }

    companion object {
        const val NO_TEMPLATE = "__yu_no_template__"
    }
}

data class HighlightPackage(
    val rules: List<HighlightRule>,
    val assets: Map<String, ByteArray>,
    val warnings: List<String> = emptyList(),
    val resources: List<io.legado.app.help.reader.ReaderAssetPayload> = emptyList()
)
