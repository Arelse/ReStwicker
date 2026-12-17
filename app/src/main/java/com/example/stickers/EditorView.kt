package com.example.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class StickerText(val text: String) {
    var fx = 0.5f
    var fy = 0.5f
}

/** Shows the picked photo and turns a chosen part of it into a sticker. */
class EditorView(context: Context) : View(context) {

    enum class Mode { NONE, FREEHAND, SQUARE }

    var source: Bitmap? = null
    var sticker: Bitmap? = null
        private set
    var outlined = false
        private set
    val texts = mutableListOf<StickerText>()
    var onChanged: (() -> Unit)? = null

    var mode: Mode = Mode.NONE
        set(value) {
            field = value
            if (value != Mode.NONE) reset()
            invalidate()
        }

    private val density = context.resources.displayMetrics.density
    private val pad = 24 * density
    private val livePoints = mutableListOf<PointF>()
    private var liveRect: RectF? = null

    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
        color = palette(context).accent
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun fitRect(w: Int, h: Int): RectF {
        val scale = min((width - 2 * pad) / w, (height - 2 * pad) / h)
        val dw = w * scale
        val dh = h * scale
        val l = (width - dw) / 2f
        val t = (height - dh) / 2f
        return RectF(l, t, l + dw, t + dh)
    }

    private fun toSrc(x: Float, y: Float, r: RectF, src: Bitmap) = PointF(
        (x - r.left) / r.width() * src.width,
        (y - r.top) / r.height() * src.height
    )

    private fun drawSticker(c: Canvas, bmp: Bitmap, r: RectF, items: List<StickerText>) {
        c.drawBitmap(bmp, null, r, null)
        items.forEach { t ->
            val size = r.width() * 0.13f
            fill.textSize = size
            edge.textSize = size
            edge.strokeWidth = size * 0.12f
            val x = r.left + t.fx * r.width()
            val y = r.top + t.fy * r.height() + size / 3f
            c.drawText(t.text, x, y, edge)
            c.drawText(t.text, x, y, fill)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = sticker
        if (s != null) {
            drawSticker(canvas, s, fitRect(s.width, s.height), texts)
            return
        }
        val src = source ?: return
        canvas.drawBitmap(src, null, fitRect(src.width, src.height), null)
        if (livePoints.size > 1) {
            val path = Path()
            livePoints.forEachIndexed { i, p ->
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            canvas.drawPath(path, guidePaint)
        }
        liveRect?.let { canvas.drawRect(it, guidePaint) }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x
        val y = e.y
        when (mode) {
            Mode.FREEHAND -> when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    livePoints.clear()
                    livePoints.add(PointF(x, y))
                }
                MotionEvent.ACTION_MOVE -> livePoints.add(PointF(x, y))
                MotionEvent.ACTION_UP -> {
                    livePoints.add(PointF(x, y))
                    cutFreehand()
                    livePoints.clear()
                }
                else -> {}
            }
            Mode.SQUARE -> when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { liveRect = RectF(x, y, x, y) }
                MotionEvent.ACTION_MOVE -> liveRect?.let { it.right = x; it.bottom = y }
                MotionEvent.ACTION_UP -> {
                    liveRect?.let { it.right = x; it.bottom = y; cutSquare(it) }
                    liveRect = null
                }
                else -> {}
            }
            Mode.NONE -> {
                // Drag the newest text around the sticker.
                val last = texts.lastOrNull()
                val s = sticker
                if (last != null && s != null &&
                    (e.actionMasked == MotionEvent.ACTION_DOWN || e.actionMasked == MotionEvent.ACTION_MOVE)
                ) {
                    val r = fitRect(s.width, s.height)
                    last.fx = ((x - r.left) / r.width()).coerceIn(0f, 1f)
                    last.fy = ((y - r.top) / r.height()).coerceIn(0f, 1f)
                }
            }
        }
        invalidate()
        return true
    }

    private fun cutFreehand() {
        val src = source ?: return
        if (livePoints.size < 3) return
        val r = fitRect(src.width, src.height)
        val path = Path()
        livePoints.forEachIndexed { i, p ->
            val q = toSrc(p.x, p.y, r, src)
            if (i == 0) path.moveTo(q.x, q.y) else path.lineTo(q.x, q.y)
        }
        path.close()
        val box = RectF()
        path.computeBounds(box, true)
        val w = box.width().toInt().coerceAtLeast(1)
        val h = box.height().toInt().coerceAtLeast(1)
        path.offset(-box.left, -box.top)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.clipPath(path)
        c.drawBitmap(src, -box.left, -box.top, null)
        setSticker(out)
    }

    private fun cutSquare(r: RectF) {
        val src = source ?: return
        val limit = min(src.width, src.height)
        if (limit < 8) return
        val fr = fitRect(src.width, src.height)
        val a = toSrc(r.left, r.top, fr, src)
        val b = toSrc(r.right, r.bottom, fr, src)
        val side = min(limit, max(8, max(abs(b.x - a.x), abs(b.y - a.y)).toInt()))
        val cx = (a.x + b.x) / 2
        val cy = (a.y + b.y) / 2
        val left = (cx - side / 2).toInt().coerceIn(0, src.width - side)
        val top = (cy - side / 2).toInt().coerceIn(0, src.height - side)
        setSticker(Bitmap.createBitmap(src, left, top, side, side))
    }

    /** Smart Select: removes the background that touches the photo's edges. */
    fun smartSelect() {
        val src = source ?: return
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val bg = px[0]
        val isBg = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun tryAdd(i: Int) {
            if (isBg[i]) return
            val c = px[i]
            val d = abs(Color.red(c) - Color.red(bg)) +
                abs(Color.green(c) - Color.green(bg)) + abs(Color.blue(c) - Color.blue(bg))
            if (d < 90) {
                isBg[i] = true
                queue[tail++] = i
            }
        }

        for (x in 0 until w) { tryAdd(x); tryAdd((h - 1) * w + x) }
        for (y in 0 until h) { tryAdd(y * w); tryAdd(y * w + w - 1) }
        while (head < tail) {
            val i = queue[head++]
            val x = i % w
            if (x > 0) tryAdd(i - 1)
            if (x < w - 1) tryAdd(i + 1)
            if (i >= w) tryAdd(i - w)
            if (i < w * (h - 1)) tryAdd(i + w)
        }

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (i in px.indices) {
            if (isBg[i]) {
                px[i] = Color.TRANSPARENT
                continue
            }
            val x = i % w
            val y = i / w
            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
        }
        if (maxX < 0) return
        val full = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        setSticker(Bitmap.createBitmap(full, minX, minY, maxX - minX + 1, maxY - minY + 1))
    }

    fun selectAll() {
        source?.let { setSticker(it.copy(Bitmap.Config.ARGB_8888, true)) }
    }

    fun rotate() {
        val src = source ?: return
        val m = Matrix().apply { postRotate(90f) }
        source = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        reset()
    }

    /** Adds a white border by stamping the silhouette around the sticker. */
    fun addOutline() {
        val s = sticker ?: return
        if (outlined) return
        val r = max(4, s.width / 40)
        val out = Bitmap.createBitmap(s.width + 2 * r, s.height + 2 * r, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        }
        for (k in 0 until 24) {
            val a = 2 * PI * k / 24
            c.drawBitmap(s, (r + r * cos(a)).toFloat(), (r + r * sin(a)).toFloat(), white)
        }
        c.drawBitmap(s, r.toFloat(), r.toFloat(), null)
        sticker = out
        outlined = true
        changed()
    }

    fun addText(text: String) {
        if (sticker == null) return
        texts.add(StickerText(text))
        changed()
    }

    /** Returns the finished sticker as a square bitmap, or null if nothing is selected. */
    fun renderSticker(): Bitmap? {
        val s = sticker ?: return null
        val side = max(s.width, s.height)
        val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val r = RectF(
            (side - s.width) / 2f, (side - s.height) / 2f,
            (side + s.width) / 2f, (side + s.height) / 2f
        )
        drawSticker(Canvas(out), s, r, texts)
        return out
    }

    private fun setSticker(b: Bitmap) {
        sticker = b
        outlined = false
        texts.clear()
        changed()
    }

    private fun reset() {
        sticker = null
        outlined = false
        texts.clear()
        livePoints.clear()
        liveRect = null
        changed()
    }

    private fun changed() {
        invalidate()
        onChanged?.invoke()
    }
}
