package com.example.stickers

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class AccountActivity : Activity() {

    companion object {
        const val REQ_PFP = 10
        const val REQ_BANNER = 11
    }

    private val store by lazy { PackStore(this) }
    private lateinit var user: User
    private lateinit var banner: ImageView
    private lateinit var avatar: ImageView
    private lateinit var packsBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val current = Accounts.current(this)
        if (current == null) {
            startActivity(Intent(this, AuthActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
            return
        }
        user = current
        setContentView(buildUi())
        refreshImages()
        refreshPacks()
    }

    private fun buildUi(): FrameLayout {
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@AccountActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(48), dp(16), dp(24))
        }
        col.addView(pillButton("‹  Back") { finish() },
            LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(12) })

        val header = FrameLayout(this)
        banner = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = glass(this@AccountActivity, 24)
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            pressable()
            setOnClickListener { pick(REQ_BANNER) }
        }
        header.addView(banner, FrameLayout.LayoutParams(-1, dp(170)))

        avatar = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                setShape(GradientDrawable.OVAL)
                setColor(Color.WHITE)
                setStroke(dp(3), Color.WHITE)
            }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            pressable()
            setOnClickListener { pick(REQ_PFP) }
        }
        header.addView(avatar, FrameLayout.LayoutParams(dp(96), dp(96), Gravity.BOTTOM or Gravity.START)
            .apply { setMargins(dp(16), 0, 0, 0) })

        col.addView(header, LinearLayout.LayoutParams(-1, dp(170)))
        col.addView(TextView(this).apply {
            text = user.name
            textSize = 24f
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.text)
        }, vlp(top = 14))
        col.addView(TextView(this).apply {
            text = user.email
            textSize = 14f
            setTextColor(p.subtext)
        }, vlp(top = 2))
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(pillButton("Change photo") { pick(REQ_PFP) },
                LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
            addView(pillButton("Change banner") { pick(REQ_BANNER) },
                LinearLayout.LayoutParams(0, -2, 1f))
        }, vlp(top = 16, bottom = 10))
        col.addView(pillButton("Log out") { logOut() }, vlp(bottom = 22))
        col.addView(TextView(this).apply {
            text = "Your packs"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(p.text)
        }, vlp(bottom = 10))
        packsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(packsBox, vlp())

        for (i in 0 until col.childCount) col.getChildAt(i).enter(i * 60L)
        root.addView(ScrollView(this).apply { addView(col) }, FrameLayout.LayoutParams(-1, -1))
        return root
    }

    private fun pick(request: Int) {
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }, request)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val bmp = Accounts.decode(this, uri) ?: run {
            toast("Couldn't open that image")
            return
        }
        when (requestCode) {
            REQ_PFP -> Accounts.setPfp(this, user.id, bmp)
            REQ_BANNER -> Accounts.setBanner(this, user.id, bmp)
        }
        refreshImages()
    }

    private fun refreshImages() {
        val pfp = Accounts.pfpFile(this, user.id)
        if (pfp.exists()) avatar.setImageBitmap(BitmapFactory.decodeFile(pfp.path))
        val ban = Accounts.bannerFile(this, user.id)
        if (ban.exists()) banner.setImageBitmap(BitmapFactory.decodeFile(ban.path))
    }

    private fun refreshPacks() {
        packsBox.removeAllViews()
        val packs = store.packs()
        if (packs.isEmpty()) {
            packsBox.addView(TextView(this).apply {
                text = "No packs yet. Create one on the home screen."
                textSize = 15f
                setTextColor(palette(this@AccountActivity).subtext)
            }, vlp())
        }
        packs.forEachIndexed { i, pack ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = glass(this@AccountActivity, 22)
                addView(bubble(Icon.STICKER, 44))
                addView(TextView(this@AccountActivity).apply {
                    text = "${pack.name}  ·  ${pack.stickers.size}/30"
                    textSize = 16f
                    setPadding(dp(12), 0, 0, 0)
                    setTextColor(palette(this@AccountActivity).text)
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            packsBox.addView(row, vlp(bottom = 10))
            row.enter(i * 60L)
        }
    }

    private fun logOut() {
        Accounts.signOut(this)
        startActivity(Intent(this, AuthActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
