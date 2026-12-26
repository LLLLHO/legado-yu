package io.legado.app.help.book.highlight

import android.graphics.Color
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.StyleSpan
import android.text.style.MetricAffectingSpan
import androidx.core.graphics.toColorInt
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.ui.book.read.page.entities.TextLine
import io.legado.app.ui.book.read.page.entities.column.BaseColumn
import io.legado.app.ui.book.read.page.entities.column.TextBaseColumn
import io.legado.app.ui.book.read.page.entities.column.TextColumn
import io.legado.app.ui.book.read.page.entities.column.TextHtmlColumn

/** Native paint spans share the matcher; complex box/image CSS is handled by the Direct renderer. */
class NativeHighlights(
    rules: List<HighlightRule>,
    palette: HighlightStyle.Palette,
    marks: List<ReadMark> = emptyList()
) {
    // 阅读YU：原生划线/想法直接按 ReadMark 字面量匹配绘制，不依赖内部 yu-mark-* 规则同步。
    private val userRules = rules.filterNot { it.id.startsWith("yu-mark-") }
    private val matcher = HighlightMatcher(userRules)
    private val styles = userRules.associate { rule ->
        rule.id to HighlightStyle.declarations(rule, palette) { "" }
    }
    private val fonts = userRules.flatMap { ReaderAssetReferences.fontIds(it.styleCssText) }.distinct()
        .associateWith { ReaderAssets.typeface(it) }
    // 阅读YU：无色记录也要参与字面量命中，以便点开重设颜色，但绘制层不输出任何颜色。
    private val marks = marks.filter { it.quote.isNotBlank() }
        .sortedByDescending { it.createdAt }
    private fun typeface(style: Map<String, String>): Typeface? =
        ReaderAssetReferences.fontIds(style["font-family"].orEmpty()).firstNotNullOfOrNull { fonts[it] }
    data class Run(
        val start: Int, val end: Int, val style: Map<String, String>, val ruleIds: List<String> = emptyList(),
        val markId: String? = null, val underlineStyle: String? = null, val underlineColor: Int? = null
    )
    data class Prepared(val text: CharSequence, val runs: List<Run>, val metricsChanged: Boolean, val scale: Float)
    private data class MarkHit(val start: Int, val end: Int, val mark: ReadMark)

    fun prepare(text: String, title: Boolean, paint: TextPaint): Prepared {
        val matches = matcher.matches(text, title)
        val underlineHits = literalHits(text, marks.filter { it.isUnderlineOnly })
        val ideaHits = literalHits(text, marks.filterNot { it.isUnderlineOnly })
        if (matches.isEmpty() && underlineHits.isEmpty() && ideaHits.isEmpty()) {
            return Prepared(text, emptyList(), false, 1f)
        }
        val cuts = (listOf(0, text.length) + matches.flatMap { listOf(it.start, it.end) } +
            underlineHits.flatMap { listOf(it.start, it.end) } +
            ideaHits.flatMap { listOf(it.start, it.end) }).distinct().sorted()
        val runs = cuts.zipWithNext().mapNotNull { (start, end) ->
            val active = matches.filter { it.start <= start && it.end >= end }
            val idea = ideaHits.lastOrNull { it.start <= start && it.end >= end }
            val underline = underlineHits.lastOrNull { it.start <= start && it.end >= end }
            if (active.isEmpty() && idea == null && underline == null) null else Run(
                start, end, buildMap {
                active.forEach { putAll(styles[it.rule.id].orEmpty()) }
                idea?.let { if (!ReadMark.isNoColor(it.mark.color)) put("background-color", ReadMark.ideaRgba(it.mark.color)) }
            },
            active.map { it.rule.id },
            markId = idea?.mark?.id ?: underline?.mark?.id,
            underlineStyle = underline?.mark?.let { mark ->
                mark.style.takeUnless { ReadMark.isNoColor(mark.color) }
            },
            underlineColor = underline?.mark?.color?.takeUnless { ReadMark.isNoColor(it) }?.let(::parseColor)
                ?: ReadBookConfig.textAccentColor
            )
        }
        val spanned = SpannableStringBuilder(text)
        var changed = false
        var scale = 1f
        runs.forEach { run ->
            typeface(run.style)?.let { face ->
                spanned.setSpan(ResourceFontSpan(face), run.start, run.end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                changed = true
                val metrics = TextPaint(paint).apply {
                    typeface = face
                    textSize = textSize(run.style, paint.textSize)
                }.fontMetrics
                val base = paint.fontMetrics
                scale = maxOf(scale, ((metrics.bottom - metrics.top) / (base.bottom - base.top).coerceAtLeast(1f)).coerceIn(1f, 3f))
            }
            val size = textSize(run.style, paint.textSize)
            if (size != paint.textSize) {
                spanned.setSpan(AbsoluteSizeSpan(size.toInt()), run.start, run.end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                changed = true
                scale = maxOf(scale, size / paint.textSize)
            }
            val style = fontStyle(run.style)
            if (style != Typeface.NORMAL) {
                spanned.setSpan(StyleSpan(style), run.start, run.end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                changed = true
            }
        }
        return Prepared(if (changed) spanned else text, runs, changed, scale)
    }

    fun measure(prepared: Prepared, paint: TextPaint, widths: FloatArray) {
        if (!prepared.metricsChanged) return
        val text = prepared.text.toString()
        prepared.runs.forEach { run ->
            val copy = TextPaint(paint)
            copy.textSize = textSize(run.style, paint.textSize)
            val combinedStyle = (paint.typeface?.style ?: Typeface.NORMAL) or fontStyle(run.style)
            copy.typeface = Typeface.create(typeface(run.style) ?: paint.typeface, when (combinedStyle) {
                Typeface.BOLD -> Typeface.BOLD
                Typeface.ITALIC -> Typeface.ITALIC
                Typeface.BOLD_ITALIC -> Typeface.BOLD_ITALIC
                else -> Typeface.NORMAL
            })
            val measured = FloatArray(run.end - run.start)
            copy.getTextWidths(text, run.start, run.end, measured)
            measured.copyInto(widths, run.start)
        }
    }

    fun apply(line: TextLine, lineStart: Int, prepared: Prepared, paint: TextPaint) {
        if (prepared.runs.isEmpty()) return
        var offset = lineStart
        line.mapColumns { column ->
            val start = offset
            offset += (column as? TextBaseColumn)?.charData?.length ?: 1
            val run = prepared.runs.lastOrNull { start < it.end && offset > it.start }
            if (run == null || column !is TextBaseColumn) column
            else decorate(column, run, paint)
        }
    }

    private fun decorate(column: TextBaseColumn, run: Run, paint: TextPaint): BaseColumn {
        val old = column as? TextHtmlColumn
        if (old == null && column !is TextColumn) return column
        val fontStyle = fontStyle(run.style)
        val decoration = run.style["text-decoration-line"] ?: run.style["text-decoration"].orEmpty()
        val markUnderline = run.underlineStyle != null && run.underlineColor != null
        return TextHtmlColumn(
            start = column.start, end = column.end, charData = column.charData,
            mTextSize = old?.mTextSize ?: textSize(run.style, paint.textSize),
            mTextColor = parseColor(run.style["color"]) ?: old?.mTextColor,
            linkUrl = old?.linkUrl,
            isBold = fontStyle and Typeface.BOLD != 0 || old?.isBold == true,
            isItalic = fontStyle and Typeface.ITALIC != 0 || old?.isItalic == true,
            isUnderline = markUnderline || decoration.contains("underline") || old?.isUnderline == true,
            isStrikethrough = decoration.contains("line-through") || old?.isStrikethrough == true,
            backgroundColor = parseColor(run.style["background-color"]) ?: old?.backgroundColor,
            htmlTypeface = typeface(run.style) ?: old?.htmlTypeface ?: paint.typeface,
            underlineStyle = if (markUnderline) run.underlineStyle else null,
            underlineColor = if (markUnderline) run.underlineColor else null,
            readMarkId = run.markId ?: old?.readMarkId
        )
    }

    private class ResourceFontSpan(private val face: Typeface) : MetricAffectingSpan() {
        override fun updateDrawState(tp: TextPaint) = apply(tp)
        override fun updateMeasureState(tp: TextPaint) = apply(tp)
        private fun apply(tp: TextPaint) { tp.typeface = Typeface.create(face, tp.typeface?.style ?: Typeface.NORMAL) }
    }

    companion object {
        private fun literalHits(text: String, marks: List<ReadMark>): List<MarkHit> {
            if (text.isEmpty() || marks.isEmpty()) return emptyList()
            val claimed = arrayListOf<Pair<Int, Int>>()
            val result = arrayListOf<MarkHit>()
            marks.forEach { mark ->
                var from = 0
                while (result.size < 4096) {
                    val at = text.indexOf(mark.quote, from)
                    if (at < 0) break
                    subtractUnclaimed(at, at + mark.quote.length, claimed)?.let { (s, e) ->
                        result.add(MarkHit(s, e, mark))
                        claimed.add(s to e)
                        claimed.sortBy { it.first }
                    }
                    from = at + mark.quote.length
                }
            }
            return result
        }

        private fun subtractUnclaimed(start: Int, end: Int, claimed: List<Pair<Int, Int>>): Pair<Int, Int>? {
            var cursor = start
            for ((cs, ce) in claimed) {
                if (ce <= cursor) continue
                if (cs >= end) break
                if (cs > cursor) return cursor to minOf(cs, end)
                cursor = maxOf(cursor, ce)
                if (cursor >= end) return null
            }
            return if (cursor < end) cursor to end else null
        }

        private fun fontStyle(style: Map<String, String>): Int =
            (if (style["font-weight"] == "bold" || (style["font-weight"]?.toIntOrNull() ?: 0) >= 600) Typeface.BOLD else 0) or
                (if (style["font-style"] in setOf("italic", "oblique")) Typeface.ITALIC else 0)

        private fun textSize(style: Map<String, String>, base: Float): Float {
            val value = style["font-size"] ?: return base
            val number = Regex("^[0-9.]+").find(value)?.value?.toFloatOrNull() ?: return base
            val size = when {
                value.endsWith("em") -> base * number
                value.endsWith("%") -> base * number / 100f
                value.endsWith("px") -> number * splitties.init.appCtx.resources.displayMetrics.density
                else -> base
            }
            return size.coerceIn(base * .5f, base * 3f)
        }

        fun parseColor(css: String?): Int? {
            css ?: return null
            return runCatching {
                if (css.startsWith("rgb")) {
                    val values = css.substringAfter('(').substringBefore(')').split(',').map { it.trim().toFloat() }
                    require(values.size in 3..4)
                    Color.argb(((values.getOrNull(3) ?: 1f).coerceIn(0f, 1f) * 255).toInt(),
                        values[0].toInt().coerceIn(0, 255), values[1].toInt().coerceIn(0, 255), values[2].toInt().coerceIn(0, 255))
                } else if (css.startsWith("#") && css.length == 9) {
                    ("#" + css.takeLast(2) + css.substring(1, 7)).toColorInt()
                } else css.toColorInt()
            }.getOrNull()
        }
    }
}
