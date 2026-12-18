package com.example.stickers

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** One pack: its stickers, a three-dot menu, and a floating "Add to WhatsApp" button. */
class PackActivity : Activity() {

    companion object {
        const val REQ_PICK = 30
        const val REQ_WA = 31
    }

    private val store by lazy { PackStore(this) }
    private var packId = ""
    private var pack: Pack? = null
    private lateinit var titleView: TextView
    private lateinit var rows: LinearLayout
    private lateinit var waButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packId = intent.getStringExtra("packId") ?: return finish()
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        if (::rows.isInitialized) refresh()
    }

    private fun buildUi(): FrameLayout {
        val p = palette(this)
        val root = FrameLayout(this).apply { background = gradientBg(this@PackActivity) }
        floatingCircles(this, root)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(52), dp(20), 0)
        }
        col.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(backButton { finish() }, LinearLayout.LayoutParams(dp(44), dp(44)))
            titleView = TextView(this@PackActivity).apply {
                textSize = 18f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(p.text)
                maxLines = 1
            }
            addView(titleView, LinearLayout.LayoutParams(0, -2, 1f))
            addView(bubble(Icon.MORE, 44).apply {
                pressable()
                setOnClickListener { packMenu() }
            }, LinearLayout.LayoutParams(dp(44), dp(44)))
        }, vlp(bottom = 16))

        rows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(96))
        }
        col.addView(ScrollView(this).apply { addView(rows) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        waButton = pillButton("Add to WhatsApp", white = true) { addToWhatsApp() }
        root.addView(waButton, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END)
            .apply { setMargins(0, 0, dp(20), dp(28)) })
        return root
    }

    private fun refresh() {
        val p = store.packs().find { it.id == packId }
        if (p == null) {
            finish()
            return
        }
        pack = p
        titleView.text = p.name
        rows.removeAllViews()
        val cells = p.stickers.map { stickerCell(p.id, it) } + addCell()
        cells.chunked(3).forEachIndexed { i, items ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            items.forEach {
                row.addView(it, LinearLayout.LayoutParams(0, dp(112), 1f)
                    .apply { setMargins(dp(5), dp(5), dp(5), dp(5)) })
            }
            repeat(3 - items.size) { row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            rows.addView(row)
            row.enter(i * 50L)
        }
        waButton.alpha = if (p.stickers.size >= 3) 1f else 0.5f
    }

    private fun stickerCell(id: String, name: String): FrameLayout {
        val file = store.fileFor(id, name)
        return FrameLayout(this).apply {
            background = glass(this@PackActivity, 18)
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
            addView(ImageView(this@PackActivity).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setImageBitmap(BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 2 }))
            }, FrameLayout.LayoutParams(-1, -1))
            pressable()
            setOnClickListener {
                showActions("Sticker", listOf(
                    Act(Icon.TRASH, "Delete sticker", danger = true) {
                        store.deleteSticker(id, name)
                        refresh()
                    }
                ))
            }
        }
    }

    private fun addCell(): FrameLayout = FrameLayout(this).apply {
        background = glass(this@PackActivity, 18)
        addView(bubble(Icon.PLUS, 44), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        pressable()
        setOnClickListener { pickSticker() }
    }

    private fun packMenu() {
        val p = pack ?: return
        showActions(p.name, listOf(
            Act(Icon.PENCIL, "Rename") { renamePack(p) },
            Act(Icon.CHECK, "Test WhatsApp link") { testLink(p) },
            Act(Icon.TRASH, "Delete pack", danger = true) { confirmDelete(p) }
        ))
    }

    private fun renamePack(p: Pack) =
        showInput("Rename pack", listOf("Pack name"), listOf(p.name)) { f ->
            if (f[0].isNotEmpty()) {
                store.rename(p.id, f[0])
                refresh()
            }
        }

    private fun confirmDelete(p: Pack) = showActions("Delete \"${p.name}\" and its stickers?", listOf(
        Act(Icon.TRASH, "Delete", danger = true) {
            store.delete(p.id)
            finish()
        }
    ))

    /** Reads our own provider the way WhatsApp does, so problems on this side show up here. */
    private fun testLink(p: Pack) {
        val base = "content://${StickerProvider.AUTHORITY}"
        val meta = try {
            contentResolver.query(Uri.parse("$base/metadata/${p.id}"), null, null, null, null)?.use { it.count } ?: -1
        } catch (e: Exception) { -2 }
        val stick = try {
            contentResolver.query(Uri.parse("$base/stickers/${p.id}"), null, null, null, null)?.use { it.count } ?: -1
        } catch (e: Exception) { -2 }
        val tray = try {
            contentResolver.openAssetFileDescriptor(Uri.parse("$base/stickers_asset/${p.id}/tray.png"), "r")
                ?.use { it.length } ?: -1L
        } catch (e: Exception) { -2L }
        showActions("WhatsApp link", listOf(
            Act(Icon.CHECK, "Metadata rows: $meta") { },
            Act(Icon.CHECK, "Sticker rows: $stick") { },
            Act(Icon.CHECK, "Tray file bytes: $tray") { }
        ))
    }

    private fun pickSticker() {
        if ((pack?.stickers?.size ?: 0) >= 30) {
            toast("This pack is full (30 stickers)")
            return
        }
        if (hasDraft(this, packId)) {
            showActions("Unfinished sticker", listOf(
                Act(Icon.PENCIL, "Continue editing") {
                    startActivity(Intent(this, EditorActivity::class.java).putExtra("packId", packId))
                },
                Act(Icon.IMAGE, "Choose a new photo") { choosePhoto() }
            ))
        } else {
            choosePhoto()
        }
    }

    private fun choosePhoto() {
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }, REQ_PICK)
    }

    private fun addToWhatsApp() {
        val p = pack ?: return
        val problems = store.problems(p.id)
        if (problems.isNotEmpty()) {
            showActions("Fix these first", problems.map { Act(Icon.CHECK, it) { } })
            return
        }
        val intent = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK")
            .putExtra("sticker_pack_id", p.id)
            .putExtra("sticker_pack_authority", StickerProvider.AUTHORITY)
            .putExtra("sticker_pack_name", p.name)
        try {
            startActivityForResult(intent, REQ_WA)
        } catch (e: ActivityNotFoundException) {
            toast("WhatsApp is not installed")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_PICK -> if (resultCode == RESULT_OK) {
                data?.data?.let { uri ->
                    startActivity(Intent(this, EditorActivity::class.java)
                        .putExtra("uri", uri.toString())
                        .putExtra("packId", packId)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                }
            }
            REQ_WA -> if (resultCode == RESULT_CANCELED) {
                toast(data?.getStringExtra("validation_error") ?: "WhatsApp rejected this pack")
            }
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
