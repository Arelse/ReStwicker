package com.example.stickers

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.max

/** Folder that keeps an unfinished sticker for one pack, so progress survives leaving or restarting. */
fun draftDir(c: Context, packId: String): File =
    File(Accounts.userDir(c, Accounts.currentId(c)), "drafts/$packId")

fun hasDraft(c: Context, packId: String): Boolean = File(draftDir(c, packId), "source.jpg").exists()

class EditorActivity : Activity() {

    private val store by lazy { PackStore(this) }
    private lateinit var editor: EditorView
    private lateinit var hintView: TextView
    private lateinit var textBtn: TextView
    private lateinit var outlineBtn: TextView
    private lateinit var undoBtn: FrameLayout
    private lateinit var redoBtn: FrameLayout
    private var packId = ""
    private var added = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packId = intent.getStringExtra("packId") ?: return finish()
        editor = EditorView(this)
        val uri = intent.getStringExtra("uri")
        if (uri == null) {
            if (!loadDraft()) {
                toast("Nothing to continue")
                finish()
                return
            }
        } else {
            draftDir(this, packId).deleteRecursively()
            val src = loadBitmap(Uri.parse(uri))
            if (src == null) {
                toast("Couldn't open that image")
                finish()
                return
            }
            editor.restore(EditorView.Snap(src, null, false, emptyList()))
            saveDraft()
        }
        editor.onChanged = {
            if (!added) saveDraft()
            refreshActions()
        }
        setContentView(buildUi())
        refreshActions()
    }

    /** Leaving the editor keeps the progress unless the sticker was already added. */
    override fun onPause() {
        super.onPause()
        if (::editor.isInitialized && !added) saveDraft()
    }

    private fun buildUi(): FrameLayout {
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@EditorActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(52), dp(20), dp(24))
        }

        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(backButton { finish() }, LinearLayout.LayoutParams(dp(44), dp(44)))
            addView(TextView(this@EditorActivity).apply {
                text = "Edit sticker"
                textSize = 18f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(p.text)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            undoBtn = iconAction(Icon.UNDO) { editor.undo() }
            redoBtn = iconAction(Icon.REDO) { editor.redo() }
            addView(undoBtn, LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(0, 0, dp(8), 0) })
            addView(redoBtn, LinearLayout.LayoutParams(dp(44), dp(44)))
            addView(iconAction(Icon.CHECK) { saveSticker() },
                LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(dp(8), 0, 0, 0) })
        }, vlp(bottom = 12))

        editor.background = glass(this, 24)
        col.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f).apply { setMargins(0, dp(4), 0, dp(14)) })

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
            outlineBtn = pillButton("Add Outline") {
                editor.toggleOutline()
            }
            addView(textBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(0, 0, dp(8), 0) })
            addView(outlineBtn, LinearLayout.LayoutParams(0, -2, 1f))
        }, vlp())

        for (i in 0 until col.childCount) col.getChildAt(i).enter(i * 70L)
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        return root
    }

    private fun iconAction(icon: Icon, onClick: () -> Unit): FrameLayout =
        bubble(icon, 44).apply {
            pressable()
            setOnClickListener { onClick() }
        }

    private fun refreshActions() {
        if (!::textBtn.isInitialized) return
        setEnabled(textBtn, editor.sticker != null)
        setEnabled(outlineBtn, editor.hasCutOut)
        outlineBtn.text = if (editor.outlined) "Remove Outline" else "Add Outline"
        setEnabled(undoBtn, editor.canUndo)
        setEnabled(redoBtn, editor.canRedo)
    }

    private fun setEnabled(v: View, on: Boolean) {
        v.isEnabled = on
        v.alpha = if (on) 1f else 0.4f
    }

    private fun say(s: String) {
        hintView.text = s
    }

    private fun askText() = showInput("Add text", listOf("Your text")) { f ->
        if (f[0].isNotEmpty()) editor.addText(f[0])
    }

    private fun saveSticker() {
        val bmp: Bitmap? = editor.renderSticker()
        if (bmp == null) {
            toast("Select part of the photo first")
            return
        }
        if (store.addSticker(packId, bmp)) {
            added = true
            draftDir(this, packId).deleteRecursively()
            toast("Sticker added")
            setResult(RESULT_OK)
            finish()
        } else {
            toast("This pack is full (30 stickers)")
        }
    }

    private fun saveDraft() {
        val dir = draftDir(this, packId).apply { mkdirs() }
        val s = editor.snapshot()
        s.source?.let { src ->
            File(dir, "source.jpg").outputStream().use { src.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        }
        val baseFile = File(dir, "base.png")
        val cut = s.base
        if (cut != null) {
            baseFile.outputStream().use { cut.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } else {
            baseFile.delete()
        }
        val arr = JSONArray()
        s.texts.forEach {
            arr.put(JSONObject().put("t", it.text).put("x", it.fx.toDouble()).put("y", it.fy.toDouble()))
        }
        File(dir, "state.json").writeText(
            JSONObject().put("outlined", s.outlined).put("texts", arr).toString()
        )
    }

    private fun loadDraft(): Boolean {
        val dir = draftDir(this, packId)
        return try {
            val src = BitmapFactory.decodeFile(File(dir, "source.jpg").path) ?: return false
            val baseFile = File(dir, "base.png")
            val cut = if (baseFile.exists()) BitmapFactory.decodeFile(baseFile.path) else null
            val state = JSONObject(File(dir, "state.json").readText())
            val arr = state.getJSONArray("texts")
            val texts = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StickerText(o.getString("t"), o.getDouble("x").toFloat(), o.getDouble("y").toFloat())
            }
            editor.restore(EditorView.Snap(src, cut, state.getBoolean("outlined") && cut != null, texts))
            true
        } catch (e: Exception) {
            false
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
