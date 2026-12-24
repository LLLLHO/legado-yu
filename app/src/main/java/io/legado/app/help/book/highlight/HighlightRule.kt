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
    /** Orange-style day/night switches. Both default on for rules created before this feature. */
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
    /** Simple day/night colors, independent of any raw CSS. Empty means follow the theme. */
    val dayColor: String? = null,
    val nightColor: String? = null,
    /** Optional night-only CSS and background image overrides; empty means reuse day settings. */
    val nightStyleCssText: String? = null,
    val nightAsset: String? = null,
    /** Empty means the rule applies to every template; otherwise only these template IDs. */
    val templateIds: List<String>? = null,
    /** "", "stretch", "nineSlice", "tile", "original". Empty keeps legacy auto geometry. */
    val stretchMode: String? = null,
    /** Explicit nine-slice source pixels: x1,y1,x2,y2 (optionally followed by width,height). */
    val nineSliceSpec: String? = null
) {
    fun displayName(): String = name.ifBlank { keyword.take(60).ifBlank { "标题高亮" } }
    fun appliesTo(url: String, styled: Boolean, templateId: String = "", night: Boolean = false): Boolean =
        enabled && (nightEnabled || !night) && (dayEnabled || night) &&
        (global || bookUrl == url) && (!styled || applyToStyledBooks) &&
        (templateIds.isNullOrEmpty() || templateId.isEmpty() || templateId in templateIds)
    fun dayNightLabel(): String = when {
        !enabled -> "已停用"
        dayEnabled && nightEnabled -> "日间 + 夜间"
        dayEnabled -> "仅日间"
        nightEnabled -> "仅夜间"
        else -> "日夜均未启用"
    }
}

data class HighlightPackage(
    val rules: List<HighlightRule>,
    val assets: Map<String, ByteArray>,
    val warnings: List<String> = emptyList(),
    val resources: List<io.legado.app.help.reader.ReaderAssetPayload> = emptyList()
)
