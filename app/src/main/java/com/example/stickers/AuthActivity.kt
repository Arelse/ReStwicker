package com.example.stickers

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class AuthActivity : Activity() {

    private var signUp = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    private fun render() {
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@AuthActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(88), dp(20), dp(40))
        }
        col.addView(TextView(this).apply {
            text = if (signUp) "Create account" else "Welcome back"
            textSize = 30f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.text)
        }, vlp())
        col.addView(TextView(this).apply {
            text = "Your packs and profile are saved on this phone."
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(p.subtext)
        }, vlp(top = 10, bottom = 28))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glass(this@AuthActivity, 26)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val name = if (signUp) field("Name") else null
        val email = field("Email", email = true)
        val pass = field("Password (6+ characters)", password = true)
        name?.let { card.addView(it, vlp(bottom = 10)) }
        card.addView(email, vlp(bottom = 10))
        card.addView(pass, vlp(bottom = 10))

        val error = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#FF453A"))
            alpha = 0f
        }
        card.addView(error, vlp(bottom = 10))
        card.addView(pillButton(if (signUp) "Create account" else "Sign in") {
            val msg = if (signUp) {
                Accounts.register(this, email.text.toString(), name?.text?.toString() ?: "", pass.text.toString())
            } else {
                Accounts.signIn(this, email.text.toString(), pass.text.toString())
            }
            if (msg == null) {
                openHome()
            } else {
                error.text = msg
                error.animate().alpha(1f).setDuration(250).start()
            }
        }, vlp())
        col.addView(card, vlp())
        col.addView(pillButton(if (signUp) "Already have an account? Sign in" else "New here? Create an account") {
            signUp = !signUp
            render()
        }, vlp(top = 18))

        for (i in 0 until col.childCount) col.getChildAt(i).enter(i * 70L)
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        root.addView(pillButton("Skip") {
            Accounts.continueAsGuest(this)
            openHome()
        }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, dp(52), dp(20), 0) })
        setContentView(root)
    }

    private fun field(hint: String, email: Boolean = false, password: Boolean = false) = EditText(this).apply {
        this.hint = hint
        textSize = 17f
        setTextColor(palette(this@AuthActivity).text)
        setHintTextColor(palette(this@AuthActivity).subtext)
        background = glass(this@AuthActivity, 16)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        inputType = when {
            password -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            email -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            else -> InputType.TYPE_CLASS_TEXT
        }
    }

    private fun openHome() {
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
