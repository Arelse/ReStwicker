package com.example.stickers

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** iOS-style ease-out curve used for most animations. */
val EASE = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)

/** One row in an action sheet. */
data class Act(val icon: String, val label: String, val danger: Boolean = false, val action: () -> Unit)

private data class Blob(val gravity: Int, val dx: Int, val dy: Int, val size: Int)

private val BLOBS = listOf(
    Blob(Gravity.TOP or Gravity.START, -40, 90, 200),
    Blob(Gravity.TOP or Gravity.END, 30, 260, 140),
    Blob(Gravity.BOTTOM or Gravity.START, 50, -180, 180),
    Blob(Gravity.BOTTOM or Gravity.END, -30, -90, 240)
)

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.vlp(top: Int = 0, bottom: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply {
    topMargin = dp(top)
    bottomMargin = dp(bottom)
}

/** Translucent rounded panel. */
fun glass(c: Context, radius: Int = 28, selected: Boolean = false): GradientDrawable {
    val p = palette(c)
    return GradientDrawable().apply {
        setCornerRadius(c.dp(radius).toFloat())
        setColor(p.glassFill)
        setStroke(c.dp(if (selected) 2 else 1), if (selected) p.accent else p.glassStroke)
    }
}

/** Translucent circle with an emoji centered in it. */
fun Context.bubble(icon: String, sizeDp: Int): FrameLayout {
    val c = this
    val circle = GradientDrawable().apply {
        setShape(GradientDrawable.OVAL)
        setColor(palette(c).circle)
    }
    return FrameLayout(c).apply {
        background = circle
        layoutParams = LinearLayout.LayoutParams(c.dp(sizeDp), c.dp(sizeDp))
        addView(TextView(c).apply {
            text = icon
            textSize = sizeDp * 0.4f
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(-1, -1))
    }
}

fun Context.pillButton(label: String, onClick: () -> Unit): TextView {
    val c = this
    return TextView(c).apply {
        text = label
        textSize = 17f
        gravity = Gravity.CENTER
        setTypeface(null, Typeface.BOLD)
        setTextColor(palette(c).accent)
        setPadding(c.dp(16), c.dp(16), c.dp(16), c.dp(16))
        background = glass(c, 22)
        pressable()
        setOnClickListener { onClick() }
    }
}

fun Context.cancelText(onClick: () -> Unit): TextView {
    val c = this
    return TextView(c).apply {
        text = "Cancel"
        textSize = 17f
        gravity = Gravity.CENTER
        setTextColor(palette(c).subtext)
        setPadding(0, c.dp(12), 0, c.dp(4))
        pressable()
        setOnClickListener { onClick() }
    }
}

fun gradientBg(c: Context) = GradientDrawable(GradientDrawable.Orientation.TL_BR, palette(c).gradient)

/** Drifting translucent circles that sit behind the content. */
fun floatingCircles(c: Context, parent: FrameLayout) {
    BLOBS.forEachIndexed { i, b ->
        val v = View(c)
        v.background = GradientDrawable().apply {
            setShape(GradientDrawable.OVAL)
            setColor(palette(c).circle)
        }
        parent.addView(v, FrameLayout.LayoutParams(c.dp(b.size), c.dp(b.size), b.gravity))
        v.translationX = c.dp(b.dx).toFloat()
        val top = c.dp(b.dy).toFloat()
        v.translationY = top
        ObjectAnimator.ofFloat(v, View.TRANSLATION_Y, top, top + c.dp(36)).apply {
            duration = 5000L + i * 900L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }
}

/** Springy shrink on touch, like an iPhone button. Clicks still work. */
fun View.pressable() {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN ->
                v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(140).setInterpolator(EASE).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(350)
                    .setInterpolator(OvershootInterpolator(1.4f)).start()
        }
        false
    }
}

/** Fade and rise into place. */
fun View.enter(delay: Long = 0L) {
    alpha = 0f
    translationY = context.dp(16).toFloat()
    animate().alpha(1f).translationY(0f).setStartDelay(delay)
        .setDuration(450).setInterpolator(EASE).start()
}

/** Shows a sheet over a dimmed background. Returns a function that closes it. */
fun Activity.present(sheet: View): () -> Unit {
    val root = window.decorView as ViewGroup
    val scrim = FrameLayout(this).apply {
        setBackgroundColor(Color.argb(120, 0, 0, 0))
        alpha = 0f
    }
    scrim.addView(sheet, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
        setMargins(dp(12), 0, dp(12), dp(12))
    })
    root.addView(scrim, ViewGroup.LayoutParams(-1, -1))
    sheet.translationY = dp(480).toFloat()
    scrim.animate().alpha(1f).setDuration(250).start()
    sheet.animate().translationY(0f).setDuration(380).setInterpolator(EASE).start()

    var closed = false
    val close: () -> Unit = {
        if (!closed) {
            closed = true
            sheet.animate().translationY(dp(480).toFloat()).setDuration(260).setInterpolator(EASE).start()
            scrim.animate().alpha(0f).setDuration(260).withEndAction { root.removeView(scrim) }.start()
        }
    }
    scrim.setOnClickListener { close() }
    return close
}

private fun Activity.sheetCard(title: String): LinearLayout {
    val p = palette(this)
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = glass(this@sheetCard, 28)
        setPadding(dp(16), dp(20), dp(16), dp(16))
        isClickable = true
        addView(TextView(this@sheetCard).apply {
            text = title
            textSize = 18f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.text)
        }, vlp(bottom = 14))
    }
}

fun Activity.showActions(title: String, acts: List<Act>) {
    val p = palette(this)
    lateinit var close: () -> Unit
    val card = sheetCard(title)
    acts.forEach { act ->
        card.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(10), dp(14), dp(10))
            background = glass(this@showActions, 18)
            addView(bubble(act.icon, 36))
            addView(TextView(this@showActions).apply {
                text = act.label
                textSize = 17f
                setPadding(dp(12), 0, 0, 0)
                setTextColor(if (act.danger) Color.parseColor("#FF453A") else p.text)
            })
            pressable()
            setOnClickListener { close(); act.action() }
        }, vlp(bottom = 8))
    }
    card.addView(cancelText { close() })
    close = present(card)
}

fun Activity.showInput(
    title: String,
    hints: List<String>,
    initial: List<String> = emptyList(),
    onOk: (List<String>) -> Unit
) {
    val p = palette(this)
    lateinit var close: () -> Unit
    val card = sheetCard(title)
    val fields = hints.mapIndexed { i, h ->
        EditText(this).apply {
            hint = h
            setText(initial.getOrElse(i) { "" })
            setTextColor(p.text)
            setHintTextColor(p.subtext)
            textSize = 17f
            background = glass(this@showInput, 16)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }.also { card.addView(it, vlp(bottom = 10)) }
    }
    card.addView(pillButton("Save") {
        val values = fields.map { it.text.toString().trim() }
        close()
        onOk(values)
    }, vlp(top = 6))
    card.addView(cancelText { close() })
    close = present(card)
}
