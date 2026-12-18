package com.example.stickers

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.sin

enum class Backdrop(val label: String) {
    NONE("None"), CIRCLES("Circles"), TRIANGLES("Triangles"), SHAPES("Material shapes"),
    CHERRY("Cherry blossom"), SNOW("Snowfall"), BREAD("Cute bread")
}

fun currentBackdrop(c: Context): Backdrop {
    val name = c.getSharedPreferences("restwicker", Context.MODE_PRIVATE)
        .getString("backdrop", Backdrop.CIRCLES.name) ?: Backdrop.CIRCLES.name
    return Backdrop.valueOf(name)
}

fun setBackdrop(c: Context, b: Backdrop) {
    c.getSharedPreferences("restwicker", Context.MODE_PRIVATE).edit().putString("backdrop", b.name).apply()
}

private class Item(
    var x: Float, var y: Float, val vx: Float, val vy: Float, val size: Float,
    var rot: Float, val spin: Float, val sway: Float, val freq: Float, val phase: Float
)

/** Background decoration that moves continuously. Its look follows the chosen [Backdrop]. */
class DecorLayer(c: Context, private val style: Backdrop = currentBackdrop(c)) : View(c) {

    private val density = c.resources.displayMetrics.density
    private val rnd = java.util.Random()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette(c).circle }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
        color = palette(c).glassStroke
    }
    private val petal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 255, 183, 197) }
    private val snow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 255, 255, 255) }
    private val bread = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 224, 169, 109) }
    private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 70, 45, 30) }

    private val items: List<Item> = List(countFor(style)) { newItem() }
    private var t = 0f
    private var last = 0L

    private val ticker = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1000L
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            val now = System.nanoTime()
            val dt = if (last == 0L) 0f else minOf((now - last) / 1_000_000_000f, 0.05f)
            last = now
            t += dt
            step(dt)
            invalidate()
        }
    }

    private fun countFor(s: Backdrop): Int = when (s) {
        Backdrop.NONE -> 0
        Backdrop.CIRCLES -> 6
        Backdrop.TRIANGLES -> 7
        Backdrop.SHAPES -> 6
        Backdrop.CHERRY -> 14
        Backdrop.SNOW -> 40
        Backdrop.BREAD -> 6
    }

    private fun newItem(): Item {
        val falls = style == Backdrop.CHERRY || style == Backdrop.SNOW
        val base = when (style) {
            Backdrop.CIRCLES -> 120f + rnd.nextFloat() * 140f
            Backdrop.TRIANGLES -> 60f + rnd.nextFloat() * 50f
            Backdrop.SHAPES -> 50f + rnd.nextFloat() * 40f
            Backdrop.CHERRY -> 10f + rnd.nextFloat() * 8f
            Backdrop.SNOW -> 4f + rnd.nextFloat() * 5f
            Backdrop.BREAD -> 22f + rnd.nextFloat() * 12f
            Backdrop.NONE -> 0f
        }
        val vy = if (falls) 0.05f + rnd.nextFloat() * 0.06f else (rnd.nextFloat() - 0.5f) * 0.08f
        val vx = if (falls) 0f else (rnd.nextFloat() - 0.5f) * 0.06f
        return Item(
            x = rnd.nextFloat(), y = rnd.nextFloat(), vx = vx, vy = vy, size = base * density,
            rot = rnd.nextFloat() * 360f, spin = (rnd.nextFloat() - 0.5f) * 40f,
            sway = 0.02f + rnd.nextFloat() * 0.04f, freq = 0.4f + rnd.nextFloat() * 0.8f,
            phase = rnd.nextFloat() * 6.28f
        )
    }

    private fun step(dt: Float) {
        for (p in items) {
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rot += p.spin * dt
            if (p.y > 1.15f) {
                p.y = -0.15f
                p.x = rnd.nextFloat()
            }
            if (p.y < -0.15f) p.y = 1.15f
            if (p.x > 1.2f) p.x = -0.2f
            if (p.x < -0.2f) p.x = 1.2f
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || style == Backdrop.NONE) return
        for (p in items) {
            canvas.save()
            canvas.translate((p.x + p.sway * sin(t * p.freq + p.phase)) * w, p.y * h)
            canvas.rotate(p.rot)
            val s = p.size
            when (style) {
                Backdrop.CIRCLES -> canvas.drawCircle(0f, 0f, s / 2, fill)
                Backdrop.TRIANGLES -> canvas.drawPath(Path().apply {
                    moveTo(0f, -s / 2); lineTo(s / 2, s / 2); lineTo(-s / 2, s / 2); close()
                }, line)
                Backdrop.SHAPES -> canvas.drawRoundRect(RectF(-s / 2, -s / 2, s / 2, s / 2), s * 0.3f, s * 0.3f, line)
                Backdrop.CHERRY -> canvas.drawOval(RectF(-s * 0.35f, -s / 2, s * 0.35f, s / 2), petal)
                Backdrop.SNOW -> canvas.drawCircle(0f, 0f, s / 2, snow)
                Backdrop.BREAD -> drawBread(canvas, s)
                Backdrop.NONE -> Unit
            }
            canvas.restore()
        }
    }

    private fun drawBread(canvas: Canvas, s: Float) {
        canvas.drawRoundRect(RectF(-s / 2, -s / 2, s / 2, s / 2), s * 0.3f, s * 0.3f, bread)
        canvas.drawCircle(-s * 0.18f, -s * 0.08f, s * 0.05f, dark)
        canvas.drawCircle(s * 0.18f, -s * 0.08f, s * 0.05f, dark)
        canvas.drawCircle(0f, s * 0.12f, s * 0.07f, dark)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        last = 0L
        ticker.start()
    }

    override fun onDetachedFromWindow() {
        ticker.cancel()
        super.onDetachedFromWindow()
    }
}
