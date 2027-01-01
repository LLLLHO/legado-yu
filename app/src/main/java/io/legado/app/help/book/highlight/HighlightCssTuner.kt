package io.legado.app.help.book.highlight

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Declaration-list helpers for the highlight rule editor's live tuner.
 * It only rewrites the value of known properties and never changes other text,
 * so importing/exporting the CSS text stays untouched outside edited fields.
 */
object HighlightCssTuner {
    data class NineSlice(
        val stretch: List<Double>,
        val width: Double,
        val height: Double,
        val content: List<Double>?,
        /** Imported .red rules may declare only the 4 stretch numbers; keep that form on write. */
        val legacy: Boolean = false
    )

    private val lengthPattern = Regex("^(0|[+-]?[0-9]+(\\.[0-9]+)?(px|em|rem|%))$")

    private fun propertyRegex(property: String) =
        Regex("(?i)(^|;)(\\s*" + Regex.escape(property) + "\\s*:\\s*)([^;]*)")

    fun value(css: String, property: String): String? =
        propertyRegex(property).find(css)?.groupValues?.get(3)?.trim()?.takeIf { it.isNotEmpty() }

    fun setValue(css: String, property: String, newValue: String): String {
        val match = propertyRegex(property).find(css)
        if (match != null) {
            val group = match.groups[3] ?: return css
            return css.substring(0, group.range.first) + newValue + css.substring(group.range.last + 1)
        }
        val trimmed = css.trim().trimEnd(';').trimEnd()
        return if (trimmed.isEmpty()) "$property: $newValue" else "$trimmed; $property: $newValue"
    }

    /** Default line height used when a content box exists: one glyph plus both image borders. */
    fun contentLineHeight(spec: NineSlice): Double? {
        val c = spec.content ?: return null
        val glyph = c[3] - c[1]
        if (glyph <= 0.0) return null
        val k = 1.0 / glyph
        return 1.0 + c[1] * k + (spec.height - c[3]) * k
    }

    fun removeValue(css: String, property: String): String {
        val match = propertyRegex(property).find(css) ?: return css
        val start = match.groups[1]?.range?.first ?: match.range.first
        val result = css.substring(0, start) + css.substring(match.range.last + 1)
        return result.trim().trimStart(';').trim()
    }

    fun parseNineSlice(
        css: String,
        fallbackWidth: Double = 0.0,
        fallbackHeight: Double = 0.0
    ): NineSlice? {
        val spec = value(css, "reeden-background-nine-slice")
            ?: value(css, "--reeden-background-nine-slice") ?: return null
        val groups = spec.split('/').map { it.trim() }
        fun numbers(text: String) = Regex("[+-]?[0-9]+(?:\\.[0-9]+)?")
            .findAll(text).map { it.value.toDouble() }.toList()
        val stretch = numbers(groups.getOrNull(0).orEmpty())
        if (stretch.size != 4) return null
        // Reeden v1 exports only the 4 stretch numbers; derive canvas dimensions from the image.
        if (groups.size == 1) {
            if (fallbackWidth <= 0.0 || fallbackHeight <= 0.0) return null
            return NineSlice(stretch, fallbackWidth, fallbackHeight, null, legacy = true)
        }
        val size = numbers(groups[1])
        val content = if (groups.size >= 3) numbers(groups[2]) else null
        if (size.size != 2) return null
        if (content != null && content.size != 4) return null
        if (size[0] <= 0.0 || size[1] <= 0.0) return null
        return NineSlice(stretch, size[0], size[1], content)
    }

    fun formatNineSlice(spec: NineSlice): String {
        if (spec.legacy) return spec.stretch.joinToString(" ") { fmt(it) }
        val base = spec.stretch.joinToString(" ") { fmt(it) } + " / " +
            fmt(spec.width) + " " + fmt(spec.height)
        return if (spec.content == null) base else base + " / " + spec.content.joinToString(" ") { fmt(it) }
    }

    fun setNineSlice(css: String, spec: NineSlice): String {
        val property = if (value(css, "reeden-background-nine-slice") != null)
            "reeden-background-nine-slice" else "--reeden-background-nine-slice"
        return setValue(css, property, formatNineSlice(spec))
    }

    fun valid(spec: NineSlice): Boolean {
        val w = spec.width
        val h = spec.height
        val s = spec.stretch
        if (w <= 0.0 || h <= 0.0) return false
        if (s.any { it < 0.0 } || s[0] >= s[2] || s[1] >= s[3] || s[2] > w || s[3] > h) return false
        val c = spec.content ?: return true
        if (c.any { it < 0.0 }) return false
        return c[0] < c[2] && c[1] < c[3] && c[2] <= w && c[3] <= h
    }

    /** Split "1.5em" into ("1.5", "em"); blank or non-numeric returns empty strings. */
    fun splitLength(raw: String?): Pair<String, String> {
        val text = raw?.trim().orEmpty()
        val match = Regex("^([+-]?[0-9]*\\.?[0-9]+)([a-zA-Z%]*)$").find(text)
            ?: return "" to ""
        return match.groupValues[1] to match.groupValues[2]
    }

    /** Resolve one side of padding, falling back to the shorthand declaration. */
    fun padding(css: String, side: String): String {
        value(css, "padding-$side")?.let { return it }
        val parts = value(css, "padding")?.split(Regex("\\s+"))
            ?.filter { it.isNotEmpty() }.orEmpty()
        if (parts.isEmpty()) return "0px"
        val index = when (side) {
            "top" -> 0
            "right" -> 1
            "bottom" -> 2
            else -> 3
        }
        return when (parts.size) {
            1 -> parts[0]
            2 -> parts[index % 2]
            3 -> if (index == 3) parts[1] else parts[index]
            else -> parts.getOrElse(index) { parts[0] }
        }
    }

    fun isLength(raw: String): Boolean = lengthPattern.matches(raw.trim())

    fun fmt(value: Double): String {
        val rounded = (value * 1000.0).roundToLong() / 1000.0
        return if (abs(rounded - floor(rounded)) < 1e-9) rounded.toLong().toString()
        else rounded.toString()
    }
}
