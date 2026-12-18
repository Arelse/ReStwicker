package com.example.stickers

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.max

class EditorActivity : Activity() {

    private val store by lazy { PackStore(this) }
    private lateinit var editor: EditorView
    private lateinit var hintView: TextView
    private lateinit var textBtn: TextView
    private lateinit var outlineBtn: TextView
    private var packId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packId = intent.getStringExtra("packId") ?: return finish()
        val uri = Uri.parse(intent.getStringExtra("uri") ?: return finish())
        val src = loadBitmap(uri)
        if (src == null) {
            toast("Couldn't open that image")
            finish()
            return
        }
        editor = EditorView(this).apply { source = src }
        editor.onChanged = { refreshActions() }
        setContentView(buildUi())
        refreshActions()
    }

    private fun buildUi(): FrameLayout {
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@EditorActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(48), dp(16), dp(20))
        }

        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(pillButton("Cancel") { finish() })
            addView(TextView(this@EditorActivity).apply {
                text = "Edit sticker"
                textSize = 18f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(p.text)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(pillButton("Add") { saveSticker() })
        }, vlp())

        editor.background = glass(this, 24)
        col.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f).apply { setMargins(0, dp(14), 0, dp(14)) })

        hintView = TextView(this).apply {
            text = "Pick a tool to start"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(p.subtext)
        }
        col.addView(hintView, vlp(bottom = 12))

        val tools = listOf(
            Act(Icon.ROTATE, "Rotate") { editor.rotate(); say("Rotated 90°") },
            Act(Icon.SELECT_ALL, "Select All") { editor.selectAll(); say("Whole photo selected") },
            Act(Icon.WAND, "Smart Select") { editor.smartSelect(); say("Background removed") },
            Act(Icon.LASSO, "Freehand") { editor.mode = EditorView.Mode.FREEHAND; say("Draw around the subject") },
            Act(Icon.SQUARE, "Square") { editor.mode = EditorView.Mode.SQUARE; say("Drag a box over the area") }
        )
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            tools.forEach { t ->
                addView(LinearLayout(this@EditorActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    addView(bubble(t.icon, 52))
                    addView(TextView(this@EditorActivity).apply {
                        text = t.label
                        textSize = 12f
                        gravity = Gravity.CENTER
                        setTextColor(p.text)
                    }, vlp(top = 6))
                    pressable()
                    setOnClickListener { t.action() }
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
        }, vlp(bottom = 16))

        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            textBtn = pillButton("Add Text") { askText() }
            outlineBtn = pillButton("Add Outline") { editor.addOutline() }
            addView(textBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, dp(6), 0) })
            addView(outlineBtn, LinearLayout.LayoutParams(0, -2, 1f))
        }, vlp())

        for (i in 0 until col.childCount) col.getChildAt(i).enter(i * 70L)
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        return root
    }

    private fun say(s: String) {
        hintView.text = s
    }

    private fun askText() = showInput("Add text", listOf("Your text")) { f ->
        if (f[0].isNotEmpty()) editor.addText(f[0])
    }

    private fun refreshActions() {
        val has = editor.sticker != null
        val canOutline = has && !editor.outlined
        textBtn.isEnabled = has
        textBtn.alpha = if (has) 1f else 0.4f
        outlineBtn.isEnabled = canOutline
        outlineBtn.alpha = if (canOutline) 1f else 0.4f
    }

    private fun saveSticker() {
        val bmp: Bitmap? = editor.renderSticker()
        if (bmp == null) {
            toast("Select part of the photo first")
            return
        }
        if (store.addSticker(packId, bmp)) {
            toast("Sticker added")
            setResult(RESULT_OK)
            finish()
        } else {
            toast("This pack is full (30 stickers)")
        }
    }

    /** Decodes the photo at a size that fits comfortably in memory. */
    private fun loadBitmap(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val largest = max(bounds.outWidth, bounds.outHeight)
        val opts = BitmapFactory.Options().apply { inSampleSize = max(1, largest / 1024) }
        return contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
