package com.example.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class Pack(val id: String, val name: String, val author: String, val stickers: MutableList<String>)

/** Everything lives in filesDir/packs, so packs survive app restarts. */
class PackStore(ctx: Context) {
    private val root = File(ctx.filesDir, "users/${Accounts.currentId(ctx)}/packs").apply { mkdirs() }
    private val index = File(root, "packs.json")

    fun packs(): List<Pack> {
        if (!index.exists()) return emptyList()
        val arr = JSONArray(index.readText())
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val s = o.getJSONArray("stickers")
            Pack(o.getString("id"), o.getString("name"), o.getString("author"),
                MutableList(s.length()) { s.getString(it) })
        }
    }

    fun fileFor(packId: String, name: String) = File(root, "$packId/$name")

    fun create(name: String, author: String): Pack {
        val p = Pack(UUID.randomUUID().toString().take(8), name, author, mutableListOf())
        save(packs() + p)
        File(root, p.id).mkdirs()
        return p
    }

    fun rename(id: String, name: String) =
        save(packs().map { if (it.id == id) it.copy(name = name) else it })

    fun delete(id: String) {
        save(packs().filter { it.id != id })
        File(root, id).deleteRecursively()
    }

    /** Returns false if the pack is full (30 stickers) or does not exist. */
    fun addSticker(id: String, src: Bitmap): Boolean {
        val all = packs()
        val pack = all.find { it.id == id } ?: return false
        if (pack.stickers.size >= 30) return false
        val square = squareCrop(src)
        val name = "s${System.currentTimeMillis()}.webp"
        fileFor(id, name).writeBytes(encodeWebp(square))
        val tray = fileFor(id, "tray.png")
        if (!tray.exists()) tray.outputStream().use {
            Bitmap.createScaledBitmap(square, 96, 96, true).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        pack.stickers.add(name)
        save(all)
        return true
    }

    /** Lists everything WhatsApp would reject, so the app can explain it. */
    fun problems(id: String): List<String> {
        val pack = packs().find { it.id == id } ?: return listOf("Pack not found")
        val out = mutableListOf<String>()
        if (pack.name.isBlank()) out += "Pack name is empty"
        if (pack.author.isBlank()) out += "Author is empty"
        if (pack.stickers.size < 3) out += "Needs at least 3 stickers (has ${pack.stickers.size})"
        val tray = fileFor(id, "tray.png")
        if (!tray.exists()) {
            out += "Tray icon is missing"
        } else {
            if (tray.length() > 50_000) out += "Tray icon is over 50 KB"
            if (pixelSize(tray) != (96 to 96)) out += "Tray icon must be 96x96"
        }
        pack.stickers.forEach { name ->
            val f = fileFor(id, name)
            if (!f.exists()) {
                out += "Sticker file missing: $name"
            } else {
                if (f.length() > 100_000) out += "A sticker is over 100 KB"
                if (pixelSize(f) != (512 to 512)) out += "A sticker is not 512x512"
            }
        }
        return out
    }

    private fun pixelSize(f: File): Pair<Int, Int> {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        return o.outWidth to o.outHeight
    }

    /** Removes one sticker from a pack and deletes its file. */
    fun deleteSticker(id: String, name: String) {
        val all = packs()
        all.find { it.id == id }?.stickers?.remove(name)
        save(all)
        fileFor(id, name).delete()
    }

    private fun squareCrop(src: Bitmap): Bitmap {
        val s = minOf(src.width, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - s) / 2, (src.height - s) / 2, s, s)
        return Bitmap.createScaledBitmap(cropped, 512, 512, true)
    }

    /** WhatsApp requires each sticker to be under 100 KB, so lower quality until it fits. */
    @Suppress("DEPRECATION")
    private fun encodeWebp(bmp: Bitmap): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY
                     else Bitmap.CompressFormat.WEBP
        var quality = 90
        while (true) {
            val out = ByteArrayOutputStream()
            bmp.compress(format, quality, out)
            if (out.size() <= 100_000 || quality <= 10) return out.toByteArray()
            quality -= 10
        }
    }

    private fun save(list: List<Pack>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("name", p.name)
                .put("author", p.author).put("stickers", JSONArray(p.stickers)))
        }
        index.writeText(arr.toString())
    }
}
