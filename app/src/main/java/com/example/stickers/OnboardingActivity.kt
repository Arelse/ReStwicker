package com.example.stickers

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class OnboardingActivity : Activity() {

    private val choices = listOf(
        Triple(ThemeMode.LIGHT, Icon.SUN, "Light"),
        Triple(ThemeMode.DARK, Icon.MOON, "Dark"),
        Triple(ThemeMode.GREY, Icon.HALF, "Grey"),
        Triple(ThemeMode.SYSTEM, Icon.PHONE, "System")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render(firstRun = true)
    }

    /** Rebuilds the screen so the gradient and colors match the chosen theme. */
    private fun render(firstRun: Boolean) {
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@OnboardingActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(96), dp(20), dp(40))
        }
        col.addView(TextView(this).apply {
            text = "Welcome to ReStwicker"
            textSize = 32f
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.text)
            gravity = Gravity.CENTER
        }, vlp())
        col.addView(TextView(this).apply {
            text = "Choose how it looks. You can change this later."
            textSize = 16f
            setTextColor(p.subtext)
            gravity = Gravity.CENTER
        }, vlp(top = 10, bottom = 36))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val current = Prefs.mode(this)
        choices.forEach { (mode, icon, label) ->
            row.addView(modeCard(icon, label, mode == current) {
                Prefs.setMode(this, mode)
                render(firstRun = false)
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(5), 0, dp(5), 0) })
        }
        col.addView(row, vlp())
        col.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        col.addView(pillButton("Continue") {
            Prefs.setOnboarded(this)
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, vlp())

        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        root.addView(pillButton("Skip") {
            Prefs.setOnboarded(this)
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, dp(52), dp(20), 0) })
        setContentView(root)

        root.alpha = 0f
        root.animate().alpha(1f).setDuration(350).setInterpolator(EASE).start()
        if (firstRun) for (i in 0 until col.childCount) col.getChildAt(i).enter(i * 90L)
    }

    private fun modeCard(icon: Icon, label: String, selected: Boolean, onClick: () -> Unit): LinearLayout {
        val p = palette(this)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(22), dp(8), dp(22))
            background = glass(this@OnboardingActivity, 26, selected)
            addView(bubble(icon, 64))
            addView(TextView(this@OnboardingActivity).apply {
                text = label
                textSize = 16f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(p.text)
            }, vlp(top = 12))
            pressable()
            setOnClickListener { onClick() }
        }
    }
}
