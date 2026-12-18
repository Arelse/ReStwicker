package com.example.stickers

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class AppearanceActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@AppearanceActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(48), dp(16), dp(24))
        }
        col.addView(pillButton("‹  Back") { finish() },
            LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(12) })
        col.addView(TextView(this).apply {
            text = "Appearance"
            textSize = 30f
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.text)
        }, vlp(bottom = 18))

        col.addView(section("Theme"))
        val currentMode = Prefs.mode(this)
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            listOf(
                Triple(Icon.SUN, "Light", ThemeMode.LIGHT),
                Triple(Icon.MOON, "Dark", ThemeMode.DARK),
                Triple(Icon.PHONE, "System", ThemeMode.SYSTEM)
            ).forEach { (icon, label, mode) ->
                addView(chip(icon, label, mode == currentMode) {
                    Prefs.setMode(this@AppearanceActivity, mode)
                    recreate()
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
            }
        }, vlp(bottom = 22))

        col.addView(section("Background"))
        val currentBg = currentBackdrop(this)
        Backdrop.values().toList().chunked(2).forEach { pair ->
            col.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                pair.forEach { b ->
                    addView(tile(b, b == currentBg),
                        LinearLayout.LayoutParams(0, dp(130), 1f).apply { setMargins(dp(4), 0, dp(4), dp(10)) })
                }
                if (pair.size == 1) addView(View(this@AppearanceActivity), LinearLayout.LayoutParams(0, 1, 1f))
            }, vlp())
        }

        root.addView(ScrollView(this).apply { addView(col) }, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    private fun section(title: String) = TextView(this).apply {
        text = title.uppercase()
        textSize = 13f
        setTypeface(null, Typeface.BOLD)
        setTextColor(palette(this@AppearanceActivity).subtext)
    }

    private fun chip(icon: Icon, label: String, selected: Boolean, onClick: () -> Unit): LinearLayout {
        val p = palette(this)
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(8), dp(14), dp(8), dp(14))
            background = glass(this@AppearanceActivity, 22, selected)
            addView(bubble(icon, 44))
            addView(TextView(this@AppearanceActivity).apply {
                text = label
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(p.text)
            }, vlp(top = 8))
            pressable()
            setOnClickListener { onClick() }
        }
    }

    private fun tile(b: Backdrop, selected: Boolean): FrameLayout {
        val p = palette(this)
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setCornerRadius(dp(24).toFloat())
                setColor(p.glassFill)
                setStroke(dp(if (selected) 3 else 1), if (selected) Color.WHITE else p.glassStroke)
            }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            addView(DecorLayer(this@AppearanceActivity, b), FrameLayout.LayoutParams(-1, -1))
            addView(TextView(this@AppearanceActivity).apply {
                text = b.label
                textSize = 15f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (selected) Color.WHITE else p.text)
            }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = dp(12) })
            pressable()
            setOnClickListener {
                setBackdrop(this@AppearanceActivity, b)
                recreate()
            }
        }
    }
}
