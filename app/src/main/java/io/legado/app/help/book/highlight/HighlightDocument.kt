package io.legado.app.help.book.highlight

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.text.BreakIterator
import java.util.Locale

/** Decorates text before pagination. Original words, block attributes and resource URLs survive. */
object HighlightDocument {
    private val excluded = setOf("script", "style", "noscript", "template", "svg", "math",
        "rt", "rp", "textarea", "iframe", "object", "audio", "video")
    private data class Block(val parent: Element, val nodes: List<Node>, val text: String, val start: Int, val title: Boolean)
    private data class IdeaPaint(val start: Int, val end: Int, val mark: ReadMark)

    fun apply(
        html: String,
        rules: List<HighlightRule>,
        palette: HighlightStyle.Palette = HighlightStyle.Palette(),
        assetUrl: (String) -> String,
        ideas: List<ReadMark> = emptyList()
    ): String {
        // 想法底色与用户高亮规则分开渲染，想法不会被转成规则，也不生成规则 CSS。
        val activeRules = rules.filter { it.enabled && it.styleMode != ReadMark.IDEA_STYLE_MODE }
        if (activeRules.isEmpty() && ideas.isEmpty()) return html
        val document = Jsoup.parse(html)
        if (document.getElementById("legado-reeden-highlight-style") != null) return html
        document.outputSettings().prettyPrint(false)
        val blocks = arrayListOf<Block>()
        val chapterText = StringBuilder()
        collectBlocks(document.body(), blocks, chapterText)
        if (chapterText.length > 2 * 1024 * 1024) return html
        val fullText = chapterText.toString()
        val allMatches = HighlightMatcher(activeRules.filterNot { it.titleOnly }).matches(fullText)
        // 阅读YU：想法浅色底直接覆盖整个想法范围（包括高亮规则命中的字）；
        // 只铺背景色、不加内外边距，因此不会造成行高差，和下划线一样是纯绘制层。
        val ideaPaints = ideaPaintRanges(fullText, ideas)
        var changed = false
        if (activeRules.isNotEmpty() || ideaPaints.isNotEmpty()) {
        val titles = HighlightMatcher(activeRules.filter { it.titleOnly })
        val used = hashSetOf<String>()
        val order = rules.withIndex().associate { it.value.id to it.index }
        val classes = rules.mapIndexed { index, rule -> rule.id to "legado-highlight-" + index }.toMap()
        // 划线与想法都通过高亮引擎呈现；想法优先响应点击，保证写了想法后能点开。
        val markIds = rules.mapNotNull { rule ->
            rule.id.takeIf { it.startsWith("yu-mark-") }?.removePrefix("yu-mark-")
                ?.let { rule.id to Pair(it, rule.styleMode == ReadMark.IDEA_STYLE_MODE || rule.name == "想法") }
        }.toMap()
        fun markAttr(ids: List<String>): String? =
            ids.mapNotNull { markIds[it] }.maxByOrNull { it.second }?.first
        val layouts = rules.mapNotNull { rule ->
            HighlightStyle.inlineLayout(rule, palette)?.let { rule.id to it }
        }.toMap()
        val contentInsets = rules.mapNotNull { rule ->
            HighlightStyle.contentBoxInset(rule)?.let { rule.id to it }
        }.toMap()
        val lineBreaks by lazy(LazyThreadSafetyMode.NONE) { BreakIterator.getLineInstance(Locale.ROOT) }
        for (block in blocks) {
            val matches = (allMatches.filter {
                it.start < block.start + block.text.length && it.end > block.start
            }.map {
                it.copy(start = maxOf(0, it.start - block.start), end = minOf(block.text.length, it.end - block.start))
            } + if (block.title) titles.matches(block.text, true) else emptyList())
                .sortedBy { order[it.rule.id] }
            val localIdeas = ideaPaints.filter {
                it.start < block.start + block.text.length && it.end > block.start
            }.map {
                it.copy(start = maxOf(0, it.start - block.start), end = minOf(block.text.length, it.end - block.start))
            }
            if (matches.isEmpty() && localIdeas.isEmpty()) continue
            matches.forEach { used.add(it.rule.id) }
            // 阅读YU：参照 Orange 的行尾预留——花纹只向右侧探出时，给命中高亮的
            // 段落单独加右边距，把行尾空出来容纳气泡；左侧与正文起点完全不动。
            val tailRight = matches.mapNotNull { contentInsets[it.rule.id]?.right ?: layouts[it.rule.id]?.inset }.distinct()
            if (tailRight.isNotEmpty()) block.parent.addClass("legado-highlight-tail")
            val whole = matches.filter { it.start == 0 && it.end == block.text.length }
            // One background for a complete paragraph/title, including its nested emphasis.
            val entireParent = block.nodes == block.parent.childNodes()
            val inlineStyle = matches.any {
                Regex("\\bdisplay\\s*:\\s*inline\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.rule.styleCssText)
            }
            if (localIdeas.isEmpty() && entireParent && !inlineStyle && matches.all { it in whole }) {
                whole.forEach { block.parent.addClass(classes.getValue(it.rule.id)) }
                markAttr(whole.map { it.rule.id })?.let { block.parent.attr("data-yu-mark-id", it) }
                continue
            }
            val cuts = (listOf(0, block.text.length) + matches.flatMap { listOf(it.start, it.end) } +
                localIdeas.flatMap { listOf(it.start, it.end) }).distinct().sorted()
            val originals = block.nodes.map { it.clone() }
            val seenIds = hashSetOf<String>()
            val replacement = arrayListOf<Node>()
            val contentStart = block.text.indexOfFirst { !it.isWhitespace() }
            val contentEnd = block.text.indexOfLast { !it.isWhitespace() } + 1
            if (matches.any { it.rule.id in layouts }) lineBreaks.setText(block.text)
            val activeParts = cuts.zipWithNext { start, end -> matches.filter { it.start <= start && it.end >= end } }
            val artworkParts = activeParts.map { active -> active.filter { it.rule.id in layouts } }
            val gapBefore = artworkParts.indices.map { index ->
                artworkParts[index].isNotEmpty() && cuts[index] > contentStart && breakableGap(block.text, cuts[index], lineBreaks)
            }
            val gapAfter = artworkParts.indices.map { index ->
                artworkParts[index].isNotEmpty() && cuts[index + 1] < contentEnd && breakableGap(block.text, cuts[index + 1], lineBreaks)
            }
            for (index in 0 until cuts.lastIndex) {
                val start = cuts[index]
                val end = cuts[index + 1]
                val active = activeParts[index]
                if (active.isEmpty()) {
                    val idea = localIdeas.filter { it.start <= start && it.end >= end }
                        .maxByOrNull { it.mark.createdAt }
                    if (idea != null) {
                        // 独立想法层：不套任何高亮规则类名，纯背景色不改变行高。
                        val span = Element("span").addClass("yu-idea-mark")
                            .attr("data-yu-idea-layer", "true")
                            .attr("data-yu-mark-id", idea.mark.id)
                            .attr("style", "display:inline;background-color:${ReadMark.ideaBackground(idea.mark.color)}!important;")
                        slice(originals, start, end, block.text.length, seenIds).forEach(span::appendChild)
                        replacement.add(span)
                        continue
                    }
                    var leadingEnd = start
                    var trailingStart = end
                    if (gapAfter.getOrNull(index - 1) == true) {
                        while (leadingEnd < end && collapsibleSpace(block.text[leadingEnd])) leadingEnd++
                    }
                    if (gapBefore.getOrNull(index + 1) == true) {
                        while (trailingStart > start && collapsibleSpace(block.text[trailingStart - 1])) trailingStart--
                    }
                    if (leadingEnd == start && trailingStart == end) {
                        replacement.addAll(slice(originals, start, end, block.text.length, seenIds))
                        continue
                    }
                    // Existing whitespace must own the gap. A second generated
                    // separator could remain at the new line after that space
                    // has already wrapped. Keep every source character and its
                    // inline markup, letting CSS collapse the original space.
                    val spaceCuts = listOf(start, leadingEnd, trailingStart, end).distinct().sorted()
                    spaceCuts.zipWithNext().forEach { (left, right) ->
                        val nodes = slice(originals, left, right, block.text.length, seenIds)
                        val space = Element("span").attr("data-legado-highlight-source-gap", "true")
                        if (right <= leadingEnd) artworkParts[index - 1].forEach {
                            space.addClass(classes.getValue(it.rule.id) + "-gap-after")
                        }
                        if (left >= trailingStart) artworkParts[index + 1].forEach {
                            space.addClass(classes.getValue(it.rule.id) + "-gap-before")
                        }
                        if (space.classNames().isEmpty()) replacement.addAll(nodes)
                        else { nodes.forEach(space::appendChild); replacement.add(space) }
                    }
                }
                else {
                    val idea = localIdeas.filter { it.start <= start && it.end >= end }
                        .maxByOrNull { it.mark.createdAt }
                    val span = Element("span").attr("data-legado-highlight", "true")
                    val outer = active.filterNot { it.rule.styleMode == ReadMark.IDEA_STYLE_MODE }
                    val ideaLayers = active.filter { it.rule.styleMode == ReadMark.IDEA_STYLE_MODE }
                    val content = slice(originals, start, end, block.text.length, seenIds)
                    // 阅读YU：外层保留高亮规则装饰，内层想法底色整段铺在规则背景之上；
                    // 内层只有 background-color 与 display:inline，不产生任何高度差。
                    outer.forEach { span.addClass(classes.getValue(it.rule.id)) }
                    val inner = Element("span")
                    if (idea != null) {
                        inner.addClass("yu-idea-mark").attr("data-yu-idea-layer", "true")
                            .attr("style", "display:inline;background-color:${ReadMark.ideaBackground(idea.mark.color)}!important;")
                    }
                    ideaLayers.forEach { inner.addClass(classes.getValue(it.rule.id)) }
                    if (inner.classNames().isEmpty() && inner.attr("data-yu-idea-layer").isEmpty()) {
                        content.forEach(span::appendChild)
                    } else {
                        content.forEach(inner::appendChild)
                        span.appendChild(inner)
                    }
                    (idea?.mark?.id ?: markAttr(active.map { it.rule.id }))
                        ?.let { span.attr("data-yu-mark-id", it) }
                    val artwork = artworkParts[index]
                    if (artwork.isEmpty()) replacement.add(span)
                    else {
                        val spacing = Element("span").attr("data-legado-highlight-spacing", "true")
                        artwork.forEach { spacing.addClass(classes.getValue(it.rule.id) + "-spacing") }
                        // At paragraph edges the artwork can use the page margin
                        // (and first-line indent). Only internal match boundaries
                        // need separation from neighboring unhighlighted text.
                        val boundaryStyle = buildString {
                            if (start <= contentStart) append("margin-left:0!important;")
                            if (end >= contentEnd) append("margin-right:0!important;")
                        }
                        if (boundaryStyle.isNotEmpty()) spacing.attr("style", boundaryStyle)
                        // An inline margin survives when a match wraps to the
                        // next line. A generated, collapsible gap uses the same
                        // artwork space inside a line and disappears at its edge.
                        // Keep margins at nonbreaking boundaries (punctuation,
                        // word interiors, NBSP) so decoration cannot split them.
                        fun gap(side: String, sourceSpace: Boolean) {
                            spacing.attr("data-legado-highlight-gap-$side", "true")
                            if (!sourceSpace) spacing.appendElement("span").attr("data-legado-highlight-gap", side)
                                .attr("aria-hidden", "true")
                        }
                        if (gapBefore[index]) gap("before",
                            activeParts.getOrNull(index - 1)?.isEmpty() == true && collapsibleSpace(block.text[start - 1]))
                        spacing.appendChild(span)
                        if (gapAfter[index]) gap("after",
                            activeParts.getOrNull(index + 1)?.isEmpty() == true && collapsibleSpace(block.text[end]))
                        replacement.add(spacing)
                    }
                }
            }
            val first = block.nodes.first()
            val leftInsets = matches.mapNotNull { contentInsets[it.rule.id]?.left ?: layouts[it.rule.id]?.inset }.distinct()
            val rightInsets = matches.mapNotNull { contentInsets[it.rule.id]?.right ?: layouts[it.rule.id]?.inset }.distinct()
            if (leftInsets.isEmpty() && rightInsets.isEmpty()) replacement.forEach { first.before(it) }
            else {
                // 阅读YU：参照 Orange 行尾预留，flow 盒只做块级包裹；绝不用负 margin
                // 把盒子越出分页列边界，否则 Chromium 会在列边缘把行尾花纹整块裁掉。
                val flow = Element("span").attr("data-legado-highlight-flow", "true")
                replacement.forEach(flow::appendChild)
                first.before(flow)
            }
            block.nodes.forEach(Node::remove)
        }
        changed = used.isNotEmpty() || ideaPaints.isNotEmpty()
        if (used.isNotEmpty()) {
        // CSS order is the management order, independent of which paragraph first matched a rule.
        val css = rules.filter { it.id in used }.joinToString("\n") { rule ->
            val selector = "." + classes.getValue(rule.id)
            selector + "{" + HighlightStyle.css(rule, palette, assetUrl) + "}" +
                layouts[rule.id]?.let { layout ->
                    "$selector-spacing{margin-left:${layout.spaceLeft}!important;margin-right:${layout.spaceRight}!important;" +
                        "--legado-highlight-gap-left:${layout.spaceLeft};--legado-highlight-gap-right:${layout.spaceRight};}" +
                        "$selector-gap-before{--legado-source-gap-left:${layout.spaceLeft};}" +
                        "$selector-gap-after{--legado-source-gap-right:${layout.spaceRight};}"
                }.orEmpty()
        }
        // 阅读YU：所有已启用规则里最大的右侧花纹探出宽度，供分页按右侧预留使用。
        val tailRight = rules.filter { it.id in used }
            .mapNotNull { contentInsets[it.id]?.right ?: layouts[it.id]?.inset }.distinct()
        // 同时在正文流视口上声明，使 em 按正文流字号解析（body 字号可能更小）。
        val tailVars = if (tailRight.isEmpty()) "" else
            "\nbody,.reader-template-flow-viewport{--legado-highlight-tail-right:max(${tailRight.joinToString(",")});}"
        document.head().appendElement("style").attr("id", "legado-reeden-highlight-style").appendText(
            io.legado.app.help.reader.ReaderAssetReferences.fontCss(css) + "\n" + css + tailVars +
                if (layouts.isEmpty() && contentInsets.isEmpty()) "" else
                "\n[data-legado-highlight-flow]{display:block!important;box-sizing:border-box!important;" +
                    "line-height:var(--legado-highlight-line-grid,inherit)!important;" +
                    "min-width:0!important;break-inside:auto!important;page-break-inside:auto!important;}" +
                    "[data-legado-highlight-spacing]{display:inline!important;" +
                    "box-decoration-break:slice!important;-webkit-box-decoration-break:slice!important;}" +
                    "[data-legado-highlight-spacing][data-legado-highlight-gap-before]{margin-left:0!important;}" +
                    "[data-legado-highlight-spacing][data-legado-highlight-gap-after]{margin-right:0!important;}" +
                    "[data-legado-highlight-gap=before]{word-spacing:var(--legado-highlight-gap-left)!important;}" +
                    "[data-legado-highlight-gap=after]{word-spacing:var(--legado-highlight-gap-right)!important;}" +
                    "[data-legado-highlight-source-gap]{display:inline!important;word-spacing:calc(var(--legado-source-gap-left,0px) + " +
                    "var(--legado-source-gap-right,0px))!important;}" +
                    // Resolve em/rem against the parent font before the generated
                    // space inherits word-spacing with a zero-width font.
                    "[data-legado-highlight-gap]::before{content:' ';font-size:0!important;" +
                    "line-height:0!important;letter-spacing:0!important;word-spacing:inherit!important;white-space:normal!important;}")
        }
        }
        return if (changed) document.outerHtml() else html
    }

    private fun collectBlocks(root: Element, blocks: MutableList<Block>, chapterText: StringBuilder) {
        fun collect(parent: Element, depth: Int) {
            if (parent.normalName() in excluded || depth > 128 || chapterText.length > 2 * 1024 * 1024) return
            val inline = arrayListOf<Node>()
            fun flush() {
                if (inline.isEmpty()) return
                val text = inline.joinToString("") { visibleText(it) }
                if (text.isNotBlank()) {
                    if (chapterText.isNotEmpty()) chapterText.append('\n')
                    val title = parent.normalName() in setOf("h1", "h2", "h3", "h4", "h5", "h6") ||
                        parent.attr("data-reader-kind") == "title" || parent.hasClass("reader-chapter-title")
                    blocks.add(Block(parent, inline.toList(), text, chapterText.length, title))
                    chapterText.append(text)
                }
                inline.clear()
            }
            parent.childNodes().forEach { node ->
                if (node is Element && node.isBlock && node.normalName() !in excluded) {
                    flush()
                    collect(node, depth + 1)
                } else inline.add(node)
            }
            flush()
        }
        collect(root, 0)
    }

    /**
     * 阅读YU：想法高亮用字面量定位原文，整段想法范围都铺浅色底，
     * 包括被高亮规则命中的那几个字；只扣掉另一条想法已占用的区间。
     */
    private fun ideaPaintRanges(
        text: String,
        ideas: List<ReadMark>
    ): List<IdeaPaint> {
        if (text.isEmpty() || ideas.isEmpty()) return emptyList()
        val claimed = arrayListOf<Pair<Int, Int>>()
        val result = arrayListOf<IdeaPaint>()
        // 阅读YU：无色想法同样生成透明可点范围，保证能点开重新选色；
        // 有色的优先占位，避免无色想法盖掉附近的有色底色。
        ideas.filter { it.effectiveKind == "idea" && it.quote.isNotBlank() }
            .sortedWith(compareByDescending<ReadMark> { !ReadMark.isNoColor(it.color) }
                .thenByDescending { it.createdAt })
            .forEach { mark ->
                var from = 0
                while (result.size < 4096) {
                    val at = text.indexOf(mark.quote, from)
                    if (at < 0) break
                    subtractRanges(at, at + mark.quote.length, claimed)
                        .forEach { (s, e) -> result.add(IdeaPaint(s, e, mark)) }
                    claimed.add(at to at + mark.quote.length)
                    claimed.sortBy { it.first }
                    from = at + mark.quote.length
                }
            }
        return result
    }

    /** Remove sorted, non-overlapping blocked intervals from [start, end). */
    private fun subtractRanges(
        start: Int,
        end: Int,
        blocked: List<Pair<Int, Int>>
    ): List<Pair<Int, Int>> {
        var cursor = start
        val out = arrayListOf<Pair<Int, Int>>()
        for ((bs, be) in blocked) {
            if (be <= cursor) continue
            if (bs >= end) break
            if (bs > cursor) out.add(cursor to minOf(bs, end))
            cursor = maxOf(cursor, be)
            if (cursor >= end) return out
        }
        if (cursor < end) out.add(cursor to end)
        return out
    }

    private fun breakableGap(text: String, offset: Int, breaks: BreakIterator): Boolean {
        // Older platform line-break tables do not all recognize the same joiners.
        // Generated whitespace must never cut an explicit glue/emoji sequence.
        val glue = "\u2060\uFEFF\u200D\u00A0\u202F\u2007\u2011"
        if (offset > 0 && text[offset - 1] in glue || offset < text.length && text[offset] in glue) return false
        // ICU's root locale glues curly opening quotes to the preceding text,
        // unlike Chromium's CJK wrapping. Do not retain an artwork margin at
        // that visual line start just because platform iterator data differs.
        if (offset > 0 && offset < text.length) {
            val next = text.codePointAt(offset)
            val previous = Character.getType(text.codePointBefore(offset))
            if (Character.getType(next) == Character.INITIAL_QUOTE_PUNCTUATION.toInt() &&
                previous != Character.START_PUNCTUATION.toInt() && previous != Character.INITIAL_QUOTE_PUNCTUATION.toInt()) return true
            // Older ICU tables also glue a closing quote to a following CJK
            // letter. WebView can wrap there; punctuation and combining marks
            // must still keep their normal nonbreaking behavior. Block names
            // also cover newer CJK extensions without newer Android API calls.
            if (previous == Character.FINAL_QUOTE_PUNCTUATION.toInt() && Character.isLetterOrDigit(next)) {
                val block = Character.UnicodeBlock.of(next)?.toString().orEmpty()
                if (block.startsWith("CJK_") || block.startsWith("HIRAGANA") ||
                    block.startsWith("KATAKANA") || block.startsWith("HANGUL_")) return true
            }
        }
        var boundary = offset
        // Line breaks are recorded after collapsible whitespace. Do not skip
        // nonbreaking spaces, which Character.isWhitespace deliberately excludes.
        while (boundary < text.length && Character.isWhitespace(text[boundary])) boundary++
        return breaks.isBoundary(boundary)
    }

    private fun collapsibleSpace(char: Char): Boolean = char in " \t\r\n\u000C"

    private fun visibleText(node: Node, depth: Int = 0): String {
        if (depth > 128) return ""
        return when (node) {
            is TextNode -> node.wholeText
            is Element -> when (node.normalName()) {
                in excluded -> ""
                "br" -> "\n"
                else -> node.childNodes().joinToString("") { visibleText(it, depth + 1) }
            }
            else -> ""
        }
    }

    /** Split inline ancestors at match edges, retaining images and unique fragment anchors. */
    private fun slice(nodes: List<Node>, start: Int, end: Int, total: Int, seenIds: MutableSet<String>): List<Node> {
        var offset = 0
        val output = arrayListOf<Node>()
        for (node in nodes) {
            val length = visibleText(node).length
            val left = maxOf(start, offset)
            val right = minOf(end, offset + length)
            if (length == 0) {
                if (offset >= start && (offset < end || offset == total && end == total)) output.add(node.clone())
            } else if (left < right) {
                val copy = when (node) {
                    is TextNode -> TextNode(node.wholeText.substring(left - offset, right - offset))
                    is Element -> node.clone().also { element ->
                        if (element.normalName() != "br") {
                            element.empty()
                            slice(node.childNodes(), left - offset, right - offset, length, seenIds)
                                .forEach(element::appendChild)
                        }
                        if (element.id().isNotEmpty() && !seenIds.add(element.id())) element.removeAttr("id")
                    }
                    else -> node.clone()
                }
                output.add(copy)
            }
            offset += length
        }
        return output
    }
}
