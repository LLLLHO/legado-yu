package io.legado.app.ui.book.read.page.entities.column

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import androidx.annotation.Keep
import io.legado.app.help.TextViewTagHandler.Companion.HR_PLACE_CHAR
import io.legado.app.help.TextViewTagHandler.Companion.HR_PLACE_STR
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.ui.book.read.page.ContentTextView
import io.legado.app.ui.book.read.page.entities.TextLine
import io.legado.app.ui.book.read.page.entities.TextLine.Companion.emptyTextLine
import io.legado.app.ui.book.read.page.provider.ChapterProvider

/**
 * 带html样式的文字列
 */
@Keep
data class TextHtmlColumn(
    override var start: Float,
    override var end: Float,
    override val charData: String,
    val mTextSize: Float,
    val mTextColor: Int?,
    val linkUrl: String?,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val backgroundColor: Int? = null,
    /** usehtml / @font: resolved typeface; never named `typeface` (shadows TextPaint.typeface). */
    val htmlTypeface: Typeface? = null,
    /** 阅读YU：划线与想法用的自定义线型、颜色与点击定位。 */
    val underlineStyle: String? = null,
    val underlineColor: Int? = null,
    val readMarkId: String? = null,
) : TextBaseColumn {

    override var textLine: TextLine = emptyTextLine

    private val textPaint: TextPaint by lazy {
        TextPaint(ChapterProvider.contentPaint).apply {
            textSize = mTextSize
            htmlTypeface?.let { face -> this.typeface = face }
        }
    }

    override var selected: Boolean = false
        set(value) {
            if (field != value) {
                textLine.invalidate()
            }
            field = value
        }

    override var isSearchResult: Boolean = false
        set(value) {
            if (field != value) {
                textLine.invalidate()
                if (value) {
                    textLine.searchResultColumnCount++
                } else {
                    textLine.searchResultColumnCount--
                }
            }
            field = value
        }

    override fun draw(view: ContentTextView, canvas: Canvas) {
        val y = textLine.lineBase - textLine.lineTop
        if (linkUrl != null) {
            textPaint.run {
                htmlTypeface?.let { face -> typeface = face }
                color = ReadBookConfig.textAccentColor
                isUnderlineText = true
                isStrikeThruText = false
                isFakeBoldText = isBold
                textSkewX = if (isItalic) -0.25f else 0f
            }
            drawText(view, canvas, y, textPaint)
            return
        }
        textPaint.run {
            htmlTypeface?.let { face -> typeface = face }
            color = if (textLine.isReadAloud || isSearchResult) {
                ReadBookConfig.textAccentColor
            } else {
                mTextColor ?: ReadBookConfig.textColor
            }
            isUnderlineText = isUnderline && underlineColor == null
            isStrikeThruText = isStrikethrough
            isFakeBoldText = isBold
            textSkewX = if (isItalic) -0.25f else 0f
        }
        drawText(view, canvas, y, textPaint)
    }

    private fun drawText(view: ContentTextView, canvas: Canvas, y: Float, textPaint: TextPaint) {
        val enablePaperInk = linkUrl == null && !textLine.isReadAloud && !isSearchResult
        backgroundColor?.takeIf { it != Color.TRANSPARENT }?.let { color ->
            val oldColor = textPaint.color
            textPaint.color = color
            val fontMetrics = textPaint.fontMetrics
            val verticalPadding = textPaint.textSize * 0.18f
            val horizontalPadding = if (Color.alpha(color) == 255) {
                textPaint.textSize * 0.16f
            } else {
                0f
            }
            val top = (y + fontMetrics.ascent - verticalPadding).coerceAtLeast(0f)
            val bottom = (y + fontMetrics.descent + verticalPadding).coerceAtMost(textLine.height)
            canvas.drawRect(start - horizontalPadding, top, end + horizontalPadding, bottom, textPaint)
            textPaint.color = oldColor
        }
        if (charData == HR_PLACE_STR) {
            canvas.drawRect(start, 0f, end, 3f, textPaint)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val letterSpacing = textPaint.letterSpacing * textPaint.textSize
            val letterSpacingHalf = letterSpacing * 0.5f
            view.drawTextWithPaperInk(canvas, charData, start + letterSpacingHalf, y, textPaint, enablePaperInk)
        } else {
            view.drawTextWithPaperInk(canvas, charData, start, y, textPaint, enablePaperInk)
        }
        if (underlineColor != null && isUnderline) {
            drawUnderline(canvas, y)
        }
        if (selected) {
            view.drawSelectedRect(canvas, start, 0f, end, textLine.height)
        }
    }

    private fun drawUnderline(canvas: Canvas, y: Float) {
        val stroke = TextPaint(textPaint).apply {
            color = underlineColor ?: textPaint.color
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 2.5f
            isAntiAlias = true
            isUnderlineText = false
        }
        // 阅读YU：把下划线压在行盒内部（字脚下方），不再落到行距里被下一行背景盖掉。
        val lineY = (y + textPaint.fontMetrics.descent - 1.5f).coerceIn(2f, textLine.height - 2f)
        when (underlineStyle) {
            "dashed" -> {
                if (((start / 12f).toInt() % 3) != 2) canvas.drawLine(start, lineY, end, lineY, stroke)
            }
            "wavy" -> {
                val path = Path()
                val mid = (start + end) / 2f
                path.moveTo(start, lineY + 1f)
                path.quadTo(mid, lineY - 3f, end, lineY + 1f)
                canvas.drawPath(path, stroke)
            }
            "double" -> {
                canvas.drawLine(start, lineY, end, lineY, stroke)
                canvas.drawLine(start, lineY + 3.5f, end, lineY + 3.5f, stroke)
            }
            else -> canvas.drawLine(start, lineY, end, lineY, stroke)
        }
    }

}
