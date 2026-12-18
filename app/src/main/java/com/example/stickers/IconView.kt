package com.example.stickers

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.widget.FrameLayout
import kotlin.math.cos
import kotlin.math.sin

/** Icons used instead of emoji. Each is drawn as a line icon in the theme's text color. */
enum class Icon {
    APPEARANCE, PERSON, STICKER, IMAGE, CHAT, PENCIL, LASSO, TRASH, SELECT_ALL, WAND,
    ROTATE, SQUARE, SUN, MOON, PHONE, CHECK, BACK, HALF, MORE, PLUS, UNDO, REDO
}

class IconView(c: Context, private val kind: Icon) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * d
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = palette(c).text
    }
    private val solid = Paint(line).apply { style = Paint.Style.FILL }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = minOf(width, height).toFloat()
        if (s == 0f) return
        val m = s * 0.22f
        val w = s - 2 * m
        fun x(f: Float) = m + w * f
        fun y(f: Float) = m + w * f
        fun seg(ax: Float, ay: Float, bx: Float, by: Float) =
            canvas.drawLine(x(ax), y(ay), x(bx), y(by), line)
        fun box(l: Float, t: Float, r: Float, b: Float, rad: Float = 0.12f) =
            canvas.drawRoundRect(RectF(x(l), y(t), x(r), y(b)), rad * w, rad * w, line)
        fun path(block: Path.() -> Unit) = canvas.drawPath(Path().apply(block), line)
        fun dot(cx: Float, cy: Float, r: Float) = canvas.drawCircle(x(cx), y(cy), r * w, solid)

        when (kind) {
            Icon.APPEARANCE -> {
                canvas.drawOval(RectF(x(0f), y(0f), x(1f), y(1f)), line)
                dot(0.35f, 0.4f, 0.07f); dot(0.62f, 0.3f, 0.07f); dot(0.7f, 0.6f, 0.07f)
            }
            Icon.PERSON -> {
                canvas.drawCircle(x(0.5f), y(0.28f), 0.22f * w, line)
                path {
                    moveTo(x(0.12f), y(1f))
                    quadTo(x(0.12f), y(0.6f), x(0.5f), y(0.6f))
                    quadTo(x(0.88f), y(0.6f), x(0.88f), y(1f))
                }
            }
            Icon.STICKER -> {
                box(0f, 0f, 1f, 1f, 0.22f)
                path { moveTo(x(0.55f), y(1f)); lineTo(x(0.55f), y(0.7f)); lineTo(x(1f), y(0.7f)) }
            }
            Icon.IMAGE -> {
                box(0f, 0.05f, 1f, 0.95f)
                canvas.drawCircle(x(0.7f), y(0.3f), 0.09f * w, line)
                path {
                    moveTo(x(0.05f), y(0.85f)); lineTo(x(0.38f), y(0.5f)); lineTo(x(0.58f), y(0.7f))
                    lineTo(x(0.7f), y(0.58f)); lineTo(x(0.95f), y(0.85f))
                }
            }
            Icon.CHAT -> {
                box(0f, 0f, 1f, 0.75f, 0.22f)
                path { moveTo(x(0.25f), y(0.75f)); lineTo(x(0.18f), y(1f)); lineTo(x(0.48f), y(0.75f)) }
            }
            Icon.PENCIL -> path {
                moveTo(x(0.1f), y(0.9f)); lineTo(x(0.2f), y(0.65f)); lineTo(x(0.7f), y(0.15f))
                lineTo(x(0.85f), y(0.3f)); lineTo(x(0.35f), y(0.8f)); close()
            }
            Icon.LASSO -> {
                canvas.drawOval(RectF(x(0f), y(0f), x(1f), y(0.7f)), line)
                path { moveTo(x(0.5f), y(0.7f)); quadTo(x(0.5f), y(0.95f), x(0.72f), y(0.95f)) }
            }
            Icon.TRASH -> {
                seg(0f, 0.2f, 1f, 0.2f)
                box(0.35f, 0f, 0.65f, 0.2f, 0.05f)
                path {
                    moveTo(x(0.18f), y(0.2f)); lineTo(x(0.28f), y(1f))
                    lineTo(x(0.72f), y(1f)); lineTo(x(0.82f), y(0.2f))
                }
            }
            Icon.SELECT_ALL -> {
                line.pathEffect = DashPathEffect(floatArrayOf(4f * d, 4f * d), 0f)
                box(0f, 0f, 1f, 1f)
                line.pathEffect = null
            }
            Icon.WAND -> path {
                moveTo(x(0.5f), y(0f)); quadTo(x(0.5f), y(0.5f), x(1f), y(0.5f))
                quadTo(x(0.5f), y(0.5f), x(0.5f), y(1f))
                quadTo(x(0.5f), y(0.5f), x(0f), y(0.5f)); quadTo(x(0.5f), y(0.5f), x(0.5f), y(0f))
            }
            Icon.ROTATE -> {
                canvas.drawArc(RectF(x(0.05f), y(0.1f), x(0.95f), y(0.95f)), -90f, 290f, false, line)
                seg(0.5f, 0.1f, 0.3f, 0.25f)
                seg(0.5f, 0.1f, 0.7f, 0.25f)
            }
            Icon.SQUARE -> path {
                moveTo(x(0f), y(0.3f)); lineTo(x(0f), y(0f)); lineTo(x(0.3f), y(0f))
                moveTo(x(0.7f), y(0f)); lineTo(x(1f), y(0f)); lineTo(x(1f), y(0.3f))
                moveTo(x(1f), y(0.7f)); lineTo(x(1f), y(1f)); lineTo(x(0.7f), y(1f))
                moveTo(x(0.3f), y(1f)); lineTo(x(0f), y(1f)); lineTo(x(0f), y(0.7f))
            }
            Icon.SUN -> {
                canvas.drawCircle(x(0.5f), y(0.5f), 0.2f * w, line)
                for (k in 0 until 8) {
                    val a = k * Math.PI / 4
                    val ca = cos(a).toFloat()
                    val sa = sin(a).toFloat()
                    seg(0.5f + 0.32f * ca, 0.5f + 0.32f * sa, 0.5f + 0.45f * ca, 0.5f + 0.45f * sa)
                }
            }
            Icon.MOON -> {
                val outer = Path().apply { addCircle(x(0.5f), y(0.5f), 0.42f * w, Path.Direction.CW) }
                val inner = Path().apply { addCircle(x(0.72f), y(0.38f), 0.36f * w, Path.Direction.CW) }
                outer.op(inner, Path.Op.DIFFERENCE)
                canvas.drawPath(outer, line)
            }
            Icon.PHONE -> {
                box(0.2f, 0f, 0.8f, 1f, 0.12f)
                seg(0.42f, 0.88f, 0.58f, 0.88f)
            }
            Icon.BACK -> path {
                moveTo(x(0.65f), y(0.2f)); lineTo(x(0.3f), y(0.5f)); lineTo(x(0.65f), y(0.8f))
            }
            Icon.HALF -> {
                canvas.drawCircle(x(0.5f), y(0.5f), 0.38f * w, line)
                canvas.drawArc(RectF(x(0.12f), y(0.12f), x(0.88f), y(0.88f)), -90f, 180f, true, solid)
            }
            Icon.MORE -> {
                dot(0.5f, 0.2f, 0.07f); dot(0.5f, 0.5f, 0.07f); dot(0.5f, 0.8f, 0.07f)
            }
            Icon.PLUS -> {
                seg(0.5f, 0.15f, 0.5f, 0.85f)
                seg(0.15f, 0.5f, 0.85f, 0.5f)
            }
            Icon.UNDO -> {
                canvas.drawArc(RectF(x(0.15f), y(0.3f), x(0.85f), y(0.9f)), 180f, 180f, false, line)
                seg(0.15f, 0.6f, 0.38f, 0.42f)
                seg(0.15f, 0.6f, 0.38f, 0.78f)
            }
            Icon.REDO -> {
                canvas.drawArc(RectF(x(0.15f), y(0.3f), x(0.85f), y(0.9f)), 180f, 180f, false, line)
                seg(0.85f, 0.6f, 0.62f, 0.42f)
                seg(0.85f, 0.6f, 0.62f, 0.78f)
            }
            Icon.CHECK -> path {
                moveTo(x(0.1f), y(0.55f)); lineTo(x(0.4f), y(0.85f)); lineTo(x(0.92f), y(0.2f))
            }
        }
    }
}

/** Round back button with a chevron and no text. */
fun Context.backButton(onClick: () -> Unit): FrameLayout =
    bubble(Icon.BACK, 44).apply { pressable(); setOnClickListener { onClick() } }
    
