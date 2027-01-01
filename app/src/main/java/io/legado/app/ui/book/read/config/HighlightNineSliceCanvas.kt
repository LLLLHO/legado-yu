package io.legado.app.ui.book.read.config

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import io.legado.app.help.book.highlight.HighlightCssTuner
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.utils.dpToPx
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Orange-style nine-slice editor for standalone highlight bubble images.
 * Two drag modes: orange content box (4 corner handles + move) and 4 green
 * dashed slice guides. Coordinates are source-image pixels, matching the
 * Reeden `reeden-background-nine-slice` format (both 4-number legacy and
 * three-group v2).
 */
class HighlightNineSliceCanvas @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class Mode { CONTENT, SLICE }

    private enum class Drag {
        CONTENT_MOVE, CONTENT_NW, CONTENT_NE, CONTENT_SW, CONTENT_SE,
        GUIDE_TOP, GUIDE_RIGHT, GUIDE_BOTTOM, GUIDE_LEFT
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.WHITE }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11f.dpToPx()
        color = Color.WHITE
    }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val touchSlop = 12f.dpToPx()
    private val handleRadius = 8f.dpToPx()

    private val sliceColor = Color.parseColor("#2FA36B")
    private val contentColor = Color.parseColor("#E67E22")

    private var bitmap: Bitmap? = null
    private var scale = 1f
    private var offsetX = 0f
    private var offsetY = 0f
    private var active: Drag? = null
    private var downX = 0f
    private var downY = 0f
    private var downSpec: HighlightCssTuner.NineSlice? = null

    var mode: Mode = Mode.CONTENT
        set(value) {
            field = value
            invalidate()
            onModeChanged?.invoke(value)
        }

    var spec: HighlightCssTuner.NineSlice? = null
        set(value) {
            field = value
            invalidate()
        }

    var onModeChanged: ((Mode) -> Unit)? = null
    var onSpecChanged: ((HighlightCssTuner.NineSlice) -> Unit)? = null

    fun setBitmap(value: Bitmap?) {
        bitmap = value
        requestLayout()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val bmp = bitmap
        val w = measuredWidth - paddingLeft - paddingRight
        val h = measuredHeight - paddingTop - paddingBottom
        if (bmp != null && w > 0 && h > 0) {
            scale = min(w.toFloat() / bmp.width.toFloat(), h.toFloat() / bmp.height.toFloat())
            offsetX = paddingLeft + (w - bmp.width * scale) / 2f
            offsetY = paddingTop + (h - bmp.height * scale) / 2f
        } else {
            scale = 1f
            offsetX = paddingLeft.toFloat()
            offsetY = paddingTop.toFloat()
        }
    }

    private fun rect(): RectF? {
        val bmp = bitmap ?: return null
        return RectF(offsetX, offsetY, offsetX + bmp.width * scale, offsetY + bmp.height * scale)
    }

    /** Map spec (design) pixels to view pixels; falls back to bitmap scale when size is unknown. */
    private fun axisScale(r: RectF, current: HighlightCssTuner.NineSlice): Pair<Float, Float> {
        val sx = if (current.width > 0.0) (r.width() / current.width.toFloat()) else scale
        val sy = if (current.height > 0.0) (r.height() / current.height.toFloat()) else scale
        return sx to sy
    }

    private fun contentRect(spec: HighlightCssTuner.NineSlice, r: RectF): RectF {
        val c = spec.content ?: defaultContent(spec.width, spec.height)
        val (sx, sy) = axisScale(r, spec)
        return RectF(
            r.left + c[0].toFloat() * sx,
            r.top + c[1].toFloat() * sy,
            r.left + c[2].toFloat() * sx,
            r.top + c[3].toFloat() * sy
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = rect() ?: return
        val spec = spec ?: return
        canvas.drawBitmap(bitmap!!, null, r, bitmapPaint)
        val s = spec.stretch
        val (sx, sy) = axisScale(r, spec)
        val sl = r.left + s[0].toFloat() * sx
        val st = r.top + s[1].toFloat() * sy
        val sr = r.left + s[2].toFloat() * sx
        val sb = r.top + s[3].toFloat() * sy
        val sliceActive = mode == Mode.SLICE
        linePaint.color = sliceColor
        linePaint.alpha = if (sliceActive) 255 else 110
        linePaint.strokeWidth = if (sliceActive) 3f.dpToPx() else 1.5f.dpToPx()
        linePaint.pathEffect = DashPathEffect(floatArrayOf(7f.dpToPx(), 4f.dpToPx()), 0f)
        canvas.drawLine(sl, r.top, sl, r.bottom, linePaint)
        canvas.drawLine(sr, r.top, sr, r.bottom, linePaint)
        canvas.drawLine(r.left, st, r.right, st, linePaint)
        canvas.drawLine(r.left, sb, r.right, sb, linePaint)
        linePaint.pathEffect = null
        val cr = contentRect(spec, r)
        val contentActive = mode == Mode.CONTENT
        linePaint.color = contentColor
        linePaint.alpha = if (contentActive) 255 else 120
        linePaint.strokeWidth = if (contentActive) 3f.dpToPx() else 1.5f.dpToPx()
        canvas.drawRect(cr, linePaint)
        if (contentActive) {
            listOf(
                cr.left to cr.top, cr.right to cr.top,
                cr.left to cr.bottom, cr.right to cr.bottom
            ).forEach { (cx, cy) -> drawHandle(canvas, cx, cy) }
            if (cr.width() > 46f.dpToPx() && cr.height() > 18f.dpToPx()) {
                labelPaint.alpha = 235
                canvas.drawText("内容区", cr.left + 6f.dpToPx(), cr.top + 14f.dpToPx(), labelPaint)
            }
        }
        legendPaint.color = context.secondaryTextColor
        canvas.drawText(
            if (contentActive) "拖动橙框或四角，决定文字落在图框内的位置"
            else "拖动 4 条绿虚线，保护四角花纹不被拉伸变形",
            paddingLeft.toFloat(), measuredHeight - 3f.dpToPx(), legendPaint
        )
    }

    private val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f.dpToPx() }

    private fun drawHandle(canvas: Canvas, cx: Float, cy: Float) {
        handlePaint.color = contentColor
        canvas.drawCircle(cx, cy, handleRadius, handlePaint)
        canvas.drawCircle(cx, cy, handleRadius * 0.42f, dotPaint)
    }

    private fun hitTest(px: Float, py: Float, r: RectF, spec: HighlightCssTuner.NineSlice): Drag? {
        val cr = contentRect(spec, r)
        if (mode == Mode.SLICE) {
            val s = spec.stretch
            val (sx, sy) = axisScale(r, spec)
            val sl = r.left + s[0].toFloat() * sx
            val st = r.top + s[1].toFloat() * sy
            val sr = r.left + s[2].toFloat() * sx
            val sb = r.top + s[3].toFloat() * sy
            val candidates = listOf(
                Drag.GUIDE_LEFT to kotlin.math.abs(px - sl),
                Drag.GUIDE_RIGHT to kotlin.math.abs(px - sr),
                Drag.GUIDE_TOP to kotlin.math.abs(py - st),
                Drag.GUIDE_BOTTOM to kotlin.math.abs(py - sb)
            )
            return candidates.filter { it.second <= touchSlop }.minByOrNull { it.second }?.first
        }
        val corners = listOf(
            Drag.CONTENT_NW to kotlin.math.hypot(px - cr.left, py - cr.top),
            Drag.CONTENT_NE to kotlin.math.hypot(px - cr.right, py - cr.top),
            Drag.CONTENT_SW to kotlin.math.hypot(px - cr.left, py - cr.bottom),
            Drag.CONTENT_SE to kotlin.math.hypot(px - cr.right, py - cr.bottom)
        )
        corners.filter { it.second <= touchSlop * 1.5f }.minByOrNull { it.second }?.first?.let { return it }
        if (px in cr.left..cr.right && py in cr.top..cr.bottom) return Drag.CONTENT_MOVE
        return null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val current = spec ?: return false
        val r = rect() ?: return false
        if (!isEnabled || scale <= 0f) return false
        val px = event.x
        val py = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                active = hitTest(px, py, r, current) ?: return false
                // Track the accepted geometry and last pointer position so each
                // move applies only its own incremental delta; adding the total
                // delta from ACTION_DOWN to the already-updated spec made a small
                // drag multiply across successive move events.
                downSpec = current
                downX = px
                downY = py
                parent?.requestDisallowInterceptTouchEvent(true)
                performClick()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val drag = active ?: return false
                val base = downSpec ?: return false
                val w = base.width
                val h = base.height
                // Imported Reeden rules often use a 1px-tall stretch band; only the
                // orange content box needs a multi-pixel gap for actual text.
                val sliceGap = 1.0
                val contentGap = maxOf(2.0, min(w, h) * 0.02)
                val s = base.stretch.toMutableList()
                val c = (base.content ?: defaultContent(w, h)).toMutableList()
                val (sx, sy) = axisScale(r, base)
                val dx = (px - downX) / sx
                val dy = (py - downY) / sy
                when (drag) {
                    Drag.GUIDE_LEFT -> s[0] = (s[0] + dx).coerceIn(0.0, s[2] - sliceGap)
                    Drag.GUIDE_RIGHT -> s[2] = (s[2] + dx).coerceIn(s[0] + sliceGap, w)
                    Drag.GUIDE_TOP -> s[1] = (s[1] + dy).coerceIn(0.0, s[3] - sliceGap)
                    Drag.GUIDE_BOTTOM -> s[3] = (s[3] + dy).coerceIn(s[1] + sliceGap, h)
                    Drag.CONTENT_MOVE -> {
                        val spanX = c[2] - c[0]
                        val spanY = c[3] - c[1]
                        c[0] = (c[0] + dx).coerceIn(0.0, w - spanX)
                        c[2] = c[0] + spanX
                        c[1] = (c[1] + dy).coerceIn(0.0, h - spanY)
                        c[3] = c[1] + spanY
                    }
                    Drag.CONTENT_NW -> {
                        c[0] = (c[0] + dx).coerceIn(0.0, c[2] - contentGap)
                        c[1] = (c[1] + dy).coerceIn(0.0, c[3] - contentGap)
                    }
                    Drag.CONTENT_NE -> {
                        c[2] = (c[2] + dx).coerceIn(c[0] + contentGap, w)
                        c[1] = (c[1] + dy).coerceIn(0.0, c[3] - contentGap)
                    }
                    Drag.CONTENT_SW -> {
                        c[0] = (c[0] + dx).coerceIn(0.0, c[2] - contentGap)
                        c[3] = (c[3] + dy).coerceIn(c[1] + contentGap, h)
                    }
                    Drag.CONTENT_SE -> {
                        c[2] = (c[2] + dx).coerceIn(c[0] + contentGap, w)
                        c[3] = (c[3] + dy).coerceIn(c[1] + contentGap, h)
                    }
                }
                // Upgrading a legacy rule by touching the orange content box
                // adds an explicit content rect; dragging green lines preserves
                // the original 4-number declaration.
                val legacy = base.legacy && drag.name.startsWith("GUIDE_")
                val next = HighlightCssTuner.NineSlice(
                    s.map { it.roundToInt().toDouble() }, w, h,
                    c.map { it.roundToInt().toDouble() }, legacy
                )
                if (!HighlightCssTuner.valid(next)) return true
                downSpec = next
                downX = px
                downY = py
                spec = next
                onSpecChanged?.invoke(next)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                active = null
                downSpec = null
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return false
    }

    override fun performClick(): Boolean = super.performClick()

    companion object {
        /** Orange-like proportional starter slice: green guide matches 22%/28%, content height ≈ 1 glyph. */
        fun defaultSpec(width: Double, height: Double): HighlightCssTuner.NineSlice =
            HighlightCssTuner.NineSlice(
                stretch = listOf(width * 0.22, height * 0.28, width * 0.78, height * 0.72),
                width = width,
                height = height,
                content = listOf(width * 0.18, height / 3.0, width * 0.82, height * 2.0 / 3.0)
            )

        fun defaultContent(width: Double, height: Double): List<Double> =
            listOf(width * 0.18, height / 3.0, width * 0.82, height * 2.0 / 3.0)
    }
}
