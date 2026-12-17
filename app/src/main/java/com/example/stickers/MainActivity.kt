package com.example.stickers

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        const val REQ_PICK = 1
        const val REQ_WA = 2
    }

    private val store by lazy { PackStore(this) }
    private lateinit var list: ListView
    private var packs: List<Pack> = emptyList()
    private var pendingPackId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        root.addView(TextView(this).apply {
            text = "My Sticker Packs"; textSize = 26f; gravity = Gravity.CENTER_HORIZONTAL
        })
        root.addView(Button(this).apply { text = "New pack"; setOnClickListener { newPack() } })
        list = ListView(this).apply {
            setOnItemClickListener { _, _, pos, _ -> packMenu(packs[pos]) }
        }
        root.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        refresh()
    }

    private fun refresh() {
        packs = store.packs()
        list.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_1,
            packs.map { "${it.name}  ·  ${it.author}  (${it.stickers.size}/30)" }
        )
    }

    private fun newPack() = askFields("New sticker pack", listOf("Pack name", "Author")) { f ->
        if (f[0].isNotEmpty() && f[1].isNotEmpty()) {
            store.create(f[0], f[1])
            refresh()
        }
    }

    private fun askFields(
        title: String, hints: List<String>, initial: List<String> = emptyList(),
        onOk: (List<String>) -> Unit
    ) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 24, 56, 0)
        }
        val fields = hints.mapIndexed { i, h ->
            EditText(this).apply {
                hint = h
                setText(initial.getOrElse(i) { "" })
            }.also { box.addView(it) }
        }
        AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("Save") { _, _ -> onOk(fields.map { it.text.toString().trim() }) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun packMenu(p: Pack) {
        AlertDialog.Builder(this).setTitle(p.name)
            .setItems(arrayOf("Add stickers", "Add to WhatsApp", "Rename", "Delete")) { _, which ->
                when (which) {
                    0 -> pickImages(p.id)
                    1 -> addToWhatsApp(p)
                    2 -> askFields("Rename pack", listOf("Pack name"), listOf(p.name)) {
                        if (it[0].isNotEmpty()) {
                            store.rename(p.id, it[0])
                            refresh()
                        }
                    }
                    3 -> AlertDialog.Builder(this)
                        .setMessage("Delete \"${p.name}\" and all its stickers?")
                        .setPositiveButton("Delete") { _, _ -> store.delete(p.id); refresh() }
                        .setNegativeButton("Cancel", null)
                        .show()
                    else -> {}
                }
            }
            .show()
    }

    private fun pickImages(packId: String) {
        pendingPackId = packId
        startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }, REQ_PICK)
    }

    private fun addToWhatsApp(p: Pack) {
        if (p.stickers.size < 3) {
            toast("WhatsApp needs at least 3 stickers in a pack")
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
            REQ_PICK -> if (resultCode == RESULT_OK && data != null) importImages(data)
            REQ_WA -> if (resultCode == RESULT_CANCELED) {
                toast(data?.getStringExtra("validation_error") ?: "WhatsApp rejected this pack")
            }
        }
    }

    private fun importImages(data: Intent) {
        val id = pendingPackId ?: return
        val clip = data.clipData
        val uris: List<Uri> = if (clip != null) {
            (0 until clip.itemCount).map { clip.getItemAt(it).uri }
        } else {
            listOfNotNull(data.data)
        }
        var added = 0
        uris.forEach { uri ->
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            if (bmp != null && store.addSticker(id, bmp)) added++
        }
        toast("Added $added of ${uris.size} (max 30 per pack)")
        refresh()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}

