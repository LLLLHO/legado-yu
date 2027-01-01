package io.legado.app.help.book.highlight

/** A declaration list, not a stylesheet: imported rules cannot add selectors or scripts. */
object HighlightStyle {
    data class Palette(
        val text: String = "#333333",
        val accent: String = "#008577",
        val background: String = "#ffffff",
        val night: Boolean = false
    )

    private val allowed = setOf(
        "color", "background-color", "background-position", "background-size", "background-repeat",
        "font-size", "font-weight", "font-style", "font-family", "line-height", "letter-spacing",
        "text-align", "text-indent", "text-transform", "white-space", "text-decoration",
        "text-decoration-line", "text-decoration-style",
        "text-decoration-color", "text-decoration-thickness", "text-underline-offset", "text-shadow",
        "border", "border-top", "border-bottom", "border-left", "border-right", "border-color",
        "border-width", "border-style", "border-radius", "padding", "padding-top", "padding-bottom",
        "padding-left", "padding-right", "margin", "margin-top", "margin-bottom", "margin-left",
        "margin-right", "display", "vertical-align", "box-shadow", "opacity", "box-sizing"
    )
    private val unsafe = Regex("[<>{}@\\\\]|/\\*|\\*/|url\\s*\\(|expression\\s*\\(|javascript:",
        RegexOption.IGNORE_CASE)
    private val alphaPlaceholder = Regex("\\{(textColor|primaryColor|accentColor|backgroundColor)\\|a:([0-9.]+)\\}")

    private fun hexColor(value: String, alpha: String): String? {
        val hex = value.removePrefix("#")
        val rgb = when (hex.length) {
            6 -> listOf(hex.substring(0, 2), hex.substring(2, 4), hex.substring(4, 6)).map { it.toIntOrNull(16) }
            3 -> hex.map { ("" + it + it).toIntOrNull(16) }
            else -> return null
        }
        if (rgb.any { it == null }) return null
        val a = alpha.toDoubleOrNull()?.coerceIn(0.0, 1.0) ?: return null
        return "rgba(" + rgb.joinToString(",") { it.toString() } + "," +
            java.lang.String.format(java.util.Locale.ROOT, "%.3f", a) + ")"
    }

    private fun applyPlaceholders(value: String, palette: Palette): String {
        var result = value
            .replace("{primaryColor}", palette.text)
            .replace("{textColor}", palette.text)
            .replace("{accentColor}", palette.accent)
            .replace("{backgroundColor}", palette.background)
        if (result.contains("|a:")) {
            result = alphaPlaceholder.replace(result) { match ->
                val base = when (match.groupValues[1]) {
                    "accentColor" -> palette.accent
                    "backgroundColor" -> palette.background
                    else -> palette.text
                }
                hexColor(base, match.groupValues[2]) ?: match.value
            }
        }
        return result
    }

    /**
     * Reeden v2 exports the nine-slice as three groups:
     * stretch rect x1 y1 x2 y2 / image width height / content rect x1 y1 x2 y2.
     * The content rect is the text box, its height is one glyph tall; the image
     * outside it becomes the padding around the text.
     */
    data class ContentBox(
        val sliceTop: Int, val sliceRight: Int, val sliceBottom: Int, val sliceLeft: Int,
        val top: String, val right: String, val bottom: String, val left: String,
        /** One glyph tall plus the image margins above and below; reserves the full bubble line box. */
        val lineHeight: String
    )

    private fun em(value: Double): String =
        java.lang.String.format(java.util.Locale.ROOT, "%.4fem", value)

    private fun contentBox(raw: Map<String, String>): ContentBox? {
        val spec = raw["reeden-background-nine-slice"] ?: raw["--reeden-background-nine-slice"] ?: return null
        val groups = spec.split('/')
        if (groups.size != 3) return null
        fun numbers(text: String) = Regex("[0-9]+(?:\\.[0-9]+)?").findAll(text)
            .map { it.value.toDouble() }.toList()
        val stretch = numbers(groups[0])
        val size = numbers(groups[1])
        val content = numbers(groups[2])
        if (stretch.size != 4 || size.size != 2 || content.size != 4) return null
        val (width, height) = size
        val (cl, ct, cr, cb) = content
        if (width < 2 || height < 2 || cl < 0 || ct < 0 || cr > width || cb > height ||
            cr - cl < 1 || cb - ct < 1) return null
        val k = 1.0 / (cb - ct)
        return ContentBox(
            sliceTop = kotlin.math.round(ct).toInt(),
            sliceRight = kotlin.math.round(width - cr).toInt(),
            sliceBottom = kotlin.math.round(height - cb).toInt(),
            sliceLeft = kotlin.math.round(cl).toInt(),
            top = em(ct * k),
            right = em((width - cr) * k),
            bottom = em((height - cb) * k),
            left = em(cl * k),
            // The bubble paints a full border above and below the single glyph box.
            // If the line box only reserves one glyph, adjacent lines' bubbles overlap
            // and hide each other's artwork; reserve content plus both borders instead.
            lineHeight = em(1.0 + ct * k + (height - cb) * k)
        )
    }

    data class ContentInset(val left: String, val right: String)

    /** Artwork width outside the glyph box for Reeden content-box bubbles, per side. */
    fun contentBoxInset(rule: HighlightRule): ContentInset? {
        if (rule.asset == null) return null
        val box = contentBox(rawDeclarations(rule)) ?: return null
        // box.left/right are already em strings ("0.9500em"); parse by stripping
        // the unit before converting, otherwise toDoubleOrNull() returned null and
        // the artwork border width was silently dropped from the flow padding.
        fun emValue(raw: String) = raw.removeSuffix("em").toDoubleOrNull() ?: 0.0
        // The reader's own left/right page padding is free room for the protruding
        // border-image. Only declare the artwork width plus a small safety margin;
        // HighlightDocument subtracts --legado-highlight-room-left/right so normal
        // paragraphs and highlighted paragraphs keep identical text margins.
        val safety = 0.05
        return ContentInset(
            left = em(emValue(box.left) + safety),
            right = em(emValue(box.right) + safety)
        )
    }

    fun color(name: String, palette: Palette): String {
        if (name == "accent") return palette.accent
        val colors = if (palette.night) mapOf(
            "red" to "#f87171", "orange" to "#fb923c", "yellow" to "#facc15",
            "green" to "#4ade80", "teal" to "#2dd4bf", "blue" to "#60a5fa",
            "purple" to "#c084fc", "pink" to "#f472b6", "brown" to "#bcaaa4",
            "gray" to "#9ca3af"
        ) else mapOf(
            "red" to "#dc2626", "orange" to "#c65d10", "yellow" to "#927000",
            "green" to "#15803d", "teal" to "#0f766e", "blue" to "#2563eb",
            "purple" to "#9333ea", "pink" to "#db2777", "brown" to "#795548",
            "gray" to "#6b7280"
        )
        return colors[name] ?: palette.accent
    }

    private fun rawDeclarations(rule: HighlightRule): Map<String, String> =
        rule.styleCssText.split(';').mapNotNull { entry ->
            val split = entry.indexOf(':')
            if (split < 1) null else entry.substring(0, split).trim().lowercase() to
                entry.substring(split + 1).trim()
        }.toMap()

    fun declarations(rule: HighlightRule, palette: Palette, assetUrl: (String) -> String): Map<String, String> {
        val values = linkedMapOf<String, String>()
        val raw = rawDeclarations(rule)
        if (raw.isEmpty() || raw.keys.all { it == "font-family" }) {
            val color = color(rule.styleColorType, palette)
            when (rule.styleType) {
                "background" -> {
                    values["background-color"] = color
                    values["color"] = "#ffffff"
                }
                "textColor" -> values["color"] = color
                else -> {
                    values["text-decoration-line"] = if (rule.styleType == "strikethrough") "line-through" else "underline"
                    values["text-decoration-style"] = when (rule.styleType) {
                        "doubleLine" -> "double"
                        "dottedLine" -> "dotted"
                        "wavyLine" -> "wavy"
                        else -> "solid"
                    }
                    values["text-decoration-color"] = color
                }
            }
        }
        raw.forEach { (property, original) ->
            var value = applyPlaceholders(original, palette).removeSuffix("!important").trim()
            if (property == "reeden-font-bold") {
                // Reeden draws this as an outline-bold level (1-9); map it to real bold text.
                if ((value.toIntOrNull() ?: 0) > 0) values.putIfAbsent("font-weight", "bold")
                return@forEach
            }
            if (property !in allowed) return@forEach
            if (property == "font-family" && value.contains("reeden-font:", true)) value = "inherit"
            if (value.isEmpty() || value == "px" || value.length > 1024 || unsafe.containsMatchIn(value)) return@forEach
            // A hidden or out-of-flow match would remove words from selection/pagination.
            if (property == "display" && value !in setOf("inline", "inline-block", "block")) return@forEach
            values[property] = value
        }
        rule.asset?.let { id ->
            val url = assetUrl(id)
            // Asset URLs are generated by the reader, never taken from the package CSS.
            if (!url.contains('"') && !url.contains('<') && !url.contains('>')) {
                val box = contentBox(raw)
                if (box != null) {
                    // Reeden v2: the content rect is the text box (one glyph tall).
                    // Paint the image as a per-line nine-slice whose borders are the
                    // image margins outside the content rect, so padding follows the
                    // font size just like Reeden's reader.
                    values.keys.filter { it == "padding" || it.startsWith("padding-") ||
                        it == "margin" || it.startsWith("margin-") ||
                        it == "background-image" || it.startsWith("background-size") ||
                        it.startsWith("background-position") || it.startsWith("background-repeat") }.toList()
                        .forEach(values::remove)
                    values["padding"] = "0"
                    values["margin"] = "0"
                    values["display"] = "inline"
                    // Default reserves the glyph plus both image borders so lines
                    // do not stack, but an explicit line-height from the rule CSS
                    // wins: making it smaller lets bubbles overlap on purpose.
                    if (values["line-height"].isNullOrBlank()) values["line-height"] = box.lineHeight
                    values["border-style"] = "solid"
                    values["border-color"] = "transparent"
                    val widths = listOf(box.top, box.right, box.bottom, box.left).joinToString(" ")
                    values["border-width"] = widths
                    values["border-image-source"] = "url(\"" + url + "\")"
                    values["border-image-slice"] = listOf(box.sliceTop, box.sliceRight, box.sliceBottom, box.sliceLeft)
                        .joinToString(" ") + " fill"
                    values["border-image-width"] = widths
                    values["border-image-repeat"] = "stretch"
                    values["background-image"] = "none"
                } else {
                values["background-image"] = "url(\"" + url + "\")"
                values.putIfAbsent("background-size", "100% 100%")
                values.putIfAbsent("background-repeat", "no-repeat")
                values.putIfAbsent("background-position", "center")
                nineSlice(rule, raw)?.let { slices ->
                    values["border-image-source"] = "url(\"" + url + "\")"
                    values["border-image-slice"] = slices + " fill"
                    // These are source-image caps, not text padding. Let the
                    // browser fit their intrinsic dimensions with one scale for
                    // all four sides; assigning the padding independently would
                    // squash a half-image cap into a few pixels and lose its art.
                    values["border-image-width"] = "auto"
                    values["border-image-repeat"] = "stretch"
                    values["background-image"] = "none"
                }
                }
            }
        }
        values["box-decoration-break"] = "clone"
        values["-webkit-box-decoration-break"] = "clone"
        return values
    }

    /** Reeden stores the stretch rectangle as x1,y1,x2,y2, optionally / imageWidth,imageHeight. */
    private fun nineSlice(rule: HighlightRule, raw: Map<String, String>): String? {
        val spec = raw["reeden-background-nine-slice"] ?: raw["--reeden-background-nine-slice"] ?: return null
        val numbers = Regex("[0-9]+(?:\\.[0-9]+)?").findAll(spec).map { it.value.toDouble() }.toList()
        if (numbers.size != 4 && numbers.size != 6) return null
        val width = numbers.getOrNull(4) ?: rule.imageWidth.toDouble()
        val height = numbers.getOrNull(5) ?: rule.imageHeight.toDouble()
        val (x1, y1, x2, y2) = numbers
        if (width <= 0 || height <= 0 || x1 >= x2 || y1 >= y2 || x2 > width || y2 > height) return null
        return listOf(y1 / height, (width - x2) / width, (height - y2) / height, x1 / width)
            .joinToString(" ") { java.lang.String.format(java.util.Locale.ROOT, "%.4f%%", it * 100) }
    }

    fun css(rule: HighlightRule, palette: Palette, assetUrl: (String) -> String): String {
        val values = declarations(rule, palette, assetUrl).toMutableMap()
        val layout = inlineLayout(rule, palette)?.takeIf {
            values.containsKey("background-image") || values.containsKey("border-image-source")
        }
        if (layout != null) {
            // Cloned inline padding disables Chromium's text justification. Paint
            // the same complete image outside the glyph box, while a separate,
            // sliceable inline wrapper owns the space at the two match boundaries.
            values.keys.filter { it == "padding" || it.startsWith("padding-") ||
                it == "margin" || it.startsWith("margin-") }.toList().forEach(values::remove)
            values["padding"] = "0"
            values["margin"] = "0"
            if (!values.containsKey("border-image-source")) {
                values["border-image-source"] = values.getValue("background-image")
                // Protect a narrow outer cap when the package does not provide
                // a stretch rectangle. Stretching the entire image scales its
                // transparent margins with each line's width, making short last
                // lines protrude. Keep all source pixels, including soft shadows.
                val caps = inlineImageCaps(rule)
                values["border-image-slice"] = caps ?: "0 fill"
                values["border-image-width"] = if (caps == null) "0" else "auto"
            }
            values["border-image-outset"] = layout.outset
            values["background-image"] = "none"
        }
        return values.entries.joinToString(";") { it.key + ":" + it.value + "!important" } +
            layout?.let { ";line-height:${it.fallbackLineHeight}!important;line-height:var(--legado-highlight-line-grid,${it.lineHeight})!important" }.orEmpty()
    }

    private fun inlineImageCaps(rule: HighlightRule): String? {
        val width = rule.imageWidth.toDouble()
        val height = rule.imageHeight.toDouble()
        if (width <= 2 || height <= 2) return null
        // At most half an image-height per cap leaves room for even a one-glyph
        // final line. The wide middle retains the package's horizontal stretch.
        val horizontal = minOf(width / 8, height / 2) / width
        val vertical = (height - 1) / 2 / height
        return listOf(vertical, horizontal, vertical, horizontal).joinToString(" ") {
            java.lang.String.format(java.util.Locale.ROOT, "%.6f%%", it * 100)
        } + " fill"
    }

    data class InlineLayout(val inset: String, val outset: String, val spaceLeft: String, val spaceRight: String,
                            val lineHeight: String, val fallbackLineHeight: String)

    /** Inline padding paints outside the line box, and Chromium does not reserve its cloned end. */
    fun inlineLayout(rule: HighlightRule, palette: Palette): InlineLayout? {
        if (rule.asset == null) return null
        // Rules with an explicit content rect are painted as border-image
        // nine-slices; their geometry must not be rewritten by the inline hack.
        if (contentBox(rawDeclarations(rule)) != null) return null
        val values = declarations(rule, palette) { "" }
        if (values["display"] != "inline" || values["background-size"] != "100% 100%" ||
            values["background-repeat"] != "no-repeat" || values["background-position"] != "center") return null
        // A real CSS border or colored background needs its original box painting.
        if (values.keys.any { it == "border" || it in setOf("border-top", "border-right", "border-bottom", "border-left", "border-width") } ||
            values["background-color"]?.let { it != "transparent" } == true) return null
        val sides = listOf("top", "right", "bottom", "left")
        // Percent padding depends on the containing block, not the font. Leave such
        // publisher-specific declarations alone instead of guessing their geometry.
        val length = Regex("(?:0|(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+)(?:px|em|rem))")
        fun box(name: String): List<String>? {
            val result = MutableList(4) { "0px" }
            values.forEach { (property, value) ->
                if (property == name) {
                    val parts = value.trim().split(Regex("\\s+"))
                    if (parts.size !in 1..4) return null
                    result[0] = parts[0]
                    result[1] = parts.getOrElse(1) { parts[0] }
                    result[2] = parts.getOrElse(2) { parts[0] }
                    result[3] = parts.getOrElse(3) { result[1] }
                } else {
                    val side = sides.indexOf(property.removePrefix("$name-"))
                    if (property.startsWith("$name-") && side >= 0) result[side] = value
                }
            }
            if (result.any { !length.matches(it) }) return null
            return result.map { if (it == "0") "0px" else it }
        }
        val normalized = box("padding") ?: return null
        val margins = box("margin") ?: return null
        val vertical = "max(${normalized[0]},${normalized[2]})"
        fun inFlowFont(value: String): String {
            if (!value.endsWith("em") || value.endsWith("rem")) return value
            val size = values["font-size"] ?: return value
            val relativeSize = if (size.endsWith('%')) {
                size.dropLast(1).toDoubleOrNull()?.let { "${it / 100}em" }
            } else size.takeIf(length::matches)
            return relativeSize?.let { "calc(${value.removeSuffix("em")} * $it)" } ?: value
        }
        val horizontal = "max(${inFlowFont(normalized[1])},${inFlowFont(normalized[3])})"
        val requested = values["line-height"]
        val base = when {
            requested == null || requested in setOf("normal", "inherit") -> "1lh"
            Regex("[0-9]+(?:\\.[0-9]+)?").matches(requested) -> "${requested}em"
            length.matches(requested) -> requested
            else -> return null
        }
        // A rule may enlarge the font while inheriting a smaller paragraph line
        // height. Keep room for its glyph metrics before adding the artwork edges.
        return InlineLayout(horizontal, normalized.joinToString(" "),
            "calc(${inFlowFont(normalized[3])} + ${inFlowFont(margins[3])})",
            "calc(${inFlowFont(normalized[1])} + ${inFlowFont(margins[1])})",
            "calc(max($base,1.5em) + $vertical + $vertical)",
            "calc(max(${if (base == "1lh") "1.5em" else base},1.5em) + $vertical + $vertical)")
    }
}
